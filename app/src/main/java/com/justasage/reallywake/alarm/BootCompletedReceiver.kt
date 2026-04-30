package com.justasage.reallywake.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.justasage.reallywake.core.persistence.ReallyWakeDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Re-arms every persisted, enabled alarm after the device boots, the package
 * is replaced, or wall-clock/timezone changes. AlarmManager forgets all
 * pending alarms across these events, so without this receiver the user's
 * configured alarms would silently stop firing.
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        rescheduleAll(context.applicationContext)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    private suspend fun rescheduleAll(appCtx: Context) {
        if (!AlarmScheduler.canScheduleExact(appCtx)) return
        val dao = ReallyWakeDatabase.get(appCtx).alarmDao()
        val now = System.currentTimeMillis()
        for (alarm in dao.loadEnabled()) {
            val triggerAt = AlarmTriggerPlanner.nextTriggerAt(appCtx, alarm, now) ?: continue
            AlarmScheduler.schedule(appCtx, alarmId = alarm.id, triggerAtMillis = triggerAt)
        }
    }
}
