package com.breadnot.app.data

import com.breadnot.app.domain.GoalView
import com.breadnot.app.domain.Goals
import com.breadnot.app.domain.Streaks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** Hedeflerle ilgili ham kayıtlar; ekranlar bunları [Goals.build] ile birleştirir. */
data class GoalParts(val goals: List<Goal>, val steps: List<GoalStep>, val entries: List<GoalEntry>)

class Repository(db: AppDatabase, val prefs: Prefs) {
    private val todos = db.todoDao()
    private val habits = db.habitDao()
    private val goals = db.goalDao()

    // ---------------- Görevler (tek seferlik) ----------------

    fun observeTodos(): Flow<List<Todo>> = todos.observeAll()

    /** Yeni görev ekler ya da var olanı günceller. */
    suspend fun saveTodo(todo: Todo) {
        if (todo.id == 0L) todos.insert(todo.copy(text = todo.text.trim(), createdAt = System.currentTimeMillis()))
        else todos.update(todo.copy(text = todo.text.trim()).let(::withCompletion))
    }

    suspend fun toggleTodo(todo: Todo) {
        val done = !todo.done
        todos.update(todo.copy(done = done, doneDay = if (done) LocalDate.now().toEpochDay() else null))
    }

    /** Toplam hedefe miktar ekler (ör. +25 sayfa). Bugün girilen miktar da ayrıca tutulur. Hedefe ulaşınca görev biter. */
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

    // ---------------- Rutinler (tekrarlayan, seri sayacıyla) ----------------

    fun observeHabits(): Flow<List<Habit>> = habits.observeHabits()

    /** habitId -> (gün -> kayıt) */
    fun observeLogs(): Flow<Map<Long, Map<Long, LogKind>>> = habits.observeLogs().map { list ->
        list.groupBy { it.habitId }.mapValues { (_, l) -> l.associate { it.day to it.kind } }
    }

    suspend fun saveHabit(habit: Habit) {
        if (habit.id == 0L) {
            val today = LocalDate.now().toEpochDay()
            habits.upsert(habit.copy(createdDay = today, lastReconciledDay = today - 1))
        } else {
            habits.upsert(habit)
        }
    }

    suspend fun deleteHabit(habit: Habit) {
        habits.deleteLogs(habit.id)
        habits.delete(habit)
    }

    /** habitId -> (gün -> girilen miktar), sadece miktar girilmiş günler. */
    fun observeAmounts(): Flow<Map<Long, Map<Long, Int>>> = habits.observeLogs().map { list ->
        list.filter { it.amount > 0 }.groupBy { it.habitId }.mapValues { (_, l) -> l.associate { it.day to it.amount } }
    }

    /** Bugünü miktarıyla birlikte tamamlandı olarak işaretler (ör. 25 sayfa). */
    suspend fun setTodayAmount(habit: Habit, amount: Int) {
        habits.insertLog(HabitLog(habit.id, LocalDate.now().toEpochDay(), LogKind.DONE, amount.coerceAtLeast(0)))
    }

    suspend fun toggleToday(habit: Habit) {
        val today = LocalDate.now().toEpochDay()
        val current = habits.logs(habit.id).firstOrNull { it.day == today }
        if (current?.kind == LogKind.DONE) habits.deleteLog(habit.id, today)
        else habits.insertLog(HabitLog(habit.id, today, LogKind.DONE))
    }

    /** Dünü dahil, kontrol edilmemiş günlerde kaçırılanlara dondurma hakkı uygular. */
    suspend fun reconcileStreaks(today: LocalDate = LocalDate.now()) {
        val yesterday = today.minusDays(1)
        for (h in habits.habits()) {
            val from = LocalDate.ofEpochDay(maxOf(h.lastReconciledDay + 1, h.createdDay))
            if (from.isAfter(yesterday)) continue
            val logs = habits.logs(h.id).associate { it.day to it.kind }
            Streaks.freezesToApply(h, logs, from, yesterday).forEach {
                habits.insertLog(HabitLog(h.id, it, LogKind.FROZEN))
            }
            habits.setReconciled(h.id, yesterday.toEpochDay())
        }
    }

