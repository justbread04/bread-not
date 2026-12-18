package com.breadnot.app.domain

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Renk paletleri: açık temada ilk ikisi, koyu temada son ikisi seçilebilir.
 * Saf beyaz/siyah yerine yumuşak zeminler; tüm yazılar kart üstünde en az 4.5:1 kontrastlı.
 * [todo], [habit], [goal] kartların renk şeridi; [good] tamamlanma, [late] gecikme rengi.
 */
enum class Palette(
    val label: String,
    val dark: Boolean,
    val background: Color,
    val card: Color,
    val text: Color,
    val muted: Color,
    val track: Color,
    val primary: Color,
    val onPrimary: Color,
    /** "Bugün kaç sayfa? Gir" gibi dokunulabilir yazılar. */
    val accent: Color,
    val todo: Color,
    val habit: Color,
    val goal: Color,
    val good: Color,
    val late: Color,
) {
    SAND(
        "Kum ve Adaçayı", dark = false,
        background = Color(0xFFF5F1E8), card = Color(0xFFFFFCF5), text = Color(0xFF2E3530),
        muted = Color(0xFF69716A), track = Color(0xFFE5DFD2),
        primary = Color(0xFF4D7A5C), onPrimary = Color.White, accent = Color(0xFF4D7A5C),
        todo = Color(0xFF4A6A8F), habit = Color(0xFF4D7A5C), goal = Color(0xFFA85F42),
        good = Color(0xFF4D7A5C), late = Color(0xFFB5483C),
    ),
    MIST(
        "Sis Mavisi", dark = false,
        background = Color(0xFFEEF2F6), card = Color(0xFFFAFCFE), text = Color(0xFF222D3A),
        muted = Color(0xFF5F6E82), track = Color(0xFFDAE2EB),
        primary = Color(0xFF3F6E9E), onPrimary = Color.White, accent = Color(0xFF3F6E9E),
        todo = Color(0xFF2E4A68), habit = Color(0xFF3F6E9E), goal = Color(0xFF7A62AE),
        good = Color(0xFF2A7D63), late = Color(0xFFBF4E3F),
    ),
    FOREST(
        "Gece Ormanı", dark = true,
        background = Color(0xFF131A19), card = Color(0xFF1C2523), text = Color(0xFFE4ECE8),
        muted = Color(0xFF94A39D), track = Color(0xFF2C3734),
        primary = Color(0xFF86C7A8), onPrimary = Color(0xFF10201A), accent = Color(0xFF86C7A8),
        todo = Color(0xFF9DB8DC), habit = Color(0xFF86C7A8), goal = Color(0xFFE2B37E),
        good = Color(0xFF86C7A8), late = Color(0xFFEC8D80),
    ),
    INK(
        "Mürekkep ve Lavanta", dark = true,
        background = Color(0xFF15151E), card = Color(0xFF20202C), text = Color(0xFFEBE9F4),
        muted = Color(0xFFA19FB4), track = Color(0xFF30304A),
        primary = Color(0xFFAFA2EC), onPrimary = Color(0xFF1A1630), accent = Color(0xFFAFA2EC),
        todo = Color(0xFFE8AFC6), habit = Color(0xFFAFA2EC), goal = Color(0xFF7FCAD8),
        good = Color(0xFF8FD3AC), late = Color(0xFFF08C8C),
    );

    companion object {
        val DEFAULT_LIGHT = SAND
        val DEFAULT_DARK = FOREST
        fun forMode(dark: Boolean) = entries.filter { it.dark == dark }
    }
}

/** Ekranda geçerli palet (BreadNotTheme sağlar). */
val LocalPalette = staticCompositionLocalOf { Palette.DEFAULT_LIGHT }

/** Uygulamanın vurgu renkleri; seçili paletten okunur. */
object AppColors {
    val goodColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.good
    val todoColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.todo
    val habitColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.habit
    val lateColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.late
    val accentColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.accent
    val goalColor: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.goal
}
