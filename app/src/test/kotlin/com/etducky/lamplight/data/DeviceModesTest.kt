package com.etducky.lamplight.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceModesTest {
    @Test
    fun `opening at power-on is offered on televisions in builds that include it`() {
        assertTrue(bootStartOffered(inBuild = true, isTv = true))
        assertFalse(bootStartOffered(inBuild = true, isTv = false))
        assertFalse(bootStartOffered(inBuild = false, isTv = true))
    }

    @Test
    fun `kiosk mode is offered on televisions other than Fire TV`() {
        assertTrue(kioskOffered(inBuild = true, isTv = true, isFireTv = false))
        assertFalse(kioskOffered(inBuild = true, isTv = true, isFireTv = true))
        assertFalse(kioskOffered(inBuild = true, isTv = false, isFireTv = false))
        assertFalse(kioskOffered(inBuild = false, isTv = true, isFireTv = false))
    }

    @Test
    fun `the commands name the app and the home apps found on the device`() {
        assertEquals("adb shell appops set com.example.app SYSTEM_ALERT_WINDOW allow", bootPermissionCommand("com.example.app"))
        val found = listOf("com.example.app", "com.vendor.launcher", "com.android.tv.settings", "com.vendor.launcher", "com.vendor.setup")
        val others = otherHomeApps(found, "com.example.app")
        assertEquals(listOf("com.vendor.launcher", "com.vendor.setup"), others)
        assertEquals(emptyList<String>(), otherHomeApps(listOf("com.example.app"), "com.example.app"))
        assertEquals(
            listOf("adb shell pm disable-user --user 0 com.vendor.launcher", "adb shell pm disable-user --user 0 com.vendor.setup"),
            disableCommands(others),
        )
        assertEquals(listOf("adb shell pm enable com.vendor.launcher", "adb shell pm enable com.vendor.setup"), enableCommands(others))
    }
}
