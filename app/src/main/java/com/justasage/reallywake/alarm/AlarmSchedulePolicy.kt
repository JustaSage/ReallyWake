package com.justasage.reallywake.alarm

import kotlinx.serialization.Serializable

@Serializable
enum class WeekParity { ALL, ODD, EVEN }

object IsoWeek {
    /** ISO-8601 week number (MIN_DAYS=4, first day MONDAY). */
    fun weekOf(epochMillis: Long): Int =
        java.util.Calendar.getInstance().apply {
            firstDayOfWeek = java.util.Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = epochMillis
        }.get(java.util.Calendar.WEEK_OF_YEAR)

    fun isOddWeek(epochMillis: Long): Boolean = weekOf(epochMillis) % 2 == 1
}

/**
 * 大小周 / odd-even week filter. We use ISO-8601 week-of-year with
 * `setMinimalDaysInFirstWeek=4` and `setFirstDayOfWeek=MONDAY` so the result
 * is stable across locales.
 */
@Serializable
enum class HolidayPolicy {
    /** Schedule ignores the holiday calendar entirely. */
    IGNORE,
    /** Skip days in [CnHolidayCalendar.holidays]. */
    SKIP_HOLIDAYS,
    /** Fire ONLY on days in [CnHolidayCalendar.holidays]. */
    ONLY_HOLIDAYS,
    /**
     * Use the legal workday calendar — i.e. include make-up workdays even if
     * they're a Sat/Sun, and skip holidays even if Mon-Fri. Day-of-week mask
     * is applied AFTER this filter.
     */
    USE_LEGAL_WORKDAYS,
}
