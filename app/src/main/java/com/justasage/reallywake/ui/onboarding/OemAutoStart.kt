package com.justasage.reallywake.ui.onboarding

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Best-effort intents that open the per-OEM "auto-start"/"protected apps"
 * settings page where the user can whitelist ReallyWake. None of these
 * intents are guaranteed to exist; callers must check resolution. Inspired
 * by the well-known mappings on [dontkillmyapp.com].
 */
object OemAutoStart {

    /** Returns true if this device's manufacturer is known to aggressively kill background apps. */
    fun deviceMayKillAlarms(): Boolean {
        val brand = Build.MANUFACTURER.lowercase() + " " + Build.BRAND.lowercase()
        return AGGRESSIVE_BRANDS.any { brand.contains(it) }
    }

    /** Returns the first launchable settings intent for the current OEM, or null. */
    fun resolveAutoStartIntent(context: Context): Intent? {
        val candidates = candidatesForCurrentDevice()
        for (component in candidates) {
            val intent = Intent().apply {
                this.component = component
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (context.packageManager.resolveActivity(intent, 0) != null) return intent
        }
        return null
    }

    private fun candidatesForCurrentDevice(): List<ComponentName> {
        val brand = Build.MANUFACTURER.lowercase() + " " + Build.BRAND.lowercase()
        return when {
            "xiaomi" in brand || "redmi" in brand -> XIAOMI
            "huawei" in brand || "honor" in brand -> HUAWEI
            "oppo" in brand -> OPPO
            "vivo" in brand -> VIVO
            "samsung" in brand -> SAMSUNG
            "oneplus" in brand -> ONEPLUS
            else -> emptyList()
        }
    }

    private val AGGRESSIVE_BRANDS = listOf(
        "xiaomi", "redmi", "huawei", "honor", "oppo", "vivo", "samsung", "oneplus", "meizu",
    )

    private val XIAOMI = listOf(
        ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
    )
    private val HUAWEI = listOf(
        ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
    )
    private val OPPO = listOf(
        ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
        ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
    )
    private val VIVO = listOf(
        ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
        ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
    )
    private val SAMSUNG = listOf(
        ComponentName("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"),
    )
    private val ONEPLUS = listOf(
        ComponentName("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"),
    )
}
