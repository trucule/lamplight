package com.etducky.lamplight.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.etducky.lamplight.data.MediaServer
import com.etducky.lamplight.data.Item
import com.etducky.lamplight.ui.Message
import com.etducky.lamplight.ui.SCREEN_PADDING
import com.etducky.lamplight.ui.app
import coil3.compose.AsyncImage

/** Full-screen view of the app-wide music player. Leaving it does not stop the music. */
@Composable
fun NowPlayingScreen() {
    val app = app()
    val player = app.music.player
    val track = app.music.current
    if (player == null || track == null) {
        Message("Nothing is playing.")
        return
    }
    Column(Modifier.fillMaxSize().padding(SCREEN_PADDING), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        TrackHeader(app.api, track, Modifier.weight(1f))
        key(player) {
            AndroidView(
                factory = { audioView(it, player) },
                modifier = Modifier.fillMaxWidth().height(220.dp),
                onRelease = { it.player = null },
            )
        }
    }
}

@Composable
private fun TrackHeader(api: MediaServer, track: Item, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.CenterVertically) {
        AsyncImage(
            model = api.squareUrl(track),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(220.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(track.name, style = MaterialTheme.typography.headlineMedium)
            Text(track.albumArtist.orEmpty(), style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** Same view as video, with the transport controls kept on screen. */
@OptIn(UnstableApi::class)
private fun audioView(context: Context, player: Player): PlayerView = playerView(context, player).apply {
    setShowSubtitleButton(false)
    controllerShowTimeoutMs = 0
    controllerHideOnTouch = false
    showController()
}
