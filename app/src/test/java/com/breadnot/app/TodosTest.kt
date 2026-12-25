package com.breadnot.app

import com.breadnot.app.data.Todo
import com.breadnot.app.domain.TodoBucket
import com.breadnot.app.domain.Todos
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodosTest {
    private val today = LocalDate.of(2026, 12, 6)
    private val key = today.toEpochDay()
    private val yearEnd = LocalDate.of(2026, 12, 31).toEpochDay() // bugün dahil 26 gün

    private fun pushups(progress: Int = 0, dayAmount: Int = 0, amountDay: Long = 0) = Todo(
        text = "Şınav", createdAt = 0, dueDay = yearEnd, unit = "şınav", target = 1300,
        progress = progress, dayAmount = dayAmount, amountDay = amountDay,
    )

    @Test fun quotaSplitsRemainingOverDaysLeft() {
        assertEquals(50, Todos.dailyQuota(pushups(), today))
    }

    @Test fun quotaStaysFixedDuringTheDay() {
        val t = pushups(progress = 30, dayAmount = 30, amountDay = key)
        assertEquals(50, Todos.dailyQuota(t, today))
        assertEquals(30, Todos.todayAmount(t, today))
        assertFalse(Todos.dailyDone(t, today))
    }

    @Test fun quotaReachedCountsAsDoneForToday() {
        val t = pushups(progress = 50, dayAmount = 50, amountDay = key)
        assertTrue(Todos.dailyDone(t, today))
        assertTrue(Todos.doneForToday(t, today))
        val tomorrow = today.plusDays(1)
        assertEquals(0, Todos.todayAmount(t, tomorrow))
        assertEquals(50, Todos.dailyQuota(t, tomorrow))
        assertFalse(Todos.dailyDone(t, tomorrow))
    }

    @Test fun skippedDayRaisesQuota() {
        assertEquals(52, Todos.dailyQuota(pushups(), today.plusDays(1)))
    }

    @Test fun noQuotaWithoutDeadlineOrWhenOverdue() {
        assertNull(Todos.dailyQuota(pushups().copy(dueDay = null), today))
        assertNull(Todos.dailyQuota(pushups(), LocalDate.of(2027, 1, 1)))
        assertNull(Todos.dailyQuota(pushups().copy(done = true), today))
    }

    @Test fun postponeMovesOverdueTaskToTomorrow() {
        val late = Todo(text = "Diş doktoru", createdAt = 0, dueDay = key - 3)
        val t = Todos.postponed(late, today)
        assertEquals(TodoBucket.UPCOMING, Todos.bucket(t, today))
        assertEquals(TodoBucket.TODAY, Todos.bucket(t, today.plusDays(1)))
        val total = Todos.postponed(late.copy(target = 300, progress = 120), today)
        assertEquals(TodoBucket.TODAY, Todos.bucket(total, today))
        assertEquals(key + 1, total.dueDay)
    }
}
