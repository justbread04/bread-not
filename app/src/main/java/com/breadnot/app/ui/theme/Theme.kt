package com.breadnot.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp

// Ekmek tonları: Material You desteklemeyen telefonlarda kullanılır.
private val Light = lightColorScheme(
    primary = Color(0xFF8A4B14),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCC0),
    onPrimaryContainer = Color(0xFF2F1500),
    secondary = Color(0xFF735A46),
    secondaryContainer = Color(0xFFFFDCC6),
    background = Color(0xFFFFF8F4),
    surface = Color(0xFFFFF8F4),
    surfaceContainer = Color(0xFFF8ECE3),
    surfaceContainerHigh = Color(0xFFF2E6DD),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFFB77A),
    onPrimary = Color(0xFF4C2700),
    primaryContainer = Color(0xFF6C3A00),
    onPrimaryContainer = Color(0xFFFFDCC0),
    secondary = Color(0xFFE2C0A8),
    secondaryContainer = Color(0xFF5A4231),
    background = Color(0xFF1A120D),
    surface = Color(0xFF1A120D),
    surfaceContainer = Color(0xFF271E18),
    surfaceContainerHigh = Color(0xFF322822),
)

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
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes, content = content)
}
