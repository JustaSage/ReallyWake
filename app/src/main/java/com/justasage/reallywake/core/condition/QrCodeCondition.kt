package com.justasage.reallywake.core.condition

import com.justasage.reallywake.core.rule.Condition
import com.justasage.reallywake.core.rule.ConditionContext
import com.justasage.reallywake.core.rule.ConditionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * QR-code leaf. UI launches the camera scanner; on a successful match the UI
 * calls [reportScan] with the decoded payload. Wrong payloads return false
 * but stay [ConditionState.Pending] so the user can retry.
 */
class QrCodeCondition(
    override val id: String,
    val expectedPayload: String,
) : Condition {

    override val displayName = "QR code"

    private val _state = MutableStateFlow<ConditionState>(ConditionState.Idle)
    override val state: StateFlow<ConditionState> = _state.asStateFlow()

    private val _lastScanWrong = MutableStateFlow(false)
    val lastScanWrong: StateFlow<Boolean> = _lastScanWrong.asStateFlow()

    override fun start(scope: CoroutineScope, ctx: ConditionContext) {
        _state.value = ConditionState.Pending
    }

    fun reportScan(payload: String): Boolean {
        val match = payload == expectedPayload || expectedPayload.isBlank()
        if (match) {
            _lastScanWrong.value = false
            _state.value = ConditionState.Satisfied
        } else {
            _lastScanWrong.value = true
        }
        return match
    }

    fun clearError() { _lastScanWrong.value = false }

    override fun stop() = Unit
}
