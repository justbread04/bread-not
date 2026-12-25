package com.breadnot.app

import com.breadnot.app.data.Frequency
import com.breadnot.app.data.Habit
import com.breadnot.app.data.LogKind
import com.breadnot.app.domain.Chain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.hypot

class ChainTest {
    private val monday = LocalDate.of(2027, 1, 4)
    private fun habit(f: Frequency = Frequency.DAILY, mask: Int = 0b1111111, times: Int = 3, interval: Int = 1) = Habit(
        id = 1, name = "R", frequency = f, daysMask = mask, timesPerWeek = times, intervalDays = interval,
        createdDay = monday.toEpochDay(), lastReconciledDay = monday.toEpochDay(),
    )
    private fun done(vararg days: Int) = days.associate { monday.toEpochDay() + it to LogKind.DONE }

    @Test fun yearHasOneRingPerMonday() {
        val y = Chain.mondays(2027)
        assertEquals(52, y.size)
        assertEquals(monday, y.first())
        assertEquals(LocalDate.of(2027, 12, 27), y.last())
        // 1 Ocak'ı pazartesi olan yılda 53 halka vardır.
        assertEquals(53, Chain.mondays(2029).size)
    }

    @Test fun newYearWeekBelongsToItsMonday() {
        assertEquals(2026, Chain.yearOf(LocalDate.of(2027, 1, 3)))
        assertEquals(2027, Chain.yearOf(monday))
    }

    @Test fun ringClosesOnFourthDayThenGetsRays() {
        fun ring(vararg d: Int) = Chain.rings(habit(), done(*d), 2027).first()
        assertEquals(0.75f, ring(0, 2, 5).fraction)
        assertFalse(ring(0, 2, 5).closed)
        assertTrue(ring(0, 2, 5, 6).closed)
        assertEquals(0, ring(0, 2, 5, 6).rays)
        assertEquals(3, ring(0, 1, 2, 3, 4, 5, 6).rays)
        // Sonraki haftanın günü bu halkaya sayılmaz.
        assertEquals(1, ring(6, 7).done)
    }

    @Test fun frozenDayDoesNotFillRing() {
        val logs = done(0, 1, 2) + (monday.toEpochDay() + 3 to LogKind.FROZEN)
        assertEquals(3, Chain.rings(habit(), logs, 2027).first().done)
    }

    @Test fun rareRoutinesCloseWithAllPlannedDays() {
        assertEquals(4, Chain.goal(habit(), monday))
        assertEquals(2, Chain.goal(habit(Frequency.WEEKLY, times = 2), monday))
        assertEquals(4, Chain.goal(habit(Frequency.WEEKLY, times = 6), monday))
        assertEquals(1, Chain.goal(habit(Frequency.DAYS, mask = 0b1), monday))
        // 2 günde bir: hafta sırayla 4 ve 3 planlı güne denk gelir.
        val every2 = habit(Frequency.INTERVAL, interval = 2)
        assertEquals(4, Chain.goal(every2, monday))
        assertEquals(3, Chain.goal(every2, monday.plusWeeks(1)))
    }

    @Test fun spotsNeverOverlap() {
        for (n in listOf(52, 53)) {
            val p = Chain.spots(n)
            assertEquals(n, p.size)
            for (i in p.indices) for (j in 0 until i)
                assertTrue("$n: $i-$j", hypot(p[i].x - p[j].x, p[i].y - p[j].y) > 0.22f)
            assertTrue(p.all { it.x in -1.001f..1.001f && it.y in -2.4143f..2.4143f })
        }
    }
}
