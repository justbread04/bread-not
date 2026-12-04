package com.breadnot.app

import com.breadnot.app.data.Frequency
import com.breadnot.app.data.Habit
import com.breadnot.app.data.LogKind
import com.breadnot.app.data.Todo
import com.breadnot.app.domain.Fmt
import com.breadnot.app.domain.TodoBucket
import com.breadnot.app.domain.Todos
import com.breadnot.app.domain.Streaks
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreaksTest {
    // 2026-11-23 bir pazartesi.
    private val monday = LocalDate.of(2026, 11, 23)

    private fun habit(freq: Frequency = Frequency.DAILY, mask: Int = 0b1111111, times: Int = 3, created: LocalDate = monday.minusDays(30)) =
        Habit(id = 1, name = "t", frequency = freq, daysMask = mask, timesPerWeek = times,
            createdDay = created.toEpochDay(), lastReconciledDay = created.toEpochDay() - 1)

    private fun done(vararg days: LocalDate) = days.associate { it.toEpochDay() to LogKind.DONE }

    @Test fun dailyCountsBackAndTodayPendingDoesNotBreak() {
        val logs = done(monday.minusDays(1), monday.minusDays(2), monday.minusDays(3))
        val info = Streaks.compute(habit(), logs, monday)
        assertEquals(3, info.current)
        assertEquals(3, info.best)
    }

    @Test fun missedDayBreaksStreak() {
        val logs = done(monday, monday.minusDays(1), monday.minusDays(3), monday.minusDays(4))
        val info = Streaks.compute(habit(), logs, monday)
        assertEquals(2, info.current)
        assertEquals(2, info.best)
    }

    @Test fun frozenDayKeepsStreakWithoutAdding() {
        val logs = done(monday, monday.minusDays(1), monday.minusDays(3)) +
            (monday.minusDays(2).toEpochDay() to LogKind.FROZEN)
        assertEquals(3, Streaks.compute(habit(), logs, monday).current)
        assertEquals(3, Streaks.compute(habit(), logs, monday).best)
    }

    @Test fun specificDaysIgnoreUnscheduledDays() {
        // Sadece Pazartesi (bit0) ve Çarşamba (bit2)
        val h = habit(Frequency.DAYS, mask = 0b101)
        val logs = done(monday, monday.minusDays(5), monday.minusDays(7)) // Pzt, önceki Çar, önceki Pzt
        assertEquals(3, Streaks.compute(h, logs, monday).current)
    }

    @Test fun weeklyCountsWeeks() {
        val h = habit(Frequency.WEEKLY, times = 2)
        val lastWeek = monday.minusWeeks(1)
        val twoAgo = monday.minusWeeks(2)
        val logs = done(lastWeek, lastWeek.plusDays(2), twoAgo, twoAgo.plusDays(4), monday)
        val info = Streaks.compute(h, logs, monday)
        assertEquals(2, info.current) // bu hafta henüz 1/2, bozmuyor
        assertEquals(1, info.doneThisWeek)
    }

    @Test fun freezeAppliedOnlyWhenStreakExistsAndHasRights() {
        val h = habit()
        val logs = done(monday.minusDays(3), monday.minusDays(4))
        // Dün ve önceki gün kaçırıldı: ikisi için de hak var (ayda 2)
        val freezes = Streaks.freezesToApply(h, logs, monday.minusDays(2), monday.minusDays(1))
        assertEquals(listOf(monday.minusDays(2).toEpochDay(), monday.minusDays(1).toEpochDay()), freezes)

        // Seri yoksa dondurma harcanmaz
        val none = Streaks.freezesToApply(h, emptyMap(), monday.minusDays(2), monday.minusDays(1))
        assertEquals(emptyList<Long>(), none)
    }

    @Test fun freezeLimitPerMonth() {
        val h = habit()
        val d = LocalDate.of(2026, 11, 20)
        val logs = done(d.minusDays(1), d.minusDays(2))
        val freezes = Streaks.freezesToApply(h, logs, d, d.plusDays(2))
        assertEquals(2, freezes.size) // üçüncü gün hak kalmadı
    }

    @Test fun decimalFormat() {
        assertEquals("12", Fmt.decimal(12.0))
        assertEquals("12,5", Fmt.decimal(12.5))
    }

    // ---- Rutin: N günde bir ----

    private fun everyN(n: Int, created: LocalDate) = Habit(
        id = 2, name = "Omega-3", frequency = Frequency.INTERVAL, intervalDays = n,
        createdDay = created.toEpochDay(), lastReconciledDay = created.toEpochDay() - 1,
    )

    @Test fun everyThreeDaysSchedule() {
        val h = everyN(3, monday)
        assertEquals(true, Streaks.isScheduled(h, monday))
        assertEquals(false, Streaks.isScheduled(h, monday.plusDays(1)))
        assertEquals(true, Streaks.isScheduled(h, monday.plusDays(6)))
    }

    @Test fun everyThreeDaysOffDaysDoNotBreakStreak() {
        val h = everyN(3, monday.minusDays(9))
        // Planlı günler: -9, -6, -3, 0. Bugün henüz alınmadı.
        val logs = done(monday.minusDays(9), monday.minusDays(6), monday.minusDays(3))
        val info = Streaks.compute(h, logs, monday)
        assertEquals(3, info.current)
        assertEquals(true, info.scheduledToday)
    }

    @Test fun everyThreeDaysMissedDueDayBreaks() {
        val h = everyN(3, monday.minusDays(9))
        val logs = done(monday.minusDays(9), monday.minusDays(3))
        assertEquals(1, Streaks.compute(h, logs, monday).current)
        val freezes = Streaks.freezesToApply(h, done(monday.minusDays(9)), monday.minusDays(8), monday.minusDays(1))
        assertEquals(listOf(monday.minusDays(6).toEpochDay(), monday.minusDays(3).toEpochDay()), freezes)
    }

    // ---- Miktar ortalamaları (ör. okunan sayfa) ----

    @Test fun amountAveragesCountMissingDaysAsZeroAndSkipBeforeStart() {
        val created = monday.plusDays(2) // çarşamba başladı
        val a = mapOf(created.toEpochDay() to 30, created.plusDays(1).toEpochDay() to 10)
        val sunday = monday.plusDays(6)
        val st = com.breadnot.app.domain.Amounts.stats(a, monday, sunday, created.toEpochDay())
        assertEquals(40, st.total)
        assertEquals(5, st.days) // çarşamba..pazar
        assertEquals(8.0, st.dailyAvg, 0.001)
    }

    // ---- Görevler: Bugün ekranındaki yer ----

    private fun todo(start: Long = 0, due: Long? = null, done: Boolean = false, doneDay: Long? = null) =
        Todo(text = "t", createdAt = 0, startDay = start, dueDay = due, done = done, doneDay = doneDay)

    @Test fun todoBuckets() {
        val d = monday.toEpochDay()
        assertEquals(TodoBucket.TODAY, Todos.bucket(todo(due = d), monday))
        assertEquals(TodoBucket.TODAY, Todos.bucket(todo(due = d + 3), monday))
        assertEquals(TodoBucket.TODAY, Todos.bucket(todo(due = null), monday))
        assertEquals(TodoBucket.OVERDUE, Todos.bucket(todo(due = d - 1), monday))
        assertEquals(TodoBucket.UPCOMING, Todos.bucket(todo(start = d + 5, due = d + 5), monday))
        // İleri tarihli görev günü gelince Bugün'e düşer, ertesi gün gecikir.
        assertEquals(TodoBucket.TODAY, Todos.bucket(todo(start = d, due = d), monday))
        assertEquals(TodoBucket.OVERDUE, Todos.bucket(todo(start = d - 1, due = d - 1), monday))
        assertEquals(TodoBucket.DONE_TODAY, Todos.bucket(todo(due = d - 2, done = true, doneDay = d), monday))
        assertEquals(TodoBucket.HIDDEN, Todos.bucket(todo(due = d - 2, done = true, doneDay = d - 1), monday))
    }

    @Test fun todoDueText() {
        val d = monday.toEpochDay()
        assertEquals("Bugün son gün", Todos.dueText(todo(due = d), monday))
        assertEquals("Yarın son gün", Todos.dueText(todo(due = d + 1), monday))
        assertEquals("3 gün kaldı", Todos.dueText(todo(due = d + 3), monday))
        assertEquals("2 gün gecikti", Todos.dueText(todo(due = d - 2), monday))
        assertEquals(null, Todos.dueText(todo(due = null), monday))
    }
}
