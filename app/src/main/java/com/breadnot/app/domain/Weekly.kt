package com.breadnot.app.domain

import com.breadnot.app.data.Frequency
import com.breadnot.app.data.Habit
import java.time.LocalDate
import java.time.format.TextStyle

enum class DayMark {
    DONE,
    MISSED,
    OFF,
    PENDING,
}

data class RoutineWeek(
    val habit: Habit,
    val marks: List<DayMark>,
    val done: Int,
    val planned: Int,
    val amount: Int,
    val dailyAvg: Double,
    val avgDiff: Double?,
) {
    val weekly: Boolean get() = habit.frequency == Frequency.WEEKLY
    val missed: Int get() = marks.count { it == DayMark.MISSED }
    val minutes: Int get() = done * habit.minutes
}

data class WeekReport(
    val routines: List<RoutineWeek>,
    val minutes: Int,
    val prevMinutes: Int,
)

object Weekly {
    fun weekEnd(weekStart: LocalDate): LocalDate = weekStart.plusDays(6)

    fun cutoff(weekStart: LocalDate, today: LocalDate): LocalDate = minOf(today, weekEnd(weekStart))

    fun marks(habit: Habit, logs: Set<Long>, weekStart: LocalDate, today: LocalDate): List<DayMark> =
        (0..6).map { i ->
            val day = weekStart.plusDays(i.toLong())
            val key = day.toEpochDay()
            when {
                key in logs -> DayMark.DONE
                !day.isBefore(today) ->
                    if (key >= habit.createdDay && Streaks.isScheduled(habit, day)) DayMark.PENDING else DayMark.OFF
                key < habit.createdDay -> DayMark.OFF
                // Haftada X kez rutinlerde tek tek günler "kaçırıldı" sayılmaz.
                habit.frequency == Frequency.WEEKLY -> DayMark.OFF
                Streaks.isScheduled(habit, day) -> DayMark.MISSED
                else -> DayMark.OFF
            }
        }

    fun routineWeek(
        habit: Habit,
        logs: Set<Long>,
        amounts: Map<Long, Int>,
        weekStart: LocalDate,
        today: LocalDate,
    ): RoutineWeek {
        val marks = marks(habit, logs, weekStart, today)
        val done = marks.count { it == DayMark.DONE }
        val end = cutoff(weekStart, today)
        val planned = if (habit.frequency == Frequency.WEEKLY)
            minOf(habit.timesPerWeek, (0L..6L).count { Streaks.isScheduled(habit, weekStart.plusDays(it)) })
        else
            (0..6).count { i ->
                val day = weekStart.plusDays(i.toLong())
                !day.isAfter(end) && day.toEpochDay() >= habit.createdDay && Streaks.isScheduled(habit, day)
            }.coerceAtLeast(done)
        val week = Amounts.stats(amounts, weekStart, end, habit.createdDay)
        val prevStart = weekStart.minusWeeks(1)
        val prev = Amounts.stats(amounts, prevStart, weekEnd(prevStart), habit.createdDay)
        return RoutineWeek(
            habit = habit,
            marks = marks,
            done = done,
            planned = planned,
            amount = week.total,
            dailyAvg = week.dailyAvg,
            avgDiff = if (prev.days > 0) week.dailyAvg - prev.dailyAvg else null,
        )
    }

    fun report(
        habits: List<Habit>,
        logs: Map<Long, Set<Long>>,
        amounts: Map<Long, Map<Long, Int>>,
        weekStart: LocalDate,
        today: LocalDate,
    ): WeekReport {
        val end = cutoff(weekStart, today)
        val existing = habits.filter { it.createdDay <= end.toEpochDay() }
        val routines = existing.map { routineWeek(it, logs[it.id].orEmpty(), amounts[it.id].orEmpty(), weekStart, today) }
        val prevStart = weekStart.minusWeeks(1)
        val prevMinutes = existing.sumOf { it.minutes * Streaks.doneInWeek(logs[it.id].orEmpty(), prevStart) }
        return WeekReport(routines, routines.sumOf { it.minutes }, prevMinutes)
    }

    fun duration(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> "$m dk"
            m == 0 -> "$h sa"
            else -> "$h sa $m dk"
        }
    }

    fun rangeText(weekStart: LocalDate): String {
        val end = weekEnd(weekStart)
        fun month(d: LocalDate) = d.month.getDisplayName(TextStyle.FULL, TR)
        return if (weekStart.month == end.month) "${weekStart.dayOfMonth} – ${end.dayOfMonth} ${month(end)}"
        else "${weekStart.dayOfMonth} ${month(weekStart)} – ${end.dayOfMonth} ${month(end)}"
    }

    fun weekTitle(offset: Int): String = when (offset) {
        0 -> "Bu hafta"
        -1 -> "Geçen hafta"
        else -> "${-offset} hafta önce"
    }
}
