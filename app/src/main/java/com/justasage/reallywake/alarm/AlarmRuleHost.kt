package com.justasage.reallywake.alarm

import android.content.Context
import com.justasage.reallywake.core.rule.Condition
import com.justasage.reallywake.core.rule.ConditionContext
import com.justasage.reallywake.core.rule.ConditionFactory
import com.justasage.reallywake.core.rule.ConditionNavigator
import com.justasage.reallywake.core.rule.ConditionState
import com.justasage.reallywake.core.rule.RuleNode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Owns the live [Condition] tree for one transition (RINGING→SUSPENDED *or*
 * SUSPENDED→DISMISSED).
 *
 *  - Inflates a [RuleNode] into a runtime [Condition] tree, indexed by id so
 *    interactive UI can drive leaves directly (TapCounter, Math, CAPTCHA, …).
 *  - Runs a [timeoutMs] watchdog so the user can't stall forever.
 *  - Emits [Outcome.Satisfied] once the root reaches [ConditionState.Satisfied].
 *
 * One host per transition session; call [shutdown] when leaving.
 */
class AlarmRuleHost(
    appContext: Context,
    nav: ConditionNavigator,
    val rule: RuleNode,
    val timeoutMs: Long,
) {

    sealed interface Outcome {
        data object Pending : Outcome
        data object Satisfied : Outcome
        data object TimedOut : Outcome
    }

    val root: Condition = ConditionFactory.build(rule)
    private val byId: Map<String, Condition> = collect(root)

    val rootState: StateFlow<ConditionState> = root.state

    private val _remainingMs = MutableStateFlow(timeoutMs)
    val remainingMs: StateFlow<Long> = _remainingMs.asStateFlow()

    private val _outcome = MutableStateFlow<Outcome>(Outcome.Pending)
    val outcome: StateFlow<Outcome> = _outcome.asStateFlow()

    private val ctx = ConditionContext.from(appContext, nav)
    private var rootJob: Job? = null
    private var timerJob: Job? = null

    fun start(scope: CoroutineScope) {
        if (rootJob?.isActive == true) return
        root.start(scope, ctx)

        rootJob = scope.launch {
            root.state.collect { s ->
                if (s is ConditionState.Satisfied) _outcome.value = Outcome.Satisfied
            }
        }
        timerJob = scope.launch {
            val tick = 100L
            while (_remainingMs.value > 0 && _outcome.value == Outcome.Pending) {
                delay(tick)
                _remainingMs.value -= tick
            }
            if (_outcome.value == Outcome.Pending) _outcome.value = Outcome.TimedOut
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun <T : Condition> conditionById(id: String): T? = byId[id] as? T

    fun shutdown() {
        rootJob?.cancel(); rootJob = null
        timerJob?.cancel(); timerJob = null
        root.stop()
    }

    private fun collect(c: Condition, out: MutableMap<String, Condition> = mutableMapOf()): Map<String, Condition> {
        out[c.id] = c
        when (c) {
            is com.justasage.reallywake.core.rule.CompositeCondition -> c.children.forEach { collect(it, out) }
            is com.justasage.reallywake.core.rule.NotCondition -> collect(c.child, out)
        }
        return out
    }

    companion object {
        const val DEFAULT_TIMEOUT_MS = 3 * 60 * 1000L
        const val SUSPEND_PHASE_TIMEOUT_MS = 60_000L
    }
}
