package com.etducky.lamplight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.etducky.lamplight.data.Item
import com.etducky.lamplight.data.formatTicks
import coil3.compose.AsyncImage
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

@Composable
fun AlbumScreen(albumId: String, open: (String) -> Unit) {
    val api = app().api
    val load by rememberLoad(albumId, cacheKey = "album/$albumId") {
        coroutineScope {
            val album = async { api.item(albumId) }
            val tracks = async { api.tracks(albumId) }
            album.await() to tracks.await()
        }
    }
    val app = app()
    val context = LocalContext.current
    LoadView(load) { (album, tracks) ->
        val play: (Int) -> Unit = { index ->
            app.music.play(context, tracks, index)
            open(NOW_PLAYING)
        }
        Row(Modifier.fillMaxSize().padding(SCREEN_PADDING), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            AlbumHeader(album, onPlay = { play(0) })
            TrackList(tracks, onPlay = play)
        }
    }
}

@Composable
private fun AlbumHeader(album: Item, onPlay: () -> Unit) {
    val api = app().api
    Column(Modifier.width(260.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AsyncImage(
            model = api.squareUrl(album),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(260.dp),
        )
        Text(album.name, style = MaterialTheme.typography.headlineSmall)
        Text(listOfNotNull(album.albumArtist, album.productionYear?.toString()).joinToString("     "))
        PillButton(onClick = onPlay, modifier = Modifier.initialFocus()) { Text("Play album") }
    }
}

@Composable
private fun TrackList(tracks: List<Item>, onPlay: (Int) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(tracks) { index, track ->
            AppCard(onClick = { onPlay(index) }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("${track.indexNumber ?: index + 1}. ${track.name}", modifier = Modifier.weight(1f))
                    Text(track.runTimeTicks?.let(::formatTicks).orEmpty())
                }
            }
        }
    }
}
