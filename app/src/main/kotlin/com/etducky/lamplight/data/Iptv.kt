package com.etducky.lamplight.data

import com.etducky.lamplight.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler
import java.io.BufferedInputStream
import java.io.InputStream
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.GZIPInputStream
import javax.xml.parsers.SAXParserFactory

// Live TV from a playlist, with no media server involved. A playlist is an M3U file of channels,
// optionally with an XMLTV file that says what is on. This is only in builds made outside the app stores.

/** False in the builds that go to the app stores. */
val PLAYLISTS_ENABLED: Boolean = BuildConfig.IPTV

const val PLAYLIST_ID_PREFIX = "iptv-"
private const val CONNECT_TIMEOUT_MS = 15_000
private const val READ_TIMEOUT_MS = 30_000
private const val GZIP_FIRST = 0x1f
private const val GZIP_SECOND = 0x8b
private const val TIME_DIGITS = 14
private val FRESH_FOR = Duration.ofHours(3)
private val GUIDE_BEHIND = Duration.ofHours(1)
private val GUIDE_AHEAD = Duration.ofHours(12)
private val ATTRIBUTE = Regex("""([\w-]+)="([^"]*)"""")
private val XMLTV_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss Z")

@DoNotMutate
@Serializable
data class Playlist(val name: String, val playlistUrl: String, val guideUrl: String = "")

data class PlaylistChannel(
    val name: String,
    val url: String = "",
    val logo: String? = null,
    val group: String? = null,
    val guideId: String? = null,
    val id: String = "",
) {
    fun toItem() = Item(id = id, name = name, type = "TvChannel")
}

@DoNotMutate
data class GuideEntry(val channel: String, val start: Instant, val end: Instant, val title: String = "")

@DoNotMutate
class PlaylistData(val channels: List<PlaylistChannel>, val programs: List<Item>)

/** Reads the channels out of an M3U playlist. A channel is an #EXTINF line followed by its address. */
fun parseM3u(lines: Sequence<String>): List<PlaylistChannel> {
    val channels = mutableListOf<PlaylistChannel>()
    var pending: PlaylistChannel? = null
    for (line in lines.map { it.trim() }) {
        when {
            line.startsWith("#EXTINF") -> pending = channelFrom(line)
            line.isEmpty() || line.startsWith("#") -> Unit
            else -> {
                pending?.let { channels += it.copy(url = line) }
                pending = null
            }
        }
    }
    return channels
}

/** The name is whatever follows the comma after the last quoted attribute. */
private fun channelFrom(line: String): PlaylistChannel {
    val attributes = ATTRIBUTE.findAll(line).associate { it.groupValues[1] to it.groupValues[2] }
    val name = line.substringAfterLast('"').substringAfter(',').trim()
    return PlaylistChannel(
        name = name.ifEmpty { attributes["tvg-name"].orEmpty() },
        logo = attributes["tvg-logo"]?.takeIf { it.isNotEmpty() },
        group = attributes["group-title"]?.takeIf { it.isNotEmpty() },
        guideId = attributes["tvg-id"]?.takeIf { it.isNotEmpty() },
    )
}

/** XMLTV writes times as 20261210190000 +0100. A time with no offset is taken as UTC. */
fun parseXmltvTime(text: String?): Instant? {
    val trimmed = text?.trim().orEmpty()
    val offset = trimmed.drop(TIME_DIGITS).trim().ifEmpty { "+0000" }
    return runCatching { OffsetDateTime.parse("${trimmed.take(TIME_DIGITS)} $offset", XMLTV_TIME).toInstant() }.getOrNull()
}

/**
 * Reads the programmes for the [wanted] channels that fall inside the window out of an XMLTV guide.
 * The file is read as it arrives and never held whole, because guides run to tens of megabytes.
 */
fun parseXmltv(stream: InputStream, wanted: Set<String>, from: Instant, to: Instant): List<GuideEntry> {
    val reader = GuideReader(wanted, from, to)
    SAXParserFactory.newInstance().newSAXParser().parse(stream, reader)
    return reader.entries
}

private class GuideReader(val wanted: Set<String>, val from: Instant, val to: Instant) : DefaultHandler() {
    val entries = mutableListOf<GuideEntry>()
    private var current: GuideEntry? = null
    private var inTitle = false
    private val title = StringBuilder()

    /** Guides name a DTD the parser would otherwise try to fetch. Nothing outside the file is read. */
    override fun resolveEntity(publicId: String?, systemId: String?) = InputSource(StringReader(""))

    override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes) {
        when (qName) {
            "programme" -> current = entryFrom(attributes)
            "title" -> {
                inTitle = current?.title?.isEmpty() == true
                title.setLength(0)
            }
        }
    }

    override fun characters(ch: CharArray, start: Int, length: Int) {
        if (inTitle) title.append(ch, start, length)
    }

    override fun endElement(uri: String?, localName: String?, qName: String?) {
        when (qName) {
            "title" -> {
                if (inTitle) current = current?.copy(title = title.toString().trim())
                inTitle = false
            }
            "programme" -> {
                current?.let(entries::add)
                current = null
            }
        }
    }

    private fun entryFrom(attributes: Attributes): GuideEntry? {
        val channel = attributes.getValue("channel")?.takeIf { it in wanted } ?: return null
        val start = parseXmltvTime(attributes.getValue("start")) ?: return null
        val end = parseXmltvTime(attributes.getValue("stop")) ?: return null
        return GuideEntry(channel, start, end).takeIf { end > from && start < to }
    }
}

