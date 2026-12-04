package com.breadnot.app

import com.breadnot.app.data.Frequency
import com.breadnot.app.data.Goal
import com.breadnot.app.data.GoalEntry
import com.breadnot.app.data.GoalStep
import com.breadnot.app.data.Habit
import com.breadnot.app.data.LogKind
import com.breadnot.app.domain.Goals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GoalsTest {
    private val today = LocalDate.of(2026, 12, 3)
    private val d = today.toEpochDay()
    private fun goal(created: Long = d - 30, target: Int = 0) = Goal(id = 1, name = "İngilizce B2", target = target, unit = "sayfa", createdDay = created)
    private fun step(id: Long, done: Long? = null, picked: Long? = null) =
        GoalStep(id = id, goalId = 1, text = "Adım $id", position = id.toInt(), done = done != null, doneDay = done, todayDay = picked)

    @Test fun completeWhenAllStepsDoneOrTargetReached() {
        assertFalse(Goals.isComplete(emptyList(), 0, 0))
        assertFalse(Goals.isComplete(listOf(step(1, done = d), step(2)), 0, 0))
        assertTrue(Goals.isComplete(listOf(step(1, done = d), step(2, done = d)), 0, 0))
        assertTrue(Goals.isComplete(emptyList(), 300, 300))
        assertFalse(Goals.isComplete(emptyList(), 300, 120))
    }

    @Test fun stalledAfterSevenDaysWithoutProgress() {
        val v = Goals.build(listOf(goal()), listOf(step(1, done = d - 8)), emptyList(), emptyList(), emptyMap(), today).single()
        assertEquals(8, Goals.stalledDays(v, today))
        assertEquals(0, v.week.steps)
    }

    @Test fun newGoalIsNotStalled() {
        val v = Goals.build(listOf(goal(created = d - 3)), emptyList(), emptyList(), emptyList(), emptyMap(), today).single()
        assertNull(Goals.stalledDays(v, today))
        assertFalse(v.week.any)
    }

    @Test fun amountAndLinkedRoutineCountAsProgress() {
        val habit = Habit(id = 5, name = "20 dk İngilizce", frequency = Frequency.DAILY, createdDay = d - 30, lastReconciledDay = d - 1, goalId = 1)
        val logs = mapOf(5L to mapOf(d - 1 to LogKind.DONE, d to LogKind.DONE, d - 20 to LogKind.DONE))
        val v = Goals.build(
            listOf(goal(target = 300)), emptyList(),
            listOf(GoalEntry(1, d - 2, 40), GoalEntry(1, d - 10, 80)),
            listOf(habit), logs, today,
        ).single()
        assertEquals(120, v.amount)
        assertEquals(40, v.week.amount)
        assertEquals(2, v.week.routineDays)
        assertEquals(2, v.routines.single().second.current)
        assertNull(Goals.stalledDays(v, today))
    }

    @Test fun pickedStepsShowUntilDone() {
        val steps = listOf(step(1, picked = d - 2), step(2, done = d, picked = d), step(3, done = d - 1, picked = d - 1), step(4))
        val v = Goals.build(listOf(goal()), steps, emptyList(), emptyList(), emptyMap(), today)
        assertEquals(listOf(1L, 2L), Goals.pickedForToday(v, today).map { it.first.id })
        val archived = Goals.build(listOf(goal().copy(archivedDay = d)), steps, emptyList(), emptyList(), emptyMap(), today)
        assertTrue(Goals.pickedForToday(archived, today).isEmpty())
    }

    @Test fun dueText() {
        assertEquals("42 gün kaldı", Goals.dueText(d + 42, today))
        assertEquals("Bugün son gün", Goals.dueText(d, today))
        assertEquals("3 gün geçti", Goals.dueText(d - 3, today))
    }
}
