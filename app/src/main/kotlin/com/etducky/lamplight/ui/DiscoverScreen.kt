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
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.etducky.lamplight.data.Item
import com.etducky.lamplight.data.RequestState
import com.etducky.lamplight.data.SeerrClient
import com.etducky.lamplight.data.ServerKind
import com.etducky.lamplight.data.Shelf
import com.etducky.lamplight.data.facts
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
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it },
                label = { androidx.compose.material3.Text("Search for something to request") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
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
    val load by rememberLoad(mediaType, tmdbId) { seerr.title(mediaType, tmdbId).toItem() }
    LoadView(load) { item ->
        Box(Modifier.fillMaxSize()) {
            Backdrop(item)
            Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(SCREEN_PADDING).widthIn(max = TEXT_COLUMN),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(item.name, style = MaterialTheme.typography.displaySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(item.facts, color = Mist, style = MaterialTheme.typography.bodyMedium)
                Text(item.overview.orEmpty(), maxLines = 5, overflow = TextOverflow.Ellipsis)
                RequestAction(seerr, item, mediaType, tmdbId, open)
            }
        }
    }
}

@Composable
private fun RequestAction(seerr: SeerrClient, item: Item, mediaType: String, tmdbId: Int, open: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var state by remember(item.id) { mutableStateOf(item.request?.state ?: RequestState.NOT_REQUESTED) }
    var problem by remember { mutableStateOf("") }
    val libraryId = item.request?.libraryId
    when {
        state == RequestState.AVAILABLE && libraryId != null ->
            PillButton(onClick = { open(itemRoute(libraryId)) }, modifier = Modifier.initialFocus(), primary = true) { Text("Watch") }
        state == RequestState.AVAILABLE -> Text("This is on your server.", color = Mist)
        state == RequestState.REQUESTED -> Text("Requested. It will show up in your library when it arrives.", color = Mist)
        else -> PillButton(primary = true, modifier = Modifier.initialFocus(), onClick = {
            scope.launchSafely(onError = { problem = it }) {
                seerr.request(mediaType, tmdbId)
                state = RequestState.REQUESTED
            }
        }) { Text("Request") }
    }
    Text(problem, color = Mist)
}

/** Connects the Discover section to a requests server, with the same account as the media server. */
@Composable
private fun ConnectRequests(seerr: SeerrClient, onConnected: () -> Unit) {
    val session = app().session
    val scope = rememberCoroutineScope()
    val usesPassword = session.kind != ServerKind.PLEX
    var address by rememberSaveable { mutableStateOf(session.seerrUrl) }
    var username by rememberSaveable { mutableStateOf(session.activeName) }
    var password by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Connect a requests server", style = MaterialTheme.typography.headlineMedium)
        Text("Discover uses a Seerr server to show what is popular and take requests.", color = Mist)
        ConnectField("Requests address, for example requests.example.com", address) { address = it }
        if (usesPassword) {
            ConnectField("Username", username) { username = it }
            ConnectField("Password", password, hidden = true) { password = it }
        }
        PillButton(primary = true, onClick = {
            status = "Connecting…"
            scope.launchSafely(onError = { status = it }) {
                seerr.signIn(address, username, password)
                onConnected()
            }
        }) { Text("Connect") }
        Text(status, color = Mist)
    }
}

@Composable
private fun ConnectField(label: String, value: String, hidden: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { androidx.compose.material3.Text(label) },
        singleLine = true,
        visualTransformation = if (hidden) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        modifier = Modifier.width(480.dp),
    )
}
