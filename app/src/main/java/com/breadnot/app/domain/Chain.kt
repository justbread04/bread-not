package com.breadnot.app.domain

import com.breadnot.app.data.Frequency
import com.breadnot.app.data.Habit
import com.breadnot.app.data.LogKind
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** Zincirin bir halkası = bir hafta. */
data class Ring(
    /** Haftanın pazartesisi. */
    val monday: LocalDate,
    /** O hafta rutinin yapıldığı gün sayısı (dondurulan günler sayılmaz). */
    val done: Int,
    /** Halkanın kapanması için gereken gün. */
    val goal: Int,
) {
    val closed: Boolean get() = done >= goal
    /** Halkanın dolan kısmı (0..1). */
    val fraction: Float get() = (done.toFloat() / goal).coerceAtMost(1f)
    /** Kapandıktan sonra yapılan fazla günler; halkanın dışına çizgi olarak eklenir. */
    val rays: Int get() = (done - goal).coerceIn(0, 3)
}

/** Halkanın şekildeki yeri; [outX], [outY] zincirin dışına bakan birim yön. */
data class RingSpot(val x: Float, val y: Float, val outX: Float, val outY: Float)

/** Yıllık zincir: her pazartesi bir halka, haftada 4 gün yapılınca halka kapanır. */
object Chain {
    const val DAYS_TO_CLOSE = 4

    /** Haftanın ait olduğu zincir yılı, pazartesisinin yılıdır. */
    fun yearOf(day: LocalDate): Int = Streaks.weekStart(day).year

    /** Yılın bütün pazartesileri (52 ya da 53). */
    fun mondays(year: Int): List<LocalDate> =
        generateSequence(LocalDate.of(year, 1, 1).with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))) { it.plusWeeks(1) }
            .takeWhile { it.year == year }
            .toList()

    /** Haftada 4 günden az planlı rutinlerde halka, planlı günlerin hepsi yapılınca kapanır. */
    fun goal(habit: Habit, monday: LocalDate): Int {
        val planned = if (habit.frequency == Frequency.WEEKLY) habit.timesPerWeek
        else (0L..6L).count { Streaks.isScheduled(habit, monday.plusDays(it)) }
        return planned.coerceIn(1, DAYS_TO_CLOSE)
    }

    fun rings(habit: Habit, logs: Map<Long, LogKind>, year: Int): List<Ring> = mondays(year).map { monday ->
        Ring(
            monday = monday,
            done = (0L..6L).count { logs[monday.plusDays(it).toEpochDay()] == LogKind.DONE },
            goal = goal(habit, monday),
        )
    }

    /** Şeklin merkezden uzaklığı: dar yönde 1, uzun yönde [HALF_LENGTH] (halka payı hariç). */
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
