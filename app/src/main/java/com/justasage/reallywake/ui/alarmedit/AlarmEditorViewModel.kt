package com.justasage.reallywake.ui.alarmedit

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.justasage.reallywake.alarm.AlarmRepository
import com.justasage.reallywake.alarm.AlarmRuleDefaults
import com.justasage.reallywake.alarm.AlarmTriggerMode
import com.justasage.reallywake.alarm.CalendarConfig
import com.justasage.reallywake.alarm.HolidayPolicy
import com.justasage.reallywake.alarm.HolidayRegion
import com.justasage.reallywake.alarm.WeekParity
import com.justasage.reallywake.core.persistence.AlarmEntity
import com.justasage.reallywake.core.rule.RuleNode
import com.justasage.reallywake.core.rule.isEmptyComposite
import com.justasage.reallywake.core.rule.newUuid
import com.justasage.reallywake.core.rule.replaceNode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Calendar

class AlarmEditorViewModel(app: Application) : AndroidViewModel(app) {

    enum class RuleSection { SUSPEND, DISMISS }

    private val repo = AlarmRepository.get(app)

    private val _draft = MutableStateFlow(emptyDraft())
    val draft: StateFlow<AlarmEntity> = _draft.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    fun load(alarmId: Long?) {
        if (_loaded.value) return
        viewModelScope.launch {
            val existing = alarmId?.let { repo.findById(it) }
            _draft.value = existing?.let(::normalise) ?: emptyDraft()
            _loaded.value = true
        }
    }

    fun setHour(hour: Int) = update { it.copy(hour = hour.coerceIn(0, 23)) }
    fun setMinute(minute: Int) = update { it.copy(minute = minute.coerceIn(0, 59)) }
    fun setLabel(label: String) = update { it.copy(label = label) }
    fun toggleDay(dayBit: Int) = update { it.copy(daysOfWeekMask = it.daysOfWeekMask xor dayBit) }
    fun setEnabled(enabled: Boolean) = update { it.copy(isEnabled = enabled) }
    fun setSnoozeMinutes(minutes: Int) = update { it.copy(snoozeMinutes = minutes.coerceIn(1, 60)) }
    fun setWeekParity(parity: WeekParity) = update { it.copy(weekParity = parity) }
    fun setHolidayPolicy(policy: HolidayPolicy) = update { it.copy(holidayPolicy = policy) }
    fun setHolidayRegion(region: HolidayRegion) = update { it.copy(holidayRegion = region) }
    fun setTriggerMode(mode: AlarmTriggerMode) = update {
        it.copy(
            triggerMode = mode,
            calendarConfig = if (mode == AlarmTriggerMode.CALENDAR_EVENT) {
                it.calendarConfig ?: CalendarConfig()
            } else it.calendarConfig,
        )
    }
    fun setCalendarKeyword(keyword: String) = update {
        val cfg = it.calendarConfig ?: CalendarConfig()
        it.copy(calendarConfig = cfg.copy(keyword = keyword))
    }
    fun setCalendarLeadMinutes(min: Int) = update {
        val cfg = it.calendarConfig ?: CalendarConfig()
        it.copy(calendarConfig = cfg.copy(leadMinutes = min.coerceIn(0, 240)))
    }
    fun setCalendarScanDays(days: Int) = update {
        val cfg = it.calendarConfig ?: CalendarConfig()
        it.copy(calendarConfig = cfg.copy(scanDays = days.coerceIn(1, 60)))
    }

    fun setCountdownMinutes(min: Int) = update { it.copy(countdownMinutes = min.coerceIn(1, 24 * 60)) }

    fun setCalendarGateEnabled(enabled: Boolean) = update {
        it.copy(calendarGate = if (enabled) (it.calendarGate ?: CalendarConfig(scanDays = 1)) else null)
    }
    fun setCalendarGateKeyword(keyword: String) = update {
        val cfg = it.calendarGate ?: CalendarConfig(scanDays = 1)
        it.copy(calendarGate = cfg.copy(keyword = keyword))
    }

