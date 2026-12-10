package com.etducky.lamplight.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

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
fun deviceProfile(videoCodecs: Set<String>, audioCodecs: Set<String>, choice: TrackChoice = TrackChoice()): JsonObject = buildJsonObject {
    put("MaxStreamingBitrate", bitrateFor(choice.maxHeight))
    put("MaxStaticBitrate", bitrateFor(choice.maxHeight))
    putJsonArray("CodecProfiles") {
        val limits = pictureLimits(choice)
        if (limits.isNotEmpty()) {
            addJsonObject {
                put("Type", "Video")
                putJsonArray("Conditions") {
                    limits.forEach { (property, most) ->
                        addJsonObject {
                            put("Condition", "LessThanEqual")
                            put("Property", property)
                            put("Value", most.toString())
                            put("IsRequired", false)
                        }
                    }
                }
            }
        }
    }
    putJsonArray("DirectPlayProfiles") {
        // With no codecs to offer there is nothing the device can play directly, so the list stays empty.
        if (videoCodecs.isNotEmpty()) {
            addJsonObject {
                put("Type", "Video")
                put("Container", CONTAINERS)
                put("VideoCodec", videoCodecs.joinToString(","))
                put("AudioCodec", audioCodecs.joinToString(","))
            }
        }
    }
    putJsonArray("TranscodingProfiles") {
        addJsonObject {
            put("Type", "Video")
            put("Context", "Streaming")
            put("Protocol", "hls")
            put("Container", "ts")
            put("VideoCodec", "h264")
            put("AudioCodec", "aac")
            put("MaxAudioChannels", "6")
            put("MinSegments", "1")
            put("BreakOnNonKeyFrames", true)
        }
    }
    putJsonArray("SubtitleProfiles") {
        SUBTITLE_PROFILES.forEach { (format, method) ->
            addJsonObject {
                put("Format", format)
                put("Method", method)
            }
        }
    }
}
