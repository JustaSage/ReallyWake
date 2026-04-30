package com.justasage.reallywake.core.condition

import com.justasage.reallywake.core.rule.Condition
import com.justasage.reallywake.core.rule.ConditionContext
import com.justasage.reallywake.core.rule.ConditionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.random.Random

/**
 * Pure-UI CAPTCHA: a string of [length] uppercase letters/digits is shown
 * (warped via Compose Canvas in [com.justasage.reallywake.ui.alarm.SuspendedRuleScreen]).
 * The user must transcribe it. Wrong attempts re-roll the challenge so a
 * dictionary attack is impossible.
 */
class CaptchaCondition(
    override val id: String,
    val length: Int,
) : Condition {

    override val displayName = "CAPTCHA ($length chars)"

    private val _state = MutableStateFlow<ConditionState>(ConditionState.Idle)
    override val state: StateFlow<ConditionState> = _state.asStateFlow()

    private val _challenge = MutableStateFlow(generate(length))
    val challenge: StateFlow<String> = _challenge.asStateFlow()

    private val _lastAttemptWrong = MutableStateFlow(false)
    val lastAttemptWrong: StateFlow<Boolean> = _lastAttemptWrong.asStateFlow()

    override fun start(scope: CoroutineScope, ctx: ConditionContext) {
        _state.value = ConditionState.Pending
    }

    fun submit(typed: String): Boolean {
        val correct = typed.equals(_challenge.value, ignoreCase = true)
        if (correct) {
            _lastAttemptWrong.value = false
            _state.value = ConditionState.Satisfied
        } else {
            _lastAttemptWrong.value = true
            _challenge.value = generate(length)
        }
        return correct
    }

    fun clearError() {
        _lastAttemptWrong.value = false
    }

    override fun stop() = Unit

    private fun generate(n: Int): String {
        // Ambiguous-pair-free alphabet: no I/1, O/0, etc.
        val pool = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..n).map { pool[Random.nextInt(pool.length)] }.joinToString("")
    }
}
