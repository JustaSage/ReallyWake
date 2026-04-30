package com.justasage.reallywake.core.persistence

import android.content.Context

/**
 * Façade matching the future Room API surface. Today this is a thin holder
 * around [JsonAlarmDao]; once KSP catches up with AGP 9 we replace the
 * factory with `Room.databaseBuilder(...)` without changing any caller.
 */
class ReallyWakeDatabase private constructor(private val dao: AlarmDao) {

    fun alarmDao(): AlarmDao = dao

    companion object {
        @Volatile private var INSTANCE: ReallyWakeDatabase? = null

        fun get(context: Context): ReallyWakeDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: ReallyWakeDatabase(JsonAlarmDao(context.applicationContext))
                    .also { INSTANCE = it }
            }
    }
}
