package com.etducky.lamplight.data

/** Another app on the device that can be opened from the Apps section. */
@DoNotMutate
data class InstalledApp(val id: String, val name: String)

/** Every other app that can be opened, once each, in name order whatever the capitals. */
fun launchableApps(found: List<InstalledApp>, own: String): List<InstalledApp> =
    found.filter { it.id != own }.distinctBy { it.id }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

/** The chosen apps in the order they were chosen. One that has since been uninstalled is left out. */
fun chosenApps(installed: List<InstalledApp>, chosen: List<String>): List<InstalledApp> {
    val byId = installed.associateBy { it.id }
    return chosen.mapNotNull { byId[it] }
}

/** Adds an app to the end of the chosen ones, or takes it out. */
fun toggleChosen(chosen: List<String>, id: String): List<String> = if (id in chosen) chosen - id else chosen + id
