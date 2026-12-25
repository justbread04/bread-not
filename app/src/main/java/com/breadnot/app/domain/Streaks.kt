package com.breadnot.app.domain

import com.breadnot.app.data.Frequency
import com.breadnot.app.data.Habit
import com.breadnot.app.data.LogKind
import java.time.DayOfWeek
import java.time.LocalDate

data class StreakInfo(
    /** Seri: arka arkaya tutturulan haftalarda (ve bu hafta) rutinin yapıldığı gün sayısı. */
    val current: Int,
    val scheduledToday: Boolean,
    val doneToday: Boolean,
    /** Bu hafta kaç gün yapıldı. */
    val doneThisWeek: Int,
    /** Serinin sürmesi için bu hafta gereken gün. */
    val needed: Int,
    /** Bugün yapılmazsa bu hafta artık tutmaz ve seri biter. */
    val lastChance: Boolean,
    /** Rozet puanı: tutturulan haftalarda yapılan her gün 1. Seri bozulsa da silinmez. */
    val points: Int,
) {
    val weekOk: Boolean get() = doneThisWeek >= needed
    /** Gereken günlerden sonra yapılan günler. */
    val extra: Int get() = (doneThisWeek - needed).coerceAtLeast(0)
}

/**
 * Seri hesaplaması. Saf Kotlin; veritabanından bağımsız olduğu için birim testleri yazılabilir.
 *
 * Kurallar:
 *  - Pazartesi–Pazar arasında en az [WEEK_GOAL] gün yapılan hafta seriyi sürdürür; hangi günler olduğu önemsizdir.
 *  - Seri, yapılan günleri sayar: 4'ten sonraki ekstra günler de eklenir.
 *  - Haftada 4 günden az planlı rutinlerde (ör. 2 günde bir) planlı günlerin hepsini yapmak yeter.
 *  - Hafta gereken günün altında biterse seri sıfırlanır. İçinde bulunulan hafta bitmeden seri bozulmaz.
 *  - Rutinin eklendiği haftada sadece kalan günler hesaba katılır.
 */
object Streaks {
    const val WEEK_GOAL = 4

    fun isScheduled(habit: Habit, day: LocalDate): Boolean = when (habit.frequency) {
        Frequency.DAILY, Frequency.WEEKLY -> true
        Frequency.DAYS -> habit.daysMask and (1 shl (day.dayOfWeek.value - 1)) != 0
        Frequency.INTERVAL -> Math.floorMod(day.toEpochDay() - habit.createdDay, habit.intervalDays.coerceAtLeast(1).toLong()) == 0L
    }

    fun weekStart(day: LocalDate): LocalDate = day.with(DayOfWeek.MONDAY)

    /** [monday] haftasında yapılan gün sayısı. */
    fun doneInWeek(logs: Map<Long, LogKind>, monday: LocalDate): Int =
        (0L..6L).count { monday.plusDays(it).toEpochDay() in logs }

    /** Rutinin başladığı gün: eklendiği gün ya da varsa daha eski ilk kaydı. */
    fun startDay(habit: Habit, logs: Map<Long, LogKind>): LocalDate =
        LocalDate.ofEpochDay(minOf(habit.createdDay, logs.keys.minOrNull() ?: habit.createdDay))

    /** [monday] haftasının tutması için gereken gün; [start] o haftadaysa öncesi sayılmaz. O hafta hiç planlı gün yoksa 0. */
    fun needed(habit: Habit, monday: LocalDate, start: LocalDate = monday): Int {
        val from = if (weekStart(start) == monday) start else monday
        val planned = plannedUntilSunday(habit, from)
        return minOf(WEEK_GOAL, planned, if (habit.frequency == Frequency.WEEKLY) habit.timesPerWeek else 7)
    }

    /** [from] günü dahil, pazara kadar kaç planlı gün var. */
    private fun plannedUntilSunday(habit: Habit, from: LocalDate): Int =
        (0L..7L - from.dayOfWeek.value).count { isScheduled(habit, from.plusDays(it)) }

    fun compute(habit: Habit, logs: Map<Long, LogKind>, today: LocalDate): StreakInfo {
        val start = startDay(habit, logs)
        val thisWeek = weekStart(today)
        var streak = 0
        var points = 0
        var week = weekStart(start)
        while (!week.isAfter(thisWeek)) {
            val done = doneInWeek(logs, week)
            val ok = done >= needed(habit, week, start)
            if (ok) points += done
            streak = if (ok || week == thisWeek) streak + done else 0
            week = week.plusWeeks(1)
        }

        val done = doneInWeek(logs, thisWeek)
        val doneToday = today.toEpochDay() in logs
        val scheduledToday = isScheduled(habit, today)
        val needed = needed(habit, thisWeek, start)
        return StreakInfo(
            current = streak,
            scheduledToday = scheduledToday,
            doneToday = doneToday,
            doneThisWeek = done,
            needed = needed,
            lastChance = streak > 0 && scheduledToday && !doneToday && needed - done == plannedUntilSunday(habit, today),
            points = points,
        )
    }
}
