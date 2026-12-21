package com.breadnot.app.domain

import com.breadnot.app.data.Frequency
import com.breadnot.app.data.Habit
import com.breadnot.app.data.LogKind
import com.breadnot.app.data.Todo
import java.time.LocalDate
import java.time.LocalDateTime

/** Bildirim başlığı ve metni. */
data class ReminderText(val title: String, val text: String)

/**
 * "Saat kaçta yapacaksın?" hatırlatmaları: seçilen saatte iş hâlâ yapılmadıysa
 * işin adına göre yazılmış, her gün farklı bir cümleyle tek bildirim.
 */
object Reminders {

    /** İşin adından tahmin edilen tür; mesajın tonunu belirler. */
    private class Kind(val emoji: String, val keys: List<String>, val lines: List<String>)

    // Sıra önemli: "ödev" ders sayılmalı, "öde" (ödeme) değil.
    private val kinds = listOf(
        Kind(
            "🧠", listOf("ders", "çalış", "ödev", "ingilizce", "almanca", "sınav", "kurs", "dil", "kelime", "tekrar"),
            listOf(
                "Kısa bir oturum bile ileride büyük fark yaratır. 15 dakika ayır, gerisi gelir.",
                "Bugünün emeği yarının rahatlığı. Bir başlık bitir, yeter.",
                "Beynin taze, saat uygun. Haydi küçük bir adım at.",
            ),
        ),
        Kind(
            "💊", listOf("takviye", "vitamin", "ilaç", "hap", "omega", "kolajen", "magnezyum", "çinko", "demir", "probiyotik", "d3"),
            listOf(
                "Planladığın saat geçti, henüz işaretlemedin. Bir bardak suyla hemen halledebilirsin.",
                "Küçük bir alışkanlık, büyük bir iyilik. Şimdi alıp işaretlemek 10 saniye sürer.",
                "Vücudun bugün de buna güveniyor. Unutmadan şimdi halledelim mi?",
            ),
        ),
        Kind(
            "📚", listOf("kitap", "kitab", "oku", "sayfa", "roman"),
            listOf(
                "Kitabın seni bekliyor. 10 sayfa bile yeter.",
                "Bir fincan çay, birkaç sayfa: günün en güzel molası olabilir.",
                "Kaldığın yerden devam etmek için harika bir an.",
            ),
        ),
        Kind(
            "🏃", listOf("spor", "şınav", "koş", "yürü", "egzersiz", "antrenman", "yoga", "mekik", "plank", "gym", "salon", "esneme", "bisiklet"),
            listOf(
                "Vücudun hareket istiyor. Kısa bir set bile sayılır!",
                "Başlamak işin yarısı. Ayakkabılarını giy, gerisi kolay.",
                "5 dakikalık bir başlangıç, günün enerjisini değiştirir.",
            ),
        ),
        Kind(
            "💧", listOf("su", "suyu", "sıvı"),
            listOf(
                "Bir bardak su içip işaretlemeye ne dersin?",
                "Susuz kalma! Şimdi küçük bir mola ver, bir bardak su iç.",
            ),
        ),
        Kind(
            "🧘", listOf("meditasyon", "nefes", "dua", "namaz", "şükür", "günlük"),
            listOf(
                "Birkaç dakika kendine ayır. Sakinlik iyi gelecek.",
                "Derin bir nefes al; şimdi tam zamanı.",
            ),
        ),
        Kind(
            "📞", listOf("ara", "arama", "telefon", "mesaj", "mail", "e-posta"),
            listOf(
                "Kısa bir arama bile günü güzelleştirir. ☺️",
                "Şimdi halledersen aklında kalmaz. Bir dakikanı alır.",
            ),
        ),
        Kind(
            "💳", listOf("fatura", "öde", "ödeme", "kira", "aidat", "borç", "banka"),
            listOf(
                "Şimdi halledersen aklında kalmaz, içinin rahat eder.",
                "Son dakikaya kalmasın. Birkaç dokunuşla bitebilir.",
            ),
        ),
        Kind(
            "🧹", listOf("temizl", "çamaşır", "bulaşık", "topla", "süpür", "ütü", "düzenle"),
            listOf(
                "Biraz düzen, çok huzur. 10 dakikada bitirebilirsin.",
                "Sevdiğin bir şarkıyı aç, iş kendiliğinden biter.",
            ),
        ),
        Kind(
            "🌙", listOf("uyu", "uyumak", "yat", "uyku"),
            listOf(
                "Ekranı bırakma vakti. İyi bir uyku yarını güzelleştirir.",
                "Dinlenmeyi hak ettin. Erken yatmak için harika bir an.",
            ),
        ),
    )

    private val general = listOf(
        "Planladığın saat geldi, henüz işaretlemedin. Şimdi halledelim mi?",
        "Küçük bir adım bile ilerlemedir. Hâlâ vaktin var!",
        "Unutmuş olabilirsin diye hatırlatıyorum. Bitince işaretlemeyi unutma. 🍞",
    )

    private val titles = listOf("%s seni bekliyor", "%s için hâlâ vakit var", "%s: unutmadın, değil mi?")

    private fun kindOf(name: String): Kind? {
        val words = name.lowercase(TR).split(Regex("[^\\p{L}\\d-]+")).filter { it.isNotBlank() }
        return kinds.firstOrNull { k ->
            words.any { w -> k.keys.any { key -> if (key.length <= 3) w == key || w == "${key}yu" else w.startsWith(key) } }
        }
    }

    /**
     * [name] için mesaj. [seed] (iş kimliği) ve [day] her gün farklı cümle seçer.
     * [streak] > 0 ise rutinin serisi hatırlatılır.
     */
    fun message(name: String, emoji: String?, seed: Long, day: Long, streak: Int = 0, streakUnit: String = "gün"): ReminderText {
        val kind = kindOf(name)
        val icon = kind?.emoji ?: emoji?.takeIf { it.isNotBlank() && it != "🔥" } ?: "⏰"
        val lines = kind?.lines ?: general
        val i = Math.floorMod(seed * 7 + day, lines.size.toLong()).toInt()
        val t = Math.floorMod(seed + day, titles.size.toLong()).toInt()
        val suffix = if (streakUnit == "hafta") "haftalık" else "günlük"
        val streakLine = if (streak > 0) " $streak $suffix serin devam etsin. 🔥" else ""
        return ReminderText("$icon ${titles[t].format(name.trim())}", lines[i] + streakLine)
    }

    /** Görev bugün hatırlatılmalı mı: saati var, başladı ve bugün için bitmedi. */
    fun todoPending(t: Todo, today: LocalDate): Boolean =
        t.reminderMinute != null && t.startDay <= today.toEpochDay() && !Todos.doneForToday(t, today)

    /** Rutin bugün hatırlatılmalı mı: saati var, bugün planlı ve yapılmadı. */
    fun habitPending(h: Habit, logs: Map<Long, LogKind>, today: LocalDate): Boolean {
        if (h.reminderMinute == null) return false
        val info = Streaks.compute(h, logs, today)
        if (info.doneToday || !info.scheduledToday) return false
        return !(h.frequency == Frequency.WEEKLY && info.doneThisWeek >= h.timesPerWeek)
    }

    /** Verilen dakikalardan [now]'dan sonraki ilk saat (bugün geçtiyse yarın). Hiç yoksa null. */
    fun nextTrigger(minutes: Collection<Int>, now: LocalDateTime): LocalDateTime? =
        minutes.distinct().map { m ->
            val at = now.toLocalDate().atTime(m / 60, m % 60)
            if (at.isAfter(now)) at else at.plusDays(1)
        }.minOrNull()
}
