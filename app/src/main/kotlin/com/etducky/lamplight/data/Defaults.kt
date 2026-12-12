package com.etducky.lamplight.data

/** A language to prefer, with the codes servers and files use for it. */
@DoNotMutate
data class Language(val name: String, val codes: Set<String>)

val LANGUAGES = listOf(
    Language("English", setOf("eng", "en")),
    Language("Spanish", setOf("spa", "es")),
    Language("French", setOf("fre", "fra", "fr")),
    Language("German", setOf("ger", "deu", "de")),
    Language("Italian", setOf("ita", "it")),
    Language("Portuguese", setOf("por", "pt")),
    Language("Japanese", setOf("jpn", "ja")),
    Language("Korean", setOf("kor", "ko")),
    Language("Chinese", setOf("chi", "zho", "zh")),
    Language("Hindi", setOf("hin", "hi")),
    Language("Russian", setOf("rus", "ru")),
    Language("Dutch", setOf("dut", "nld", "nl")),
    Language("Swedish", setOf("swe", "sv")),
)

/** The subtitle default that means none at all. */
const val NO_SUBTITLES = "Off"

/** Language names from [LANGUAGES]. Empty leaves the pick to the server. Subtitles may also be [NO_SUBTITLES]. */
@DoNotMutate
data class TrackDefaults(val audio: String = "", val subtitles: String = "")

/**
 * Fills in the audio and subtitle streams that were not picked by hand from the viewer's defaults.
 * A default language the title does not have leaves that pick to the server.
 */
fun TrackChoice.withDefaults(streams: List<MediaStream>, defaults: TrackDefaults): TrackChoice = copy(
    audioIndex = if (audioIndex == SERVER_PICKS) indexIn(streams, "Audio", defaults.audio) else audioIndex,
    subtitleIndex = if (subtitleIndex == SERVER_PICKS) defaultSubtitle(streams, defaults.subtitles) else subtitleIndex,
)

private fun defaultSubtitle(streams: List<MediaStream>, wanted: String): Int =
    if (wanted == NO_SUBTITLES) SUBTITLES_OFF else indexIn(streams, "Subtitle", wanted)

private fun indexIn(streams: List<MediaStream>, type: String, languageName: String): Int {
    val codes = LANGUAGES.firstOrNull { it.name == languageName }?.codes ?: return SERVER_PICKS
    return streams.firstOrNull { it.type == type && codeOf(it) in codes }?.index ?: SERVER_PICKS
}

/** "en-US" and "ENG" both count as English. */
private fun codeOf(stream: MediaStream): String = stream.language.orEmpty().lowercase().substringBefore('-')

/** The picture quality of the chosen version, such as "4K". Null when the server did not say. */
fun Item.qualityOf(version: String): String? = qualityName(streamsOf(version).firstOrNull { it.type == "Video" }?.width ?: 0)

/** Year, rating and length, then the picture quality of the chosen version when it is known. */
fun Item.factsFor(version: String): String = listOfNotNull(facts.ifEmpty { null }, qualityOf(version)).joinToString("     ")

/** The second line of a landscape card: the item's own name when the first line is something else, its quality, and the time left. */
fun Item.cardDetail(caption: String): String =
    listOfNotNull(name.takeIf { it != caption }, qualityOf(""), timeLeft.ifEmpty { null }).joinToString("     ")

/**
 * One card per title. A server that holds a film in two versions lists it twice once either has
 * been started. The first is kept, which is the one played most recently. Episodes are told apart
 * by their series and numbers.
 */
fun oneCardPerTitle(items: List<Item>): List<Item> =
    items.distinctBy { listOf(it.type, titleKey(it.name), it.productionYear, it.seriesId, it.parentIndexNumber, it.indexNumber) }

/** The streams of the chosen version, or of the item itself when it has only one. */
fun Item.streamsOf(version: String): List<MediaStream> {
    val source = mediaSources.firstOrNull { it.id == version } ?: mediaSources.firstOrNull()
    return source?.mediaStreams?.takeIf { it.isNotEmpty() } ?: mediaStreams
}
