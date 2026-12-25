package com.breadnot.app.domain

import com.breadnot.app.data.Habit
import java.time.LocalDate

/** Rutine verilen ara: [from]..[until] (dahil, epochDay). [until] null = kullanıcı açana kadar. */
data class Pause(val from: Long, val until: Long?) {
    operator fun contains(day: Long): Boolean = day >= from && (until == null || day <= until)

    val returnDay: LocalDate? get() = until?.let { LocalDate.ofEpochDay(it + 1) }
}

/**
 * Rutine ara verme (tatil, hastalık). Aradaki günler planlı sayılmaz: Bugün'de görünmez,
 * hatırlatma gelmez, seri ne artar ne bozulur. Geçmiş aralar da saklanır ki eski haftalar doğru hesaplansın.
 */
object Pauses {
    fun active(habit: Habit, today: LocalDate): Pause? = habit.pauses.firstOrNull { today.toEpochDay() in it }

    fun start(habit: Habit, today: LocalDate, days: Int?): Habit {
        val from = today.toEpochDay()
        return resume(habit, today).let { it.copy(pauses = it.pauses + Pause(from, days?.let { n -> from + n - 1 })) }
    }

    fun resume(habit: Habit, today: LocalDate): Habit {
        val day = today.toEpochDay()
        return habit.copy(pauses = habit.pauses.map { if (day in it) it.copy(until = day - 1) else it }.filter { it.until == null || it.until >= it.from })
    }

    /** Veritabanı biçimi: "20800-20806;20900-". */
    fun encode(pauses: List<Pause>): String = pauses.joinToString(";") { "${it.from}-${it.until ?: ""}" }

    fun decode(text: String): List<Pause> = text.split(";").filter { it.isNotBlank() }.map {
        val (from, until) = it.split("-")
        Pause(from.toLong(), until.toLongOrNull())
    }
}
