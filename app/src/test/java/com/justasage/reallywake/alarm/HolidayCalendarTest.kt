package com.justasage.reallywake.alarm

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class HolidayCalendarTest {

    private fun atTz(tz: TimeZone, y: Int, mo: Int, d: Int): Long =
        Calendar.getInstance(tz).apply {
            set(y, mo - 1, d, 12, 0, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test fun cn_oct1_isHoliday_oct9_isWorkday() {
        val cal = HolidayCalendars.calendarFor(HolidayRegion.CN)
        assertTrue(cal.isHoliday(atTz(cal.timeZone, 2026, 10, 1)))
        assertFalse(cal.isHoliday(atTz(cal.timeZone, 2026, 10, 9)))
        assertTrue(cal.isLegalWorkday(atTz(cal.timeZone, 2026, 10, 9)))
    }

    @Test fun cn_makeUpSat_feb14_isLegalWorkday() {
        val cal = HolidayCalendars.calendarFor(HolidayRegion.CN)
        assertTrue(cal.isMakeUpWorkday(atTz(cal.timeZone, 2026, 2, 14)))
        assertTrue(cal.isLegalWorkday(atTz(cal.timeZone, 2026, 2, 14)))
    }

    @Test fun cn_chunjieMonday_notWorkday_evenThoughWeekday() {
        val cal = HolidayCalendars.calendarFor(HolidayRegion.CN)
        // Feb 16 2026 = Mon, but inside Spring Festival → not a legal workday.
        assertFalse(cal.isLegalWorkday(atTz(cal.timeZone, 2026, 2, 16)))
    }

    @Test fun hk_buddhasBirthday_may25_obs() {
        val cal = HolidayCalendars.calendarFor(HolidayRegion.HK)
        assertTrue(cal.isHoliday(atTz(cal.timeZone, 2026, 5, 25)))
    }

    @Test fun hk_christmas_dec25_andDec26() {
        val cal = HolidayCalendars.calendarFor(HolidayRegion.HK)
        assertTrue(cal.isHoliday(atTz(cal.timeZone, 2026, 12, 25)))
        assertTrue(cal.isHoliday(atTz(cal.timeZone, 2026, 12, 26)))
    }

    @Test fun hk_normalWeekday_isLegalWorkday() {
        val cal = HolidayCalendars.calendarFor(HolidayRegion.HK)
        // April 27 2026 = Mon, no HK holiday
        assertTrue(cal.isLegalWorkday(atTz(cal.timeZone, 2026, 4, 27)))
    }

    @Test fun tw_oct10_isHoliday_oct1_isNot() {
        val cal = HolidayCalendars.calendarFor(HolidayRegion.TW)
        assertTrue(cal.isHoliday(atTz(cal.timeZone, 2026, 10, 10)))
        assertFalse(cal.isHoliday(atTz(cal.timeZone, 2026, 10, 1)))
    }

    @Test fun tw_chunjie_eve_feb16_isHoliday() {
        val cal = HolidayCalendars.calendarFor(HolidayRegion.TW)
        assertTrue(cal.isHoliday(atTz(cal.timeZone, 2026, 2, 16)))
    }

    @Test fun outsideOf2026_isNotHoliday_inAnyRegion() {
        // Robustness: planner scans up to ~14 months; year-2027 dates land in
        // unknown territory and must not be flagged as holiday.
        val day = atTz(TimeZone.getTimeZone("Asia/Shanghai"), 2027, 5, 1)
        HolidayRegion.values().forEach { r ->
            val cal = HolidayCalendars.calendarFor(r)
            assertFalse("$r should not flag 2027-05-01 as holiday", cal.isHoliday(day))
        }
    }
}
