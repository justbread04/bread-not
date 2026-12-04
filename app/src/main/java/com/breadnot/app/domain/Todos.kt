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
