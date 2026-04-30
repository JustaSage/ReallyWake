package com.justasage.reallywake.alarm

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.serialization.Serializable

/**
 * Alarm trigger source. The legacy mode fires at a wall-clock hour:minute; the
 * calendar mode fires [CalendarConfig.leadMinutes] before the next matching
 * event in the user's calendar (read via [CalendarContract], no GMS).
 */
@Serializable
enum class AlarmTriggerMode { TIME_OF_DAY, CALENDAR_EVENT, COUNTDOWN }

@Serializable
data class CalendarConfig(
    /** Case-insensitive substring match on event title. Empty = match all events. */
    val keyword: String = "",
    /** Minutes to fire BEFORE the event start. */
    val leadMinutes: Int = 30,
    /** How far ahead to scan for matching events. */
    val scanDays: Int = 14,
)

/**
 * Reads `CalendarContract.Instances` and returns the start time (epoch-millis,
 * device TZ) of the next matching event after [afterMillis]. `null` if no match
 * within the scan window or if `READ_CALENDAR` is denied.
 */
object CalendarSource {

    fun nextEventStart(
        ctx: Context,
        cfg: CalendarConfig,
        afterMillis: Long,
    ): Long? {
        if (!hasReadCalendarPermission(ctx)) return null
        val end = afterMillis + cfg.scanDays * 86_400_000L
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        android.content.ContentUris.appendId(builder, afterMillis)
        android.content.ContentUris.appendId(builder, end)
        val uri = builder.build()
        val projection = arrayOf(
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.TITLE,
        )
        val selection = if (cfg.keyword.isNotBlank()) {
            "${CalendarContract.Instances.TITLE} LIKE ?"
        } else null
        val args = if (cfg.keyword.isNotBlank()) arrayOf("%${cfg.keyword}%") else null
        ctx.contentResolver.query(
            uri,
            projection,
            selection,
            args,
            "${CalendarContract.Instances.BEGIN} ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                val begin = c.getLong(0)
                if (begin > afterMillis) return begin
            }
        }
        return null
    }

    fun hasReadCalendarPermission(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * `true` if the user's calendar has at least one event matching [cfg.keyword]
     * whose start lies inside the day containing [dayMillis] (device TZ). Used by
     * the calendar-gated time-of-day mode: an alarm fires at hh:mm only when the
     * calendar has a same-day match.
     */
    fun hasEventOnDay(ctx: Context, cfg: CalendarConfig, dayMillis: Long): Boolean {
        if (!hasReadCalendarPermission(ctx)) return false
        val cal = java.util.Calendar.getInstance().apply {
            timeInMillis = dayMillis
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis
        val end = start + 86_400_000L
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        android.content.ContentUris.appendId(builder, start)
        android.content.ContentUris.appendId(builder, end)
        val selection = if (cfg.keyword.isNotBlank()) "${CalendarContract.Instances.TITLE} LIKE ?" else null
        val args = if (cfg.keyword.isNotBlank()) arrayOf("%${cfg.keyword}%") else null
        ctx.contentResolver.query(
            builder.build(),
            arrayOf(CalendarContract.Instances.BEGIN),
            selection,
            args,
            "${CalendarContract.Instances.BEGIN} ASC LIMIT 1",
        )?.use { c -> if (c.moveToFirst()) return true }
        return false
    }
}
