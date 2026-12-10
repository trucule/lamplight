package com.etducky.lamplight.player

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.etducky.lamplight.data.ExternalSubtitle
import com.etducky.lamplight.data.Item
import com.etducky.lamplight.data.PlaybackReport
import com.etducky.lamplight.data.StreamPlan
import com.etducky.lamplight.data.TICKS_PER_MS
import com.etducky.lamplight.data.TrackChoice
import com.etducky.lamplight.data.title
import com.etducky.lamplight.ui.Ink
import com.etducky.lamplight.ui.Load
import com.etducky.lamplight.ui.LoadView
import com.etducky.lamplight.ui.Message
import com.etducky.lamplight.ui.Mist
import com.etducky.lamplight.ui.PillButton
import com.etducky.lamplight.ui.app
import com.etducky.lamplight.ui.initialFocus
import com.etducky.lamplight.ui.rememberLoad
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

private const val POSITION_POLL_MS = 500L
private const val COUNTDOWN_SECONDS = 10
private const val ONE_SECOND_MS = 1000L

private val TOP_SCRIM = Brush.verticalGradient(listOf(Ink.copy(alpha = 0.85f), Color.Transparent))

private data class PlayerData(val item: Item, val plan: StreamPlan?, val intro: LongRange?)

/** Plays a movie, episode, recording or live channel. Episodes roll on to the next one. */
@Composable
fun PlayerScreen(
    itemId: String,
    startTicks: Long,
    choice: TrackChoice,
    onFinished: () -> Unit,
    onPlayNext: (String) -> Unit,
) {
    val app = app()
    val context = LocalContext.current
    val load by rememberLoad(itemId) {
        coroutineScope {
            val item = async { app.api.item(itemId) }
            val plan = async { app.api.playbackPlan(itemId, deviceCodecs(context), choice) }
            val loaded = item.await()
            PlayerData(loaded, plan.await(), app.api.introRange(loaded))
        }
    }
    LoadView(load) { data ->
        var ended by remember { mutableStateOf(false) }
        when {
            data.plan == null -> Message("The server offered no playable stream.")
            ended -> UpNext(data.item, onPlayNext, onFinished)
            else -> Playback(data.item, data.plan, data.intro, startTicks, onEnded = { ended = true })
        }
    }
}

@Composable
private fun Playback(item: Item, plan: StreamPlan, intro: LongRange?, startTicks: Long, onEnded: () -> Unit) {
    val app = app()
    val context = LocalContext.current
    val player = remember {
        app.music.stop()
        buildPlayer(context, app.api.streamHeaders).apply { start(plan, startTicks) }
    }
    var error by remember { mutableStateOf<String?>(null) }
    var view by remember { mutableStateOf<PlayerView?>(null) }
    var controlsShown by remember { mutableStateOf(false) }

    DisposableEffect(player) {
        val listener = playerListener(onEnded = onEnded, onError = { error = it })
        player.addListener(listener)
        onDispose {
            app.reportStopped(report(plan, player))
            app.browseCache.markStale()
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(player) { reportWhilePlaying(app.api) { report(plan, player) } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player.pause() }

    val position by positionOf(player)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { playerView(it, player, onControls = { shown -> controlsShown = shown }).also { made -> view = made } },
            modifier = Modifier.fillMaxSize(),
        )
        if (controlsShown) TitleOverlay(item)
        if (intro != null && position in intro) {
            SkipIntroButton(onSkip = { player.seekTo(intro.last) }, onGone = { view?.requestFocus() })
        }
        error?.let { Message(it) }
    }
}

/** With the controls up, the top of the screen says what is playing. */
@Composable
private fun TitleOverlay(item: Item) {
    Column(
        modifier = Modifier.fillMaxWidth().background(TOP_SCRIM).padding(horizontal = 48.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(item.title, style = MaterialTheme.typography.headlineMedium)
        if (item.title != item.name) Text(item.name, color = Mist)
    }
}

private fun ExoPlayer.start(plan: StreamPlan, startTicks: Long) {
    trackSelectionParameters = trackSelectionParameters.buildUpon()
        .setPreferredAudioLanguage(plan.audioLanguage)
        .setPreferredTextLanguage(plan.subtitleLanguage)
        .build()
    setMediaItem(mediaItem(plan), startTicks / TICKS_PER_MS)
    playWhenReady = true
    prepare()
}

@Composable
private fun positionOf(player: Player): State<Long> = produceState(0L, player) {
    while (true) {
        value = player.currentPosition
        delay(POSITION_POLL_MS)
    }
}

/** Takes focus while the intro plays, so one press of select skips it, then hands focus back. */
@Composable
private fun BoxScope.SkipIntroButton(onSkip: () -> Unit, onGone: () -> Unit) {
    DisposableEffect(Unit) { onDispose { onGone() } }
    PillButton(onClick = onSkip, modifier = Modifier.align(Alignment.BottomEnd).padding(48.dp).initialFocus()) {
        Text("Skip intro")
    }
}

/** After an episode ends: find the next one and count down to it. Anything else just closes. */
@Composable
private fun UpNext(item: Item, onPlayNext: (String) -> Unit, onFinished: () -> Unit) {
    val api = app().api
    val load by rememberLoad(item.id) { api.nextEpisode(item) }
    val next = (load as? Load.Ready)?.value
    when {
        next != null -> Countdown(next, onPlayNext, onFinished)
        load is Load.Loading -> Message("Loading…")
        else -> LaunchedEffect(Unit) { onFinished() }
    }
}

@Composable
private fun Countdown(next: Item, onPlayNext: (String) -> Unit, onCancel: () -> Unit) {
    var seconds by remember { mutableIntStateOf(COUNTDOWN_SECONDS) }
    LaunchedEffect(next.id) {
        while (seconds > 0) {
            delay(ONE_SECOND_MS)
            seconds--
        }
        onPlayNext(next.id)
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Up next in $seconds", color = Mist, style = MaterialTheme.typography.titleMedium)
        Text(next.title, style = MaterialTheme.typography.displaySmall)
        Text(next.name)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PillButton(onClick = { onPlayNext(next.id) }, modifier = Modifier.initialFocus(), primary = true) { Text("Play now") }
            PillButton(onClick = onCancel) { Text("Cancel") }
        }
    }
}

private fun report(plan: StreamPlan, player: Player) = PlaybackReport(
    itemId = plan.itemId,
    mediaSourceId = plan.mediaSourceId,
    playSessionId = plan.playSessionId,
    positionTicks = player.currentPosition * TICKS_PER_MS,
    isPaused = !player.isPlaying,
    playMethod = plan.playMethod,
    liveStreamId = plan.liveStreamId,
    runTimeTicks = plan.durationTicks,
)

private fun playerListener(onEnded: () -> Unit, onError: (String) -> Unit) = object : Player.Listener {
    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_ENDED) onEnded()
    }

    override fun onPlayerError(error: PlaybackException) {
        onError("Playback failed: ${error.errorCodeName}")
    }
}

private fun mediaItem(plan: StreamPlan): MediaItem =
    MediaItem.Builder()
        .setUri(plan.url)
        .setMimeType(if (plan.isTranscode) MimeTypes.APPLICATION_M3U8 else null)
        .setSubtitleConfigurations(plan.subtitles.map(::subtitleConfiguration))
        .build()

private fun subtitleConfiguration(subtitle: ExternalSubtitle): MediaItem.SubtitleConfiguration =
    MediaItem.SubtitleConfiguration.Builder(Uri.parse(subtitle.url))
        .setMimeType(subtitle.mimeType)
        .setLanguage(subtitle.language)
        .setLabel(subtitle.label)
        .build()
