package com.breadnot.app

import android.app.Application
import com.breadnot.app.data.AppDatabase
import com.breadnot.app.data.Prefs
import com.breadnot.app.data.Repository
import com.breadnot.app.work.CheckWorker
import com.breadnot.app.work.Notifier
import com.breadnot.app.work.ReminderAlarm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class BreadNotApp : Application() {
    lateinit var repo: Repository
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        repo = Repository(AppDatabase.create(this), Prefs(this))
        Notifier.createChannels(this)
        // Kaçırılan günler MainActivity.onResume ve CheckWorker'da güncellenir.
        CheckWorker.schedule(this)
        // Bir iş eklenince, saati değişince ya da bitince hatırlatma alarmı yeniden kurulur.
        appScope.launch {
            combine(repo.observeTodos(), repo.observeHabits()) { todos, habits ->
                todos.filter { !it.done }.mapNotNull { it.reminderMinute } + habits.mapNotNull { it.reminderMinute }
            }.distinctUntilChanged().collect { ReminderAlarm.schedule(this@BreadNotApp, it) }
        }
    }
}
