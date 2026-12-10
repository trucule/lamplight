package com.etducky.lamplight.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

private const val API = "/api/v1"
private const val SESSION_COOKIE = "connect.sid="
private const val TMDB_IMAGES = "https://image.tmdb.org/t/p"
private const val RECENT_REQUESTS = 12

private val seerrJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
    coerceInputValues = true
}

/** Where a title stands on the requests server. */
enum class RequestState(val label: String) {
    AVAILABLE("On your server"),
    REQUESTED("Requested"),
    NOT_REQUESTED("Not on your server"),
}

/** Seerr's status numbers: 2 and 3 are pending and processing, 4 and 5 are partly and fully available. */
private val STATES = mapOf(
    2 to RequestState.REQUESTED,
    3 to RequestState.REQUESTED,
    4 to RequestState.AVAILABLE,
    5 to RequestState.AVAILABLE,
)

/** What a card needs to know about a title from the requests server. */
data class RequestInfo(val state: RequestState, val libraryId: String?)

@Serializable
data class SeerrPage(val results: List<SeerrTitle> = emptyList())

@Serializable
data class SeerrTitle(
    val id: Int = 0,
    val mediaType: String = "",
    val title: String? = null,
    val name: String? = null,
    val overview: String? = null,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val releaseDate: String? = null,
    val firstAirDate: String? = null,
    val mediaInfo: SeerrMediaInfo? = null,
)

/** The library id is filled in once the title is on the media server. Its name depends on the server kind. */
@Serializable
data class SeerrMediaInfo(
    val status: Int = 1,
    val status4k: Int = 1,
    val jellyfinMediaId: String? = null,
    val ratingKey: String? = null,
)

/** What the requests server allows: which accounts can sign in, and whether it takes 4K requests. */
@Serializable
data class SeerrSettings(
    val localLogin: Boolean = true,
    val mediaServerLogin: Boolean = true,
    val movie4kEnabled: Boolean = false,
    val series4kEnabled: Boolean = false,
) {
    fun takes4k(mediaType: String): Boolean = if (mediaType == "tv") series4kEnabled else movie4kEnabled
}

@Serializable
private data class SeerrError(val message: String? = null)

@Serializable
private data class SeerrLocalLogin(val email: String, val password: String)

@Serializable
private data class SeerrRequests(val results: List<SeerrRequest> = emptyList())

@Serializable
private data class SeerrRequest(val media: SeerrRequestMedia = SeerrRequestMedia())

@Serializable
private data class SeerrRequestMedia(val tmdbId: Int = 0, val mediaType: String = "")

@Serializable
private data class SeerrLogin(val username: String, val password: String)

@Serializable
private data class SeerrPlexLogin(val authToken: String)

@Serializable
private data class SeerrNewRequest(val mediaType: String, val mediaId: Int, val seasons: String? = null, val is4k: Boolean = false)

fun SeerrTitle.state(): RequestState = mediaInfo?.status?.let { STATES[it] } ?: RequestState.NOT_REQUESTED

fun SeerrTitle.state4k(): RequestState = mediaInfo?.status4k?.let { STATES[it] } ?: RequestState.NOT_REQUESTED

/**
 * Which sign-in to use. A local Seerr account signs in by email. A media server account signs in
 * by username, when the requests server allows that at all.
 */
fun usesLocalLogin(settings: SeerrSettings, name: String): Boolean =
    settings.localLogin && ("@" in name || !settings.mediaServerLogin)

private fun SeerrTitle.libraryId(): String? = mediaInfo?.jellyfinMediaId ?: mediaInfo?.ratingKey

private fun tmdbImage(size: String, path: String?): String? = path?.let { "$TMDB_IMAGES/$size$it" }

/** A title as a card for the Discover section. Pressing it opens the request page. */
fun SeerrTitle.toItem(): Item = Item(
    id = "$mediaType/$id",
    name = title ?: name ?: "",
    type = if (mediaType == "tv") "Series" else "Movie",
    overview = overview,
    productionYear = (releaseDate ?: firstAirDate)?.take(4)?.toIntOrNull(),
    remoteArt = ArtPaths(tmdbImage("w342", posterPath), tmdbImage("w780", backdropPath), tmdbImage("w1280", backdropPath)),
    request = RequestInfo(state(), libraryId()),
)

/** The same title as an ordinary library card, for titles that are already on the media server. */
fun SeerrTitle.toLibraryItem(): Item? {
    val libraryId = libraryId()?.takeIf { state() == RequestState.AVAILABLE } ?: return null
    return toItem().copy(id = libraryId, request = null)
}

