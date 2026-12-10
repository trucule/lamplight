package com.etducky.lamplight.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.JsonObject

/** Emby measures time in 100 ns ticks. */
const val TICKS_PER_MS = 10_000L
private const val TICKS_PER_SECOND = 10_000_000L
private const val SECONDS_PER_MINUTE = 60L
private const val MINUTES_PER_HOUR = 60L

/** A position, as on a player: 1:04:09. */
fun formatTicks(ticks: Long): String {
    val seconds = ticks / TICKS_PER_SECOND
    val minutes = seconds / SECONDS_PER_MINUTE
    return "%d:%02d:%02d".format(minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR, seconds % SECONDS_PER_MINUTE)
}

/** A length, as people say it: 52 min, or 1 h 52 min. */
fun formatRuntime(ticks: Long): String {
    val minutes = (ticks / TICKS_PER_SECOND / SECONDS_PER_MINUTE).coerceAtLeast(1)
    val hours = minutes / MINUTES_PER_HOUR
    return if (hours > 0) "$hours h ${minutes % MINUTES_PER_HOUR} min" else "$minutes min"
}

// Property names are camelCase here and PascalCase on the wire. See embyJson in EmbyServer.kt.
// Plex answers are translated into these same shapes in PlexMapping.kt.

@Serializable
data class LoginRequest(val username: String, val pw: String)

@Serializable
data class AuthResult(val user: User, val accessToken: String)

@Serializable
data class User(val id: String, val name: String = "")

@Serializable
data class ItemsPage(val items: List<Item> = emptyList(), val totalRecordCount: Int = 0)

@Serializable
data class UserData(
    val playbackPositionTicks: Long = 0,
    val played: Boolean = false,
    val isFavorite: Boolean = false,
)

@Serializable
data class Item(
    val id: String = "",
    val name: String = "",
    val type: String = "",
    val collectionType: String? = null,
    val isFolder: Boolean = false,
    val overview: String? = null,
    val seriesName: String? = null,
    val seriesId: String? = null,
    val seasonId: String? = null,
    val backdropImageTags: List<String> = emptyList(),
    val parentBackdropItemId: String? = null,
    val indexNumber: Int? = null,
    val parentIndexNumber: Int? = null,
    val productionYear: Int? = null,
    val officialRating: String? = null,
    val runTimeTicks: Long? = null,
    val userData: UserData? = null,
    val albumArtist: String? = null,
    val albumId: String? = null,
    val channelNumber: String? = null,
    val channelId: String? = null,
    val currentProgram: Item? = null,
    val startDate: String? = null,
    val endDate: String? = null,
    val mediaStreams: List<MediaStream> = emptyList(),
    val chapters: List<Chapter> = emptyList(),
    /** Set only for Plex, which addresses pictures and files by path. */
    @Transient val art: ArtPaths? = null,
    @Transient val mediaPath: String? = null,
)

@Serializable
data class Chapter(val startPositionTicks: Long = 0, val markerType: String? = null)

/** A signed-in user on one server. Several can be saved and switched between. */
@Serializable
data class Profile(
    val userId: String,
    val name: String,
    val token: String,
    val serverUrl: String = "",
    val kind: ServerKind = ServerKind.EMBY,
)

/** Audio and subtitle streams picked on the detail page. -1 leaves the choice to the server. */
data class TrackChoice(val audioIndex: Int = -1, val subtitleIndex: Int = -1)

val Item.isEpisode: Boolean get() = type == "Episode"

val Item.episodeCode: String? get() = indexNumber?.let { "S${parentIndexNumber ?: 1}E$it" }

val Item.resumeTicks: Long get() = userData?.playbackPositionTicks ?: 0L

/** Year, rating and length on one line, for under a title. */
val Item.facts: String
    get() = listOfNotNull(productionYear?.toString(), officialRating, runTimeTicks?.let(::formatRuntime)).joinToString("     ")

/** "20 min left" for something started, otherwise its length. */
val Item.timeLeft: String
    get() {
        val total = runTimeTicks ?: return ""
        return if (resumeTicks > 0) "${formatRuntime(total - resumeTicks)} left" else formatRuntime(total)
    }

/** How far through the item the user is, from 0 to 1. */
val Item.progress: Float
    get() {
        val total = runTimeTicks?.takeIf { it > 0 } ?: return 0f
        val position = userData?.playbackPositionTicks ?: 0L
        return (position.toFloat() / total).coerceIn(0f, 1f)
    }

val Item.title: String
    get() = if (isEpisode) listOfNotNull(seriesName, episodeCode).joinToString(" ").ifEmpty { name } else name

@Serializable
data class PlaybackInfoRequest(val deviceProfile: JsonObject)

@Serializable
data class PlaybackInfo(val mediaSources: List<MediaSource> = emptyList(), val playSessionId: String? = null)

@Serializable
data class MediaSource(
    val id: String,
    val supportsDirectPlay: Boolean = false,
    val supportsDirectStream: Boolean = false,
    val directStreamUrl: String? = null,
    val transcodingUrl: String? = null,
    val liveStreamId: String? = null,
    val mediaStreams: List<MediaStream> = emptyList(),
)

@Serializable
data class MediaStream(
    val index: Int = -1,
    val type: String = "",
    val language: String? = null,
    val displayTitle: String? = null,
    val deliveryMethod: String? = null,
    val deliveryUrl: String? = null,
) {
    val label: String get() = displayTitle ?: language ?: "Track $index"
}

@Serializable
data class PlaybackReport(
    val itemId: String,
    val mediaSourceId: String,
    val playSessionId: String?,
    val positionTicks: Long,
    val isPaused: Boolean,
    val playMethod: String,
    val liveStreamId: String? = null,
    val runTimeTicks: Long? = null,
    val canSeek: Boolean = true,
)
