package com.justasage.reallywake.alarm

import android.content.Context
import com.justasage.reallywake.core.persistence.AlarmDao
import com.justasage.reallywake.core.persistence.AlarmEntity
import com.justasage.reallywake.core.persistence.ReallyWakeDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Single chokepoint between the DAO and the rest of the app. Every state
 * mutation goes through here so the AlarmManager schedule mirrors the DB.
 */
class AlarmRepository(
    appContext: Context,
    private val dao: AlarmDao = ReallyWakeDatabase.get(appContext).alarmDao(),
    private val app: Context = appContext.applicationContext,
) {

    fun observeAll(): Flow<List<AlarmEntity>> = dao.observeAll()

    suspend fun findById(id: Long): AlarmEntity? = dao.findById(id)

    /**
     * All mutators hop to [Dispatchers.IO] before touching the DAO and the
     * AlarmManager. The JSON DAO's `file.writeText` is a synchronous blocking
     * call; running it on the caller's dispatcher (typically `viewModelScope`'s
     * Main) jank-blocks rapid UI taps like switch-toggling.
     */

    /** Insert/update + reschedule. Returns the persisted id. */
    suspend fun save(alarm: AlarmEntity): Long = withContext(Dispatchers.IO) {
        val id = dao.upsert(alarm)
        val saved = alarm.copy(id = id)
        if (saved.isEnabled) reschedule(saved) else AlarmScheduler.cancel(app, id)
        id
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) = withContext(Dispatchers.IO) {
        dao.setEnabled(id, enabled)
        val current = dao.findById(id) ?: return@withContext
        if (enabled) reschedule(current) else AlarmScheduler.cancel(app, id)
    }

    suspend fun delete(alarm: AlarmEntity) = withContext(Dispatchers.IO) {
        AlarmScheduler.cancel(app, alarm.id)
        dao.delete(alarm)
    }

    /** Test-only: arms a fresh one-shot alarm 5 s into the future. */
    suspend fun scheduleTestAlarm(): Long = withContext(Dispatchers.IO) {
        val triggerAt = System.currentTimeMillis() + 5_000L
        val entity = AlarmEntity(
            hour = 0,
            minute = 0,
            daysOfWeekMask = 0,
            isEnabled = true,
            label = "Test",
            ruleTree = AlarmRuleDefaults.testRule(),
            oneShotTriggerAtMillis = triggerAt,
        )
        val id = dao.upsert(entity)
        AlarmScheduler.schedule(app, id, triggerAt)
        id
    }

    private fun reschedule(alarm: AlarmEntity) {
        val nextAt = AlarmTriggerPlanner.nextTriggerAt(app, alarm) ?: return
        AlarmScheduler.schedule(app, alarm.id, nextAt)
    }

    companion object {
        @Volatile private var INSTANCE: AlarmRepository? = null
        fun get(context: Context): AlarmRepository =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: AlarmRepository(context.applicationContext).also { INSTANCE = it }
            }
    }
}
