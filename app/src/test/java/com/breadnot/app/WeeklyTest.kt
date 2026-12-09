package com.breadnot.app

import com.breadnot.app.data.Frequency
import com.breadnot.app.data.Habit
import com.breadnot.app.data.LogKind
import com.breadnot.app.domain.DayMark.DONE
import com.breadnot.app.domain.DayMark.MISSED
import com.breadnot.app.domain.DayMark.OFF
import com.breadnot.app.domain.DayMark.PENDING
import com.breadnot.app.domain.Weekly
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class WeeklyTest {
    // Çarşamba; hafta 7 Aralık Pazartesi başlar.
    private val today = LocalDate.of(2026, 12, 9)
    private val monday = LocalDate.of(2026, 12, 7)
    private val m = monday.toEpochDay()
    private fun habit(id: Long, f: Frequency = Frequency.DAILY, interval: Int = 1, times: Int = 3, minutes: Int = 0, created: Long = m - 30) =
        Habit(id = id, name = "R$id", frequency = f, intervalDays = interval, timesPerWeek = times, minutes = minutes, createdDay = created, lastReconciledDay = created)
    private fun done(vararg days: Int) = days.associate { (m + it) to LogKind.DONE }

    @Test fun dailyMarksAndCounts() {
        val w = Weekly.routineWeek(habit(1), done(0, 2), emptyMap(), monday, today)
        assertEquals(listOf(DONE, MISSED, DONE, PENDING, PENDING, PENDING, PENDING), w.marks)
        assertEquals(2, w.done)
        assertEquals(3, w.planned)
        assertEquals(1, w.missed)
    }

    @Test fun todayNotDoneIsPendingNotMissed() {
        val w = Weekly.routineWeek(habit(1), done(0, 1), emptyMap(), monday, today)
        assertEquals(PENDING, w.marks[2])
        assertEquals(0, w.missed)
    }

    @Test fun intervalOffDaysAreOff() {
        // m günü planlı, 2 günde bir: Pzt, Çar, Cum, Paz.
        val w = Weekly.routineWeek(habit(1, Frequency.INTERVAL, interval = 2, created = m), done(2), emptyMap(), monday, today)
        assertEquals(listOf(MISSED, OFF, DONE, OFF, PENDING, OFF, PENDING), w.marks)
        assertEquals("1 / 2", "${w.done} / ${w.planned}")
    }

    @Test fun weeklyRoutineNeverMisses() {
        val w = Weekly.routineWeek(habit(1, Frequency.WEEKLY, times = 3), done(0), emptyMap(), monday, today)
        assertEquals(0, w.missed)
        assertEquals(3, w.planned)
        assertEquals(1, w.done)
    }

    @Test fun pastWeekIsFullyEvaluated() {
        val prev = monday.minusWeeks(1)
        val w = Weekly.routineWeek(habit(1), (0..6).associate { (prev.toEpochDay() + it) to LogKind.DONE }, emptyMap(), prev, today)
        assertEquals(7, w.done)
        assertEquals(7, w.planned)
    }

    @Test fun amountsAverageAndDiff() {
        val prev = m - 7
        val amounts = mapOf(m to 30, m + 2 to 20) + (0..6).associate { (prev + it) to 7 }
        val w = Weekly.routineWeek(habit(1), done(0, 2), amounts, monday, today)
        assertEquals(50, w.amount)
        assertEquals(50.0 / 3, w.dailyAvg, 0.01)
        assertEquals(50.0 / 3 - 7, w.avgDiff!!, 0.01)
        assertNull(Weekly.routineWeek(habit(2, created = m), done(0), mapOf(m to 5), monday, today).avgDiff)
    }

    @Test fun reportMinutesAndBestDay() {
        val habits = listOf(habit(1, minutes = 20), habit(2, minutes = 10), habit(3, created = m + 5))
        val logs = mapOf(1L to done(0, 1, 2, -7), 2L to done(0))
        val r = Weekly.report(habits, logs, emptyMap(), monday, today)
        assertEquals(2, r.routines.size) // Cumartesi eklenen rutin bu haftanın Çarşamba'sında yoktu.
        assertEquals(70, r.minutes)
        assertEquals(20, r.prevMinutes)
        assertEquals(monday to 2, r.bestDay)
    }

    @Test fun formatting() {
        assertEquals("1 sa 50 dk", Weekly.duration(110))
        assertEquals("45 dk", Weekly.duration(45))
        assertEquals("2 sa", Weekly.duration(120))
        assertEquals("7 – 13 Aralık", Weekly.rangeText(monday))
        assertEquals("30 Kasım – 6 Aralık", Weekly.rangeText(monday.minusWeeks(1)))
        assertEquals("Geçen hafta", Weekly.weekTitle(-1))
        assertEquals("Pazartesi", Weekly.dayName(monday))
    }
}
