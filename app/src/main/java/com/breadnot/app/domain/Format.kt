package com.breadnot.app.domain

import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val TR: Locale = Locale.forLanguageTag("tr-TR")

object Fmt {
    private val decimal = NumberFormat.getNumberInstance(TR).apply {
        minimumFractionDigits = 0
        maximumFractionDigits = 1
    }

    fun decimal(value: Double): String = decimal.format(value)

    private val dayFmt = DateTimeFormatter.ofPattern("d MMMM EEEE", TR)
    private val dateFmt = DateTimeFormatter.ofPattern("d MMMM", TR)
    private val shortFmt = DateTimeFormatter.ofPattern("d MMM", TR)

    fun dayLong(day: LocalDate): String = dayFmt.format(day)
    fun date(day: LocalDate): String = dateFmt.format(day)
    fun dayShort(day: LocalDate): String = shortFmt.format(day)

    fun time(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)

    val shortDays = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
}
