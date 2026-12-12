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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.etducky.lamplight.LamplightApp
import com.etducky.lamplight.data.SeerrClient
import com.etducky.lamplight.data.Shelf
import com.etducky.lamplight.data.DiscoverFilter
import com.etducky.lamplight.data.arrangeMenu
import com.etducky.lamplight.data.matching
import com.etducky.lamplight.data.moveMenuEntry
import com.etducky.lamplight.BuildConfig
import com.etducky.lamplight.data.Item
import com.etducky.lamplight.data.factsFor
import com.etducky.lamplight.data.oneCardPerTitle
import com.etducky.lamplight.data.title
import kotlinx.coroutines.CancellationException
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
    val shelves: List<Shelf>,
    val trending: List<Item>,
) {
    /** What the screen is about before anything has focus. */
    val lead: Item? get() = resume.firstOrNull() ?: nextUp.firstOrNull() ?: latest.firstOrNull()
}

private suspend fun loadHome(app: LamplightApp): HomeData = coroutineScope {
    val api = app.api
    val resume = async { api.resume() }
    val nextUp = async { api.nextUp() }
    val latest = async { api.latest() }
    val libraries = async { api.views() }
    val shelves = async { optional { api.recommendations() } }
    val trending = async { optional { trendingOnServer(app.seerr) } }
    HomeData(oneCardPerTitle(resume.await()), oneCardPerTitle(nextUp.await()), latest.await(), libraries.await(), shelves.await(), trending.await())
}

/** What is popular right now, narrowed to what is already in the library. Empty until Discover is connected. */
private suspend fun trendingOnServer(seerr: SeerrClient): List<Item> =
    if (seerr.isConnected) matching(seerr.trending(), DiscoverFilter(onServer = true)) else emptyList()

/** Suggestions are extras. If a server cannot supply them the rest of Home still loads. */
private suspend fun <T> optional(request: suspend () -> List<T>): List<T> = try {
    request()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    emptyList()
}

@Composable
fun HomeScreen(open: (String) -> Unit) {
    val app = app()
    val load by rememberLoad(cacheKey = "home") { loadHome(app) }
    LoadView(load) { home -> HomeContent(home, open) }
}

/**
 * The picture and the words at the top always describe the card that has focus. Libraries sit
 * along the top edge, one press away, and the rows below start with what you were watching.
 */
@Composable
private fun HomeContent(home: HomeData, open: (String) -> Unit) {
    // Held as state and read only by the backdrop and the hero, so moving focus redraws those two and not the rows.
    val focused = remember { mutableStateOf(home.lead) }
    val onFocused: (Item) -> Unit = remember { { focused.value = it } }
    Box(Modifier.fillMaxSize()) {
        FocusedBackdrop(focused)
        Column {
            TopBar(home.libraries, open)
            FocusedHero(focused)
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { ItemRow("Continue watching", home.resume, open, wide = true, onFocused = onFocused) }
                item { ItemRow("Next up", home.nextUp, open, wide = true, onFocused = onFocused) }
                items(home.shelves) { shelf -> ItemRow(shelf.title, shelf.items, open, onFocused = onFocused) }
                item { ItemRow("Trending, and on your server", home.trending, open, onFocused = onFocused) }
                item { ItemRow("Recently added", home.latest, open, onFocused = onFocused) }
            }
        }
    }
}

@Composable
private fun FocusedBackdrop(focused: State<Item?>) = Backdrop(focused.value)

@Composable
private fun FocusedHero(focused: State<Item?>) = Hero(focused.value, Modifier.height(HERO_HEIGHT))

/** One button along the top of Home. */
private data class MenuEntry(val key: String, val label: String, val route: String)

/**
 * Live TV is one entry of its own, whether the channels come from the media server, from playlists
 * or from both. The server's own live TV library is folded into it.
 */
private fun menuEntries(libraries: List<Item>, hasPlaylists: Boolean, hasApps: Boolean): List<MenuEntry> {
    val (liveTv, others) = libraries.partition { it.collectionType == LIVE_TV_COLLECTION }
    val live = MenuEntry("livetv", "Live TV", LIVE_TV).takeIf { liveTv.isNotEmpty() || hasPlaylists }
    return listOf(MenuEntry("search", "Search", BROWSE_ALL)) +
        others.map { MenuEntry("library/${it.id}", it.name, routeFor(it)) } +
        listOfNotNull(live, MenuEntry("discover", "Discover", DISCOVER), MenuEntry("apps", "Apps", APPS).takeIf { hasApps })
}

private const val LIVE_TV_COLLECTION = "livetv"

private val MOVE_STEPS = mapOf(Key.DirectionLeft to -1, Key.DirectionRight to 1)
private val PLACE_KEYS = setOf(Key.Back, Key.DirectionUp, Key.DirectionDown)

/**
 * Search, the libraries and Discover, in the order the user has put them. Holding Select on a
 * button picks it up, Left and Right carry it along the row, and Select puts it down.
 */
@Composable
private fun TopBar(libraries: List<Item>, open: (String) -> Unit) {
    val session = app().session
    val hasPlaylists = app().playlists.hasPlaylists
    val entries = remember(libraries, hasPlaylists) { menuEntries(libraries, hasPlaylists, BuildConfig.KIOSK).associateBy { it.key } }
    var order by remember(entries) { mutableStateOf(arrangeMenu(entries.keys.toList(), session.menuOrder)) }
    var carried by remember { mutableStateOf<String?>(null) }
    val move: (String, Int) -> Unit = { key, step ->
        order = moveMenuEntry(order, key, step)
        session.menuOrder = order
    }
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = SCREEN_PADDING, end = SCREEN_PADDING, top = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(order, key = { _, key -> key }) { index, key ->
                    entries[key]?.let { entry ->
                        MenuButton(
                            entry = entry,
                            first = index == 0,
                            carried = carried == key,
                            onOpen = { open(entry.route) },
                            onCarry = { carried = key.takeIf { carried != key } },
                            onMove = { step -> move(key, step) },
                        )
                    }
                }
            }
            PillButton(onClick = { open(PROFILES) }) { Text(session.activeName.ifEmpty { "Profiles" }) }
            Clock()
        }
        if (carried != null) {
            Text(
                text = "Left and Right move it. Select puts it down.",
                color = Mist,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = SCREEN_PADDING, top = 6.dp),
            )
        }
    }
}

@Composable
private fun MenuButton(
    entry: MenuEntry,
    first: Boolean,
    carried: Boolean,
    onOpen: () -> Unit,
    onCarry: () -> Unit,
    onMove: (Int) -> Unit,
) {
    val start = if (first) Modifier.initialFocus() else Modifier
    PillButton(
        onClick = if (carried) onCarry else onOpen,
        onLongClick = onCarry,
        primary = carried,
        modifier = start.onPreviewKeyEvent { event -> carried && carryKey(event, onMove, onCarry) },
    ) { Text(entry.label) }
}

/** While a button is carried, Left and Right move it and leaving the row puts it down. */
private fun carryKey(event: KeyEvent, onMove: (Int) -> Unit, onPlace: () -> Unit): Boolean {
    val step = MOVE_STEPS[event.key]
    val pressed = event.type == KeyEventType.KeyDown
    if (step != null && pressed) onMove(step)
    if (event.key in PLACE_KEYS && pressed) onPlace()
    return step != null || event.key == Key.Back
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
            Text(item.factsFor(""), color = Mist, style = MaterialTheme.typography.bodyMedium)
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
