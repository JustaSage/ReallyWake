package com.justasage.reallywake.core.condition

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.justasage.reallywake.core.rule.Condition
import com.justasage.reallywake.core.rule.ConditionContext
import com.justasage.reallywake.core.rule.ConditionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Sub-active rule: user must keep the screen on continuously for [durationMs].
 * Listens to ACTION_SCREEN_ON / ACTION_SCREEN_OFF and resets on screen-off.
 */
class ScreenOnCondition(
    override val id: String,
    private val durationMs: Long,
) : Condition {

    override val displayName = "Keep screen on for %.1fs".format(durationMs / 1000f)

    private val _state = MutableStateFlow<ConditionState>(ConditionState.Idle)
    override val state: StateFlow<ConditionState> = _state.asStateFlow()

    private var receiver: BroadcastReceiver? = null
    private var appCtx: Context? = null
    private var holdJob: Job? = null

    override fun start(scope: CoroutineScope, ctx: ConditionContext) {
        appCtx = ctx.app
        _state.value = ConditionState.Pending
        receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                when (i?.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        holdJob?.cancel()
                        holdJob = null
                    }
                    Intent.ACTION_SCREEN_ON -> beginHold(scope)
                }
            }
        }
        ctx.app.registerReceiver(
            receiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
            },
        )
        beginHold(scope)
    }

    private fun beginHold(scope: CoroutineScope) {
        holdJob?.cancel()
        holdJob = scope.launch {
            delay(durationMs)
            _state.value = ConditionState.Satisfied
            stop()
        }
    }

    override fun stop() {
        holdJob?.cancel(); holdJob = null
        receiver?.let { runCatching { appCtx?.unregisterReceiver(it) } }
        receiver = null
        appCtx = null
    }
}
