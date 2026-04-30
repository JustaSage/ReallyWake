package com.justasage.reallywake.core.rule

sealed interface ConditionState {
    data object Idle : ConditionState
    data object Pending : ConditionState
    data object Satisfied : ConditionState
    data class Failed(val reason: String) : ConditionState
}
