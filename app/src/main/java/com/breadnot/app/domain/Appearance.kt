package com.breadnot.app.domain

/** Uygulamanın açık/koyu tema seçimi. */
enum class ThemeMode(val label: String) {
    SYSTEM("Sistem"), LIGHT("Açık"), DARK("Koyu");

    fun isDark(systemDark: Boolean) = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
    }
}

/** Yazı boyutu; bütün yazılar [scale] ile çarpılır. */
enum class TextSize(val label: String, val scale: Float) {
    SMALL("Küçük", 0.9f), MEDIUM("Orta", 1f), LARGE("Büyük", 1.15f)
}
