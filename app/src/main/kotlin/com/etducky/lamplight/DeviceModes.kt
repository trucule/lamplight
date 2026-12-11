package com.etducky.lamplight

import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings

private const val HOME_ALIAS = "com.etducky.lamplight.HomeAlias"
private const val FIRE_TV = "amazon.hardware.fire_tv"

/** The parts of opening at power-on and kiosk mode that have to ask Android. */
object DeviceModes {
    fun isFireTv(context: Context): Boolean = context.packageManager.hasSystemFeature(FIRE_TV)

    fun launchIntent(context: Context): Intent? {
        val packages = context.packageManager
        val intent = packages.getLeanbackLaunchIntentForPackage(context.packageName) ?: packages.getLaunchIntentForPackage(context.packageName)
        return intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** Whether Android will let the app open itself with nothing on screen. Before Android 10 it always does. */
    fun mayOpenItself(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return true
        val ops = context.getSystemService(AppOpsManager::class.java)
        val mode = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, Process.myUid(), context.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Turns the home-app entry on or off. Android then counts Lamplight among the device's home screens, or stops doing so. */
    fun setHomeApp(context: Context, on: Boolean) {
        val state = if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        context.packageManager.setComponentEnabledSetting(ComponentName(context, HOME_ALIAS), state, PackageManager.DONT_KILL_APP)
    }

    fun isHomeApp(context: Context): Boolean = runCatching {
        context.packageManager.getComponentEnabledSetting(ComponentName(context, HOME_ALIAS)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }.getOrDefault(false)

    /** Every package on the device that offers a home screen, this app included while its entry is on. */
    fun homeApps(context: Context): List<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return context.packageManager.queryIntentActivities(home, 0).map { it.activityInfo.packageName }
    }

    fun openSettings(context: Context) {
        runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
