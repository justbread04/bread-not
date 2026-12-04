package com.breadnot.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.breadnot.app.BreadNotApp
import com.breadnot.app.data.Frequency
import com.breadnot.app.domain.Goals
import com.breadnot.app.domain.Streaks
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * 15 dakikada bir çalışır:
 *  - kaçırılan günlere dondurma hakkı uygular
 *  - görev hatırlatmaları, akşam "serin bozulmak üzere" uyarısı
 *  - pazar akşamı haftalık özet (duran hedefler dahil)
 */
class CheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as BreadNotApp
        val repo = app.repo
        val prefs = repo.prefs
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val dayKey = today.toEpochDay()
        val minute = now.hour * 60 + now.minute

        repo.reconcileStreaks(today)

        for ((habit, logs) in repo.habitsWithLogs()) {
            val info = Streaks.compute(habit, logs, today)
            if (info.doneToday) continue
            if (habit.frequency == Frequency.WEEKLY && info.doneThisWeek >= habit.timesPerWeek) continue
            if (!info.scheduledToday) continue

            val reminder = habit.reminderMinute
            if (reminder != null && minute >= reminder && prefs.shouldNotify("remind_${habit.id}", dayKey)) {
                Notifier.show(
                    applicationContext, (1000 + habit.id).toInt(), Notifier.CH_HABITS,
                    "${habit.emoji} ${habit.name}",
                    if (info.current > 0) "Zamanı geldi! ${info.current} ${info.unit}lük serin devam etsin."
                    else "Zamanı geldi! Bugün yeni bir seriye başla.",
                    "today",
                )
            }
            if (!info.weekly && info.current > 0 && now.hour >= 21 &&
                prefs.shouldNotify("warn_${habit.id}", dayKey)
            ) {
                Notifier.show(
                    applicationContext, (2000 + habit.id).toInt(), Notifier.CH_HABITS,
                    "🔥 Serin bozulmak üzere",
                    "${habit.emoji} ${habit.name}: ${info.current} günlük serini kaybetme, gün bitmeden işaretle.",
                    "today",
                )
            }
        }

        if (today.dayOfWeek == DayOfWeek.SUNDAY && now.hour >= 19 && prefs.shouldNotify("weekly", dayKey)) {
            val stalled = repo.goalViews(today).filter { Goals.stalledDays(it, today) != null }.map { it.goal.name }
            Notifier.show(
                applicationContext, 4000, Notifier.CH_SUMMARY,
                "📊 Haftalık özetin hazır",
                "Bu hafta kaç görev bitirdin, rutinlerin nasıl gitti? Bir göz at." +
                    if (stalled.isEmpty()) "" else "\n⏸ Duran hedef: ${stalled.joinToString(", ")}. Bu hafta küçük bir adım at.",
                "summary",
            )
        }
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<CheckWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork("breadnot-check", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
