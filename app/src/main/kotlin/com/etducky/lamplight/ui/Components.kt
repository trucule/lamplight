package com.etducky.lamplight.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.etducky.lamplight.LamplightApp
import com.etducky.lamplight.data.Item
import com.etducky.lamplight.data.MediaServer
import com.etducky.lamplight.data.progress
import com.etducky.lamplight.data.timeLeft
import com.etducky.lamplight.data.title
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.delay

val POSTER_WIDTH = 150.dp
val WIDE_WIDTH = 264.dp
private const val POSTER_ASPECT = 2f / 3f
private const val WIDE_ASPECT = 16f / 9f
private const val BACKDROP_SETTLE_MS = 400L
private const val BACKDROP_FADE_MS = 300
private val SQUARE_TYPES = setOf("MusicAlbum", "MusicArtist", "Audio", "TvChannel")
private val BADGE_COLOR = Color(0xB3000000)

/** Darkens the left side, where the text sits, and fades the picture out toward the rows below. */
private val SIDE_SCRIM = Brush.horizontalGradient(
    0f to Ink.copy(alpha = 0.92f),
    0.55f to Ink.copy(alpha = 0.55f),
    1f to Ink.copy(alpha = 0.15f),
)
private val FLOOR_SCRIM = Brush.verticalGradient(0f to Color.Transparent, 0.5f to Ink.copy(alpha = 0.7f), 0.78f to Ink)

@Composable
fun app(): LamplightApp = LocalContext.current.applicationContext as LamplightApp

// Titles from the requests server carry full picture addresses. Everything else asks its media server.
fun MediaServer.posterOf(item: Item): String = item.remoteArt?.poster ?: posterUrl(item)

fun MediaServer.wideOf(item: Item): String = item.remoteArt?.wide ?: wideUrl(item)

fun MediaServer.backdropOf(item: Item): String = item.remoteArt?.backdrop ?: backdropUrl(item)

/** Any picture from the server. It fades in over a plain tile, so a slow image never leaves a hole. */
@Composable
fun Artwork(url: String?, modifier: Modifier, contentScale: ContentScale = ContentScale.Crop, tile: Color = Slate) {
    val context = LocalContext.current
    val request = remember(url) { ImageRequest.Builder(context).data(url).crossfade(true).build() }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = contentScale,
        modifier = modifier.background(tile),
    )
}

/**
 * The full-screen picture behind a screen. It follows [item] after a short pause, so moving
 * quickly along a row does not load a picture for every card passed on the way.
 */
@Composable
fun Backdrop(item: Item?) {
    val api = app().api
    val url by produceState(item?.let(api::backdropOf), item?.id) {
        delay(BACKDROP_SETTLE_MS)
        value = item?.let(api::backdropOf)
    }
    Box(Modifier.fillMaxSize()) {
        Crossfade(targetState = url, animationSpec = tween(BACKDROP_FADE_MS), label = "backdrop") { shown ->
            if (shown != null) Artwork(shown, Modifier.fillMaxSize(), tile = Ink)
        }
        Box(Modifier.fillMaxSize().background(SIDE_SCRIM))
        Box(Modifier.fillMaxSize().background(FLOOR_SCRIM))
    }
}

/** Picture, watched state and a caption. The base of both card shapes. */
@Composable
private fun MediaCard(
    item: Item,
    artUrl: String,
    width: Dp,
    aspect: Float,
    focusKey: String,
    caption: String,
    detail: String,
    onFocused: (Item) -> Unit,
    onLongClick: (() -> Unit)?,
    onClick: () -> Unit,
) {
    val cache = app().screenCache
    Column(Modifier.width(width)) {
        AppCard(
            // The page this opens starts from what the card already knows, then fills in the rest.
            onClick = {
                cache.putIfAbsent("item/${item.id}", item)
                onClick()
            },
            onLongClick = onLongClick,
            modifier = Modifier.focusKey(focusKey).onFocusChanged { if (it.isFocused) onFocused(item) },
        ) {
            Box {
                Artwork(artUrl, Modifier.fillMaxWidth().aspectRatio(aspect))
                if (item.userData?.played == true) WatchedBadge(Modifier.align(Alignment.TopEnd))
                if (item.progress > 0f) ProgressBar(item.progress, Modifier.align(Alignment.BottomStart))
            }
        }
        Text(
            text = caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(detail, maxLines = 1, color = Mist, style = MaterialTheme.typography.bodySmall)
    }
}

/** An upright card for a movie, show or album. */
@Composable
fun PosterCard(item: Item, focusKey: String, onFocused: (Item) -> Unit = {}, onClick: () -> Unit) {
    val api = app().api
    MediaCard(
        item = item,
        artUrl = api.posterOf(item),
        width = POSTER_WIDTH,
        aspect = if (item.type in SQUARE_TYPES) 1f else POSTER_ASPECT,
        focusKey = focusKey,
        caption = item.title,
        detail = item.request?.state?.label ?: item.productionYear?.toString().orEmpty(),
        onFocused = onFocused,
        onLongClick = null,
        onClick = onClick,
    )
}

/** A landscape card for something in progress or an episode, with room for a line about it. */
@Composable
fun WideCard(
    item: Item,
    focusKey: String,
    caption: String = item.title,
    detail: String = listOfNotNull(item.name.takeIf { it != caption }, item.timeLeft.ifEmpty { null }).joinToString("     "),
    onFocused: (Item) -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val api = app().api
    MediaCard(item, api.wideOf(item), WIDE_WIDTH, WIDE_ASPECT, focusKey, caption, detail, onFocused, onLongClick, onClick)
}

@Composable
private fun WatchedBadge(modifier: Modifier) {
    Text(
        text = "✓",
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier.padding(6.dp).background(BADGE_COLOR, CircleShape).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun ProgressBar(fraction: Float, modifier: Modifier) {
    Box(modifier.fillMaxWidth(fraction).height(4.dp).background(Lamp))
}

@Composable
fun RowTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = SCREEN_PADDING, bottom = 4.dp),
    )
}

/** A titled row of cards. Empty rows take no space. */
@Composable
fun ItemRow(
    title: String,
    items: List<Item>,
    open: (String) -> Unit,
    wide: Boolean = false,
    onFocused: (Item) -> Unit = {},
) {
    if (items.isEmpty()) return
    Column {
        RowTitle(title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = SCREEN_PADDING, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            items(items) { item ->
                val key = "$title/${item.id}"
                val onClick = { open(routeFor(item)) }
                if (wide) WideCard(item, key, onFocused = onFocused, onClick = onClick) else PosterCard(item, key, onFocused, onClick)
            }
        }
    }
}

@Composable
fun PosterGrid(
    items: List<Item>,
    open: (String) -> Unit,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(POSTER_WIDTH),
        state = state,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = SCREEN_PADDING, vertical = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        items(items) { item -> PosterCard(item, focusKey = "grid/${item.id}") { open(routeFor(item)) } }
    }
}
