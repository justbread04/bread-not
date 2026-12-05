package com.breadnot.app.domain

import com.breadnot.app.data.Todo
import java.time.LocalDate

/** Bir görevin Bugün ekranındaki yeri. */
enum class TodoBucket { OVERDUE, TODAY, UPCOMING, DONE_TODAY, HIDDEN }

object Todos {
    /**
     *  - Bitmiş: bugün bittiyse üstü çizili görünür, yoksa gizlenir.
     *  - Başlangıç günü gelmediyse "Yaklaşan".
     *  - Son günü geçtiyse "Gecikti" (bitirene kadar Bugün'de kalır).
     *  - Diğerleri Bugün.
     */
    fun bucket(t: Todo, today: LocalDate): TodoBucket {
        val day = today.toEpochDay()
        return when {
            t.done -> if (t.doneDay == day) TodoBucket.DONE_TODAY else TodoBucket.HIDDEN
            t.startDay > day -> TodoBucket.UPCOMING
            t.dueDay != null && t.dueDay < day -> TodoBucket.OVERDUE
            else -> TodoBucket.TODAY
        }
    }

    /** Bugün girilen miktar. */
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

    /** Günlük pay bugün doldu mu? (Görev listede kalır, bugün için "bitti" sayılır.) */
    fun dailyDone(t: Todo, today: LocalDate): Boolean =
        dailyQuota(t, today)?.let { todayAmount(t, today) >= it } ?: false

    /** Bugün için bitmiş sayılır mı: görevin kendisi bitti ya da günlük payı doldu. */
    fun doneForToday(t: Todo, today: LocalDate): Boolean = t.done || dailyDone(t, today)

    /** "Bugün son gün", "2 gün kaldı", "3 gün gecikti" gibi kısa açıklama. Tarihsizse null. */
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
