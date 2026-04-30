package com.justasage.reallywake.core.condition

import com.justasage.reallywake.core.rule.Condition
import com.justasage.reallywake.core.rule.ConditionContext
import com.justasage.reallywake.core.rule.ConditionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pure-UI condition: the user must tap a button [targetCount] times. UI calls
 * [tap] on every press; the condition flips to [ConditionState.Satisfied] once
 * the count is reached. Exposed as [progress] so the screen can show a chip
 * like "3 / 5".
 */
class TapCounterCondition(
    override val id: String,
    val targetCount: Int,
) : Condition {

    override val displayName = "Tap $targetCount times"

    private val _state = MutableStateFlow<ConditionState>(ConditionState.Idle)
    override val state: StateFlow<ConditionState> = _state.asStateFlow()

    private val _progress = MutableStateFlow(0)
    val progress: StateFlow<Int> = _progress.asStateFlow()

    override fun start(scope: CoroutineScope, ctx: ConditionContext) {
        _progress.value = 0
        _state.value = ConditionState.Pending
    }

    fun tap() {
        if (_state.value is ConditionState.Satisfied) return
        val next = _progress.value + 1
        _progress.value = next
        if (next >= targetCount) _state.value = ConditionState.Satisfied
    }

    override fun stop() {
        // Pure UI — nothing to release.
    }
}
