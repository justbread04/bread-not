package com.breadnot.app.domain

import com.breadnot.app.data.Habit
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

data class Ring(
    val monday: LocalDate,
    val done: Int,
    val goal: Int,
) {
    val closed: Boolean get() = done >= goal
    val fraction: Float get() = (done.toFloat() / goal).coerceAtMost(1f)
    val rays: Int get() = (done - goal).coerceIn(0, 3)
}

data class RingSpot(val x: Float, val y: Float, val outX: Float, val outY: Float)

object Chain {
    fun yearOf(day: LocalDate): Int = Streaks.weekStart(day).year

    fun mondays(year: Int): List<LocalDate> =
        generateSequence(LocalDate.of(year, 1, 1).with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))) { it.plusWeeks(1) }
            .takeWhile { it.year == year }
            .toList()

    fun rings(habit: Habit, logs: Set<Long>, year: Int): List<Ring> {
        val start = Streaks.startDay(habit, logs)
        return mondays(year).map { Ring(it, Streaks.doneInWeek(logs, it), Streaks.needed(habit, it, start).coerceAtLeast(1)) }
    }

    const val HALF_LENGTH = 2.4142135f

    /**
     * Dik "kum saati" üzerinde [n] halkanın yeri: iki birim daire ve ortada 45° kesişen iki doğru.
     * İlk halka tam ortadadır; zincir önce üst, sonra alt ilmeği dolaşır.
     */
    fun spots(n: Int): List<RingSpot> {
        val top = n / 2
        val bottom = n - 1 - top
        return listOf(RingSpot(0f, 0f, 1f, 0f)) +
            (1..top).map { loop(it.toDouble() / (top + 1), up = true) } +
            (1..bottom).map { loop(it.toDouble() / (bottom + 1), up = false) }
    }

    /** İlmeğin [t] (0..1) oranındaki noktası: ortadan sağa çıkar, daireyi dolaşır, soldan ortaya döner. */
    private fun loop(t: Double, up: Boolean): RingSpot {
        val length = 1.5 * PI + 2
        val center = -sqrt(2.0)
        val s = t * length
        val (x, y) = when {
            s < 1 -> s / sqrt(2.0) to -s / sqrt(2.0)
            s > length - 1 -> -(length - s) / sqrt(2.0) to -(length - s) / sqrt(2.0)
            else -> (PI / 4 - (s - 1)).let { cos(it) to center + sin(it) }
        }
        val far = hypot(x, y - center)
        val side = if (up) 1 else -1
        return RingSpot(x.toFloat(), (y * side).toFloat(), (x / far).toFloat(), ((y - center) / far * side).toFloat())
    }
}
