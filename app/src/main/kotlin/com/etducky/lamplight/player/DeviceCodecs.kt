package com.etducky.lamplight.player

import android.content.Context
import android.media.MediaCodecList
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioCapabilities
import com.etducky.lamplight.data.DeviceCodecs

private val VIDEO_CODEC_BY_MIME = mapOf(
    "video/avc" to "h264",
    "video/hevc" to "hevc",
    "video/x-vnd.on2.vp9" to "vp9",
    "video/x-vnd.on2.vp8" to "vp8",
    "video/av01" to "av1",
    "video/mpeg2" to "mpeg2video",
    "video/mp4v-es" to "mpeg4",
)

private val AUDIO_CODEC_BY_MIME = mapOf(
    "audio/mp4a-latm" to "aac",
    "audio/mpeg" to "mp3",
    "audio/flac" to "flac",
    "audio/opus" to "opus",
    "audio/vorbis" to "vorbis",
    "audio/raw" to "pcm",
    "audio/ac3" to "ac3",
    "audio/eac3" to "eac3",
    "audio/vnd.dts" to "dts",
    "audio/true-hd" to "truehd",
)

/** Formats the TV or receiver can take as a raw bitstream even without a decoder on this device. */
private val AUDIO_CODEC_BY_PASSTHROUGH = mapOf(
    C.ENCODING_AC3 to "ac3",
    C.ENCODING_E_AC3 to "eac3",
    C.ENCODING_E_AC3_JOC to "eac3",
    C.ENCODING_DTS to "dts",
    C.ENCODING_DOLBY_TRUEHD to "truehd",
)

/** What this device reports it can decode or pass through. Each server turns it into its own request. */
fun deviceCodecs(context: Context): DeviceCodecs {
    val mimes = decoderMimes()
    val video = VIDEO_CODEC_BY_MIME.filterKeys { it in mimes }.values.toSet()
    val audio = AUDIO_CODEC_BY_MIME.filterKeys { it in mimes }.values.toSet()
    return DeviceCodecs(video, audio + passthroughCodecs(context))
}

private fun decoderMimes(): Set<String> =
    MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        .filterNot { it.isEncoder }
        .flatMap { it.supportedTypes.asList() }
        .map { it.lowercase() }
        .toSet()

@OptIn(UnstableApi::class)
private fun passthroughCodecs(context: Context): Set<String> {
    val capabilities = AudioCapabilities.getCapabilities(context, AudioAttributes.DEFAULT, null)
    return AUDIO_CODEC_BY_PASSTHROUGH.filterKeys { capabilities.supportsEncoding(it) }.values.toSet()
}
