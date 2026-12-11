package com.etducky.lamplight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.etducky.lamplight.LamplightApp
import com.etducky.lamplight.BuildConfig
import com.etducky.lamplight.data.PlaylistChannel
import com.etducky.lamplight.data.channelsMatching
import com.etducky.lamplight.data.friendlyMessage
import com.etducky.lamplight.data.GuideSlot
import com.etducky.lamplight.data.Item
import com.etducky.lamplight.data.guideSlots
import com.etducky.lamplight.data.parseInstant
import coil3.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val GUIDE_HOURS = 3L
private val CLOCK = DateTimeFormatter.ofPattern("h:mm a")

private data class LiveTv(
    val channels: List<Item>,
    val programs: Map<String?, List<Item>>,
    val recordings: List<Item>,
    val start: Instant,
    val end: Instant,
    /** Playlist channels by id, for their logos and groups. Server channels are not in here. */
    val fromPlaylists: Map<String, PlaylistChannel> = emptyMap(),
    /** Set when the playlists could not be loaded. The server's channels still show. */
    val playlistProblem: String? = null,
) {
    val groups: List<String> get() = fromPlaylists.values.mapNotNull { it.group }.distinct().sorted()

    fun matching(group: String?, term: String): List<Item> =
        channelsMatching(channels, { fromPlaylists[it]?.group }, group?.takeIf { it in groups }, term)
}

/** Channels from the media server, when one is signed in, followed by channels from playlists. */
private suspend fun loadLiveTv(app: LamplightApp): LiveTv = coroutineScope {
    val api = app.api
    val signedIn = app.session.isLoggedIn
    val start = Instant.now()
    val end = start.plus(Duration.ofHours(GUIDE_HOURS))
    val channels = async { orNone { if (signedIn) api.channels() else emptyList() } }
    val programs = async { orNone { if (signedIn) api.programs(start.toString(), end.toString()) else emptyList() } }
    val recordings = async { orNone { if (signedIn) api.recordings() else emptyList() } }
    val playlists = async { runCatching { app.playlists.load() } }
    val lists = playlists.await()
    val extra = lists.getOrNull()
    LiveTv(
        channels = channels.await() + extra?.channels.orEmpty().map { it.toItem() },
        programs = (programs.await() + extra?.programs.orEmpty()).groupBy { it.channelId },
        recordings = recordings.await(),
        start = start,
        end = end,
        fromPlaylists = extra?.channels.orEmpty().associateBy { it.id },
        playlistProblem = lists.exceptionOrNull()?.let { "The playlists could not be loaded: ${friendlyMessage(it)}" },
    )
}

/** A server with no guide or no DVR answers these calls with an error. The channel list still works. */
private suspend fun orNone(request: suspend () -> List<Item>): List<Item> = try {
    request()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    emptyList()
}

/** Recordings on top, then one guide row per channel covering the next few hours. */
@Composable
fun LiveTvScreen(open: (String) -> Unit) {
    val app = app()
    val load by rememberLoad(cacheKey = "livetv") { loadLiveTv(app) }
    var group by rememberSaveable { mutableStateOf(app.session.liveTvGroup.ifEmpty { null }) }
    var term by rememberSaveable { mutableStateOf("") }
    val pick: (String?) -> Unit = {
        group = it
        app.session.liveTvGroup = it.orEmpty()
    }
    LoadView(load) { tv ->
        val shown = tv.matching(group, term)
        LazyColumn(
            contentPadding = PaddingValues(vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { LiveTvBar(tv, group, app.session.isLoggedIn, open, pick) }
            item { ItemRow("Recordings", tv.recordings, open) }
            item { ChannelSearch(term, shown.size, tv.channels.size) { term = it } }
            item { GuideHeader(tv) }
            items(shown, key = { it.id }) { channel ->
                val slots = guideSlots(tv.programs[channel.id].orEmpty(), tv.start, tv.end)
                GuideRow(channel, tv.fromPlaylists[channel.id]?.logo, slots, onPlay = { open(playerRoute(channel.id, 0)) })
            }
        }
    }
}

/** The group filter for playlist channels, and the ways to add channels or a media server. */
@Composable
private fun LiveTvBar(tv: LiveTv, group: String?, signedIn: Boolean, open: (String) -> Unit, onGroup: (String?) -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = SCREEN_PADDING),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Live TV", style = MaterialTheme.typography.headlineSmall)
            if (tv.groups.isNotEmpty()) PickerChip("Group", group?.takeIf { it in tv.groups }, "All", tv.groups.map { it to it }, onGroup)
            if (BuildConfig.IPTV) PillButton(onClick = { open(PLAYLISTS) }) { Text("Playlists") }
            if (!signedIn) PillButton(onClick = { open(LOGIN) }) { Text("Add a media server") }
        }
        tv.playlistProblem?.let { Text(it, color = Mist) }
        if (tv.channels.isEmpty()) Text("No channels yet.", color = Mist)
    }
}

/** Narrows the channel list by name. A playlist can hold thousands of channels. */
@Composable
private fun ChannelSearch(term: String, shown: Int, all: Int, onChange: (String) -> Unit) {
    Row(
        modifier = Modifier.padding(horizontal = SCREEN_PADDING),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppTextField("Search channels", term, Modifier.width(420.dp), onChange = onChange)
        VoiceButton(onHeard = onChange)
        if (term.isNotEmpty()) PillButton(onClick = { onChange("") }) { Text("Clear") }
        Text("$shown of $all channels", color = Mist)
    }
}

@Composable
private fun GuideHeader(tv: LiveTv) {
    Text(
        text = "Guide   ${clockTime(tv.start)} to ${clockTime(tv.end)}",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(horizontal = SCREEN_PADDING, vertical = 8.dp),
    )
}

/** Every cell tunes the channel. Cell width is proportional to the program's share of the window. */
@Composable
private fun GuideRow(channel: Item, logo: String?, slots: List<GuideSlot>, onPlay: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(72.dp).padding(horizontal = SCREEN_PADDING),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ChannelCell(channel, logo, onPlay)
        slots.forEach { slot -> ProgramCell(slot, onPlay) }
    }
}

@Composable
private fun ChannelCell(channel: Item, logo: String?, onPlay: () -> Unit) {
    val api = app().api
    AppCard(onClick = onPlay, modifier = Modifier.width(190.dp).fillMaxHeight()) {
        Row(
            modifier = Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = logo ?: api.squareUrl(channel),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(48.dp),
            )
            Text(
                text = listOfNotNull(channel.channelNumber, channel.name).joinToString("  "),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RowScope.ProgramCell(slot: GuideSlot, onPlay: () -> Unit) {
    val start = parseInstant(slot.program?.startDate)?.let(::clockTime).orEmpty()
    AppCard(onClick = onPlay, modifier = Modifier.weight(slot.minutes.toFloat()).fillMaxHeight()) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(slot.program?.name ?: "No guide data", maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(start, maxLines = 1, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun clockTime(instant: Instant): String = CLOCK.format(instant.atZone(ZoneId.systemDefault()))
