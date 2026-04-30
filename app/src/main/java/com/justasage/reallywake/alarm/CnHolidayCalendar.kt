package com.justasage.reallywake.alarm

import java.util.Calendar
import java.util.TimeZone

/**
 * 中国大陆节假日日历（State Council 国务院 official). Two-class data:
 *
 *  - [holidays]: legally off — fire/skip per [HolidayPolicy].
 *  - [makeUpWorkdays]: weekend days that the State Council redesignated as
 *    workdays (调休), needed so a Mon-Fri alarm correctly fires on a Sun
 *    that has been swapped into a workday slot.
 *
 * The data is hand-curated from the official 2026 release
 * (国办发明电〔2025〕12 号) — adjust the table when 2027 lands.
 *
 * `ymd(2026, 1, 1)` mirrors `Calendar.set(2026, JANUARY, 1)`-style ints
 * compressed into yyyymmdd ints so we can compare with a single `==`.
 */
object CnHolidayCalendar {

    /** All 2026 statutory holidays (official, full-day off). */
    val holidays: Set<Int> = setOf(
        // 元旦 Jan 1 (Thu)
        ymd(2026, 1, 1),
        // 春节 Feb 16 (Mon) – Feb 22 (Sun)  — 7 days
        ymd(2026, 2, 16), ymd(2026, 2, 17), ymd(2026, 2, 18), ymd(2026, 2, 19),
        ymd(2026, 2, 20), ymd(2026, 2, 21), ymd(2026, 2, 22),
        // 清明 Apr 4 (Sat) – Apr 6 (Mon) — 3 days
        ymd(2026, 4, 4), ymd(2026, 4, 5), ymd(2026, 4, 6),
        // 劳动节 May 1 (Fri) – May 5 (Tue) — 5 days
        ymd(2026, 5, 1), ymd(2026, 5, 2), ymd(2026, 5, 3), ymd(2026, 5, 4), ymd(2026, 5, 5),
        // 端午 Jun 19 (Fri) – Jun 21 (Sun) — 3 days
        ymd(2026, 6, 19), ymd(2026, 6, 20), ymd(2026, 6, 21),
        // 中秋 + 国庆 Sep 25 (Fri) – Oct 8 (Thu) — 14 days combined
        ymd(2026, 9, 25), ymd(2026, 9, 26), ymd(2026, 9, 27), ymd(2026, 9, 28), ymd(2026, 9, 29),
        ymd(2026, 9, 30),
        ymd(2026, 10, 1), ymd(2026, 10, 2), ymd(2026, 10, 3), ymd(2026, 10, 4),
        ymd(2026, 10, 5), ymd(2026, 10, 6), ymd(2026, 10, 7), ymd(2026, 10, 8),
    )

    /** Weekends officially redesignated as workdays for 2026. */
    val makeUpWorkdays: Set<Int> = setOf(
        // Spring Festival 调休
        ymd(2026, 2, 14), // Sat → workday for Feb 16
        ymd(2026, 2, 28), // Sat → workday for Feb 20
        // 五一 调休
        ymd(2026, 4, 26), // Sun → workday for May 4
        // 中秋+国庆 调休
        ymd(2026, 9, 19), // Sat → workday for Sep 28
        ymd(2026, 10, 11), // Sun → workday for Oct 8
    )

    fun isHoliday(epochMillis: Long): Boolean = holidays.contains(toYmd(epochMillis))

    fun isMakeUpWorkday(epochMillis: Long): Boolean = makeUpWorkdays.contains(toYmd(epochMillis))

    /** Legal workday = (Mon..Fri AND not statutory holiday) OR explicit make-up. */
    fun isLegalWorkday(epochMillis: Long): Boolean {
        if (isMakeUpWorkday(epochMillis)) return true
        if (isHoliday(epochMillis)) return false
        val cal = Calendar.getInstance(TZ).apply { timeInMillis = epochMillis }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        return dow != Calendar.SATURDAY && dow != Calendar.SUNDAY
    }

    private val TZ: TimeZone = TimeZone.getTimeZone("Asia/Shanghai")

    private fun toYmd(epochMillis: Long): Int {
        val cal = Calendar.getInstance(TZ).apply { timeInMillis = epochMillis }
        return ymd(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    private fun ymd(y: Int, m: Int, d: Int): Int = y * 10_000 + m * 100 + d
}
