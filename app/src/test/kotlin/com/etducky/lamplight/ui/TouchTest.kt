package com.etducky.lamplight.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class TouchTest {
    @Test
    fun `short touch screens are scaled down and everything else is left alone`() {
        assertEquals(1f, fitScale(isTv = true, screenHeightDp = 360), 0.001f)
        assertEquals(1f, fitScale(isTv = false, screenHeightDp = 800), 0.001f)
        assertEquals(0.5f, fitScale(isTv = false, screenHeightDp = 270), 0.001f)
    }
}
