package com.breadnot.app

import com.breadnot.app.data.Frequency
import com.breadnot.app.data.Habit
import com.breadnot.app.data.LogKind
import com.breadnot.app.data.Todo
import com.breadnot.app.domain.Reminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class RemindersTest {
    private val today = LocalDate.of(2026, 12, 21)
    private val day = today.toEpochDay()

    @Test fun messageMatchesKind() {
        assertTrue(Reminders.message("Omega-3 al", null, 1, day).title.startsWith("💊"))
        assertTrue(Reminders.message("Kitap oku", "🔥", 2, day).title.startsWith("📚"))
        assertTrue(Reminders.message("Annemi ara", null, 3, day).title.startsWith("📞"))
        assertTrue(Reminders.message("Faturayı öde", null, 4, day).title.startsWith("💳"))
        // "ödev" ödeme değil, ders sayılır.
        assertTrue(Reminders.message("Matematik ödevi", null, 5, day).title.startsWith("🧠"))
        // Tanınmayan işte rutinin kendi emojisi, o da yoksa ⏰.
        assertTrue(Reminders.message("Bitki sula", "🌱", 6, day).title.startsWith("🌱"))
        assertTrue(Reminders.message("Proje sunumu", null, 7, day).title.startsWith("⏰"))
        assertTrue(Reminders.message("Proje sunumu", null, 7, day).title.contains("Proje sunumu"))
    }

    @Test fun messageChangesDayToDayAndMentionsStreak() {
        val a = Reminders.message("Omega-3", null, 1, day)
        val b = Reminders.message("Omega-3", null, 1, day + 1)
        assertNotEquals(a, b)
        assertTrue(Reminders.message("Kitap oku", null, 2, day, streak = 6).text.endsWith("6 günlük serin devam etsin. 🔥"))
        assertTrue(Reminders.message("Koşu", null, 2, day, streak = 3, streakUnit = "hafta").text.contains("3 haftalık serin"))
    }

    @Test fun nextTriggerPicksSoonestLaterTime() {
        val now = LocalDateTime.of(2026, 12, 21, 10, 0)
        assertEquals(LocalDateTime.of(2026, 12, 21, 18, 0), Reminders.nextTrigger(listOf(540, 1080), now))
        // Bugünküler geçtiyse yarının ilki; tam şu an olan da yarına kayar.
        assertEquals(LocalDateTime.of(2026, 12, 22, 9, 0), Reminders.nextTrigger(listOf(540, 600), now))
        assertNull(Reminders.nextTrigger(emptyList(), now))
    }

    @Test fun todoPendingUntilDone() {
        val t = Todo(text = "Faturayı öde", createdAt = 0, reminderMinute = 600)
        assertTrue(Reminders.todoPending(t, today))
        assertFalse(Reminders.todoPending(t.copy(done = true, doneDay = day), today))
        assertFalse(Reminders.todoPending(t.copy(startDay = day + 3), today))
        assertFalse(Reminders.todoPending(t.copy(reminderMinute = null), today))
    }

    @Test fun habitPendingOnlyWhenScheduledAndNotDone() {
        val h = Habit(id = 1, name = "Omega-3", reminderMinute = 540, createdDay = day - 10, lastReconciledDay = day - 1)
        assertTrue(Reminders.habitPending(h, emptyMap(), today))
        assertFalse(Reminders.habitPending(h, mapOf(day to LogKind.DONE), today))
        // Pazartesi değil sadece Salı planlı.
        assertFalse(Reminders.habitPending(h.copy(frequency = Frequency.DAYS, daysMask = 0b10), emptyMap(), today))
        val weekly = h.copy(frequency = Frequency.WEEKLY, timesPerWeek = 1)
        assertFalse(Reminders.habitPending(weekly, mapOf(day - 0 to LogKind.DONE), today))
    }
}
