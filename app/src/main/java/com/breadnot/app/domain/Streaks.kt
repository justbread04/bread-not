package com.breadnot.app.domain

import com.breadnot.app.data.Frequency
import com.breadnot.app.data.Habit
import com.breadnot.app.data.LogKind
import java.time.DayOfWeek
import java.time.LocalDate

const val FREEZES_PER_MONTH = 2

data class StreakInfo(
    /** Günlük/belirli günler için gün, haftalık görevler için hafta sayısı. */
    val current: Int,
    val best: Int,
    val weekly: Boolean,
    val scheduledToday: Boolean,
    val doneToday: Boolean,
    /** Haftalık görevlerde bu hafta kaç kez yapıldı. */
    val doneThisWeek: Int,
) {
    val unit: String get() = if (weekly) "hafta" else "gün"
}

/**
 * Seri hesaplaması. Saf Kotlin; veritabanından bağımsız olduğu için birim testleri yazılabilir.
 *
 * Kurallar:
 *  - Planlı bir gün yapıldıysa seri 1 artar.
 *  - Dondurulmuş (❄️) gün seriyi korur ama artırmaz.
 *  - Bugün henüz yapılmadıysa seri bozulmaz (gün bitmedi).
 *  - Planlı olmayan günler seriyi etkilemez.
 *  - Haftalık hedefte birim haftadır: hedef tutulan her hafta +1.
 */
object Streaks {

    fun isScheduled(habit: Habit, day: LocalDate): Boolean = when (habit.frequency) {
        Frequency.DAILY, Frequency.WEEKLY -> true
        Frequency.DAYS -> habit.daysMask and (1 shl (day.dayOfWeek.value - 1)) != 0
        Frequency.INTERVAL -> Math.floorMod(day.toEpochDay() - habit.createdDay, habit.intervalDays.coerceAtLeast(1).toLong()) == 0L
    }

    fun weekStart(day: LocalDate): LocalDate = day.with(DayOfWeek.MONDAY)

    fun compute(habit: Habit, logs: Map<Long, LogKind>, today: LocalDate): StreakInfo {
        val todayKey = today.toEpochDay()
        val doneToday = logs[todayKey] == LogKind.DONE
        val ws = weekStart(today)
        val doneThisWeek = (0..6).count { logs[ws.plusDays(it.toLong()).toEpochDay()] == LogKind.DONE }
        val start = startDay(habit, logs)
        return if (habit.frequency == Frequency.WEEKLY) {
            StreakInfo(
                current = currentWeekly(habit, logs, today, start),
                best = bestWeekly(habit, logs, today, start),
                weekly = true,
                scheduledToday = true,
                doneToday = doneToday,
                doneThisWeek = doneThisWeek,
            )
        } else {
            StreakInfo(
                current = currentDaily(habit, logs, today, start),
                best = bestDaily(habit, logs, today, start),
                weekly = false,
                scheduledToday = isScheduled(habit, today),
                doneToday = doneToday,
                doneThisWeek = doneThisWeek,
            )
        }
    }

    private fun startDay(habit: Habit, logs: Map<Long, LogKind>): Long =
        minOf(habit.createdDay, logs.keys.minOrNull() ?: habit.createdDay)

    // ---- Günlük / belirli günler ----

    private fun currentDaily(habit: Habit, logs: Map<Long, LogKind>, today: LocalDate, start: Long): Int {
        var streak = 0
        var day = today
        while (day.toEpochDay() >= start) {
            val key = day.toEpochDay()
            if (isScheduled(habit, day)) {
                when (logs[key]) {
                    LogKind.DONE -> streak++
                    LogKind.FROZEN -> Unit
                    null -> if (day != today) return streak
                }
            } else if (logs[key] == LogKind.DONE) {
                // Planlı olmayan bir günde yapıldıysa bonus olarak say.
                streak++
            }
            day = day.minusDays(1)
        }
        return streak
    }

