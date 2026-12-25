package com.breadnot.app.data

import com.breadnot.app.domain.GoalView
import com.breadnot.app.domain.Goals
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** [all] içinde [part]'ın kapladığı yerleri [part]'ın yeni sırasıyla doldurur. */
fun reordered(all: List<Long>, part: List<Long>): List<Long> {
    val next = part.iterator()
    return all.map { if (it in part) next.next() else it }
}

data class GoalParts(val goals: List<Goal>, val entries: List<GoalEntry>)

class Repository(db: AppDatabase, val prefs: Prefs) {
    private val todos = db.todoDao()
    private val habits = db.habitDao()
    private val goals = db.goalDao()

    fun observeTodos(): Flow<List<Todo>> = todos.observeAll()

    suspend fun saveTodo(todo: Todo) {
        if (todo.id == 0L) todos.insert(todo.copy(text = todo.text.trim(), createdAt = System.currentTimeMillis()))
        else todos.update(todo.copy(text = todo.text.trim()).let(::withCompletion))
    }

    suspend fun toggleTodo(todo: Todo) {
        val done = !todo.done
        todos.update(todo.copy(done = done, doneDay = if (done) LocalDate.now().toEpochDay() else null))
    }

    suspend fun addProgress(todo: Todo, amount: Int) {
        val day = LocalDate.now().toEpochDay()
        val before = if (todo.amountDay == day) todo.dayAmount else 0
        todos.update(
            withCompletion(
                todo.copy(
                    progress = (todo.progress + amount).coerceAtLeast(0),
                    dayAmount = (before + amount).coerceAtLeast(0),
                    amountDay = day,
                )
            )
        )
    }

    private fun withCompletion(t: Todo): Todo {
        if (!t.isProgress) return t
        val reached = t.progress >= t.target
        return when {
            reached && !t.done -> t.copy(done = true, doneDay = LocalDate.now().toEpochDay())
            !reached && t.done -> t.copy(done = false, doneDay = null)
            else -> t
        }
    }

    suspend fun deleteTodo(todo: Todo) = todos.delete(todo)

    suspend fun openTodos(): List<Todo> = todos.open()

    fun observeHabits(): Flow<List<Habit>> = habits.observeHabits()

    fun observeLogs(): Flow<Map<Long, Set<Long>>> = habits.observeLogs().map { list ->
        list.groupBy { it.habitId }.mapValues { (_, l) -> l.map { it.day }.toSet() }
    }

    suspend fun saveHabit(habit: Habit) {
        if (habit.id == 0L) {
            habits.upsert(habit.copy(createdDay = LocalDate.now().toEpochDay(), sortOrder = habits.lastOrder() + 1))
        } else {
            habits.upsert(habit)
        }
    }

    fun observeGroups(): Flow<List<RoutineGroup>> = habits.observeGroups()

    suspend fun saveGroup(group: RoutineGroup): Long {
        val g = group.copy(name = group.name.trim())
        return habits.upsertGroup(g).takeIf { it > 0 } ?: g.id
    }

    suspend fun deleteGroup(group: RoutineGroup) {
        habits.ungroup(group.id)
        habits.deleteGroup(group.id)
    }

    suspend fun deleteHabit(habit: Habit) {
        habits.deleteLogs(habit.id)
        habits.delete(habit)
    }

    fun observeAmounts(): Flow<Map<Long, Map<Long, Int>>> = habits.observeLogs().map { list ->
        list.filter { it.amount > 0 }.groupBy { it.habitId }.mapValues { (_, l) -> l.associate { it.day to it.amount } }
    }

    /**
     * [day] gününü miktarıyla birlikte tamamlandı olarak işaretler (ör. 25 sayfa).
     * Rutin bir hedefe bağlıysa miktar hedefe de eklenir; hedef bununla dolduysa o hedef döner.
     */
    suspend fun markDay(habit: Habit, amount: Int = 0, day: Long = LocalDate.now().toEpochDay()): Goal? {
        val n = amount.coerceAtLeast(0)
        val before = log(habit, day)?.amount ?: 0
        habits.insertLog(HabitLog(habit.id, day, n))
        return addToLinkedGoal(habit, n - before, day)
    }

    suspend fun unmarkDay(habit: Habit, day: Long = LocalDate.now().toEpochDay()) {
        val current = log(habit, day) ?: return
        habits.deleteLog(habit.id, day)
        addToLinkedGoal(habit, -current.amount, day)
    }

    suspend fun toggleToday(habit: Habit) {
        if (log(habit, LocalDate.now().toEpochDay()) != null) unmarkDay(habit) else markDay(habit)
    }

    private suspend fun log(habit: Habit, day: Long) = habits.logs(habit.id).firstOrNull { it.day == day }

    private suspend fun addToLinkedGoal(habit: Habit, delta: Int, day: Long): Goal? {
        if (delta == 0) return null
        val goal = habit.goalId?.let { goals.goal(it) }?.takeIf { it.archivedDay == null } ?: return null
        return goal.takeIf { addGoalAmount(it, delta, day) }
    }

    suspend fun reorderHabits(ids: List<Long>) =
        reordered(habits.habits().map { it.id }, ids).forEachIndexed { i, id -> habits.setOrder(id, i + 1) }

    suspend fun habitsWithLogs(): List<Pair<Habit, Set<Long>>> =
        habits.habits().map { h -> h to habits.logs(h.id).map { it.day }.toSet() }

    fun observeGoalParts(): Flow<GoalParts> =
        combine(goals.observeGoals(), goals.observeEntries(), ::GoalParts)

    suspend fun goalViews(today: LocalDate): List<GoalView> {
        val hl = habitsWithLogs()
        val p = observeGoalParts().first()
        return Goals.build(p.goals, p.entries, hl.map { it.first }, hl.associate { it.first.id to it.second }, today)
    }

    suspend fun saveGoal(goal: Goal, habitIds: Set<Long>): Long {
        val g = goal.copy(name = goal.name.trim(), unit = goal.unit.trim())
        val id = if (g.id == 0L) goals.insert(g.copy(createdDay = LocalDate.now().toEpochDay())) else g.id.also { goals.update(g) }
        goals.unlinkHabits(id)
        if (habitIds.isNotEmpty()) goals.linkHabits(id, habitIds.toList())
        return id
    }

    suspend fun deleteGoal(goal: Goal) {
        goals.unlinkHabits(goal.id)
        goals.deleteEntries(goal.id)
        goals.deleteGoal(goal.id)
    }

    suspend fun setArchived(goal: Goal, archived: Boolean) {
        val fresh = goals.goal(goal.id) ?: return
        goals.update(fresh.copy(archivedDay = if (archived) LocalDate.now().toEpochDay() else null))
    }

    suspend fun addGoalAmount(goal: Goal, amount: Int, day: Long = LocalDate.now().toEpochDay()): Boolean {
        val wasComplete = isGoalComplete(goal.id)
        val prev = goals.entry(goal.id, day)?.amount ?: 0
        goals.putEntry(GoalEntry(goal.id, day, prev + amount))
        return !wasComplete && isGoalComplete(goal.id)
    }

    private suspend fun isGoalComplete(goalId: Long): Boolean {
        val g = goals.goal(goalId) ?: return false
        return Goals.isComplete(g.target, goals.amount(goalId))
    }
}
