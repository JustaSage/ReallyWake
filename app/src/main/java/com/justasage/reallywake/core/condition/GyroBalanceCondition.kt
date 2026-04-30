package com.justasage.reallywake.core.condition

import com.justasage.reallywake.core.rule.Condition
import com.justasage.reallywake.core.rule.ConditionContext
import com.justasage.reallywake.core.rule.ConditionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Headless host for the gyroscope-balance mini-game. The actual sensor reading
 * and Canvas drawing live in [com.justasage.reallywake.ui.conditiongame.GyroBalanceScreen],
 * which calls [report] when the user keeps the ball in the target zone for
 * [holdMs] uninterrupted milliseconds.
 *
 * @param targetCenter centre of the target zone, normalised to [-1, 1]
 * @param targetWidth half-width of the target zone in the same units
 */
class GyroBalanceCondition(
    override val id: String,
    val holdMs: Long,
    val targetWidth: Float,
    val targetCenter: Float = 0f,
) : Condition {

    override val displayName = "Balance the ball for %.1fs".format(holdMs / 1000f)

    private val _state = MutableStateFlow<ConditionState>(ConditionState.Idle)
    override val state: StateFlow<ConditionState> = _state.asStateFlow()

    fun report(s: ConditionState) {
        _state.value = s
    }

    override fun start(scope: CoroutineScope, ctx: ConditionContext) {
        _state.value = ConditionState.Pending
        // Inline UI on the suspended/ringing screen drives the game and calls
        // [report] when the ball stays in zone for [holdMs]. The Activity may
        // optionally route to a fullscreen [GyroBalanceScreen] via the
        // navigator; the embedded card is the canonical path.
        ctx.nav.launchGyroBalance(this)
    }

    override fun stop() {
        // Sensors are owned and released by the Compose screen via DisposableEffect.
    }
}
