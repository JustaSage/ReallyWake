package com.justasage.reallywake.ui.reliability

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.PowerManager
import com.justasage.reallywake.alarm.AlarmScheduler
import com.justasage.reallywake.ui.onboarding.OemAutoStart

/**
 * Live snapshot of the reliability stack. Read on demand — cheap, no permissions.
 */
data class ReliabilityState(
    val notifGranted: Boolean,
    val exactAlarmGranted: Boolean,
    val batteryOptIgnored: Boolean,
    val notifChannelEnabled: Boolean,
    val oemHostile: Boolean,
    val oemSettingsAvailable: Boolean,
)

object ReliabilityChecks {
    fun snapshot(context: Context): ReliabilityState {
        val app = context.applicationContext
        val pm = app.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val nm = app.getSystemService(NotificationManager::class.java)
        val notifGranted = app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        val channelEnabled = nm.getNotificationChannel("rw_alarm_ringing")?.let { ch ->
            ch.importance != NotificationManager.IMPORTANCE_NONE
        } ?: true // channel created lazily; default-true until first alarm
        return ReliabilityState(
            notifGranted = notifGranted,
            exactAlarmGranted = AlarmScheduler.canScheduleExact(app),
            batteryOptIgnored = pm?.isIgnoringBatteryOptimizations(app.packageName) == true,
            notifChannelEnabled = channelEnabled,
            oemHostile = OemAutoStart.deviceMayKillAlarms(),
            oemSettingsAvailable = OemAutoStart.resolveAutoStartIntent(app) != null,
        )
    }
}
