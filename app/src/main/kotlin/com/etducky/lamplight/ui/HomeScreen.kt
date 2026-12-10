package com.etducky.lamplight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.etducky.lamplight.data.MediaServer
import com.etducky.lamplight.data.Item
import com.etducky.lamplight.data.facts
import com.etducky.lamplight.data.title
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private const val CLOCK_TICK_MS = 20_000L
private val CLOCK = DateTimeFormatter.ofPattern("h:mm")
private val HERO_HEIGHT = 196.dp

private data class HomeData(
    val resume: List<Item>,
    val nextUp: List<Item>,
    val latest: List<Item>,
    val libraries: List<Item>,
) {
    /** What the screen is about before anything has focus. */
    val lead: Item? get() = resume.firstOrNull() ?: nextUp.firstOrNull() ?: latest.firstOrNull()
}

private suspend fun loadHome(api: MediaServer): HomeData = coroutineScope {
    val resume = async { api.resume() }
    val nextUp = async { api.nextUp() }
    val latest = async { api.latest() }
    val libraries = async { api.views() }
    HomeData(resume.await(), nextUp.await(), latest.await(), libraries.await())
}

@Composable
fun HomeScreen(open: (String) -> Unit) {
    val api = app().api
    val load by rememberLoad(cacheKey = "home") { loadHome(api) }
    LoadView(load) { home -> HomeContent(home, open) }
}

/**
 * The picture and the words at the top always describe the card that has focus. Libraries sit
 * along the top edge, one press away, and the rows below start with what you were watching.
 */
@Composable
private fun HomeContent(home: HomeData, open: (String) -> Unit) {
    var focused by remember { mutableStateOf(home.lead) }
    val onFocused: (Item) -> Unit = { focused = it }
    Box(Modifier.fillMaxSize()) {
        Backdrop(focused)
        Column {
            TopBar(home.libraries, open)
            Hero(focused, Modifier.height(HERO_HEIGHT))
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { ItemRow("Continue watching", home.resume, open, wide = true, onFocused = onFocused) }
                item { ItemRow("Next up", home.nextUp, open, wide = true, onFocused = onFocused) }
                item { ItemRow("Recently added", home.latest, open, onFocused = onFocused) }
            }
        }
    }
}

@Composable
private fun TopBar(libraries: List<Item>, open: (String) -> Unit) {
    val session = app().session
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = SCREEN_PADDING, end = SCREEN_PADDING, top = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            item { PillButton(onClick = { open(BROWSE_ALL) }, modifier = Modifier.initialFocus()) { Text("Search") } }
            items(libraries) { library -> PillButton(onClick = { open(routeFor(library)) }) { Text(library.name) } }
        }
        PillButton(onClick = { open(PROFILES) }) { Text(session.activeName.ifEmpty { "Profiles" }) }
        Clock()
    }
}

@Composable
private fun Clock() {
    val time by produceState(LocalTime.now()) {
        while (true) {
            delay(CLOCK_TICK_MS)
            value = LocalTime.now()
        }
    }
    Text(CLOCK.format(time), color = Mist, style = MaterialTheme.typography.titleMedium)
}

/** Title, the facts worth knowing before pressing play, and two lines of what it is about. */
@Composable
private fun Hero(item: Item?, modifier: Modifier) {
    Column(
        modifier = modifier.padding(horizontal = SCREEN_PADDING).widthIn(max = 600.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
    ) {
        if (item != null) {
            Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.displaySmall)
            Text(item.facts, color = Mist, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = item.overview.orEmpty(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
    }
}
