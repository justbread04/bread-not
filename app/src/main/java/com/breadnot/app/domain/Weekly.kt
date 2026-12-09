package com.breadnot.app.domain

import com.breadnot.app.data.Frequency
import com.breadnot.app.data.Habit
import com.breadnot.app.data.LogKind
import java.time.LocalDate
import java.time.format.TextStyle

/** Karnedeki bir günün durumu. */
enum class DayMark {
    DONE,
    MISSED,
    /** O gün planlı değil (ya da rutin henüz yoktu). */
    OFF,
    /** Gün henüz gelmedi ya da bugün ve daha yapılmadı. */
    PENDING,
}

/** Bir rutinin seçilen haftadaki karnesi. */
data class RoutineWeek(
    val habit: Habit,
    /** Pazartesi → Pazar. */
    val marks: List<DayMark>,
    val done: Int,
    /** Planlı gün sayısı (bugüne kadar); haftada X kez rutinlerde X. */
    val planned: Int,
    /** Haftada girilen toplam miktar (miktarlı rutinlerde). */
    val amount: Int,
    /** Günlük ortalama ve bir önceki haftayla farkı (miktarlı rutinlerde). */
    val dailyAvg: Double,
    val avgDiff: Double?,
) {
    val weekly: Boolean get() = habit.frequency == Frequency.WEEKLY
    val missed: Int get() = marks.count { it == DayMark.MISSED }
    /** Bu hafta rutine ayrılan süre (dk). */
    val minutes: Int get() = done * habit.minutes
}

/** Haftalık özetin rutinlerle ilgili kısmı. */
data class WeekReport(
    val routines: List<RoutineWeek>,
    val minutes: Int,
    val prevMinutes: Int,
    /** En verimli gün ve o gün yapılan rutin sayısı. */
    val bestDay: Pair<LocalDate, Int>?,
)

object Weekly {
    /** [weekStart] haftasının sonu (Pazar). */
    fun weekEnd(weekStart: LocalDate): LocalDate = weekStart.plusDays(6)

    /** Haftanın hangi güne kadar "geçmiş" sayıldığı: bu haftada bugün, geçmiş haftalarda Pazar. */
    fun cutoff(weekStart: LocalDate, today: LocalDate): LocalDate = minOf(today, weekEnd(weekStart))

    fun marks(habit: Habit, logs: Map<Long, LogKind>, weekStart: LocalDate, today: LocalDate): List<DayMark> =
        (0..6).map { i ->
            val day = weekStart.plusDays(i.toLong())
            val key = day.toEpochDay()
            when {
                logs[key] == LogKind.DONE -> DayMark.DONE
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
        logs: Map<Long, LogKind>,
        amounts: Map<Long, Int>,
        weekStart: LocalDate,
        today: LocalDate,
    ): RoutineWeek {
        val marks = marks(habit, logs, weekStart, today)
        val done = marks.count { it == DayMark.DONE }
        val end = cutoff(weekStart, today)
        val planned = if (habit.frequency == Frequency.WEEKLY) habit.timesPerWeek else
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

    /** Hafta içinde var olan rutinlerin karnesi, toplam süre ve en verimli gün. */
    fun report(
        habits: List<Habit>,
        logs: Map<Long, Map<Long, LogKind>>,
        amounts: Map<Long, Map<Long, Int>>,
        weekStart: LocalDate,
        today: LocalDate,
    ): WeekReport {
        val end = cutoff(weekStart, today)
        val existing = habits.filter { it.createdDay <= end.toEpochDay() }
        val routines = existing.map { routineWeek(it, logs[it.id].orEmpty(), amounts[it.id].orEmpty(), weekStart, today) }
        val prevStart = weekStart.minusWeeks(1)
        val prevMinutes = existing.sumOf { h ->
            h.minutes * (0..6).count { logs[h.id]?.get(prevStart.plusDays(it.toLong()).toEpochDay()) == LogKind.DONE }
        }
        val bestDay = (0..6).map { i -> weekStart.plusDays(i.toLong()) }
            .filter { !it.isAfter(end) }
            .map { day -> day to existing.count { logs[it.id]?.get(day.toEpochDay()) == LogKind.DONE } }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
        return WeekReport(routines, routines.sumOf { it.minutes }, prevMinutes, bestDay)
    }

    /** "1 sa 50 dk", "45 dk", "2 sa". */
    fun duration(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> "$m dk"
            m == 0 -> "$h sa"
            else -> "$h sa $m dk"
        }
    }

    /** "7 – 13 Aralık" ya da ay değişiyorsa "30 Kasım – 6 Aralık". */
    fun rangeText(weekStart: LocalDate): String {
        val end = weekEnd(weekStart)
        fun month(d: LocalDate) = d.month.getDisplayName(TextStyle.FULL, TR)
        return if (weekStart.month == end.month) "${weekStart.dayOfMonth} – ${end.dayOfMonth} ${month(end)}"
        else "${weekStart.dayOfMonth} ${month(weekStart)} – ${end.dayOfMonth} ${month(end)}"
    }

    /** 0 → "Bu hafta", -1 → "Geçen hafta", -3 → "3 hafta önce". */
    fun weekTitle(offset: Int): String = when (offset) {
        0 -> "Bu hafta"
        -1 -> "Geçen hafta"
        else -> "${-offset} hafta önce"
    }

    fun dayName(day: LocalDate): String = day.dayOfWeek.getDisplayName(TextStyle.FULL, TR)
}