/** Guide files are often gzipped whatever their name says, so the first two bytes decide. */
fun unzipped(stream: InputStream): InputStream {
    val buffered = BufferedInputStream(stream)
    buffered.mark(2)
    val gzip = buffered.read() == GZIP_FIRST && buffered.read() == GZIP_SECOND
    buffered.reset()
    return if (gzip) GZIPInputStream(buffered) else buffered
}

/** Gives every channel an id of its own and turns the guide into programs the guide screen can lay out. */
fun playlistData(channels: List<PlaylistChannel>, guide: List<GuideEntry>): PlaylistData {
    val numbered = channels.mapIndexed { index, channel -> channel.copy(id = "$PLAYLIST_ID_PREFIX$index") }
    val byGuideId = numbered.filter { it.guideId != null }.groupBy { it.guideId }
    val programs = guide.flatMap { entry -> byGuideId[entry.channel].orEmpty().map { programFor(it, entry) } }
    return PlaylistData(numbered, programs)
}

private fun programFor(channel: PlaylistChannel, entry: GuideEntry) = Item(
    id = "${channel.id}-${entry.start.epochSecond}",
    name = entry.title,
    type = "Program",
    channelId = channel.id,
    startDate = entry.start.toString(),
    endDate = entry.end.toString(),
)

/** Loads the saved playlists and keeps the result for a few hours. */
class PlaylistClient(private val session: Session) {
    private var loaded: PlaylistData? = null
    private var loadedAt: Instant = Instant.EPOCH
    private var loadedFrom: List<Playlist> = emptyList()

    val hasPlaylists: Boolean get() = PLAYLISTS_ENABLED && session.playlists.isNotEmpty()

    fun forget() {
        loaded = null
    }

    suspend fun load(): PlaylistData {
        val playlists = session.playlists.takeIf { PLAYLISTS_ENABLED }.orEmpty()
        val fresh = loaded?.takeIf { playlists == loadedFrom && Duration.between(loadedAt, Instant.now()) < FRESH_FOR }
        return fresh ?: withContext(Dispatchers.IO) { fetchAll(playlists) }.also {
            loaded = it
            loadedAt = Instant.now()
            loadedFrom = playlists
        }
    }

    /** What the player needs for a playlist channel, or null when the id belongs to a media server. */
    suspend fun stream(id: String): Pair<Item, StreamPlan>? {
        if (!id.startsWith(PLAYLIST_ID_PREFIX)) return null
        val channel = load().channels.firstOrNull { it.id == id } ?: return null
        return channel.toItem() to localPlan(id, channel.url)
    }

    private fun fetchAll(playlists: List<Playlist>): PlaylistData {
        val now = Instant.now()
        val channels = mutableListOf<PlaylistChannel>()
        val guide = mutableListOf<GuideEntry>()
        playlists.forEach { playlist ->
            val found = fetchChannels(playlist.playlistUrl)
            channels += found
            // A guide that fails to load costs the guide, not the channels.
            guide += runCatching { fetchGuide(playlist.guideUrl, found, now) }.getOrDefault(emptyList())
        }
        return playlistData(channels, guide)
    }
}

/** Reads the channels at a playlist address. Used when adding a playlist too, to check the address works. */
fun fetchChannels(url: String): List<PlaylistChannel> =
    open(url).use { stream -> parseM3u(unzipped(stream).bufferedReader().lineSequence()) }

private fun fetchGuide(url: String, channels: List<PlaylistChannel>, now: Instant): List<GuideEntry> {
    if (url.isBlank()) return emptyList()
    val wanted = channels.mapNotNull { it.guideId }.toSet()
    return open(url).use { stream -> parseXmltv(unzipped(stream), wanted, now.minus(GUIDE_BEHIND), now.plus(GUIDE_AHEAD)) }
}

private fun open(url: String): InputStream {
    val connection = URL(url.trim()).openConnection() as HttpURLConnection
    connection.connectTimeout = CONNECT_TIMEOUT_MS
    connection.readTimeout = READ_TIMEOUT_MS
    connection.setRequestProperty("User-Agent", "Lamplight")
    return connection.inputStream
}
