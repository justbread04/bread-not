package com.breadnot.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.breadnot.app.domain.LocalPalette
import com.breadnot.app.domain.Palette
import com.breadnot.app.ui.repository

/** Paletin renklerini Material bileşenlerinin (buton, sayfa, sekme çubuğu…) renk şemasına dağıtır. */
private fun Palette.scheme(): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val tint = primary.copy(alpha = 0.18f).compositeOver(background)
    return base.copy(
        primary = primary, onPrimary = onPrimary,
        primaryContainer = primary, onPrimaryContainer = onPrimary,
        secondary = primary, onSecondary = onPrimary,
        secondaryContainer = tint, onSecondaryContainer = text,
        background = background, onBackground = text,
        surface = background, onSurface = text, onSurfaceVariant = muted,
        surfaceVariant = card, surfaceContainer = card,
        surfaceContainerLowest = background, surfaceContainerLow = background,
        surfaceContainerHigh = background, surfaceContainerHighest = card,
        outline = muted, outlineVariant = track,
        error = late,
    )
}

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
)

// Metinler her zaman Türkçe kurallarıyla çizilsin: telefon dili İngilizce olsa bile
// "fi" bitişik harfi i'nin noktasını yutup "fı" gibi görünmesin, İ/ı doğru dursun.
private val Tr = LocaleList("tr")
private fun TextStyle.tr() = copy(localeList = Tr)
private val AppTypography = Typography().run {
    copy(
        displayLarge = displayLarge.tr(), displayMedium = displayMedium.tr(), displaySmall = displaySmall.tr(),
        headlineLarge = headlineLarge.tr(), headlineMedium = headlineMedium.tr(), headlineSmall = headlineSmall.tr(),
        titleLarge = titleLarge.tr(), titleMedium = titleMedium.tr(), titleSmall = titleSmall.tr(),
        bodyLarge = bodyLarge.tr(), bodyMedium = bodyMedium.tr(), bodySmall = bodySmall.tr(),
        labelLarge = labelLarge.tr(), labelMedium = labelMedium.tr(), labelSmall = labelSmall.tr(),
    )
}

@Composable
fun BreadNotTheme(content: @Composable () -> Unit) {
    val prefs = repository().prefs
    val mode by prefs.themeMode.collectAsState()
    val size by prefs.textSize.collectAsState()
    val dark = mode.isDark(isSystemInDarkTheme())
    val palette by prefs.palette(dark).collectAsState()
    SystemBarIcons(dark)

    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalDensity provides Density(density.density, density.fontScale * size.scale),
    ) {
        MaterialTheme(colorScheme = palette.scheme(), typography = AppTypography, shapes = AppShapes, content = content)
    }
}

/** Durum ve gezinme çubuğu ikonları, uygulamanın temasına (telefonunkine değil) uysun. */
@Composable
private fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}
