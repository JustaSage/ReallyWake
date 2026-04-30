package com.justasage.reallywake.ui.alarmlist

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.justasage.reallywake.alarm.AlarmRepository
import com.justasage.reallywake.core.persistence.AlarmEntity
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AlarmListViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = AlarmRepository.get(app)

    /** In-flight setEnabled jobs, keyed by alarm id. Each new toggle for an id
     *  cancels the previous one so rapid taps coalesce to the final state — the
     *  intermediate file rewrites never happen. */
    private val pendingToggles = mutableMapOf<Long, Job>()

    val alarms: StateFlow<List<AlarmEntity>> = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setEnabled(id: Long, enabled: Boolean) {
        pendingToggles[id]?.cancel()
        pendingToggles[id] = viewModelScope.launch {
            repo.setEnabled(id, enabled)
            pendingToggles.remove(id)
        }
    }

    fun delete(alarm: AlarmEntity) {
        viewModelScope.launch { repo.delete(alarm) }
    }

    fun scheduleTestAlarm() {
        viewModelScope.launch { repo.scheduleTestAlarm() }
    }
}
