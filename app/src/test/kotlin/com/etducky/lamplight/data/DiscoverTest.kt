package com.etducky.lamplight.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DiscoverTest {
    private val available = SeerrTitle(
        id = 603, mediaType = "movie", title = "The Long Orbit", releaseDate = "1997-05-02",
        posterPath = "/p.jpg", mediaInfo = SeerrMediaInfo(status = 5, jellyfinMediaId = "8812"),
    )

    @Test
    fun `a title becomes a card that opens its request page`() {
        val item = available.toItem()
        assertEquals("movie/603", item.id)
        assertEquals("Movie", item.type)
        assertEquals(1997, item.productionYear)
        assertEquals("https://image.tmdb.org/t/p/w342/p.jpg", item.remoteArt?.poster)
        assertEquals(RequestState.AVAILABLE, item.request?.state)
        assertEquals("8812", item.request?.libraryId)
    }

    @Test
    fun `only titles already on the server become library cards`() {
        assertEquals("8812", available.toLibraryItem()?.id)
        assertNull(available.toLibraryItem()?.request)
        assertNull(available.copy(mediaInfo = SeerrMediaInfo(status = 2)).toLibraryItem())
        assertNull(available.copy(mediaInfo = null).toLibraryItem())
    }

    @Test
    fun `status numbers map to three states`() {
        assertEquals(RequestState.REQUESTED, available.copy(mediaInfo = SeerrMediaInfo(status = 3)).state())
        assertEquals(RequestState.AVAILABLE, available.copy(mediaInfo = SeerrMediaInfo(status = 4)).state())
        assertEquals(RequestState.NOT_REQUESTED, available.copy(mediaInfo = SeerrMediaInfo(status = 1)).state())
        assertEquals(RequestState.NOT_REQUESTED, available.copy(mediaInfo = null).state())
    }

    @Test
    fun `the session cookie is picked out of the sign-in answer`() {
        val headers = listOf("other=1; Path=/", "connect.sid=s%3Aabc.def; Path=/; HttpOnly")
        assertEquals("connect.sid=s%3Aabc.def", sessionCookie(headers))
        assertNull(sessionCookie(listOf("other=1")))
    }

    @Test
    fun `the requests server's settings decide how to sign in`() {
        val localOnly = SeerrSettings(localLogin = true, mediaServerLogin = false)
        val both = SeerrSettings(localLogin = true, mediaServerLogin = true)
        val mediaOnly = SeerrSettings(localLogin = false, mediaServerLogin = true)
        assertEquals(true, usesLocalLogin(localOnly, "chris"))
        assertEquals(true, usesLocalLogin(both, "chris@example.com"))
        assertEquals(false, usesLocalLogin(both, "chris"))
        assertEquals(false, usesLocalLogin(mediaOnly, "chris@example.com"))
        assertEquals(true, SeerrSettings(series4kEnabled = true).takes4k("tv"))
        assertEquals(false, SeerrSettings(series4kEnabled = true).takes4k("movie"))
    }

    @Test
    fun `versions are named by picture width and picked by id`() {
        val uhd = MediaSource(id = "a", name = "Remux", mediaStreams = listOf(MediaStream(type = "Video", width = 3840)))
        val hd = MediaSource(id = "b", supportsDirectStream = true, mediaStreams = listOf(MediaStream(type = "Video", width = 1920)))
        assertEquals("4K  Remux", uhd.label)
        assertEquals("1080p", hd.label)
        assertEquals("Version", MediaSource(id = "c").label)
        val plan = planStream("http://x/emby", "7", PlaybackInfo(listOf(uhd.copy(supportsDirectStream = true), hd)), TrackChoice(version = "b"))!!
        assertEquals("b", plan.mediaSourceId)
    }
}
