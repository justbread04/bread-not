package com.breadnot.app.data

import android.content.Context
import androidx.core.content.edit

/** Küçük ayarlar: bildirim tekrarını önleme kayıtları. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("breadnot", Context.MODE_PRIVATE)

    init {
        // Kaldırılan özelliklerden (bütçe, not tekrarı) kalan ayarları temizle.
        val stale = listOf("budget", "n_review").filter(sp::contains)
        if (stale.isNotEmpty()) sp.edit { stale.forEach { remove(it) } }
    }

    /** Aynı bildirimin aynı gün iki kez gönderilmesini engeller. */
    fun shouldNotify(tag: String, day: Long): Boolean {
        val key = "n_$tag"
        if (sp.getLong(key, -1) == day) return false
        sp.edit { putLong(key, day) }
        return true
    }
}
