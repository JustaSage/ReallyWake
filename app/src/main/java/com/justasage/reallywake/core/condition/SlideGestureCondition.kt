package com.justasage.reallywake.core.condition

import com.justasage.reallywake.core.rule.Condition
import com.justasage.reallywake.core.rule.ConditionContext
import com.justasage.reallywake.core.rule.ConditionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The "slide to confirm" leaf — used as the default suspend rule when a user
 * doesn't want any extra check before silencing the alarm. UI calls
 * [confirm] when the slider hits 100 %.
 */
class SlideGestureCondition(override val id: String) : Condition {
    override val displayName = "Slide to confirm"
    private val _state = MutableStateFlow<ConditionState>(ConditionState.Idle)
    override val state: StateFlow<ConditionState> = _state.asStateFlow()

    override fun start(scope: CoroutineScope, ctx: ConditionContext) {
        _state.value = ConditionState.Pending
    }

    fun confirm() {
        if (_state.value !is ConditionState.Satisfied) _state.value = ConditionState.Satisfied
    }

    override fun stop() = Unit
}
