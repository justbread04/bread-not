package com.breadnot.app.domain

import java.time.LocalDate

/** Bir dönemde girilen miktarlar (ör. okunan sayfa). */
data class AmountStats(val total: Int, val days: Int) {
    /** Günlük ortalama: toplam / dönemdeki gün sayısı (girilmeyen günler 0 sayılır). */
    val dailyAvg: Double get() = if (days > 0) total.toDouble() / days else 0.0
}

object Amounts {
    /**
     * [from]..[to] (dahil) arası istatistik. Seri başlamadan önceki günler sayılmaz,
     * böylece yeni başlanan bir seride ortalama haksız yere düşük çıkmaz.
     */
    fun stats(amounts: Map<Long, Int>, from: LocalDate, to: LocalDate, createdDay: Long): AmountStats {
        val firstDay = minOf(createdDay, amounts.keys.minOrNull() ?: createdDay)
        val start = maxOf(from.toEpochDay(), firstDay)
        val end = to.toEpochDay()
        if (start > end) return AmountStats(0, 0)
        val total = amounts.filterKeys { it in start..end }.values.sum()
        return AmountStats(total, (end - start + 1).toInt())
    }
}
