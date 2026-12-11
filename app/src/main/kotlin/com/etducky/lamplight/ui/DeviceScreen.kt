package com.etducky.lamplight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.etducky.lamplight.BuildConfig
import com.etducky.lamplight.DeviceModes
import com.etducky.lamplight.data.bootPermissionCommand
import com.etducky.lamplight.data.disableCommands
import com.etducky.lamplight.data.enableCommands
import com.etducky.lamplight.data.kioskOffered
import com.etducky.lamplight.data.otherHomeApps

/** The device screen is for televisions. Opening at power-on means little on a tablet or phone. */
@Composable
fun deviceScreenOffered(): Boolean = LocalIsTv.current

/** Opening at power-on and, in builds that have it, kiosk mode. Both are off until turned on here, and both are undone here. */
@Composable
fun DeviceScreen() {
    val context = LocalContext.current
    val session = app().session
    var atBoot by remember { mutableStateOf(session.startAtBoot) }
    var kiosk by remember { mutableStateOf(DeviceModes.isHomeApp(context)) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = SCREEN_PADDING, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("This device", style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ToggleChip("Open at power-on", atBoot) {
                atBoot = !atBoot
                session.startAtBoot = atBoot
            }
            if (kioskOffered(BuildConfig.KIOSK, LocalIsTv.current, DeviceModes.isFireTv(context))) {
                ToggleChip("Kiosk mode", kiosk) {
                    kiosk = !kiosk
                    DeviceModes.setHomeApp(context, kiosk)
                }
            }
            PillButton(onClick = { DeviceModes.openSettings(context) }) { Text("Device settings") }
        }
        if (atBoot) BootNotes(DeviceModes.mayOpenItself(context), context.packageName)
        if (kiosk) KioskNotes(otherHomeApps(DeviceModes.homeApps(context), context.packageName))
    }
}

@Composable
private fun BootNotes(allowed: Boolean, appPackage: String) {
    Notes(
        if (allowed) {
            listOf("Lamplight opens by itself after the device restarts. Some devices take a minute or two to get to it. Waking from sleep does not count as a restart.")
        } else {
            listOf(
                "One step is left. Android blocks apps from opening themselves until this is run once from a computer:",
                bootPermissionCommand(appPackage),
                "After that, Lamplight opens by itself when the device restarts. Some devices take a minute or two to get to it. Waking from sleep does not count as a restart.",
            )
        },
    )
}

@Composable
private fun KioskNotes(others: List<String>) {
    Notes(
        listOf("Lamplight is now a home app. To make the Home button and power-on land here, switch off the device's own home app from a computer:") +
            disableCommands(others) +
            listOf("Keep debugging turned on first. If it is off and something goes wrong, the only way back is a factory reset. To undo:") +
            enableCommands(others) +
            listOf("Then turn Kiosk mode off here. Device settings stay reachable from the button above."),
    )
}

@Composable
private fun Notes(lines: List<String>) {
    Column(Modifier.widthIn(max = 900.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { line ->
            val command = line.startsWith("adb ")
            Text(line, color = if (command) Paper else Mist, style = if (command) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium)
        }
    }
}
