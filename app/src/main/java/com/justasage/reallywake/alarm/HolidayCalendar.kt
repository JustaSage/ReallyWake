package com.justasage.reallywake.alarm

import kotlinx.serialization.Serializable
import java.util.Calendar
import java.util.TimeZone

/**
 * Region-agnostic holiday calendar contract. Each region exposes the legally-
 * off [holidays] set and an optional [makeUpWorkdays] set (used in mainland
 * China's 调休 system; HK and TW currently report empty).
 *
 * The 2026 datasets in this file are best-effort, hand-curated from each
 * region's official gazette. Update or replace per year — the framework picks
 * up new entries through [HolidayCalendars.calendarFor].
 */
interface HolidayCalendar {
    val holidays: Set<Int>
    val makeUpWorkdays: Set<Int>
    val timeZone: TimeZone

    fun isHoliday(epochMillis: Long): Boolean = holidays.contains(toYmd(epochMillis))
    fun isMakeUpWorkday(epochMillis: Long): Boolean = makeUpWorkdays.contains(toYmd(epochMillis))

    /** Legal workday: explicit make-up OR (Mon..Fri AND not a holiday). */
    fun isLegalWorkday(epochMillis: Long): Boolean {
        if (isMakeUpWorkday(epochMillis)) return true
        if (isHoliday(epochMillis)) return false
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        return dow != Calendar.SATURDAY && dow != Calendar.SUNDAY
    }

    fun toYmd(epochMillis: Long): Int {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        return ymd(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    companion object {
        fun ymd(y: Int, m: Int, d: Int): Int = y * 10_000 + m * 100 + d
    }
}

@Serializable
enum class HolidayRegion { CN, HK, TW }

object HolidayCalendars {
    fun calendarFor(region: HolidayRegion): HolidayCalendar = when (region) {
        HolidayRegion.CN -> CnHolidayCalendar2026
        HolidayRegion.HK -> HkHolidayCalendar2026
        HolidayRegion.TW -> TwHolidayCalendar2026
    }
}

/**
 * Hong Kong general holidays for 2026 (Cap. 149 Sch.1, gazetted by Labour Dept).
 * Substitute days follow HK rules: Sun → following Mon; conflicts → next available
 * weekday. No make-up workdays in HK.
 */
object HkHolidayCalendar2026 : HolidayCalendar {
    private val tz = TimeZone.getTimeZone("Asia/Hong_Kong")
    override val timeZone: TimeZone get() = tz

    override val holidays: Set<Int> = setOf(
        HolidayCalendar.ymd(2026, 1, 1),   // New Year's Day
        HolidayCalendar.ymd(2026, 2, 17),  // LNY day 1
        HolidayCalendar.ymd(2026, 2, 18),  // LNY day 2
        HolidayCalendar.ymd(2026, 2, 19),  // LNY day 3
        HolidayCalendar.ymd(2026, 4, 3),   // Good Friday
        HolidayCalendar.ymd(2026, 4, 4),   // Day after Good Friday
        HolidayCalendar.ymd(2026, 4, 6),   // Easter Monday (Ching Ming Apr 5 Sun → conflicts)
        HolidayCalendar.ymd(2026, 4, 7),   // Ching Ming sub-holiday
        HolidayCalendar.ymd(2026, 5, 1),   // Labour Day
        HolidayCalendar.ymd(2026, 5, 25),  // Buddha's Birthday (May 24 Sun → Mon obs)
        HolidayCalendar.ymd(2026, 6, 19),  // Tuen Ng (Dragon Boat)
        HolidayCalendar.ymd(2026, 7, 1),   // HKSAR Establishment Day
        HolidayCalendar.ymd(2026, 9, 26),  // Day following Mid-Autumn Festival
        HolidayCalendar.ymd(2026, 10, 1),  // National Day
        HolidayCalendar.ymd(2026, 10, 19), // Chung Yeung (Oct 18 Sun → Mon obs)
        HolidayCalendar.ymd(2026, 12, 25), // Christmas Day
        HolidayCalendar.ymd(2026, 12, 26), // First weekday after Christmas
    )

    override val makeUpWorkdays: Set<Int> = emptySet()
}

/**
 * Taiwan major statutory holidays for 2026 (per Directorate-General of Personnel
 * Administration, ROC). 调休/bridging days vary year-to-year and are omitted
 * here — only the firm legal holidays are listed.
 */
object TwHolidayCalendar2026 : HolidayCalendar {
    private val tz = TimeZone.getTimeZone("Asia/Taipei")
    override val timeZone: TimeZone get() = tz

    override val holidays: Set<Int> = setOf(
        HolidayCalendar.ymd(2026, 1, 1),  // 元旦
        HolidayCalendar.ymd(2026, 2, 16), // 春節 除夕
        HolidayCalendar.ymd(2026, 2, 17), // 春節 D1
        HolidayCalendar.ymd(2026, 2, 18), // 春節 D2
        HolidayCalendar.ymd(2026, 2, 19), // 春節 D3
        HolidayCalendar.ymd(2026, 2, 20), // 春節 D4
        HolidayCalendar.ymd(2026, 2, 28), // 和平紀念日
        HolidayCalendar.ymd(2026, 4, 4),  // 兒童節 / 清明
        HolidayCalendar.ymd(2026, 4, 5),  // 清明
        HolidayCalendar.ymd(2026, 5, 1),  // 勞動節
        HolidayCalendar.ymd(2026, 6, 19), // 端午
        HolidayCalendar.ymd(2026, 9, 25), // 中秋
        HolidayCalendar.ymd(2026, 10, 10), // 國慶
    )

    override val makeUpWorkdays: Set<Int> = emptySet()
}

/** Adapter to expose the existing CN data through the HolidayCalendar shape. */
object CnHolidayCalendar2026 : HolidayCalendar {
    override val timeZone: TimeZone = TimeZone.getTimeZone("Asia/Shanghai")
    override val holidays: Set<Int> get() = CnHolidayCalendar.holidays
    override val makeUpWorkdays: Set<Int> get() = CnHolidayCalendar.makeUpWorkdays
}