    private fun bestDaily(habit: Habit, logs: Map<Long, LogKind>, today: LocalDate, start: Long): Int {
        var best = 0
        var run = 0
        var day = LocalDate.ofEpochDay(start)
        while (!day.isAfter(today)) {
            val kind = logs[day.toEpochDay()]
            when {
                kind == LogKind.DONE -> { run++; best = maxOf(best, run) }
                kind == LogKind.FROZEN -> Unit
                !isScheduled(habit, day) -> Unit
                day == today -> Unit
                else -> run = 0
            }
            day = day.plusDays(1)
        }
        return best
    }

    // ---- Haftalık hedef ----

    private fun weekOk(habit: Habit, logs: Map<Long, LogKind>, weekStart: LocalDate): Boolean {
        var done = 0
        for (i in 0..6) {
            when (logs[weekStart.plusDays(i.toLong()).toEpochDay()]) {
                LogKind.DONE -> done++
                LogKind.FROZEN -> return true
                null -> Unit
            }
        }
        return done >= habit.timesPerWeek
    }

    private fun weekFrozen(logs: Map<Long, LogKind>, weekStart: LocalDate): Boolean =
        (0..6).any { logs[weekStart.plusDays(it.toLong()).toEpochDay()] == LogKind.FROZEN }

    private fun currentWeekly(habit: Habit, logs: Map<Long, LogKind>, today: LocalDate, start: Long): Int {
        val firstWeek = weekStart(LocalDate.ofEpochDay(start))
        var week = weekStart(today)
        var streak = 0
        while (!week.isBefore(firstWeek)) {
            val ok = weekOk(habit, logs, week)
            val isCurrent = week == weekStart(today)
            when {
                ok && !weekFrozen(logs, week) -> streak++
                ok -> Unit // dondurulmuş hafta
                isCurrent -> Unit // hafta henüz bitmedi
                else -> return streak
            }
            week = week.minusWeeks(1)
        }
        return streak
    }

    private fun bestWeekly(habit: Habit, logs: Map<Long, LogKind>, today: LocalDate, start: Long): Int {
        var best = 0
        var run = 0
        var week = weekStart(LocalDate.ofEpochDay(start))
        val thisWeek = weekStart(today)
        while (!week.isAfter(thisWeek)) {
            val ok = weekOk(habit, logs, week)
            when {
                ok && !weekFrozen(logs, week) -> { run++; best = maxOf(best, run) }
                ok -> Unit
                week == thisWeek -> Unit
                else -> run = 0
            }
            week = week.plusWeeks(1)
        }
        return best
    }

    /**
     * Kaçırılan günleri inceler ve hak varsa otomatik dondurma uygular.
     * [from]..[to] (dahil) aralığındaki, henüz kontrol edilmemiş günler için çağrılır.
     * Dönen liste: eklenmesi gereken FROZEN günleri.
     */
    fun freezesToApply(habit: Habit, logs: Map<Long, LogKind>, from: LocalDate, to: LocalDate): List<Long> {
        val working = logs.toMutableMap()
        val result = mutableListOf<Long>()
        var day = from
        while (!day.isAfter(to)) {
            val key = day.toEpochDay()
            val missed = when (habit.frequency) {
                Frequency.WEEKLY ->
                    day.dayOfWeek == DayOfWeek.SUNDAY && !weekOk(habit, working, weekStart(day))
                else -> isScheduled(habit, day) && working[key] == null
            }
            if (missed && key >= habit.createdDay) {
                // "day" günü bekleyen gün gibi davranır, böylece önceki seri ölçülür.
                val streakBefore = compute(habit, working, day).current
                val usedThisMonth = working.count { (d, k) ->
                    k == LogKind.FROZEN && LocalDate.ofEpochDay(d).let { it.year == day.year && it.month == day.month }
                }
                if (streakBefore > 0 && usedThisMonth < FREEZES_PER_MONTH) {
                    working[key] = LogKind.FROZEN
                    result += key
                }
            }
            day = day.plusDays(1)
        }
        return result
    }
}
