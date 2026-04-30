package com.justasage.reallywake.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.justasage.reallywake.core.persistence.ReallyWakeDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * After a recurring alarm fires, AlarmManager has nothing left to fire — we
 * have to reinsert the *next* occurrence ourselves. The ringing receiver
 * delegates that work here so the reschedule happens off the main thread.
 *
 * One-shot alarms (mask == 0) are auto-disabled after firing.
 */
class AlarmRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_RESCHEDULE) return
        val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
        if (alarmId == -1L) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = ReallyWakeDatabase.get(context.applicationContext).alarmDao()
                val alarm = dao.findById(alarmId) ?: return@launch
                val isCalendar = alarm.triggerMode == AlarmTriggerMode.CALENDAR_EVENT
                if (alarm.daysOfWeekMask == 0 && !isCalendar) {
                    dao.setEnabled(alarmId, false)
                } else if (alarm.isEnabled) {
                    val nextAt = AlarmTriggerPlanner.nextTriggerAt(context.applicationContext, alarm)
                        ?: return@launch
                    AlarmScheduler.schedule(context.applicationContext, alarmId, nextAt)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_RESCHEDULE = "com.justasage.reallywake.action.ALARM_RESCHEDULE"
    }
}
