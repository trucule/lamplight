package com.etducky.lamplight

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

private val BOOT_ACTIONS = setOf(Intent.ACTION_BOOT_COMPLETED, "android.intent.action.QUICKBOOT_POWERON")

/** Opens the app once the device has started, when that has been turned on in the app. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? LamplightApp ?: return
        if (intent.action !in BOOT_ACTIONS || !app.session.startAtBoot) return
        val launch = DeviceModes.launchIntent(context) ?: return
        // Android refuses this until the permission on the device screen has been given. The app then opens by hand as usual.
        runCatching { context.startActivity(launch) }.onFailure { Log.w("Lamplight", "Could not open at power-on", it) }
    }
}
