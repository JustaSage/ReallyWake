package com.justasage.reallywake.alarm

import android.content.Context
import com.justasage.reallywake.core.persistence.AlarmEntity
import java.util.Calendar

/**
 * Pure function: given an [AlarmEntity], return the next epoch-millis at which
 * it should fire, or `null` if it can no longer fire (one-shot in the past).
 *
 * Recurring alarms scan up to ~14 months ahead and pick the earliest day that
 * passes EVERY filter:
 *  1. day-of-week mask (or [HolidayPolicy.USE_LEGAL_WORKDAYS] override)
 *  2. [WeekParity] (ISO week, MIN_DAYS=4 → consistent with China)
 *  3. [HolidayPolicy]
 *
 * One-shot alarms (mask == 0 AND [HolidayPolicy.IGNORE]) just return
 * [AlarmEntity.oneShotTriggerAtMillis] if it's in the future, else null.
 */
object AlarmTriggerPlanner {

    private const val SCAN_DAYS = 366 + 31

    /**
     * Compute the next trigger. Pure form (no Context) — used by unit tests
     * and by callers that already know the alarm is in TIME_OF_DAY mode.
     * For CALENDAR_EVENT mode, callers must use [nextTriggerAt] with a
     * [Context] so we can read [CalendarContract].
     */
    fun nextTriggerAt(alarm: AlarmEntity, nowMillis: Long = System.currentTimeMillis()): Long? {
        if (alarm.triggerMode == AlarmTriggerMode.CALENDAR_EVENT) return null
        // COUNTDOWN behaves like a one-shot — repository sets oneShotTriggerAtMillis
        // on save (= now + countdownMinutes); we just honor it here.
        if (alarm.triggerMode == AlarmTriggerMode.COUNTDOWN) {
            return alarm.oneShotTriggerAtMillis.takeIf { it > nowMillis }
        }
        // Calendar-gated time-of-day requires Context to query Instances; the
        // pure form reports null and the caller should use the context-aware
        // overload instead.
        if (alarm.triggerMode == AlarmTriggerMode.TIME_OF_DAY && alarm.calendarGate != null) {
            return null
        }
        // Pure one-shot: no policy filters apply.
        if (alarm.daysOfWeekMask == 0 &&
            alarm.weekParity == WeekParity.ALL &&
            alarm.holidayPolicy == HolidayPolicy.IGNORE
        ) {
            return alarm.oneShotTriggerAtMillis.takeIf { it > nowMillis }
        }
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        repeat(SCAN_DAYS) { offset ->
            val candidate = (cal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, alarm.hour)
                set(Calendar.MINUTE, alarm.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (candidate.timeInMillis <= nowMillis) return@repeat
            if (matches(candidate, alarm)) return candidate.timeInMillis
        }
        return null
    }

    /** Context-aware variant. Handles CALENDAR_EVENT and TIME_OF_DAY+calendarGate. */
    fun nextTriggerAt(
        ctx: Context,
        alarm: AlarmEntity,
        nowMillis: Long = System.currentTimeMillis(),
    ): Long? {
        if (alarm.triggerMode == AlarmTriggerMode.CALENDAR_EVENT) {
            val cfg = alarm.calendarConfig ?: return null
            val eventStart = CalendarSource.nextEventStart(ctx, cfg, nowMillis) ?: return null
            val candidate = eventStart - cfg.leadMinutes * 60_000L
            return candidate.takeIf { it > nowMillis }
        }
        if (alarm.triggerMode == AlarmTriggerMode.TIME_OF_DAY && alarm.calendarGate != null) {
            return scanGated(ctx, alarm, nowMillis)
        }
        return nextTriggerAt(alarm, nowMillis)
    }

    private fun scanGated(ctx: Context, a: AlarmEntity, nowMillis: Long): Long? {
        val gate = a.calendarGate ?: return null
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        repeat(SCAN_DAYS) { offset ->
            val candidate = (cal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, a.hour)
                set(Calendar.MINUTE, a.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (candidate.timeInMillis <= nowMillis) return@repeat
            // Apply the same day-of-week + parity + holiday filters first…
            if (!matches(candidate, a)) return@repeat
            // …then the calendar-gate: at least one matching event same day.
            if (CalendarSource.hasEventOnDay(ctx, gate, candidate.timeInMillis)) {
                return candidate.timeInMillis
            }
        }
        return null
    }

    private fun matches(c: Calendar, a: AlarmEntity): Boolean {
        val millis = c.timeInMillis
        val cal = HolidayCalendars.calendarFor(a.holidayRegion)

        // Holiday filter — must hold before day-of-week.
        when (a.holidayPolicy) {
            HolidayPolicy.IGNORE -> Unit
            HolidayPolicy.SKIP_HOLIDAYS -> if (cal.isHoliday(millis)) return false
            HolidayPolicy.ONLY_HOLIDAYS -> if (!cal.isHoliday(millis)) return false
            HolidayPolicy.USE_LEGAL_WORKDAYS -> if (!cal.isLegalWorkday(millis)) return false
        }

        // Day-of-week mask. USE_LEGAL_WORKDAYS already implies "weekday-ish",
        // but we still let the user pick a subset (e.g. only Mon/Wed/Fri).
        // Mask=0 with a non-IGNORE holiday policy means "any day allowed by the policy".
        if (a.daysOfWeekMask != 0) {
            val dowBit = 1 shl ((c.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6))
            if (a.daysOfWeekMask and dowBit == 0) return false
        }

        // Week parity (ISO).
        if (a.weekParity != WeekParity.ALL) {
            val isoCal = (c.clone() as Calendar).apply {
                firstDayOfWeek = Calendar.MONDAY
                minimalDaysInFirstWeek = 4
            }
            val week = isoCal.get(Calendar.WEEK_OF_YEAR)
            val isOdd = week % 2 == 1
            if (a.weekParity == WeekParity.ODD && !isOdd) return false
            if (a.weekParity == WeekParity.EVEN && isOdd) return false
        }

        return true
    }
}
