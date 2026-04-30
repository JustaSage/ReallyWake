package com.justasage.reallywake.alarm

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 4-state machine: IDLE → RINGING → SUSPENDED → DISMISSED.
 * Held in a process-local [StateFlow] so the [AlarmRingingService] (the
 * authoritative source of truth) and [AlarmRingingActivity] (the UI) stay in
 * sync without having to round-trip through Intents.
 */
enum class AlarmState { IDLE, RINGING, SUSPENDED, DISMISSED }

object AlarmStateBus {
    private val _state = MutableStateFlow(AlarmState.IDLE)
    val state: StateFlow<AlarmState> = _state.asStateFlow()

    fun set(s: AlarmState) {
        _state.value = s
    }
}
