package com.justasage.reallywake.core.condition

import com.justasage.reallywake.core.rule.Condition
import com.justasage.reallywake.core.rule.ConditionContext
import com.justasage.reallywake.core.rule.ConditionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Headless host for the biometric/device-credential leaf. The Compose card
 * on the suspended screen owns the [androidx.biometric.BiometricPrompt]
 * lifecycle and calls [report] with the outcome — keeps androidx.biometric
 * out of the core/rule layer so non-UI tests don't need it.
 */
class BiometricCondition(
    override val id: String,
    val allowDeviceCredential: Boolean,
) : Condition {

    override val displayName = "Authenticate"

    private val _state = MutableStateFlow<ConditionState>(ConditionState.Idle)
    override val state: StateFlow<ConditionState> = _state.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun report(s: ConditionState) {
        _state.value = s
    }

    fun reportError(message: String?) {
        _lastError.value = message
    }

    override fun start(scope: CoroutineScope, ctx: ConditionContext) {
        _state.value = ConditionState.Pending
    }

    override fun stop() {
        _lastError.value = null
    }
}
