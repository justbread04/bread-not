package com.breadnot.app.data

import android.content.Context
import androidx.core.content.edit
import com.breadnot.app.domain.Palette
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Küçük ayarlar: seçili renk paletleri ve bildirim tekrarını önleme kayıtları. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("breadnot", Context.MODE_PRIVATE)

    init {
        // Kaldırılan özelliklerden (bütçe, not tekrarı) kalan ayarları temizle.
        val stale = listOf("budget", "n_review").filter(sp::contains)
        if (stale.isNotEmpty()) sp.edit { stale.forEach { remove(it) } }
    }

    private val light = MutableStateFlow(load(KEY_LIGHT, Palette.DEFAULT_LIGHT))
    private val dark = MutableStateFlow(load(KEY_DARK, Palette.DEFAULT_DARK))

    /** Açık ya da koyu tema için seçili palet. */
    fun palette(darkMode: Boolean): StateFlow<Palette> = (if (darkMode) dark else light).asStateFlow()

    fun setPalette(p: Palette) {
        sp.edit { putString(if (p.dark) KEY_DARK else KEY_LIGHT, p.name) }
        (if (p.dark) dark else light).value = p
    }

    private fun load(key: String, default: Palette): Palette =
        sp.getString(key, null)?.let { name -> Palette.entries.firstOrNull { it.name == name } } ?: default

    /** Aynı bildirimin aynı gün iki kez gönderilmesini engeller. */
    fun shouldNotify(tag: String, day: Long): Boolean {
        val key = "n_$tag"
        if (sp.getLong(key, -1) == day) return false
        sp.edit { putLong(key, day) }
        return true
    }

    private companion object {
        const val KEY_LIGHT = "palette_light"
        const val KEY_DARK = "palette_dark"
    }
}
