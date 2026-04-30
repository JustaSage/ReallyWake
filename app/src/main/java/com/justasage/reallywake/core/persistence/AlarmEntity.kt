package com.justasage.reallywake.core.persistence

import com.justasage.reallywake.alarm.AlarmTriggerMode
import com.justasage.reallywake.alarm.CalendarConfig
import com.justasage.reallywake.alarm.HolidayPolicy
import com.justasage.reallywake.alarm.HolidayRegion
import com.justasage.reallywake.alarm.WeekParity
import com.justasage.reallywake.core.rule.RuleNode
import kotlinx.serialization.Serializable

/**
 * Persisted alarm row. Independent of Room — when KSP becomes compatible
 * with AGP 9 again, swap the JSON-backed [AlarmDao] implementation for a
 * generated one without touching this type.
 *
 * Two rules per alarm:
 *  - [suspendRule] — RINGING → SUSPENDED. Null means "slide gesture is enough".
 *  - [dismissRule] — SUSPENDED → DISMISSED. Null means "manual dismiss is enough".
 *
 * The legacy single [ruleTree] field is preserved for backwards-compat with
 * already-persisted JSON; [effectiveDismissRule] folds it into the new model.
 */
@Serializable
data class AlarmEntity(
    val id: Long = 0L,
    val hour: Int,
    val minute: Int,
    val daysOfWeekMask: Int = 0,
    val isEnabled: Boolean = true,
    val label: String = "",
    val suspendRule: RuleNode? = null,
    val dismissRule: RuleNode? = null,
    val ruleTree: RuleNode? = null,
    val snoozeMinutes: Int = 5,
    val oneShotTriggerAtMillis: Long = 0L,
    val weekParity: WeekParity = WeekParity.ALL,
    val holidayPolicy: HolidayPolicy = HolidayPolicy.IGNORE,
    val holidayRegion: HolidayRegion = HolidayRegion.CN,
    val triggerMode: AlarmTriggerMode = AlarmTriggerMode.TIME_OF_DAY,
    val calendarConfig: CalendarConfig? = null,
    /** When [triggerMode] = COUNTDOWN, fire `now + countdownMinutes` (one-shot). */
    val countdownMinutes: Int = 25,
    /** When non-null AND [triggerMode] = TIME_OF_DAY, alarm only fires on days
     *  where the calendar has a matching event (any time of that day). */
    val calendarGate: CalendarConfig? = null,
) {
    /** Resolves the dismiss rule, falling back to the legacy [ruleTree]. */
    val effectiveDismissRule: RuleNode? get() = dismissRule ?: ruleTree

    object DaysOfWeek {
        const val SUN = 1 shl 0
        const val MON = 1 shl 1
        const val TUE = 1 shl 2
        const val WED = 1 shl 3
        const val THU = 1 shl 4
        const val FRI = 1 shl 5
        const val SAT = 1 shl 6
        const val WEEKDAYS = MON or TUE or WED or THU or FRI
        const val WEEKENDS = SUN or SAT
        const val EVERY_DAY = WEEKDAYS or WEEKENDS
    }
}
