package com.etducky.lamplight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.etducky.lamplight.data.Item
import com.etducky.lamplight.data.RequestState
import com.etducky.lamplight.data.SeerrClient
import com.etducky.lamplight.data.SeerrTitle
import com.etducky.lamplight.data.ServerKind
import com.etducky.lamplight.data.Shelf
import com.etducky.lamplight.data.facts
import com.etducky.lamplight.data.state
import com.etducky.lamplight.data.state4k
import com.etducky.lamplight.data.toItem
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

private const val TYPING_PAUSE_MS = 400L
private val TEXT_COLUMN = 620.dp

/**
 * What is popular beyond your own library, from a Seerr requests server. Titles already on the
 * media server open to watch. Anything else can be requested, and never appears elsewhere in the
 * app until it has arrived.
 */
@Composable
fun DiscoverScreen(open: (String) -> Unit) {
    val seerr = app().seerr
    var connected by remember { mutableStateOf(seerr.isConnected) }
    if (connected) {
        DiscoverContent(seerr, open, onDisconnect = {
            seerr.signOut()
            connected = false
        })
    } else {
        ConnectRequests(seerr, onConnected = { connected = true })
    }
}

private suspend fun loadShelves(seerr: SeerrClient): List<Shelf> = coroutineScope {
    val rows = listOf(
        "Trending" to async { seerr.trending() },
        "Popular movies" to async { seerr.popularMovies() },
        "Popular series" to async { seerr.popularSeries() },
        "Upcoming movies" to async { seerr.upcomingMovies() },
        "Recent requests" to async { seerr.recentRequests() },
    )
    rows.map { (title, titles) -> Shelf(title, titles.await().map { it.toItem() }) }
}

@Composable
private fun DiscoverContent(seerr: SeerrClient, open: (String) -> Unit, onDisconnect: () -> Unit) {
    var typed by rememberSaveable { mutableStateOf("") }
    var term by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(typed) {
        delay(TYPING_PAUSE_MS)
        term = typed
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(start = SCREEN_PADDING, end = SCREEN_PADDING, top = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppTextField("Search for something to request", typed, Modifier.weight(1f)) { typed = it }
            PillButton(onClick = onDisconnect) { Text("Disconnect") }
        }
        if (term.isBlank()) DiscoverShelves(seerr, open) else DiscoverResults(seerr, term, open)
    }
}

@Composable
private fun DiscoverShelves(seerr: SeerrClient, open: (String) -> Unit) {
    val load by rememberLoad(cacheKey = "discover") { loadShelves(seerr) }
    LoadView(load) { shelves ->
        LazyColumn(
            contentPadding = PaddingValues(vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(shelves.size) { index -> ItemRow(shelves[index].title, shelves[index].items, open) }
        }
    }
}

@Composable
private fun DiscoverResults(seerr: SeerrClient, term: String, open: (String) -> Unit) {
    val load by rememberLoad(term) { seerr.search(term).map { it.toItem() } }
    LoadView(load) { found ->
        if (found.isEmpty()) Message("Nothing found for \"$term\".") else PosterGrid(found, open)
    }
}

/** One title from the requests server: watch it if it is here, request it if it is not. */
@Composable
fun RequestScreen(mediaType: String, tmdbId: Int, open: (String) -> Unit) {
    val seerr = app().seerr
    val load by rememberLoad(mediaType, tmdbId) {
        coroutineScope {
            val title = async { seerr.title(mediaType, tmdbId) }
            val settings = async { seerr.settings() }
            title.await() to settings.await().takes4k(mediaType)
        }
    }
    LoadView(load) { (title, offers4k) ->
        val item = title.toItem()
        Box(Modifier.fillMaxSize()) {
            Backdrop(item)
            Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(SCREEN_PADDING).widthIn(max = TEXT_COLUMN),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(item.name, style = MaterialTheme.typography.displaySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(item.facts, color = Mist, style = MaterialTheme.typography.bodyMedium)
                Text(item.overview.orEmpty(), maxLines = 5, overflow = TextOverflow.Ellipsis)
                RequestAction(seerr, item, title, offers4k, open)
            }
        }
    }
}

@Composable
private fun RequestAction(seerr: SeerrClient, item: Item, title: SeerrTitle, offers4k: Boolean, open: (String) -> Unit) {
    val libraryId = item.request?.libraryId
    var problem by remember { mutableStateOf("") }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (title.state() == RequestState.AVAILABLE && libraryId != null) {
            PillButton(onClick = { open(itemRoute(libraryId)) }, modifier = Modifier.initialFocus(), primary = true) { Text("Watch") }
        } else {
            RequestButton(seerr, title, title.state(), "Request", is4k = false, onProblem = { problem = it })
        }
        if (offers4k) RequestButton(seerr, title, title.state4k(), "Request in 4K", is4k = true, onProblem = { problem = it })
    }
    Text(problem, color = Mist)
}

/** A button while the title can still be asked for, and a plain line once it has been or has arrived. */
@Composable
private fun RequestButton(
    seerr: SeerrClient,
    title: SeerrTitle,
    initial: RequestState,
    label: String,
    is4k: Boolean,
    onProblem: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var state by remember(title.id, is4k) { mutableStateOf(initial) }
    if (state != RequestState.NOT_REQUESTED) {
        Text(if (is4k) "4K: ${state.label.lowercase()}" else state.label, color = Mist)
        return
    }
    PillButton(primary = !is4k, modifier = if (is4k) Modifier else Modifier.initialFocus(), onClick = {
        scope.launchSafely(onError = onProblem) {
            seerr.request(title.mediaType, title.id, is4k)
            state = RequestState.REQUESTED
        }
    }) { Text(label) }
}

/**
 * Connects the Discover section to a requests server. The server decides which kinds of account
 * may sign in, so one box takes either an email address or a media server username.
 */
@Composable
private fun ConnectRequests(seerr: SeerrClient, onConnected: () -> Unit) {
    val session = app().session
    val scope = rememberCoroutineScope()
    val usesPassword = session.kind != ServerKind.PLEX
    var address by rememberSaveable { mutableStateOf(session.seerrUrl) }
    var name by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    val field = Modifier.width(480.dp)
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Connect a requests server", style = MaterialTheme.typography.headlineMedium)
        Text("Use the account you sign in to Seerr with in a browser.", color = Mist)
        AppTextField("Requests address, for example requests.example.com", address, field) { address = it }
        if (usesPassword) {
            AppTextField("Email or username", name, field) { name = it }
            AppTextField("Password", password, field, hidden = true) { password = it }
        }
        PillButton(primary = true, onClick = {
            status = "Connecting…"
            scope.launchSafely(onError = { status = it }) {
                seerr.signIn(address, name, password)
                onConnected()
            }
        }) { Text("Connect") }
        Text(status, color = Mist)
    }
}
