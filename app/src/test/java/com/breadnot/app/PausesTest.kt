package com.breadnot.app

import com.breadnot.app.data.Frequency
import com.breadnot.app.data.Habit
import com.breadnot.app.data.reordered
import com.breadnot.app.domain.Pause
import com.breadnot.app.domain.Pauses
import com.breadnot.app.domain.Reminders
import com.breadnot.app.domain.Streaks
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PausesTest {
    private val monday = LocalDate.of(2026, 11, 23)
    private val m = monday.toEpochDay()
    private val habit = Habit(id = 1, name = "Koşu", reminderMinute = 540, createdDay = m - 28)
    private fun done(vararg days: Int) = days.map { m + it }.toSet()
    private val lastWeek = done(-7, -6, -5, -4)

    @Test fun pauseCoversChosenDaysThenRoutineReturns() {
        val h = Pauses.start(habit, monday, 7)
        assertNotNull(Pauses.active(h, monday.plusDays(6)))
        assertNull(Pauses.active(h, monday.plusDays(7)))
        assertEquals(monday.plusDays(7), Pauses.active(h, monday)?.returnDay)
        assertFalse(Streaks.isScheduled(h, monday))
        assertFalse(Reminders.habitPending(h, emptySet(), monday))
        assertTrue(Reminders.habitPending(h, emptySet(), monday.plusDays(7)))
    }

    @Test fun streakFreezesDuringPause() {
        val h = Pauses.start(habit, monday, 14)
        assertEquals(4, Streaks.compute(h, lastWeek, monday.plusDays(14)).current)
        assertEquals(0, Streaks.compute(habit, lastWeek, monday.plusDays(14)).current)
        assertEquals(4, Streaks.needed(h, monday.plusDays(14)))
    }

    @Test fun halfPausedWeekNeedsOnlyRemainingDays() {
        val h = Pauses.start(habit, monday.plusDays(2), 5)
        assertEquals(2, Streaks.needed(h, monday))
        assertEquals(6, Streaks.compute(h, lastWeek + done(0, 1), monday.plusDays(7)).current)
        assertEquals(0, Streaks.compute(h, lastWeek + done(0), monday.plusDays(7)).current)
        assertEquals(2, Streaks.needed(h.copy(frequency = Frequency.WEEKLY, timesPerWeek = 3), monday))
    }

    @Test fun resumeEndsPauseYesterdayAndKeepsHistory() {
        val open = Pauses.start(habit, monday, null)
        assertNotNull(Pauses.active(open, monday.plusDays(90)))
        val back = Pauses.resume(open, monday.plusDays(3))
        assertEquals(listOf(Pause(m, m + 2)), back.pauses)
        assertTrue(Streaks.isScheduled(back, monday.plusDays(3)))
        assertEquals(emptyList<Pause>(), Pauses.resume(open, monday).pauses)
        assertEquals(listOf(Pause(m, m + 2)), Pauses.start(open, monday, 3).pauses)
    }

    @Test fun pausesSurviveDatabaseFormat() {
        val list = listOf(Pause(20800, 20806), Pause(20900, null))
        assertEquals(list, Pauses.decode(Pauses.encode(list)))
        assertEquals(emptyList<Pause>(), Pauses.decode(""))
    }

    @Test fun reorderingGroupKeepsOthersInPlace() {
        assertEquals(listOf(1L, 7L, 3L, 5L), reordered(listOf(1L, 5L, 3L, 7L), listOf(7L, 5L)))
    }
}
