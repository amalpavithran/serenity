package com.serenity.launcher.data

import com.serenity.launcher.domain.blocking.ScheduleEvaluator
import java.time.DayOfWeek
import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test

class LegacySettingsMigrationTest {
    @Test fun importsManualAndOvernightRestrictions() {
        val (blocked, schedules) = parsePreviewRules(mapOf(
            "rule.blocked" to "1,127,540,1020",
            "rule.night" to "2,64,1320,360",
            "rule.allowed" to "0,127,540,1020",
            "rule.invalid" to "invalid"
        ))
        assertEquals(setOf("blocked"), blocked)
        val night = schedules.single()
        assertEquals(setOf("night"), night.appliesToPackages)
        assertEquals(setOf(DayOfWeek.SUNDAY), night.days)
        assertTrue(ScheduleEvaluator.isActiveAt(LocalDateTime.parse("2026-12-21T05:59"), night))
        assertFalse(ScheduleEvaluator.isActiveAt(LocalDateTime.parse("2026-12-21T06:00"), night))
    }

    @Test fun equalTimesKeepWholeDaySemantics() {
        val (_, schedules) = parsePreviewRules(mapOf("rule.app" to "2,1,540,540"))
        val schedule = schedules.single()
        assertTrue(ScheduleEvaluator.isActiveAt(LocalDateTime.parse("2026-12-21T00:01"), schedule))
        assertTrue(ScheduleEvaluator.isActiveAt(LocalDateTime.parse("2026-12-21T23:59"), schedule))
        assertFalse(ScheduleEvaluator.isActiveAt(LocalDateTime.parse("2026-12-22T00:01"), schedule))
    }
}
