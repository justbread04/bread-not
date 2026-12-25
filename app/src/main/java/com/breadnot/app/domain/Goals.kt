package com.breadnot.app.domain

import com.breadnot.app.data.Goal
import com.breadnot.app.data.GoalEntry
import com.breadnot.app.data.Habit
import java.time.LocalDate

data class WeekProgress(val amount: Int, val routineDays: Int) {
    val any: Boolean get() = amount > 0 || routineDays > 0
}

data class GoalView(
    val goal: Goal,
    val amount: Int,
    val routines: List<Pair<Habit, StreakInfo>>,
    val lastProgressDay: Long,
    val week: WeekProgress,
) {
    val archived: Boolean get() = goal.archivedDay != null
    val percent: Int? get() = goal.target.takeIf { it > 0 }?.let { (amount.toLong() * 100 / it).toInt().coerceIn(0, 100) }
}

object Goals {
    const val STALL_DAYS = 7

    fun isComplete(target: Int, amount: Int): Boolean = target > 0 && amount >= target

    fun build(
        goals: List<Goal>,
        entries: List<GoalEntry>,
        habits: List<Habit>,
        logs: Map<Long, Set<Long>>,
        today: LocalDate,
    ): List<GoalView> {
        val day = today.toEpochDay()
        val weekFrom = day - 6
        val entriesBy = entries.groupBy { it.goalId }
        val habitsBy = habits.filter { it.goalId != null }.groupBy { it.goalId }
        return goals.map { g ->
            val en = entriesBy[g.id].orEmpty()
            val hs = habitsBy[g.id].orEmpty()
            val routineDays = hs.flatMap { h -> logs[h.id].orEmpty() }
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

    fun stalledDays(v: GoalView, today: LocalDate): Int? =
        (today.toEpochDay() - v.lastProgressDay).toInt().takeIf { it >= STALL_DAYS && !v.archived }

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
