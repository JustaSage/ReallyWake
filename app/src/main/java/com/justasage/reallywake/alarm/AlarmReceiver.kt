package com.justasage.reallywake.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat

/**
 * Fires when [AlarmScheduler] hits the configured time. We grab a short
 * partial wake lock so the CPU keeps running long enough to start the
 * foreground service, which then takes over wake-lock duties.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)

        if (alarmId == -1L) return
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "ReallyWake:AlarmReceiver",
        )
        wakeLock.acquire(WAKE_LOCK_TIMEOUT_MS)
        try {
            val serviceIntent = Intent(context, AlarmRingingService::class.java)
                .setAction(AlarmRingingService.ACTION_START)
                .putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
            ContextCompat.startForegroundService(context, serviceIntent)

            // Recurring alarms self-rearm: AlarmManager fires once per setAlarmClock,
            // so on every wake we ask the repository to schedule the next occurrence.
            val rescheduleIntent = Intent(context, AlarmRescheduleReceiver::class.java)
                .setAction(AlarmRescheduleReceiver.ACTION_RESCHEDULE)
                .putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
            context.sendBroadcast(rescheduleIntent)
        } finally {
            if (wakeLock.isHeld) wakeLock.release()
        }
    }

    companion object {
        const val ACTION_FIRE = "com.justasage.reallywake.action.ALARM_FIRE"
        private const val WAKE_LOCK_TIMEOUT_MS = 10_000L
    }
}