    suspend fun habitsWithLogs(): List<Pair<Habit, Map<Long, LogKind>>> =
        habits.habits().map { h -> h to habits.logs(h.id).associate { it.day to it.kind } }

    // ---------------- Hedefler ----------------

    fun observeGoalParts(): Flow<GoalParts> =
        combine(goals.observeGoals(), goals.observeSteps(), goals.observeEntries(), ::GoalParts)

    /** Bildirimler için anlık hedef listesi. */
    suspend fun goalViews(today: LocalDate): List<GoalView> {
        val hl = habitsWithLogs()
        val p = observeGoalParts().first()
        return Goals.build(p.goals, p.steps, p.entries, hl.map { it.first }, hl.associate { it.first.id to it.second }, today)
    }

    /** Hedefi kaydeder ve seçilen rutinleri ona bağlar. Hedefin id'sini döner. */
    suspend fun saveGoal(goal: Goal, habitIds: Set<Long>): Long {
        val g = goal.copy(name = goal.name.trim(), unit = goal.unit.trim())
        val id = if (g.id == 0L) goals.insert(g.copy(createdDay = LocalDate.now().toEpochDay())) else g.id.also { goals.update(g) }
        goals.unlinkHabits(id)
        if (habitIds.isNotEmpty()) goals.linkHabits(id, habitIds.toList())
        return id
    }

    suspend fun deleteGoal(goal: Goal) {
        goals.unlinkHabits(goal.id)
        goals.deleteSteps(goal.id)
        goals.deleteEntries(goal.id)
        goals.deleteGoal(goal.id)
    }

    suspend fun setArchived(goal: Goal, archived: Boolean) {
        val fresh = goals.goal(goal.id) ?: return
        goals.update(fresh.copy(archivedDay = if (archived) LocalDate.now().toEpochDay() else null))
    }

    suspend fun addStep(goalId: Long, text: String) {
        if (text.isBlank()) return
        goals.insertStep(GoalStep(goalId = goalId, text = text.trim(), position = goals.maxPosition(goalId) + 1))
    }

    suspend fun deleteStep(step: GoalStep) = goals.deleteStep(step)

    /** Adımı bitti/bitmedi yapar. Hedef bununla tamamlandıysa true döner (sorulsun diye). */
    suspend fun toggleStep(step: GoalStep): Boolean {
        val wasComplete = isGoalComplete(step.goalId)
        val done = !step.done
        goals.updateStep(step.copy(done = done, doneDay = if (done) LocalDate.now().toEpochDay() else null))
        return !wasComplete && isGoalComplete(step.goalId)
    }

    /** "📌 Bugün yap": adım Bugün ekranına düşer; tekrar basınca geri alınır. */
    suspend fun togglePickToday(step: GoalStep) {
        goals.updateStep(step.copy(todayDay = if (step.todayDay == null) LocalDate.now().toEpochDay() else null))
    }

    /** Hedefe sayı ekler (ör. +40 sayfa). Hedef bununla tamamlandıysa true döner. */
    suspend fun addGoalAmount(goal: Goal, amount: Int): Boolean {
        val wasComplete = isGoalComplete(goal.id)
        val day = LocalDate.now().toEpochDay()
        val prev = goals.entry(goal.id, day)?.amount ?: 0
        goals.putEntry(GoalEntry(goal.id, day, prev + amount))
        return !wasComplete && isGoalComplete(goal.id)
    }

    private suspend fun isGoalComplete(goalId: Long): Boolean {
        val g = goals.goal(goalId) ?: return false
        return Goals.isComplete(goals.steps(goalId), g.target, goals.amount(goalId))
    }
}
