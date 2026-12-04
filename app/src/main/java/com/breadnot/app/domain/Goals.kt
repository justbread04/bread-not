package com.breadnot.app.domain

import com.breadnot.app.data.Goal
import com.breadnot.app.data.GoalEntry
import com.breadnot.app.data.GoalStep
import com.breadnot.app.data.Habit
import com.breadnot.app.data.LogKind
import java.time.LocalDate

/** Son 7 günde hedefte ne kadar ilerlendi. */
data class WeekProgress(val steps: Int, val amount: Int, val routineDays: Int) {
    val any: Boolean get() = steps > 0 || amount > 0 || routineDays > 0
}

/** Bir hedefin ekranlarda gösterilen hali: adımları, girilen toplam sayı ve bağlı rutinleri. */
data class GoalView(
    val goal: Goal,
    val steps: List<GoalStep>,
    /** Girilen toplam sayı (ör. 120 sayfa). */
    val amount: Int,
    val routines: List<Pair<Habit, StreakInfo>>,
    /** En son ilerleme günü (adım, sayı ya da bağlı rutin); hiç yoksa hedefin eklendiği gün. */
    val lastProgressDay: Long,
    val week: WeekProgress,
) {
    val archived: Boolean get() = goal.archivedDay != null
    val stepsDone: Int get() = steps.count { it.done }
    val complete: Boolean get() = Goals.isComplete(steps, goal.target, amount)
}

object Goals {
    /** Bu kadar gün hiç ilerleme olmayan hedef "⏸ durdu" sayılır. */
    const val STALL_DAYS = 7

    /** Tüm adımlar bittiyse ya da sayıya ulaşıldıysa hedef tamamlanmış olabilir (kullanıcıya sorulur). */
    fun isComplete(steps: List<GoalStep>, target: Int, amount: Int): Boolean =
        (steps.isNotEmpty() && steps.all { it.done }) || (target > 0 && amount >= target)

    fun build(
        goals: List<Goal>,
        steps: List<GoalStep>,
        entries: List<GoalEntry>,
        habits: List<Habit>,
        logs: Map<Long, Map<Long, LogKind>>,
        today: LocalDate,
    ): List<GoalView> {
        val day = today.toEpochDay()
        val weekFrom = day - 6
        val stepsBy = steps.groupBy { it.goalId }
        val entriesBy = entries.groupBy { it.goalId }
        val habitsBy = habits.filter { it.goalId != null }.groupBy { it.goalId }
        return goals.map { g ->
            val st = stepsBy[g.id].orEmpty().sortedWith(compareBy({ it.position }, { it.id }))
            val en = entriesBy[g.id].orEmpty()
            val hs = habitsBy[g.id].orEmpty()
            val routineDays = hs.flatMap { h -> logs[h.id].orEmpty().filterValues { it == LogKind.DONE }.keys }
            val last = (st.mapNotNull { it.doneDay } + en.filter { it.amount > 0 }.map { it.day } + routineDays + g.createdDay).max()
            GoalView(
                goal = g,
                steps = st,
                amount = en.sumOf { it.amount }.coerceAtLeast(0),
                routines = hs.map { it to Streaks.compute(it, logs[it.id].orEmpty(), today) },
                lastProgressDay = last,
                week = WeekProgress(
                    steps = st.count { (it.doneDay ?: Long.MIN_VALUE) >= weekFrom },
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

    /** Bugün ekranına düşen adımlar: "Bugün yap" denmiş, bitmemiş ya da bugün bitmiş (arşivdeki hedefler hariç). */
    fun pickedForToday(views: List<GoalView>, today: LocalDate): List<Pair<GoalStep, Goal>> {
        val day = today.toEpochDay()
        return views.filter { !it.archived }.flatMap { v ->
            v.steps.filter { s ->
                val picked = s.todayDay != null && s.todayDay <= day
                picked && (!s.done || s.doneDay == day)
            }.map { it to v.goal }
        }
    }
}
