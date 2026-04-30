package com.justasage.reallywake.core.persistence

import com.justasage.reallywake.alarm.AlarmTriggerMode
import com.justasage.reallywake.alarm.HolidayPolicy
import com.justasage.reallywake.alarm.HolidayRegion
import com.justasage.reallywake.alarm.WeekParity
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Forwards-compat tests: every JSON file written by an older version of the
 * app must still decode under the current schema, with reasonable defaults.
 */
class AlarmEntityMigrationTest {

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    @Test fun legacy_minimalJson_decodes_withDefaults() {
        // What the very first prototype could have written.
        val legacy = """{"id":1,"hour":7,"minute":30}"""
        val decoded = json.decodeFromString(AlarmEntity.serializer(), legacy)
        assertEquals(1L, decoded.id)
        assertEquals(7, decoded.hour)
        assertEquals(30, decoded.minute)
        // Newer fields should slot in with their declared defaults.
        assertEquals(WeekParity.ALL, decoded.weekParity)
        assertEquals(HolidayPolicy.IGNORE, decoded.holidayPolicy)
        assertEquals(HolidayRegion.CN, decoded.holidayRegion)
        assertEquals(AlarmTriggerMode.TIME_OF_DAY, decoded.triggerMode)
        assertNull(decoded.calendarConfig)
        assertNull(decoded.suspendRule)
    }

    @Test fun legacy_ruleTreeOnly_isRecoverableViaEffectiveDismissRule() {
        // Pre-v2 alarms only had `ruleTree`; the v2 split into suspend/dismiss
        // must still let `effectiveDismissRule` find that legacy tree.
        val legacy = """
            {"id":2,"hour":8,"minute":0,
             "ruleTree":{"type":"com.justasage.reallywake.core.rule.RuleNode.Leaf.SlideGesture","id":"s"}}
        """.trimIndent()
        val decoded = json.decodeFromString(AlarmEntity.serializer(), legacy)
        assertEquals("s", decoded.effectiveDismissRule?.id)
    }

    @Test fun unknownKeys_doNotCrash() {
        val withExtras = """
            {"id":3,"hour":9,"minute":15,"futurePolicy":"newThing","futureCount":42}
        """.trimIndent()
        val decoded = json.decodeFromString(AlarmEntity.serializer(), withExtras)
        assertEquals(3L, decoded.id)
    }

    @Test fun roundTrip_preservesAllNewFields() {
        val full = AlarmEntity(
            id = 99,
            hour = 6, minute = 45,
            daysOfWeekMask = AlarmEntity.DaysOfWeek.WEEKDAYS,
            isEnabled = true,
            label = "Workout",
            weekParity = WeekParity.ODD,
            holidayPolicy = HolidayPolicy.SKIP_HOLIDAYS,
            holidayRegion = HolidayRegion.HK,
            triggerMode = AlarmTriggerMode.TIME_OF_DAY,
            calendarConfig = null,
        )
        val text = json.encodeToString(AlarmEntity.serializer(), full)
        val back = json.decodeFromString(AlarmEntity.serializer(), text)
        assertEquals(full, back)
    }
}
