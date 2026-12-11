package com.etducky.lamplight.data

@DoNotMutate
data class ExternalSubtitle(val url: String, val mimeType: String, val language: String?, val label: String?)

/** Everything the player needs to start a stream and report on it. */
data class StreamPlan(
    val itemId: String,
    val url: String,
    val isTranscode: Boolean,
    val mediaSourceId: String,
    val playSessionId: String?,
    val liveStreamId: String?,
    val subtitles: List<ExternalSubtitle>,
    val audioLanguage: String? = null,
    val subtitleLanguage: String? = null,
    val durationTicks: Long? = null,
    val subtitlesOff: Boolean = false,
    /**
     * Where the picked audio stream sits among the file's audio streams, counting from 0, or -1 when
     * none was picked. The player picks by position, because two streams can share a language and a
     * file can leave the language out.
     */
    val audioOrdinal: Int = -1,
    /** True for a playlist channel, which plays straight from its address with no media server involved. */
    val local: Boolean = false,
    /** Headers a playlist channel's address asks for. A media server's sign-in headers are added by the player instead. */
    val headers: Map<String, String> = emptyMap(),
) {
    val playMethod: String get() = if (isTranscode) "Transcode" else "DirectStream"

    /** Whether asking the server to convert the stream is still an option when this one fails. */
    val canConvert: Boolean get() = !isTranscode && !local
}

private val SUBTITLE_MIME_BY_EXTENSION = mapOf(
    "srt" to "application/x-subrip",
    "vtt" to "text/vtt",
    "ass" to "text/x-ssa",
    "ssa" to "text/x-ssa",
)

/** A stream that is just an address, as a playlist channel is. */
fun localPlan(id: String, url: String, headers: Map<String, String> = emptyMap()) = StreamPlan(
    itemId = id,
    url = url,
    isTranscode = false,
    mediaSourceId = "",
    playSessionId = null,
    liveStreamId = null,
    subtitles = emptyList(),
    local = true,
    headers = headers,
)

/**
 * Picks the stream the server offered. The original file is used whenever the server
 * says this device can play it. Otherwise the server's HLS transcode is used.
 */
fun planStream(
    baseUrl: String,
    itemId: String,
    info: PlaybackInfo,
    choice: TrackChoice = TrackChoice(),
): StreamPlan? {
    val source = info.mediaSources.firstOrNull { it.id == choice.version } ?: info.mediaSources.firstOrNull() ?: return null
    val direct = source.supportsDirectStream || source.supportsDirectPlay
    val path = if (direct) directPath(itemId, source, info.playSessionId) else source.transcodingUrl
    return path?.let {
        StreamPlan(
            itemId = itemId,
            url = absolute(baseUrl, it),
            isTranscode = !direct,
            mediaSourceId = source.id,
            playSessionId = info.playSessionId,
            liveStreamId = source.liveStreamId,
            subtitles = externalSubtitles(baseUrl, source),
            audioLanguage = languageOf(source, choice.audioIndex),
            subtitleLanguage = languageOf(source, choice.subtitleIndex),
            subtitlesOff = choice.subtitleIndex == SUBTITLES_OFF,
            audioOrdinal = source.mediaStreams.filter { it.type == "Audio" }.indexOfFirst { it.index == choice.audioIndex },
        )
    }
}

private fun directPath(itemId: String, source: MediaSource, playSessionId: String?): String =
    source.directStreamUrl
        ?: "/Videos/$itemId/stream?static=true&MediaSourceId=${source.id}&PlaySessionId=${playSessionId.orEmpty()}"

private fun absolute(baseUrl: String, path: String): String = when {
    "://" in path -> path
    path.startsWith("/") -> baseUrl + path
    else -> "$baseUrl/$path"
}

private fun externalSubtitles(baseUrl: String, source: MediaSource): List<ExternalSubtitle> =
    source.mediaStreams
        .filter { it.type == "Subtitle" && it.deliveryMethod == "External" }
        .mapNotNull { externalSubtitle(baseUrl, it) }

private fun externalSubtitle(baseUrl: String, stream: MediaStream): ExternalSubtitle? {
    val url = stream.deliveryUrl ?: return null
    val extension = url.substringBefore('?').substringAfterLast('.').lowercase()
    val mimeType = SUBTITLE_MIME_BY_EXTENSION[extension] ?: return null
    return ExternalSubtitle(absolute(baseUrl, url), mimeType, stream.language, stream.displayTitle)
}

/** The player selects embedded tracks by language, so a chosen stream is passed on as its language. */
private fun languageOf(source: MediaSource, streamIndex: Int): String? =
    source.mediaStreams.firstOrNull { streamIndex >= 0 && it.index == streamIndex }?.language

/** The intro as a range of milliseconds, when the server has marked one. */
fun introRange(chapters: List<Chapter>): LongRange? {
    val start = chapters.firstOrNull { it.markerType == "IntroStart" }?.startPositionTicks ?: return null
    val end = chapters.firstOrNull { it.markerType == "IntroEnd" && it.startPositionTicks > start } ?: return null
    return (start / TICKS_PER_MS)..(end.startPositionTicks / TICKS_PER_MS)
}

/** The episode that follows [currentId] in a list that is already in viewing order. */
fun nextAfter(episodes: List<Item>, currentId: String): Item? {
    val position = episodes.indexOfFirst { it.id == currentId }
    return if (position < 0) null else episodes.getOrNull(position + 1)
}
