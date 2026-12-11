package com.etducky.lamplight.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private const val CONTAINERS = "mkv,mp4,m4v,mov,ts,m2ts,webm,avi"

/** Subtitle formats the player renders itself. Anything else is burned in by the server. */
private val SUBTITLE_PROFILES = listOf(
    "srt" to "External",
    "vtt" to "External",
    "ass" to "External",
    "ssa" to "External",
    "srt" to "Embed",
    "subrip" to "Embed",
    "ass" to "Embed",
    "ssa" to "Embed",
    "pgssub" to "Embed",
    "pgs" to "Embed",
)

/** The picture limits picked in the player, as the server names them. A file over a limit is converted. */
fun pictureLimits(choice: TrackChoice): List<Pair<String, Int>> = listOfNotNull(
    ("Width" to choice.maxWidth).takeIf { choice.maxHeight > 0 },
    ("VideoFramerate" to choice.maxFrameRate).takeIf { choice.maxFrameRate > 0 },
)

/**
 * Tells the server what this device can play, so it only transcodes when it has to.
 * Codec names are Emby's (h264, hevc, eac3 and so on).
 */
fun deviceProfile(videoCodecs: Set<String>, audioCodecs: Set<String>, choice: TrackChoice = TrackChoice()): JsonObject = JsonObject(
    mapOf(
        "MaxStreamingBitrate" to JsonPrimitive(bitrateFor(choice.maxHeight)),
        "MaxStaticBitrate" to JsonPrimitive(bitrateFor(choice.maxHeight)),
        "CodecProfiles" to JsonArray(codecProfiles(pictureLimits(choice))),
        "DirectPlayProfiles" to JsonArray(directPlayProfiles(videoCodecs, audioCodecs)),
        "TranscodingProfiles" to JsonArray(listOf(TRANSCODING_PROFILE)),
        "SubtitleProfiles" to JsonArray(SUBTITLE_PROFILES.map { (format, method) -> texts("Format" to format, "Method" to method) }),
    ),
)

private fun texts(vararg fields: Pair<String, String>): JsonObject = JsonObject(fields.associate { (name, value) -> name to JsonPrimitive(value) })

private val TRANSCODING_PROFILE = JsonObject(
    texts(
        "Type" to "Video",
        "Context" to "Streaming",
        "Protocol" to "hls",
        "Container" to "ts",
        "VideoCodec" to "h264",
        "AudioCodec" to "aac",
        "MaxAudioChannels" to "6",
        "MinSegments" to "1",
    ) + ("BreakOnNonKeyFrames" to JsonPrimitive(true)),
)

private fun codecProfiles(limits: List<Pair<String, Int>>): List<JsonObject> {
    if (limits.isEmpty()) return emptyList()
    val conditions = limits.map { (property, most) ->
        JsonObject(
            texts("Condition" to "LessThanEqual", "Property" to property, "Value" to most.toString()) +
                ("IsRequired" to JsonPrimitive(false)),
        )
    }
    return listOf(JsonObject(mapOf("Type" to JsonPrimitive("Video"), "Conditions" to JsonArray(conditions))))
}

/** With no codecs to offer there is nothing the device can play directly, so the list stays empty. */
private fun directPlayProfiles(videoCodecs: Set<String>, audioCodecs: Set<String>): List<JsonObject> {
    if (videoCodecs.isEmpty()) return emptyList()
    val profile = texts(
        "Type" to "Video",
        "Container" to CONTAINERS,
        "VideoCodec" to videoCodecs.joinToString(","),
        "AudioCodec" to audioCodecs.joinToString(","),
    )
    return listOf(profile)
}
