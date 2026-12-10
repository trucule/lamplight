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
import com.etducky.lamplight.data.MediaServer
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
)

private suspend fun loadLiveTv(api: MediaServer): LiveTv = coroutineScope {
    val start = Instant.now()
    val end = start.plus(Duration.ofHours(GUIDE_HOURS))
    val channels = async { api.channels() }
    val programs = async { orNone { api.programs(start.toString(), end.toString()) } }
    val recordings = async { orNone { api.recordings() } }
    LiveTv(channels.await(), programs.await().groupBy { it.channelId }, recordings.await(), start, end)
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
    val api = app().api
    val load by rememberLoad(cacheKey = "livetv") { loadLiveTv(api) }
    LoadView(load) { tv ->
        LazyColumn(
            contentPadding = PaddingValues(vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { ItemRow("Recordings", tv.recordings, open) }
            item { GuideHeader(tv) }
            items(tv.channels) { channel ->
                val slots = guideSlots(tv.programs[channel.id].orEmpty(), tv.start, tv.end)
                GuideRow(channel, slots, onPlay = { open(playerRoute(channel.id, 0)) })
            }
        }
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
private fun GuideRow(channel: Item, slots: List<GuideSlot>, onPlay: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(72.dp).padding(horizontal = SCREEN_PADDING),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ChannelCell(channel, onPlay)
        slots.forEach { slot -> ProgramCell(slot, onPlay) }
    }
}

@Composable
private fun ChannelCell(channel: Item, onPlay: () -> Unit) {
    val api = app().api
    AppCard(onClick = onPlay, modifier = Modifier.width(190.dp).fillMaxHeight()) {
        Row(
            modifier = Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = api.squareUrl(channel),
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
