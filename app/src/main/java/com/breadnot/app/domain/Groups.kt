package com.breadnot.app.domain

import com.breadnot.app.data.Habit
import com.breadnot.app.data.RoutineGroup

fun List<RoutineGroup>.of(habit: Habit): RoutineGroup? = firstOrNull { it.id == habit.groupId }

/** Gruplar sırasıyla; grupsuz ya da grubu silinmiş rutinler (null) en sonda. */
fun <T> List<T>.byGroup(groups: List<RoutineGroup>, habit: (T) -> Habit): List<Pair<RoutineGroup?, List<T>>> {
    val parts = groupBy { groups.of(habit(it)) }
    return (groups + null).mapNotNull { g -> parts[g]?.let { g to it } }
}
