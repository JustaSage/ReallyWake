package com.justasage.reallywake.core.persistence

import kotlinx.coroutines.flow.Flow

/**
 * DAO surface that BootCompletedReceiver and the (future) repository talk to.
 * Implementation can be JSON-file-backed today and Room-backed once KSP-2
 * supports AGP 9; callers stay identical.
 */
interface AlarmDao {
    fun observeAll(): Flow<List<AlarmEntity>>
    suspend fun loadAll(): List<AlarmEntity>
    suspend fun loadEnabled(): List<AlarmEntity>
    suspend fun findById(id: Long): AlarmEntity?
    suspend fun upsert(alarm: AlarmEntity): Long
    suspend fun delete(alarm: AlarmEntity)
    suspend fun setEnabled(id: Long, enabled: Boolean)
}