/** Picks the session cookie out of a sign-in answer. */
fun sessionCookie(setCookieHeaders: List<String>): String? =
    setCookieHeaders.firstOrNull { it.startsWith(SESSION_COOKIE) }?.substringBefore(';')

/**
 * A Seerr requests server (the successor to Overseerr and Jellyseerr). It lists what is popular,
 * knows which of it is already on the media server, and takes requests for the rest.
 */
class SeerrClient(private val session: Session) {
    private val client = HttpClient(OkHttp) {
        expectSuccess = true
        install(ContentNegotiation) { json(seerrJson) }
    }

    val isConnected: Boolean get() = session.seerrUrl.isNotEmpty() && session.seerrCookie.isNotEmpty()

    /** Reads what the server allows. Needs no sign-in. */
    suspend fun settings(base: String = session.seerrUrl): SeerrSettings =
        client.get { url("$base$API/settings/public") }.body()

    /**
     * Signs in the way the requests server allows: a Plex account by its token, a local Seerr
     * account by email, or a media server account by username.
     */
    suspend fun signIn(address: String, name: String, password: String) {
        val base = normalizeServerUrl(address, ServerKind.JELLYFIN)
        val settings = settings(base)
        val response = client.post {
            expectSuccess = false
            contentType(ContentType.Application.Json)
            when {
                session.kind == ServerKind.PLEX -> login(base, "plex", SeerrPlexLogin(session.token))
                usesLocalLogin(settings, name) -> login(base, "local", SeerrLocalLogin(name.trim(), password))
                else -> login(base, "jellyfin", SeerrLogin(name.trim(), password))
            }
        }
        if (!response.status.isSuccess()) error(signInProblem(response))
        val cookie = sessionCookie(response.headers.getAll("Set-Cookie").orEmpty())
        session.seerrUrl = base
        session.seerrCookie = cookie ?: error("The requests server did not start a session.")
    }

    private inline fun <reified T> HttpRequestBuilder.login(base: String, kind: String, body: T) {
        url("$base$API/auth/$kind")
        setBody(body)
    }

    /** The server's own explanation when it gives one, since a bare status number says little. */
    private suspend fun signInProblem(response: HttpResponse): String {
        val reason = runCatching { response.body<SeerrError>().message }.getOrNull()
        val detail = reason ?: "status ${response.status.value}"
        return "The requests server did not sign you in ($detail). Check the email or username and the password."
    }

    fun signOut() {
        session.seerrCookie = ""
    }

    suspend fun trending(): List<SeerrTitle> = titles("/discover/trending")

    suspend fun popularMovies(): List<SeerrTitle> = titles("/discover/movies")

    suspend fun popularSeries(): List<SeerrTitle> = titles("/discover/tv")

    suspend fun upcomingMovies(): List<SeerrTitle> =
        titles("/discover/movies") { parameter("primaryReleaseDateGte", LocalDate.now().toString()) }

    suspend fun search(term: String): List<SeerrTitle> = titles("/search") { parameter("query", term.trim()) }

    suspend fun title(mediaType: String, id: Int): SeerrTitle {
        val found: SeerrTitle = client.get { seerr("/$mediaType/$id") }.body()
        return found.copy(mediaType = mediaType)
    }

    /** The request list holds ids only, so each title is looked up, all at once. */
    suspend fun recentRequests(): List<SeerrTitle> = coroutineScope {
        val requests: SeerrRequests = client.get {
            seerr("/request")
            parameter("take", RECENT_REQUESTS)
            parameter("sort", "added")
        }.body()
        requests.results.map { it.media }.distinct().map { async { title(it.mediaType, it.tmdbId) } }.awaitAll()
    }

    /** Asks for a movie, or for every season of a series, in the standard or the 4K version. */
    suspend fun request(mediaType: String, id: Int, is4k: Boolean) {
        client.post {
            seerr("/request")
            contentType(ContentType.Application.Json)
            setBody(SeerrNewRequest(mediaType, id, seasons = "all".takeIf { mediaType == "tv" }, is4k = is4k))
        }
    }

    private suspend fun titles(path: String, configure: HttpRequestBuilder.() -> Unit = {}): List<SeerrTitle> {
        val page: SeerrPage = client.get {
            seerr(path)
            configure()
        }.body()
        return page.results.filter { it.mediaType == "movie" || it.mediaType == "tv" }
    }

    private fun HttpRequestBuilder.seerr(path: String) {
        url(session.seerrUrl + API + path)
        header("Cookie", session.seerrCookie)
    }
}
