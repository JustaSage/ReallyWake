package com.justasage.reallywake.core.persistence

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * File-backed [AlarmDao]. Single JSON document at
 * `<filesDir>/reallywake_alarms.json`. Reads are served from the in-memory
 * cache so the [observeAll] flow can update synchronously after writes.
 *
 * Concurrency model: a single [Mutex] serialises every mutating operation;
 * the cache is rebuilt under the lock, then the [_state] StateFlow emits the
 * new immutable list.
 */
class JsonAlarmDao(context: Context) : AlarmDao {

    private val file: File = File(context.applicationContext.filesDir, FILE_NAME)
    private val mutex = Mutex()
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        prettyPrint = false
    }
    private val listSerializer = ListSerializer(AlarmEntity.serializer())

    private val _state: MutableStateFlow<List<AlarmEntity>> = MutableStateFlow(loadFromDisk())
    val state: StateFlow<List<AlarmEntity>> get() = _state.asStateFlow()

    override fun observeAll() = state

    override suspend fun loadAll(): List<AlarmEntity> = _state.value

    override suspend fun loadEnabled(): List<AlarmEntity> = _state.value.filter { it.isEnabled }

    override suspend fun findById(id: Long): AlarmEntity? = _state.value.firstOrNull { it.id == id }

    override suspend fun upsert(alarm: AlarmEntity): Long = mutex.withLock {
        val current = _state.value.toMutableList()
        val finalAlarm = if (alarm.id == 0L) {
            val nextId = (current.maxOfOrNull { it.id } ?: 0L) + 1L
            alarm.copy(id = nextId)
        } else {
            alarm
        }
        val index = current.indexOfFirst { it.id == finalAlarm.id }
        if (index >= 0) current[index] = finalAlarm else current += finalAlarm
        persist(current)
        finalAlarm.id
    }

    override suspend fun delete(alarm: AlarmEntity) = mutex.withLock {
        val updated = _state.value.filter { it.id != alarm.id }
        persist(updated)
    }

    override suspend fun setEnabled(id: Long, enabled: Boolean) = mutex.withLock {
        val updated = _state.value.map { if (it.id == id) it.copy(isEnabled = enabled) else it }
        persist(updated)
    }

    private fun persist(alarms: List<AlarmEntity>) {
        val sorted = alarms.sortedWith(compareBy({ it.hour }, { it.minute }))
        file.writeText(json.encodeToString(listSerializer, sorted))
        _state.value = sorted
    }

    private fun loadFromDisk(): List<AlarmEntity> {
        if (!file.exists()) return emptyList()
        return runCatching { json.decodeFromString(listSerializer, file.readText()) }
            .getOrElse { emptyList() }
    }

    companion object {
        private const val FILE_NAME = "reallywake_alarms.json"
    }
}