    fun setRule(section: RuleSection, rule: RuleNode) = update {
        // Suspend rule must never be empty: deleting the last leaf re-seeds a
        // SlideGesture so the user can't get stuck in RINGING with no exit.
        // Dismiss rule may be empty — that means "no operation needed; alarm
        // auto-dismisses after the suspend phase".
        val finalRule = if (section == RuleSection.SUSPEND && rule.isEmptyComposite()) {
            defaultSuspendRule()
        } else rule
        when (section) {
            RuleSection.SUSPEND -> it.copy(suspendRule = finalRule)
            RuleSection.DISMISS -> it.copy(dismissRule = finalRule, ruleTree = finalRule)
        }
    }

    private fun defaultSuspendRule(): RuleNode = RuleNode.Composite.And(
        id = newUuid(),
        children = listOf(RuleNode.Leaf.SlideGesture(newUuid())),
    )

    /**
     * Replace one Geofence leaf inside the given rule tree section with a new
     * lat/lng/radius/mustEnter. Falls back to the previous tree if the leaf is
     * no longer present (rare race when the user deletes mid-pick).
     */
    fun applyGeofence(
        section: RuleSection,
        leafId: String,
        lat: Double,
        lng: Double,
        radiusM: Float,
        mustEnter: Boolean,
    ) {
        val current = when (section) {
            RuleSection.SUSPEND -> _draft.value.suspendRule
            RuleSection.DISMISS -> _draft.value.effectiveDismissRule
        } ?: return
        val updated = current.replaceNode(
            targetId = leafId,
            replacement = RuleNode.Leaf.Geofence(
                id = leafId,
                lat = lat,
                lng = lng,
                radiusM = radiusM,
                mustEnter = mustEnter,
            ),
        )
        setRule(section, updated)
    }

    fun applyTemplate(template: AlarmTemplate) {
        val (suspendRule, dismissRule) = template.build()
        update {
            it.copy(suspendRule = suspendRule, dismissRule = dismissRule, ruleTree = dismissRule)
        }
    }

    fun save(onDone: (Long) -> Unit) {
        viewModelScope.launch {
            val current = _draft.value
            val toPersist = when {
                current.triggerMode == AlarmTriggerMode.COUNTDOWN -> current.copy(
                    oneShotTriggerAtMillis = System.currentTimeMillis() +
                        current.countdownMinutes.coerceAtLeast(1) * 60_000L,
                )
                current.daysOfWeekMask == 0 -> current.copy(
                    oneShotTriggerAtMillis = nextOneShotMillis(current.hour, current.minute),
                )
                else -> current.copy(oneShotTriggerAtMillis = 0L)
            }
            val id = repo.save(toPersist)
            onDone(id)
        }
    }

    fun deleteAndExit(onDone: () -> Unit) {
        viewModelScope.launch {
            val current = _draft.value
            if (current.id != 0L) repo.delete(current)
            onDone()
        }
    }

    private inline fun update(block: (AlarmEntity) -> AlarmEntity) {
        _draft.value = block(_draft.value)
    }

    /** Migrate legacy `ruleTree`-only entities into the dual-rule shape. */
    private fun normalise(e: AlarmEntity): AlarmEntity {
        val suspendRule = e.suspendRule ?: AlarmRuleDefaults.slideOnly()
        val dismissRule = e.effectiveDismissRule ?: AlarmRuleDefaults.emptyRule()
        return e.copy(suspendRule = suspendRule, dismissRule = dismissRule, ruleTree = dismissRule)
    }

    private fun emptyDraft(): AlarmEntity {
        val now = Calendar.getInstance()
        val (suspendRule, dismissRule) = AlarmTemplate.all.first().build()
        return AlarmEntity(
            id = 0L,
            hour = (now.get(Calendar.HOUR_OF_DAY) + 1) % 24,
            minute = 0,
            daysOfWeekMask = 0,
            isEnabled = true,
            label = "",
            suspendRule = suspendRule,
            dismissRule = dismissRule,
            ruleTree = dismissRule,
            snoozeMinutes = 5,
            oneShotTriggerAtMillis = 0L,
        )
    }

    private fun nextOneShotMillis(hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }
}
