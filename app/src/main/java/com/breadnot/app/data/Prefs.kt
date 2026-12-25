package com.breadnot.app.data

import android.content.Context
import androidx.core.content.edit
import com.breadnot.app.domain.Palette
import com.breadnot.app.domain.TextSize
import com.breadnot.app.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("breadnot", Context.MODE_PRIVATE)

    private val lightPalette = load("palette_light", Palette.DEFAULT_LIGHT)
    private val darkPalette = load("palette_dark", Palette.DEFAULT_DARK)
    private val mode = load("theme_mode", ThemeMode.SYSTEM)
    private val size = load("text_size", TextSize.MEDIUM)

    val themeMode: StateFlow<ThemeMode> = mode.asStateFlow()
    val textSize: StateFlow<TextSize> = size.asStateFlow()

    fun palette(dark: Boolean): StateFlow<Palette> = (if (dark) darkPalette else lightPalette).asStateFlow()

    fun setPalette(p: Palette) =
        if (p.dark) save("palette_dark", darkPalette, p) else save("palette_light", lightPalette, p)
    fun setThemeMode(m: ThemeMode) = save("theme_mode", mode, m)
    fun setTextSize(s: TextSize) = save("text_size", size, s)

    private inline fun <reified E : Enum<E>> load(key: String, default: E) = MutableStateFlow(
        sp.getString(key, null)?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default
    )

    private fun <E : Enum<E>> save(key: String, flow: MutableStateFlow<E>, value: E) {
        sp.edit { putString(key, value.name) }
        flow.value = value
    }

    private val chain = MutableStateFlow(sp.getLong("chain_habit", 0L))

    val chainHabit: StateFlow<Long> = chain.asStateFlow()

    fun setChainHabit(id: Long) {
        sp.edit { putLong("chain_habit", id) }
        chain.value = id
    }

    fun shouldNotify(tag: String, day: Long): Boolean {
        val key = "n_$tag"
        if (sp.getLong(key, -1) == day) return false
        sp.edit { putLong(key, day) }
        return true
    }
}
