package com.breadnot.app.work

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.breadnot.app.BreadNotApp
import com.breadnot.app.data.Repository
import com.breadnot.app.domain.Reminders
import com.breadnot.app.domain.Streaks
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.launch

/**
 * "Saat kaçta yapacaksın?" hatırlatmaları. Tek bir tam saatli alarm, sıradaki
 * hatırlatma saatine kurulur; çalınca o an zamanı gelmiş ve yapılmamış işler
 * bildirilir, alarm bir sonrakine kurulur. CheckWorker da 15 dakikada bir aynı
 * kontrolü yapar (alarm kaçarsa yedek).
 */
object ReminderAlarm {

    /** Zamanı gelmiş, bugün henüz yapılmamış ve bugün bildirilmemiş işler için birer bildirim. */
    suspend fun notifyDue(context: Context, repo: Repository, now: LocalDateTime = LocalDateTime.now()) {
        val today = now.toLocalDate()
        val day = today.toEpochDay()
        val minute = now.hour * 60 + now.minute
        val prefs = repo.prefs

        for ((h, logs) in repo.habitsWithLogs()) {
            val at = h.reminderMinute ?: continue
            if (minute < at || !Reminders.habitPending(h, logs, today)) continue
            if (!prefs.shouldNotify("remind_${h.id}", day)) continue
            val info = Streaks.compute(h, logs, today)
            val m = Reminders.message(h.name, h.emoji, h.id, day, info.current, info.unit)
            Notifier.show(context, (1000 + h.id).toInt(), Notifier.CH_HABITS, m.title, m.text, "today")
        }
        for (t in repo.openTodos()) {
            val at = t.reminderMinute ?: continue
            if (minute < at || !Reminders.todoPending(t, today)) continue
            if (!prefs.shouldNotify("remind_todo_${t.id}", day)) continue
            val m = Reminders.message(t.text, null, t.id, day)
            Notifier.show(context, (100_000 + t.id).toInt(), Notifier.CH_HABITS, m.title, m.text, "today")
        }
    }

    /** Alarmı sıradaki hatırlatma saatine kurar (hatırlatma yoksa iptal eder). */
    suspend fun reschedule(context: Context, repo: Repository) {
        val minutes = repo.habitsWithLogs().mapNotNull { it.first.reminderMinute } +
            repo.openTodos().mapNotNull { it.reminderMinute }
        schedule(context, minutes)
    }

    fun schedule(context: Context, minutes: Collection<Int>) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            context, 0, Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val next = Reminders.nextTrigger(minutes, LocalDateTime.now())
        if (next == null) {
            am.cancel(pi)
            return
        }
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            // Tam saat izni yoksa Android birkaç dakika kaydırabilir.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }
}

/** Alarm çalınca, telefon açılınca ya da saat değişince: bildir ve sonraki alarmı kur. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as BreadNotApp
        val pending = goAsync()
        app.appScope.launch {
            try {
                ReminderAlarm.notifyDue(app, app.repo)
                ReminderAlarm.reschedule(app, app.repo)
            } finally {
                pending.finish()
            }
        }
    }
}
