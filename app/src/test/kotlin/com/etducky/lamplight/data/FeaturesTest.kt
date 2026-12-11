package com.etducky.lamplight.data

import kotlinx.serialization.json.jsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

private const val MINUTE_TICKS = 600_000_000L

class FeaturesTest {
    @Test
    fun `intro range comes from the server's markers`() {
        val chapters = listOf(
            Chapter(0),
            Chapter(MINUTE_TICKS, "IntroStart"),
            Chapter(2 * MINUTE_TICKS, "IntroEnd"),
        )
        assertEquals(60_000L..120_000L, introRange(chapters))
        assertNull(introRange(listOf(Chapter(0), Chapter(MINUTE_TICKS, "IntroStart"))))
        assertNull(introRange(emptyList()))
    }

    @Test
    fun `next episode is the one after the current`() {
        val episodes = listOf(Item(id = "1"), Item(id = "2"), Item(id = "3"))
        assertEquals("3", nextAfter(episodes, "2")?.id)
        assertNull(nextAfter(episodes, "3"))
        assertNull(nextAfter(episodes, "9"))
    }

    @Test
    fun `guide slots are clipped to the window and fill it`() {
        val start = Instant.parse("2026-12-10T04:00:00Z")
        val end = Instant.parse("2026-12-10T07:00:00Z")
        val programs = listOf(
            Item(id = "a", startDate = "2026-12-10T03:30:00.0000000Z", endDate = "2026-12-10T04:30:00.0000000Z"),
            Item(id = "b", startDate = "2026-12-10T04:30:00.0000000Z", endDate = "2026-12-10T06:00:00.0000000Z"),
        )
        val slots = guideSlots(programs, start, end)
        assertEquals(listOf(30, 90, 60), slots.map { it.minutes })
        assertNull(slots.last().program)
        assertEquals(listOf(GuideSlot(null, 180)), guideSlots(emptyList(), start, end))
    }

    @Test
    fun `chosen streams are passed to the player as languages`() {
        val streams = listOf(
            MediaStream(index = 1, type = "Audio", language = "eng"),
            MediaStream(index = 2, type = "Audio", language = "jpn"),
            MediaStream(index = 3, type = "Subtitle", language = "eng"),
        )
        val source = MediaSource(id = "ms", supportsDirectStream = true, mediaStreams = streams)
        val plan = planStream("http://x/emby", "7", PlaybackInfo(listOf(source)), TrackChoice(2, 3))!!
        assertEquals("jpn", plan.audioLanguage)
        assertEquals("eng", plan.subtitleLanguage)
        assertNull(planStream("http://x/emby", "7", PlaybackInfo(listOf(source)))!!.audioLanguage)
        // The second audio stream is at position 1, whatever its index in the file.
        assertEquals(1, plan.audioOrdinal)
        assertEquals(-1, planStream("http://x/emby", "7", PlaybackInfo(listOf(source)))!!.audioOrdinal)
    }

    @Test
    fun `lengths read the way people say them`() {
        assertEquals("52 min", formatRuntime(52 * MINUTE_TICKS))
        assertEquals("1 h 52 min", formatRuntime(112 * MINUTE_TICKS))
        assertEquals("1:52:00", formatTicks(112 * MINUTE_TICKS))
        val started = Item(id = "1", runTimeTicks = 50 * MINUTE_TICKS, userData = UserData(30 * MINUTE_TICKS))
        assertEquals("20 min left", started.timeLeft)
        assertEquals("50 min", started.copy(userData = null).timeLeft)
    }

    @Test
    fun `claiming no codecs leaves nothing to play directly`() {
        val none = deviceProfile(DeviceCodecs.NONE.video, DeviceCodecs.NONE.audio)
        assertEquals(0, none.getValue("DirectPlayProfiles").jsonArray.size)
        assertEquals(1, deviceProfile(setOf("h264"), setOf("aac")).getValue("DirectPlayProfiles").jsonArray.size)
    }

    @Test
    fun `progress is the watched share of the runtime`() {
        val half = Item(id = "1", runTimeTicks = 100, userData = UserData(playbackPositionTicks = 50))
        assertEquals(0.5f, half.progress, 0.001f)
        assertEquals(0f, Item(id = "2").progress, 0.001f)
    }

    @Test
    fun `limits picked in the player reach the server as conditions and a bitrate`() {
        assertEquals(emptyList<Pair<String, Int>>(), pictureLimits(TrackChoice()))
        val limited = TrackChoice(maxHeight = 720, maxFrameRate = 30)
        assertEquals(listOf("Width" to 1280, "VideoFramerate" to 30), pictureLimits(limited))
        assertEquals(1, deviceProfile(setOf("h264"), setOf("aac"), limited).getValue("CodecProfiles").jsonArray.size)
        assertEquals(0, deviceProfile(setOf("h264"), setOf("aac")).getValue("CodecProfiles").jsonArray.size)
        assertEquals(5_000_000, bitrateFor(720))
        assertEquals(bitrateFor(0), bitrateFor(2160))
    }

    @Test
    fun `default languages fill in only the streams nobody picked`() {
        val streams = listOf(
            MediaStream(index = 1, type = "Audio", language = "ita"),
            MediaStream(index = 2, type = "Audio", language = "ENG"),
            MediaStream(index = 3, type = "Subtitle", language = "en-US"),
        )
        val english = TrackDefaults(audio = "English", subtitles = "English")
        assertEquals(TrackChoice(audioIndex = 2, subtitleIndex = 3), TrackChoice().withDefaults(streams, english))
        assertEquals(1, TrackChoice(audioIndex = 1).withDefaults(streams, english).audioIndex)
        assertEquals(SUBTITLES_OFF, TrackChoice().withDefaults(streams, TrackDefaults(subtitles = NO_SUBTITLES)).subtitleIndex)
        assertEquals(TrackChoice(), TrackChoice().withDefaults(streams, TrackDefaults(audio = "Korean")))
        assertEquals(TrackChoice(), TrackChoice().withDefaults(streams, TrackDefaults()))
    }

    @Test
    fun `the phone page takes search text only at the address with its code`() {
        assertTrue(phoneReply("GET /123456/ HTTP/1.1", "123456").response.startsWith("HTTP/1.1 200"))
        assertEquals("blade runner", phoneReply("GET /123456/q?t=blade%20runner HTTP/1.1", "123456").text)
        assertNull(phoneReply("GET /000000/q?t=x HTTP/1.1", "123456").text)
        assertTrue(phoneReply("GET / HTTP/1.1", "123456").response.startsWith("HTTP/1.1 404"))
        assertTrue(phoneReply("", "123456").response.startsWith("HTTP/1.1 404"))
        assertEquals(100, phoneReply("GET /123456/q?t=" + "a".repeat(300) + " HTTP/1.1", "123456").text!!.length)
    }
}
