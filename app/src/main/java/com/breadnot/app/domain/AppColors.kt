package com.breadnot.app.domain

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Renk paletleri. Açık temada 1 ve 3, koyu temada 2 ve 4 seçilebilir.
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
    FOCUS(
        "Odak ve Dopamin", dark = false,
        background = Color(0xFFF8F9FA), card = Color(0xFFFFFFFF), text = Color(0xFF1E293B),
        muted = Color(0xFF64748B), track = Color(0xFFE2E8F0),
        primary = Color(0xFF6366F1), onPrimary = Color.White, accent = Color(0xFF6366F1),
        todo = Color(0xFF1E293B), habit = Color(0xFF6366F1), goal = Color(0xFF6366F1),
        good = Color(0xFF10B981), late = Color(0xFFEF4444),
    ),
    CALM(
        "Zihinsel Dinginlik", dark = false,
        background = Color(0xFFF4F7F6), card = Color(0xFFE2E8F0), text = Color(0xFF2D3748),
        muted = Color(0xFF718096), track = Color(0xFFCBD5E0),
        primary = Color(0xFF0D9488), onPrimary = Color.White, accent = Color(0xFF8B5CF6),
        todo = Color(0xFF8B5CF6), habit = Color(0xFF0D9488), goal = Color(0xFF8B5CF6),
        good = Color(0xFF0D9488), late = Color(0xFFE53E3E),
    ),
    NIGHT(
        "Gece ve Minimal", dark = true,
        background = Color(0xFF0F172A), card = Color(0xFF1E293B), text = Color(0xFFF1F5F9),
        muted = Color(0xFF94A3B8), track = Color(0xFF334155),
        primary = Color(0xFF34D399), onPrimary = Color(0xFF0F172A), accent = Color(0xFF34D399),
        todo = Color(0xFF818CF8), habit = Color(0xFF34D399), goal = Color(0xFF818CF8),
        good = Color(0xFF34D399), late = Color(0xFFF43F5E),
    ),
    ENERGY(
        "Yüksek Enerji", dark = true,
        background = Color(0xFF18181B), card = Color(0xFF27272A), text = Color(0xFFFAFAFA),
        muted = Color(0xFFA1A1AA), track = Color(0xFF3F3F46),
        primary = Color(0xFF3B82F6), onPrimary = Color.White, accent = Color(0xFF3B82F6),
        todo = Color(0xFF3B82F6), habit = Color(0xFFF59E0B), goal = Color(0xFF3B82F6),
        good = Color(0xFF22C55E), late = Color(0xFFEF4444),
    );

    companion object {
        val DEFAULT_LIGHT = FOCUS
        val DEFAULT_DARK = NIGHT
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
