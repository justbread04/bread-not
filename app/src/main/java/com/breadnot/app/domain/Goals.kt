package com.breadnot.app.domain

import com.breadnot.app.data.Goal
import com.breadnot.app.data.GoalEntry
import com.breadnot.app.data.Habit
import com.breadnot.app.data.LogKind
import java.time.LocalDate

/** Son 7 günde hedefte ne kadar ilerlendi. */
data class WeekProgress(val amount: Int, val routineDays: Int) {
    val any: Boolean get() = amount > 0 || routineDays > 0
}

/** Bir hedefin ekranlarda gösterilen hali: girilen toplam sayı ve bağlı rutinleri. */
data class GoalView(
    val goal: Goal,
    /** Girilen toplam sayı (ör. 120 sayfa). */
    val amount: Int,
    val routines: List<Pair<Habit, StreakInfo>>,
    /** En son ilerleme günü (sayı ya da bağlı rutin); hiç yoksa hedefin eklendiği gün. */
    val lastProgressDay: Long,
    val week: WeekProgress,
) {
    val archived: Boolean get() = goal.archivedDay != null
    /** Sayılı hedefte tamamlanma oranı (0–100, tam sayı); sayısız hedefte null. */
    val percent: Int? get() = goal.target.takeIf { it > 0 }?.let { (amount.toLong() * 100 / it).toInt().coerceIn(0, 100) }
}

object Goals {
    /** Bu kadar gün hiç ilerleme olmayan hedef "⏸ durdu" sayılır. */
    const val STALL_DAYS = 7

    /** Sayıya ulaşıldıysa hedef tamamlanmış olabilir (kullanıcıya sorulur). */
    fun isComplete(target: Int, amount: Int): Boolean = target > 0 && amount >= target

    fun build(
        goals: List<Goal>,
        entries: List<GoalEntry>,
        habits: List<Habit>,
        logs: Map<Long, Map<Long, LogKind>>,
        today: LocalDate,
    ): List<GoalView> {
        val day = today.toEpochDay()
        val weekFrom = day - 6
        val entriesBy = entries.groupBy { it.goalId }
        val habitsBy = habits.filter { it.goalId != null }.groupBy { it.goalId }
        return goals.map { g ->
            val en = entriesBy[g.id].orEmpty()
            val hs = habitsBy[g.id].orEmpty()
            val routineDays = hs.flatMap { h -> logs[h.id].orEmpty().filterValues { it == LogKind.DONE }.keys }
            val last = (en.filter { it.amount > 0 }.map { it.day } + routineDays + g.createdDay).max()
            GoalView(
                goal = g,
                amount = en.sumOf { it.amount }.coerceAtLeast(0),
                routines = hs.map { it to Streaks.compute(it, logs[it.id].orEmpty(), today) },
                lastProgressDay = last,
                week = WeekProgress(
                    amount = en.filter { it.day >= weekFrom }.sumOf { it.amount },
                    routineDays = routineDays.count { it >= weekFrom },
                ),
            )
        }
    }

    /** Durmuşsa kaç gündür ilerleme olmadığı, durmamışsa null. */
    fun stalledDays(v: GoalView, today: LocalDate): Int? =
        (today.toEpochDay() - v.lastProgressDay).toInt().takeIf { it >= STALL_DAYS && !v.archived }

    /** "42 gün kaldı", "Bugün son gün", "3 gün geçti". */
    fun dueText(dueDay: Long, today: LocalDate): String {
        val left = dueDay - today.toEpochDay()
        return when {
            left < 0 -> "${-left} gün geçti"
            left == 0L -> "Bugün son gün"
            left == 1L -> "Yarın son gün"
            else -> "$left gün kaldı"
        }
    }
}
