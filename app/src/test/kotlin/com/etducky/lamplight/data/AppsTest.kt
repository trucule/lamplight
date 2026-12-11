package com.etducky.lamplight.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AppsTest {
    private val films = InstalledApp("com.films", "films")
    private val store = InstalledApp("com.store", "App Store")
    private val music = InstalledApp("com.music", "Music")

    @Test
    fun `other apps are listed once each in name order`() {
        val own = InstalledApp("com.own", "Aaa")
        assertEquals(listOf(store, films, music), launchableApps(listOf(music, own, films, store, music.copy(name = "Music again")), "com.own"))
        assertEquals(emptyList<InstalledApp>(), launchableApps(listOf(own), "com.own"))
    }

    @Test
    fun `chosen apps keep the order they were chosen in and drop uninstalled ones`() {
        assertEquals(listOf(music, films), chosenApps(listOf(films, store, music), listOf("com.music", "com.gone", "com.films")))
        assertEquals(emptyList<InstalledApp>(), chosenApps(listOf(films), emptyList()))
    }

    @Test
    fun `choosing adds an app at the end and choosing again takes it out`() {
        assertEquals(listOf("a", "b"), toggleChosen(listOf("a"), "b"))
        assertEquals(listOf("a", "c"), toggleChosen(listOf("a", "b", "c"), "b"))
        assertEquals(listOf("b"), toggleChosen(emptyList(), "b"))
    }
}
