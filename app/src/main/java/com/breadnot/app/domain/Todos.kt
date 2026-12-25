package com.breadnot.app.domain

import com.breadnot.app.data.Todo
import java.time.LocalDate

enum class TodoBucket { OVERDUE, TODAY, UPCOMING, DONE_TODAY, HIDDEN }

object Todos {
    fun bucket(t: Todo, today: LocalDate): TodoBucket {
        val day = today.toEpochDay()
        return when {
            t.done -> if (t.doneDay == day) TodoBucket.DONE_TODAY else TodoBucket.HIDDEN
            t.startDay > day -> TodoBucket.UPCOMING
            t.dueDay != null && t.dueDay < day -> TodoBucket.OVERDUE
            else -> TodoBucket.TODAY
        }
    }

    fun postponed(t: Todo, today: LocalDate): Todo {
        val tomorrow = today.toEpochDay() + 1
        return t.copy(dueDay = tomorrow, startDay = if (t.isProgress) t.startDay else tomorrow)
    }

    fun todayAmount(t: Todo, today: LocalDate): Int =
        if (t.amountDay == today.toEpochDay()) t.dayAmount else 0

    /**
     * Son tarihli toplam hedefte bugünkü pay: gün başında kalan miktar ÷ (bugün dahil) kalan gün,
     * yukarı yuvarlanır. Her gün yeniden hesaplanır: bir gün atlanırsa pay artar, fazla yapılırsa azalır.
     * Tarihsiz, bitmiş ya da süresi geçmiş görevlerde null.
     */
    fun dailyQuota(t: Todo, today: LocalDate): Int? {
        val day = today.toEpochDay()
        val due = t.dueDay ?: return null
        if (!t.isProgress || t.done || due < day) return null
        val remaining = t.target - (t.progress - todayAmount(t, today))
        if (remaining <= 0) return null
        val days = (due - day + 1).toInt()
        return (remaining + days - 1) / days
    }

    fun dailyDone(t: Todo, today: LocalDate): Boolean =
        dailyQuota(t, today)?.let { todayAmount(t, today) >= it } ?: false

    fun doneForToday(t: Todo, today: LocalDate): Boolean = t.done || dailyDone(t, today)

    fun dueText(t: Todo, today: LocalDate): String? {
        val day = today.toEpochDay()
        val due = t.dueDay ?: return null
        val left = due - day
        return when {
            left < 0 -> "${-left} gün gecikti"
            left == 0L -> "Bugün son gün"
            left == 1L -> "Yarın son gün"
            else -> "$left gün kaldı"
        }
    }
}
