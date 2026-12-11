package com.etducky.lamplight.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ChannelsTest {
    private val channels = listOf(
        Item(id = "s1", name = "Local News"),
        Item(id = "p1", name = "ABC News"),
        Item(id = "p2", name = "ABC Kids"),
        Item(id = "p3", name = "News 24 France"),
    )
    private val groups = mapOf("p1" to "USA", "p2" to "USA", "p3" to "France")

    private fun names(group: String?, term: String) = channelsMatching(channels, { groups[it] }, group, term).map { it.name }

    @Test
    fun `with nothing chosen every channel is listed`() {
        assertEquals(channels, channelsMatching(channels, { groups[it] }, null, ""))
        assertEquals(channels.map { it.name }, names(null, "   "))
    }

    @Test
    fun `a group keeps only its own channels`() {
        assertEquals(listOf("ABC News", "ABC Kids"), names("USA", ""))
        assertEquals(listOf("News 24 France"), names("France", ""))
        assertEquals(emptyList<String>(), names("Spain", ""))
    }

    @Test
    fun `typed words must all be in the name, in any order and any case`() {
        assertEquals(listOf("Local News", "ABC News", "News 24 France"), names(null, "news"))
        assertEquals(listOf("ABC News"), names(null, " NEWS  abc "))
        assertEquals(listOf("ABC News", "ABC Kids"), names(null, "abc"))
        assertEquals(emptyList<String>(), names(null, "abc sports"))
        assertEquals(listOf("ABC News"), names("USA", "news"))
        assertEquals(emptyList<String>(), names("France", "abc"))
    }
}
