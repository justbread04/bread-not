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

object ReminderAlarm {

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
            val m = Reminders.message(h.name, h.emoji, h.id, day, info.current)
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
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }
}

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
