package com.example

import com.example.core.utils.DateStreakUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class DateStreakUtilsTest {
    @Test
    fun streak_preservesThroughRestDays_andDoesNotBreakOnToday() {
        val today = "2026-12-10"
        val workouts = setOf("2026-12-09", "2026-12-07", "2026-12-06")
        val restDays = setOf("2026-12-08")

        // Today not trained yet -> shouldn't break streak, 12-08 rest preserves, 12-09 + 12-07 + 12-06 = 3
        val streak = DateStreakUtils.calculateStreak(
            workoutDates = workouts,
            restDates = restDays,
            todayIso = today,
        )
        assertEquals(3, streak)
    }

    @Test
    fun streak_incrementsWhenTodayHasDoneSet_andBreaksOnMissedPastDay() {
        val today = "2026-12-10"
        // Missed 2026-12-08 (neither workout nor rest)
        val workouts = setOf("2026-12-10", "2026-12-09", "2026-12-07")
        val restDays = emptySet<String>()

        val streak = DateStreakUtils.calculateStreak(
            workoutDates = workouts,
            restDates = restDays,
            todayIso = today,
        )
        assertEquals(2, streak)
    }

    @Test
    fun weekSaturdayToFriday_startsOnSaturday() {
        // 2026-12-10 is Thursday -> week is Sat 2026-12-05 .. Fri 2026-12-11
        val week = DateStreakUtils.currentWeekSaturdayToFriday("2026-12-10")
        assertEquals(
            listOf(
                "2026-12-05",
                "2026-12-06",
                "2026-12-07",
                "2026-12-08",
                "2026-12-09",
                "2026-12-10",
                "2026-12-11",
            ),
            week,
        )
    }

    @Test
    fun dateMath_handlesLeapYearAndMonthBoundary() {
        assertEquals("2024-02-29", DateStreakUtils.isoDaysOffset(-1, "2024-03-01"))
        assertEquals("2026-02-28", DateStreakUtils.isoDaysOffset(-1, "2026-03-01"))
        assertEquals("الخميس، 10 ديسمبر", DateStreakUtils.arabicDateFull("2026-12-10"))
        assertEquals("10/12", DateStreakUtils.shortSlashDate("2026-12-10"))
        assertEquals("01:30", DateStreakUtils.formatTimer(90))
    }
}
