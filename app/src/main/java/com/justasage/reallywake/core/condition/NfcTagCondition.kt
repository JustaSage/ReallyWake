package com.justasage.reallywake.core.condition

import com.justasage.reallywake.core.rule.Condition
import com.justasage.reallywake.core.rule.ConditionContext
import com.justasage.reallywake.core.rule.ConditionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * NFC-tag leaf. The host activity owns NFC foreground dispatch; on every
 * `ACTION_TAG_DISCOVERED`/`ACTION_NDEF_DISCOVERED` it calls [reportTag] with
 * the tag's UID hex string. Matching is case-insensitive; an empty
 * [expectedTagId] accepts any tag (useful for "tap anything to dismiss" rules).
 */
class NfcTagCondition(
    override val id: String,
    val expectedTagId: String,
) : Condition {

    override val displayName = if (expectedTagId.isBlank()) "Any NFC tag" else "NFC tag $expectedTagId"

    private val _state = MutableStateFlow<ConditionState>(ConditionState.Idle)
    override val state: StateFlow<ConditionState> = _state.asStateFlow()

    private val _lastWrong = MutableStateFlow(false)
    val lastWrong: StateFlow<Boolean> = _lastWrong.asStateFlow()

    override fun start(scope: CoroutineScope, ctx: ConditionContext) {
        if (ctx.nfcAdapter == null) {
            _state.value = ConditionState.Failed("Device has no NFC")
            return
        }
        _state.value = ConditionState.Pending
    }

    fun reportTag(uidHex: String) {
        val match = expectedTagId.isBlank() ||
            uidHex.equals(expectedTagId, ignoreCase = true)
        if (match) {
            _lastWrong.value = false
            _state.value = ConditionState.Satisfied
        } else {
            _lastWrong.value = true
        }
    }

    fun clearError() { _lastWrong.value = false }

    override fun stop() = Unit
}
