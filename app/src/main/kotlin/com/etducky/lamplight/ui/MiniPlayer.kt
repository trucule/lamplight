package com.etducky.lamplight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text

/** Screens that own the whole display, or that already show the music controls. */
private val ROUTES_WITHOUT_MINI_PLAYER = listOf("login", "profiles", "player/", NOW_PLAYING)

fun hidesMiniPlayer(route: String?): Boolean =
    route == null || ROUTES_WITHOUT_MINI_PLAYER.any { route.startsWith(it) }

/** A bar along the bottom of every browsing screen while music is playing. */
@Composable
fun MiniPlayer(route: String?, onOpen: () -> Unit) {
    val music = app().music
    val track = music.current ?: return
    if (hidesMiniPlayer(route)) return
    Row(
        modifier = Modifier.fillMaxWidth().background(Slate).padding(horizontal = SCREEN_PADDING, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(app().api.squareUrl(track), Modifier.size(40.dp))
        Text(
            text = listOfNotNull(track.name, track.albumArtist).joinToString("     "),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        PillButton(onClick = music::toggle) { Text(if (music.playing) "Pause" else "Play") }
        PillButton(onClick = onOpen) { Text("Now playing") }
        PillButton(onClick = music::stop) { Text("Stop") }
    }
}
