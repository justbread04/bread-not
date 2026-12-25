package com.breadnot.app.ui.summary

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import com.breadnot.app.domain.AppColors
import com.breadnot.app.domain.Chain
import com.breadnot.app.domain.LocalPalette
import com.breadnot.app.domain.Palette
import com.breadnot.app.domain.Ring
import com.breadnot.app.domain.RingSpot
import com.breadnot.app.domain.TR
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Halka yarıçapı ve kenar payı, ilmek yarıçapına oranla. */
private const val RING = 0.088f
private const val MARGIN = 0.16f
private const val HALF_W = 1f + MARGIN
private const val HALF_H = Chain.HALF_LENGTH + MARGIN

/**
 * Yılın zinciri. [detailed] = dik kum saati (tarihler, aylar ve 5-7. gün çizgileriyle);
 * değilse yatık sonsuzluk işareti. [current] bu haftanın pazartesisi, çerçeveyle belirtilir.
 */
@Composable
fun ChainView(rings: List<Ring>, current: LocalDate, detailed: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val fill = AppColors.goalColor
    val measurer = rememberTextMeasurer(cacheSize = 80)
    val spots = remember(rings.size, detailed) {
        // Yatık hali, dik şeklin sola çevrilmiş hali: zincir önce sol ilmeği dolaşır.
        Chain.spots(rings.size).map { if (detailed) it else RingSpot(it.y, -it.x, it.outY, -it.outX) }
    }
    val summary = "${rings.count { it.closed }} / ${rings.size} halka kapandı"
    Canvas(
        modifier.fillMaxWidth().aspectRatio(if (detailed) HALF_W / HALF_H else HALF_H / HALF_W)
            .semantics { contentDescription = summary },
    ) {
        val unit = size.minDimension / (2 * HALF_W)
        val r = RING * unit
        rings.forEachIndexed { i, ring ->
            val spot = spots[i]
            val at = center + Offset(spot.x, spot.y) * unit
            drawRing(ring, at, r, fill, palette)
            if (ring.monday == current) drawCircle(palette.primary, r * 1.36f, at, style = Stroke(r * 0.17f))
            if (detailed) {
                drawRays(ring.rays, at, r, Offset(spot.outX, spot.outY), fill)
                drawCentered(measurer, ring.monday.dayOfMonth.toString(), at, r * 0.86f, if (ring.closed) palette.card else palette.muted)
                if (i == 0 || ring.monday.month != rings[i - 1].monday.month) drawMonth(measurer, ring.monday, spot, i == 0, unit, palette.text)
            }
        }
    }
}

/** Açıklama satırındaki tek halka. */
@Composable
fun RingSample(ring: Ring, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val fill = AppColors.goalColor
    Canvas(modifier) {
        val r = size.minDimension * 0.3f
        drawRing(ring, center, r, fill, palette)
        drawRays(ring.rays, center, r, Offset(0f, -1f), fill)
    }
}

private fun DrawScope.drawRing(ring: Ring, at: Offset, r: Float, fill: Color, palette: Palette) {
    val line = r * 0.2f
    if (ring.closed) {
        drawCircle(fill, r + line / 2, at)
        return
    }
    drawCircle(palette.card, r, at)
    drawCircle(palette.muted.copy(alpha = 0.35f), r, at, style = Stroke(line))
    if (ring.done > 0) drawArc(
        fill, startAngle = -90f, sweepAngle = 360 * ring.fraction, useCenter = false,
        topLeft = at - Offset(r, r), size = Size(2 * r, 2 * r), style = Stroke(line * 1.2f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawRays(count: Int, at: Offset, r: Float, out: Offset, color: Color) = repeat(count) { k ->
    val a = (k - 1) * 0.6f
    val dir = Offset(out.x * cos(a) - out.y * sin(a), out.x * sin(a) + out.y * cos(a))
    drawLine(color, at + dir * (r * 1.3f), at + dir * (r * 1.6f), r * 0.17f, StrokeCap.Round)
}

/** Ay adı, ayın ilk halkasının iç tarafına yazılır. */
private fun DrawScope.drawMonth(m: TextMeasurer, day: LocalDate, spot: RingSpot, first: Boolean, unit: Float, color: Color) {
    val name = day.month.getDisplayName(java.time.format.TextStyle.FULL, TR).uppercase(TR)
    val textPx = unit * 0.068f
    // Harf başına yaklaşık genişlik; yazı halkaya değmeyecek kadar içeri kaydırılır.
    val halfWidth = name.length * textPx * 0.36f
    val at = center + when {
        first -> Offset(unit * 0.2f + halfWidth, 0f)
        // Kesişmeye yakın halkalarda içeride yer dar: yazı ilmeğin ortasına alınır.
        abs(spot.y) < 0.3f -> Offset(0f, spot.y * unit * 2.6f)
        else -> Offset(
            (spot.x - spot.outX * RING * 1.5f) * unit - spot.outX * halfWidth,
            (spot.y - spot.outY * RING * 1.9f) * unit,
        )
    }
    drawCentered(m, name, at, textPx, color, FontWeight.Bold)
}

/** Yazı şekille birlikte ölçeklenir ([px]); telefonun yazı boyutu halkaları taşırmaz. */
private fun DrawScope.drawCentered(m: TextMeasurer, text: String, at: Offset, px: Float, color: Color, weight: FontWeight = FontWeight.Medium) {
    val layout = m.measure(text, TextStyle(color = color, fontSize = px.toSp(), fontWeight = weight), softWrap = false, maxLines = 1)
    drawText(layout, topLeft = at - Offset(layout.size.width / 2f, layout.size.height / 2f))
}
