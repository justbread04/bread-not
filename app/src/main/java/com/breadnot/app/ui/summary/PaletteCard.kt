package com.breadnot.app.ui.summary

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.breadnot.app.domain.Palette
import com.breadnot.app.ui.SectionCard
import com.breadnot.app.ui.repository

/** Telefonun temasına (açık/koyu) uygun iki palet arasından seçim. */
@Composable
fun PaletteCard() {
    val prefs = repository().prefs
    val dark = isSystemInDarkTheme()
    val selected by prefs.palette(dark).collectAsState()

    SectionCard {
        Text("🎨 Renkler", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Palette.forMode(dark).forEach { p ->
                PaletteOption(p, p == selected, Modifier.weight(1f)) { prefs.setPalette(p) }
            }
        }
        Text(
            if (dark) "Koyu tema için. Telefon açık temadayken diğer iki palet çıkar."
            else "Açık tema için. Telefon koyu temadayken diğer iki palet çıkar.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Paletin kendi arka planı üstünde ana, rutin ve tamam renkleri. */
@Composable
private fun PaletteOption(p: Palette, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .clip(shape)
            .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else p.track, shape)
            .background(p.background)
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(p.primary, p.habit, p.good).distinct().forEach { Dot(it) }
        }
        Text(
            (if (selected) "✓ " else "") + p.label,
            Modifier.padding(top = 8.dp),
            color = p.text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Dot(c: Color) = Box(Modifier.size(20.dp).background(c, CircleShape))
