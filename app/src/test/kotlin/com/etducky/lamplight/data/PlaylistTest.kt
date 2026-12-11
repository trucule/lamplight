package com.etducky.lamplight.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.zip.GZIPOutputStream

class PlaylistTest {
    private val m3u = """
        #EXTM3U
        #EXTINF:-1 tvg-id="news.one" tvg-logo="http://x/logo.png" group-title="News, Local",News One, HD
        http://x/stream/1.ts

        #EXTVLCOPT:something
        #EXTINF:-1,Plain Channel
        http://x/stream/2.m3u8
        #EXTINF:-1 tvg-name="Named Only" group-title="",
        http://x/stream/3
        http://x/orphan
    """.trimIndent()

    @Test
    fun `channels come out of a playlist with their attributes`() {
        val channels = parseM3u(m3u.lineSequence())
        assertEquals(3, channels.size)
        assertEquals(PlaylistChannel("News One, HD", "http://x/stream/1.ts", "http://x/logo.png", "News, Local", "news.one"), channels[0])
        assertEquals(PlaylistChannel("Plain Channel", "http://x/stream/2.m3u8"), channels[1])
        assertEquals(PlaylistChannel("Named Only", "http://x/stream/3"), channels[2])
    }

    @Test
    fun `guide times are read with and without an offset`() {
        assertEquals(Instant.parse("2026-12-10T18:00:00Z"), parseXmltvTime("20261210190000 +0100"))
        assertEquals(Instant.parse("2026-12-10T19:00:00Z"), parseXmltvTime("20261210190000"))
        assertNull(parseXmltvTime("soon"))
        assertNull(parseXmltvTime(null))
    }

    private val xmltv = """
        <?xml version="1.0" encoding="UTF-8"?>
        <!DOCTYPE tv SYSTEM "xmltv.dtd">
        <tv>
          <channel id="news.one"><display-name>News One</display-name></channel>
          <programme start="20261210180000 +0000" stop="20261210190000 +0000" channel="news.one">
            <title lang="en">Evening News</title><title lang="es">Noticias</title><desc>Today.</desc>
          </programme>
          <programme start="20261210190000 +0000" stop="20261210200000 +0000" channel="other"><title>Elsewhere</title></programme>
          <programme start="20261209180000 +0000" stop="20261209190000 +0000" channel="news.one"><title>Yesterday</title></programme>
          <programme start="20261210190000 +0000" stop="20261210193000 +0000" channel="news.one"><title>Weather</title></programme>
          <programme start="bad" stop="20261210193000 +0000" channel="news.one"><title>Broken</title></programme>
        </tv>
    """.trimIndent()
    private val from = Instant.parse("2026-12-10T18:30:00Z")
    private val to = Instant.parse("2026-12-10T21:00:00Z")

    @Test
    fun `only wanted channels inside the window are kept from a guide`() {
        val entries = parseXmltv(ByteArrayInputStream(xmltv.toByteArray()), setOf("news.one"), from, to)
        assertEquals(listOf("Evening News", "Weather"), entries.map { it.title })
        assertEquals(Instant.parse("2026-12-10T19:30:00Z"), entries[1].end)
    }

    @Test
    fun `a programme that only touches the edge of the window is left out`() {
        val edge = Instant.parse("2026-12-10T19:00:00Z")
        assertEquals(listOf("Weather"), parseXmltv(ByteArrayInputStream(xmltv.toByteArray()), setOf("news.one"), edge, to).map { it.title })
        assertEquals(listOf("Evening News"), parseXmltv(ByteArrayInputStream(xmltv.toByteArray()), setOf("news.one"), from, edge).map { it.title })
    }

    @Test
    fun `gzipped and plain files both read as text`() {
        val zipped = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write("hello".toByteArray()) } }.toByteArray()
        assertEquals("hello", unzipped(ByteArrayInputStream(zipped)).readBytes().decodeToString())
        assertEquals("hello", unzipped(ByteArrayInputStream("hello".toByteArray())).readBytes().decodeToString())
    }

    @Test
    fun `channels get ids and the guide is attached to every channel that shares its guide id`() {
        val channels = listOf(PlaylistChannel("A", "u1", guideId = "g"), PlaylistChannel("B", "u2"), PlaylistChannel("A HD", "u3", guideId = "g"))
        val start = Instant.parse("2026-12-10T19:00:00Z")
        val data = playlistData(channels, listOf(GuideEntry("g", start, start.plusSeconds(1800), "Show"), GuideEntry("nobody", start, start, "Lost")))
        assertEquals(listOf("iptv-0", "iptv-1", "iptv-2"), data.channels.map { it.id })
        assertEquals(listOf("iptv-0", "iptv-2"), data.programs.map { it.channelId })
        val program = data.programs.first()
        assertEquals(Item(id = "iptv-0-${start.epochSecond}", name = "Show", type = "Program", channelId = "iptv-0", startDate = "2026-12-10T19:00:00Z", endDate = "2026-12-10T19:30:00Z"), program)
        assertEquals(Item(id = "iptv-1", name = "B", type = "TvChannel"), data.channels[1].toItem())
    }

    @Test
    fun `a playlist channel plays from its address with nothing asked of a server`() {
        val plan = localPlan("iptv-4", "http://x/4.ts")
        assertEquals("http://x/4.ts", plan.url)
        assertEquals(true, plan.local)
        assertEquals(false, plan.canConvert)
        assertEquals("DirectStream", plan.playMethod)
    }
}
