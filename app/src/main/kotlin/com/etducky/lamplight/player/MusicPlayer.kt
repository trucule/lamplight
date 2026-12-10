package com.etducky.lamplight.player

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.etducky.lamplight.LamplightApp
import com.etducky.lamplight.data.Item
import com.etducky.lamplight.data.PlaybackReport
import com.etducky.lamplight.data.TICKS_PER_MS
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The one music player for the whole app. It lives outside any screen, so an album keeps
 * playing while you browse. Screens read its state and call play, toggle and stop.
 */
class MusicPlayer(private val app: LamplightApp) {
    var tracks by mutableStateOf(emptyList<Item>())
        private set
    var index by mutableIntStateOf(0)
        private set
    var playing by mutableStateOf(false)
        private set
    var player by mutableStateOf<ExoPlayer?>(null)
        private set

    val current: Item? get() = tracks.getOrNull(index)

    private var reporting: Job? = null

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            playing = isPlaying
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            onTrackChanged(finished = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
        }
    }

    fun play(context: Context, album: List<Item>, startIndex: Int) {
        if (album.isEmpty()) return
        stop()
        tracks = album
        index = startIndex.coerceIn(album.indices)
        player = buildPlayer(context.applicationContext, app.api.streamHeaders).apply {
            addListener(listener)
            setMediaItems(album.map(::mediaItem), index, 0L)
            playWhenReady = true
            prepare()
        }
        startReporting()
    }

    fun toggle() {
        val active = player ?: return
        if (active.isPlaying) active.pause() else active.play()
    }

    fun pause() {
        player?.pause()
    }

    fun stop() {
        val active = player ?: return
        reporting?.cancel()
        current?.let { app.reportStopped(report(it, active.currentPosition)) }
        active.release()
        player = null
        playing = false
        tracks = emptyList()
    }

    /** A track that played to its end is reported as finished, so the server counts the play. */
    private fun onTrackChanged(finished: Boolean) {
        val active = player ?: return
        if (active.currentMediaItemIndex == index) return
        current?.let { app.reportStopped(report(it, if (finished) durationMs(it) else 0L)) }
        index = active.currentMediaItemIndex
        startReporting()
    }

    private fun startReporting() {
        reporting?.cancel()
        reporting = app.scope.launch { reportWhilePlaying(app.api, ::currentReport) }
    }

    private fun currentReport(): PlaybackReport = report(current ?: tracks.first(), player?.currentPosition ?: 0L)

    private fun report(track: Item, positionMs: Long) = PlaybackReport(
        itemId = track.id,
        mediaSourceId = track.id,
        playSessionId = null,
        positionTicks = positionMs * TICKS_PER_MS,
        isPaused = !playing,
        playMethod = "DirectStream",
        runTimeTicks = track.runTimeTicks,
    )

    private fun durationMs(track: Item): Long = (track.runTimeTicks ?: 0L) / TICKS_PER_MS

    private fun mediaItem(track: Item): MediaItem =
        MediaItem.Builder().setUri(app.api.audioUrl(track)).setMediaId(track.id).build()
}
