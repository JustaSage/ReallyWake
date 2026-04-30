package com.justasage.reallywake.alarm

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.justasage.reallywake.core.persistence.AlarmEntity
import com.justasage.reallywake.core.rule.ConditionNavigator
import com.justasage.reallywake.core.rule.RuleNode
import com.justasage.reallywake.core.rule.isEmptyComposite
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Single source of truth for the ringing-flow UI. Lives on [viewModelScope]
 * so rotation never resets the timer or rule progress — the activity rebinds.
 *
 * Two distinct rules per alarm:
 *  - [suspendRule] — used while RINGING; satisfied → service goes silent and
 *    the bus moves to SUSPENDED.
 *  - [dismissRule] — used while SUSPENDED; satisfied → service tears down.
 */
class AlarmViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = AlarmRepository.get(application)

    val alarmState: StateFlow<AlarmState> = AlarmStateBus.state

    private val _ruleHost = MutableStateFlow<AlarmRuleHost?>(null)
    val ruleHost: StateFlow<AlarmRuleHost?> = _ruleHost.asStateFlow()

    private val _outcome = MutableStateFlow<AlarmRuleHost.Outcome>(AlarmRuleHost.Outcome.Pending)
    val outcome: StateFlow<AlarmRuleHost.Outcome> = _outcome.asStateFlow()

    private val _alarm = MutableStateFlow<AlarmEntity?>(null)
    val alarm: StateFlow<AlarmEntity?> = _alarm.asStateFlow()

    private var loadedAlarmId: Long = -1L
    private var ruleObserverJob: kotlinx.coroutines.Job? = null

    init {
        viewModelScope.launch {
            AlarmStateBus.state.collect { state ->
                when (state) {
                    AlarmState.RINGING -> ensureHostFor(Phase.SUSPEND)
                    AlarmState.SUSPENDED -> ensureHostFor(Phase.DISMISS)
                    AlarmState.IDLE,
                    AlarmState.DISMISSED -> tearDownRuleHost()
                }
            }
        }
    }

    fun bindAlarmId(alarmId: Long) {
        if (alarmId == loadedAlarmId) return
        loadedAlarmId = alarmId
        viewModelScope.launch {
            _alarm.value = repo.findById(alarmId)
            // Re-evaluate the host now that the alarm is loaded.
            when (alarmState.value) {
                AlarmState.RINGING -> ensureHostFor(Phase.SUSPEND)
                AlarmState.SUSPENDED -> ensureHostFor(Phase.DISMISS)
                else -> Unit
            }
        }
    }

    fun onSuspend() = AlarmRingingService.suspend(getApplication())
    fun onResume() = AlarmRingingService.resume(getApplication())
    fun onDismiss() = AlarmRingingService.dismiss(getApplication())
    fun onSnooze() {
        val minutes = _alarm.value?.snoozeMinutes ?: 5
        AlarmRingingService.snooze(getApplication(), minutes)
    }

    private enum class Phase { SUSPEND, DISMISS }

    private fun ensureHostFor(phase: Phase) {
        val current = _ruleHost.value
        val rule = ruleFor(phase)

        // Empty dismiss rule (or null) = no operation needed; auto-dismiss as
        // soon as the alarm enters SUSPENDED. The Activity's outcome observer
        // will pick up Satisfied + state==SUSPENDED and call onDismiss.
        if (phase == Phase.DISMISS && (rule == null || rule.isEmptyComposite())) {
            tearDownRuleHost()
            _outcome.value = AlarmRuleHost.Outcome.Satisfied
            return
        }

        val target = rule ?: defaultFor(phase)
        if (current != null && current.rule.id == target.id) return

        tearDownRuleHost()
        val timeoutMs = when (phase) {
            Phase.SUSPEND -> AlarmRuleHost.SUSPEND_PHASE_TIMEOUT_MS
            Phase.DISMISS -> AlarmRuleHost.DEFAULT_TIMEOUT_MS
        }
        val host = AlarmRuleHost(
            appContext = getApplication<Application>().applicationContext,
            nav = ConditionNavigator.Noop,
            rule = target,
            timeoutMs = timeoutMs,
        ).also { it.start(viewModelScope) }
        _ruleHost.value = host
        _outcome.value = AlarmRuleHost.Outcome.Pending

        ruleObserverJob = viewModelScope.launch {
            host.outcome.collect { _outcome.value = it }
        }
    }

    private fun ruleFor(phase: Phase): RuleNode? {
        val a = _alarm.value ?: return null
        return when (phase) {
            Phase.SUSPEND -> a.suspendRule
            Phase.DISMISS -> a.effectiveDismissRule
        }
    }

    private fun defaultFor(phase: Phase): RuleNode = when (phase) {
        Phase.SUSPEND -> AlarmRuleDefaults.slideOnly()
        Phase.DISMISS -> AlarmRuleDefaults.testRule()
    }

    private fun tearDownRuleHost() {
        ruleObserverJob?.cancel(); ruleObserverJob = null
        _ruleHost.value?.shutdown()
        _ruleHost.value = null
        _outcome.value = AlarmRuleHost.Outcome.Pending
    }

    override fun onCleared() {
        tearDownRuleHost()
        super.onCleared()
    }
}
