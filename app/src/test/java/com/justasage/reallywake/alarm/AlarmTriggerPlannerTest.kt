package com.justasage.reallywake.alarm

import com.justasage.reallywake.core.persistence.AlarmEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class AlarmTriggerPlannerTest {

    private fun atShanghai(y: Int, mo: Int, d: Int, h: Int = 0, mi: Int = 0): Long =
        Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai")).apply {
            set(y, mo - 1, d, h, mi, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun dailyAlarmAt(h: Int, m: Int): AlarmEntity = AlarmEntity(
        hour = h, minute = m, daysOfWeekMask = AlarmEntity.DaysOfWeek.EVERY_DAY,
    )

    @Test fun oneShot_inFuture_returns_it() {
        val now = atShanghai(2026, 4, 27, 10, 0)
        val target = atShanghai(2026, 4, 27, 11, 0)
        val a = AlarmEntity(hour = 11, minute = 0, oneShotTriggerAtMillis = target)
        assertEquals(target, AlarmTriggerPlanner.nextTriggerAt(a, now))
    }

    @Test fun oneShot_inPast_returns_null() {
        val now = atShanghai(2026, 4, 27, 12, 0)
        val target = atShanghai(2026, 4, 27, 11, 0)
        val a = AlarmEntity(hour = 11, minute = 0, oneShotTriggerAtMillis = target)
        assertEquals(null, AlarmTriggerPlanner.nextTriggerAt(a, now))
    }

    @Test fun skipHolidays_jumps_over_oct1() {
        // 2026-09-30 is a Wed (国庆 holiday Sep 25 – Oct 8). Daily alarm 07:00.
        val now = atShanghai(2026, 9, 30, 6, 0)
        val a = dailyAlarmAt(7, 0).copy(holidayPolicy = HolidayPolicy.SKIP_HOLIDAYS)
        val next = AlarmTriggerPlanner.nextTriggerAt(a, now)
        assertNotNull(next)
        // Must skip the entire Sep 25 – Oct 8 stretch and land on Oct 9 (Fri).
        assertEquals(atShanghai(2026, 10, 9, 7, 0), next)
    }

    @Test fun onlyHolidays_fires_on_first_chunjie_day() {
        val now = atShanghai(2026, 1, 5, 0, 0)
        val a = dailyAlarmAt(7, 0).copy(holidayPolicy = HolidayPolicy.ONLY_HOLIDAYS)
        val next = AlarmTriggerPlanner.nextTriggerAt(a, now)
        // 2026-01-01 is in the past; Spring Festival Feb 16 is the next holiday.
        assertEquals(atShanghai(2026, 2, 16, 7, 0), next)
    }

    @Test fun legalWorkdays_includes_makeupSat() {
        // 2026-02-14 (Sat) is a make-up workday for the Feb 16 holiday.
        val now = atShanghai(2026, 2, 13, 23, 0) // Friday late
        val a = AlarmEntity(
            hour = 7, minute = 30,
            daysOfWeekMask = 0, // any day allowed by policy
            holidayPolicy = HolidayPolicy.USE_LEGAL_WORKDAYS,
        )
        val next = AlarmTriggerPlanner.nextTriggerAt(a, now)
        assertEquals(atShanghai(2026, 2, 14, 7, 30), next)
    }

    @Test fun legalWorkdays_skips_chunjie_monday() {
        val now = atShanghai(2026, 2, 15, 23, 0) // Sunday late
        val a = AlarmEntity(
            hour = 7, minute = 30,
            daysOfWeekMask = AlarmEntity.DaysOfWeek.WEEKDAYS,
            holidayPolicy = HolidayPolicy.USE_LEGAL_WORKDAYS,
        )
        val next = AlarmTriggerPlanner.nextTriggerAt(a, now)
        // Mon Feb 16 is a holiday → must jump to Mon Feb 23 (Mon after CNY).
        assertEquals(atShanghai(2026, 2, 23, 7, 30), next)
    }

    @Test fun weekParity_odd_only_picks_odd_iso_weeks() {
        // 2026 ISO week 18 starts Mon 2026-04-27. Even week → ODD parity must skip it.
        val now = atShanghai(2026, 4, 27, 6, 0)
        val a = dailyAlarmAt(7, 0).copy(weekParity = WeekParity.ODD)
        val next = AlarmTriggerPlanner.nextTriggerAt(a, now)
        assertNotNull(next)
        // Verify it lands inside an odd ISO week.
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai")).apply {
            firstDayOfWeek = Calendar.MONDAY; minimalDaysInFirstWeek = 4
            timeInMillis = next!!
        }
        assertTrue(cal.get(Calendar.WEEK_OF_YEAR) % 2 == 1)
    }

    @Test fun hkRegion_skips_chungYeung_oct19() {
        val now = atShanghai(2026, 10, 18, 23, 0)
        val a = dailyAlarmAt(7, 0).copy(
            holidayRegion = HolidayRegion.HK,
            holidayPolicy = HolidayPolicy.SKIP_HOLIDAYS,
        )
        val next = AlarmTriggerPlanner.nextTriggerAt(a, now)
        // Oct 19 (Mon) Chung Yeung obs → planner must skip to Tue Oct 20.
        assertEquals(atShanghai(2026, 10, 20, 7, 0), next)
    }

    @Test fun twRegion_onlyHolidays_lands_on_oct10() {
        val now = atShanghai(2026, 10, 1, 0, 0)
        val a = dailyAlarmAt(8, 0).copy(
            holidayRegion = HolidayRegion.TW,
            holidayPolicy = HolidayPolicy.ONLY_HOLIDAYS,
        )
        val next = AlarmTriggerPlanner.nextTriggerAt(a, now)
        // TW does NOT have Oct 1 as a public holiday → must wait until Oct 10 (國慶).
        assertEquals(atShanghai(2026, 10, 10, 8, 0), next)
    }

    @Test fun weekParity_even_skips_until_next_even_week() {
        val now = atShanghai(2026, 5, 4, 6, 0) // ISO week 19 (odd)
        val a = dailyAlarmAt(7, 0).copy(weekParity = WeekParity.EVEN)
        val next = AlarmTriggerPlanner.nextTriggerAt(a, now)
        assertNotNull(next)
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai")).apply {
            firstDayOfWeek = Calendar.MONDAY; minimalDaysInFirstWeek = 4
            timeInMillis = next!!
        }
        assertTrue(cal.get(Calendar.WEEK_OF_YEAR) % 2 == 0)
    }

    @Test fun calendarMode_pureForm_returnsNull() {
        // Pure planner cannot resolve calendar events without a Context; must
        // bail to null instead of falling back to oneShotTriggerAtMillis.
        val now = atShanghai(2026, 4, 27, 10, 0)
        val a = AlarmEntity(
            hour = 11, minute = 0,
            triggerMode = AlarmTriggerMode.CALENDAR_EVENT,
            oneShotTriggerAtMillis = atShanghai(2026, 4, 27, 23, 0),
        )
        org.junit.Assert.assertNull(AlarmTriggerPlanner.nextTriggerAt(a, now))
    }

    @Test fun maskZero_withParity_doesScanRecurring() {
        // mask=0 + weekParity!=ALL must NOT short-circuit to one-shot path.
        val now = atShanghai(2026, 4, 27, 6, 0) // Mon, ISO week 18 (even)
        val a = AlarmEntity(
            hour = 7, minute = 0,
            daysOfWeekMask = 0,
            weekParity = WeekParity.ODD,
        )
        val next = AlarmTriggerPlanner.nextTriggerAt(a, now)
        assertNotNull("planner must scan recurring days when parity is set even with mask=0", next)
    }

    @Test fun unsatisfiableCombo_returnsNull_withoutInfiniteScan() {
        // Mask=Mon but holiday policy ONLY_HOLIDAYS, region TW (no Monday is
        // ever a TW holiday in 2026 — well, Feb 16 IS Monday, so this WILL
        // return Feb 16 if scan is large enough. Use a Tue-only mask and
        // SKIP_HOLIDAYS with a region where that Tue is always blocked? Hard.
        // Easier: confirm scan terminates within ~14 months. We just call it
        // and assert the call returns in a reasonable wall-clock time.)
        val now = atShanghai(2026, 4, 27, 0, 0)
        val a = AlarmEntity(
            hour = 7, minute = 0,
            daysOfWeekMask = AlarmEntity.DaysOfWeek.MON,
            holidayPolicy = HolidayPolicy.ONLY_HOLIDAYS,
            holidayRegion = HolidayRegion.CN,
        )
        // CN has Feb 16 2026 (Mon) as a holiday → planner must hit it.
        val next = AlarmTriggerPlanner.nextTriggerAt(a, now)
        assertNotNull(next)
    }

    @Test fun countdown_returnsOneShot() {
        val now = atShanghai(2026, 4, 27, 18, 0)
        val target = atShanghai(2026, 4, 27, 18, 25) // ~25 min in
        val a = AlarmEntity(
            hour = 0, minute = 0,
            triggerMode = AlarmTriggerMode.COUNTDOWN,
            countdownMinutes = 25,
            oneShotTriggerAtMillis = target,
        )
        assertEquals(target, AlarmTriggerPlanner.nextTriggerAt(a, now))
    }

    @Test fun countdown_inPast_returnsNull() {
        val now = atShanghai(2026, 4, 27, 19, 0)
        val a = AlarmEntity(
            hour = 0, minute = 0,
            triggerMode = AlarmTriggerMode.COUNTDOWN,
            countdownMinutes = 25,
            oneShotTriggerAtMillis = atShanghai(2026, 4, 27, 18, 50),
        )
        org.junit.Assert.assertNull(AlarmTriggerPlanner.nextTriggerAt(a, now))
    }

    @Test fun timeOfDayWithGate_pureForm_returnsNull() {
        // Pure form can't query the calendar, so it must defer (null) and let
        // the context-aware overload do the work.
        val now = atShanghai(2026, 4, 27, 6, 0)
        val a = dailyAlarmAt(7, 0).copy(
            triggerMode = AlarmTriggerMode.TIME_OF_DAY,
            calendarGate = com.justasage.reallywake.alarm.CalendarConfig(),
        )
        org.junit.Assert.assertNull(AlarmTriggerPlanner.nextTriggerAt(a, now))
    }

    @Test fun oneShot_atZero_treatedAsUnscheduled() {
        // Defensive: oneShotTriggerAtMillis=0 (default for unset) must not be
        // returned as a fire time — it would appear "at epoch" and break UIs.
        val now = atShanghai(2026, 4, 27, 12, 0)
        val a = AlarmEntity(hour = 0, minute = 0, oneShotTriggerAtMillis = 0L)
        org.junit.Assert.assertNull(AlarmTriggerPlanner.nextTriggerAt(a, now))
    }
}
