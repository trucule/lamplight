package com.etducky.lamplight.data

/** Opening at power-on is for televisions, in builds that include it. */
fun bootStartOffered(inBuild: Boolean, isTv: Boolean): Boolean = inBuild && isTv

/** Kiosk mode replaces the home screen. Fire TV does not allow that, so it is not offered there. */
fun kioskOffered(inBuild: Boolean, isTv: Boolean, isFireTv: Boolean): Boolean = inBuild && isTv && !isFireTv

/** Run from a computer. It lets the app open itself after the device starts, which Android otherwise blocks. */
fun bootPermissionCommand(appPackage: String): String = "adb shell appops set $appPackage SYSTEM_ALERT_WINDOW allow"

/**
 * The home apps that would have to be switched off for Lamplight to take their place. Settings
 * apps are left out: some register as a home screen for the first moments after start-up, and
 * switching one off would leave the device without settings.
 */
fun otherHomeApps(found: List<String>, own: String): List<String> =
    found.filter { it != own }.filter { "settings" !in it }.distinct()

fun disableCommands(apps: List<String>): List<String> = apps.map { "adb shell pm disable-user --user 0 $it" }

fun enableCommands(apps: List<String>): List<String> = apps.map { "adb shell pm enable $it" }
