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
            createdDay = created.toEpochDay())

    private fun done(vararg days: LocalDate) = days.associate { it.toEpochDay() to LogKind.DONE }

    /** [week] hafta önceki (0 = bu hafta) pazartesiden başlayarak yapılan günler; 0 = Pazartesi. */
    private fun week(week: Int, vararg days: Int) = done(*days.map { monday.minusWeeks(week.toLong()).plusDays(it.toLong()) }.toTypedArray())
    private val sunday = monday.plusDays(6)

    @Test fun fourDaysAWeekKeepsStreakAndCountsDays() {
        // Hangi günler olduğu önemsiz; 6 gün yapılan haftanın ekstraları da seriye eklenir.
        val logs = week(2, 0, 2, 4, 6) + week(1, 0, 1, 2, 3, 4, 5)
        assertEquals(10, Streaks.compute(habit(), logs, monday).current)
        // Bu hafta yapılan günler hemen eklenir.
        assertEquals(11, Streaks.compute(habit(), logs + week(0, 0), monday).current)
    }

    @Test fun weekBelowFourResetsOnlyWhenOver() {
        val logs = week(1, 0, 1, 2, 3) + week(0, 0, 1, 2)
        assertEquals(7, Streaks.compute(habit(), logs, sunday).current)
        assertEquals(0, Streaks.compute(habit(), logs, sunday.plusDays(1)).current)
    }

    @Test fun rareRoutinesNeedOnlyPlannedDays() {
        val twice = habit(Frequency.WEEKLY, times = 2)
        assertEquals(2, Streaks.compute(twice, week(1, 0, 2), monday).current)
        assertEquals(0, Streaks.compute(twice, week(1, 0), monday).current)
        // Sadece Pazartesi ve Çarşamba planlı.
        val monWed = habit(Frequency.DAYS, mask = 0b101)
        assertEquals(4, Streaks.compute(monWed, week(2, 0, 2) + week(1, 0, 2), monday).current)
        // Haftada 6 kez planlı rutinde de 4 gün yeter.
        assertEquals(4, Streaks.needed(habit(Frequency.WEEKLY, times = 6), monday))
    }

    @Test fun everyTwoDaysKeepsStreakThroughThreeDayWeeks() {
        val start = monday.minusWeeks(4)
        val h = everyN(2, start)
        assertEquals(listOf(4, 3), listOf(Streaks.needed(h, start), Streaks.needed(h, start.plusWeeks(1))))
        // 4 hafta hiç aksatılmadı: 4 + 3 + 4 + 3 gün.
        val logs = done(*(0L until 28L step 2).map { start.plusDays(it) }.toTypedArray())
        assertEquals(14, Streaks.compute(h, logs, monday).current)
        // 3 planlı günden birini kaçırmak seriyi bozar.
        assertEquals(0, Streaks.compute(h, logs - monday.minusWeeks(1).plusDays(1).toEpochDay(), monday).current)
    }

    @Test fun weekWithoutPlannedDayDoesNotBreak() {
        // 10 günde bir: planlı günü olmayan hafta seriyi ne artırır ne bozar.
        val start = monday.minusWeeks(3)
        val h = everyN(10, start.plusDays(6))
        val logs = done(start.plusDays(6), start.plusDays(16))
        assertEquals(0, Streaks.needed(h, start.plusWeeks(1)))
        assertEquals(2, Streaks.compute(h, logs, monday).current)
    }

    @Test fun rareRoutineLastChanceOnLastPlannedDay() {
        val monWed = habit(Frequency.DAYS, mask = 0b101)
        val before = week(1, 0, 2)
        assertEquals(true, Streaks.compute(monWed, before + week(0, 0), monday.plusDays(2)).lastChance)
        // Salı planlı değil: uyarı gelmez.
        assertEquals(false, Streaks.compute(monWed, before + week(0, 0), monday.plusDays(1)).lastChance)
    }

    @Test fun extrasAndWeekProgress() {
        val info = Streaks.compute(habit(), week(0, 0, 1, 2, 3, 4, 5), sunday)
        assertEquals(6, info.doneThisWeek)
        assertEquals(true, info.weekOk)
        assertEquals(2, info.extra)
        assertEquals(0, Streaks.compute(habit(), week(0, 0, 1), sunday).extra)
    }

    @Test fun pointsRewardExtrasAndSurviveBrokenStreak() {
        // 4 gün = 4 puan, 7 gün = 7 puan, 3 günlük hafta = 0 puan ve seri bozulur.
        val logs = week(3, 0, 1, 2, 3) + week(2, 0, 1, 2, 3, 4, 5, 6) + week(1, 0, 1, 2)
        val info = Streaks.compute(habit(), logs, monday)
        assertEquals(11, info.points)
        assertEquals(0, info.current)
        // Bu haftanın puanı 4. günde gelir.
        assertEquals(11, Streaks.compute(habit(), logs + week(0, 0, 1, 2), sunday).points)
        assertEquals(15, Streaks.compute(habit(), logs + week(0, 0, 1, 2, 3), sunday).points)
    }

    @Test fun firstWeekNeedsOnlyRemainingDays() {
        // Cumartesi eklenen rutin: ilk hafta 2 gün yeter.
        val h = habit(created = monday.minusDays(2))
        assertEquals(2, Streaks.compute(h, week(1, 5, 6), monday).current)
        assertEquals(0, Streaks.compute(h, week(1, 5), monday).current)
        // Perşembe eklenen rutinde 4 gün kalmıştır: hepsi gerekir.
        assertEquals(4, Streaks.compute(habit(created = monday.plusDays(3)), emptyMap(), sunday).needed)
    }

    @Test fun lastChanceOnlyWhenTodayDecides() {
        val before = week(1, 0, 1, 2, 3)
        fun risk(day: Int, vararg d: Int) = Streaks.compute(habit(), before + week(0, *d), monday.plusDays(day.toLong())).lastChance
        assertEquals(false, risk(2))        // Çarşamba 0/4: 5 gün var
        assertEquals(true, risk(3))         // Perşembe 0/4: 4 gün var, hepsi gerekli
        assertEquals(false, risk(3, 0))     // Perşembe 1/4: bir gün boşluk var
        assertEquals(true, risk(6, 0, 1, 2)) // Pazar 3/4
        assertEquals(false, risk(6, 0, 1, 2, 3)) // hafta tamam
        assertEquals(false, risk(6, 0))     // artık yetişmez
    }

    @Test fun decimalFormat() {
        assertEquals("12", Fmt.decimal(12.0))
        assertEquals("12,5", Fmt.decimal(12.5))
    }

    // ---- Rutin: N günde bir ----

    private fun everyN(n: Int, created: LocalDate) = Habit(
        id = 2, name = "Omega-3", frequency = Frequency.INTERVAL, intervalDays = n,
        createdDay = created.toEpochDay(),
    )

    @Test fun everyThreeDaysSchedule() {
        val h = everyN(3, monday)
        assertEquals(true, Streaks.isScheduled(h, monday))
        assertEquals(false, Streaks.isScheduled(h, monday.plusDays(1)))
        assertEquals(true, Streaks.isScheduled(h, monday.plusDays(6)))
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
