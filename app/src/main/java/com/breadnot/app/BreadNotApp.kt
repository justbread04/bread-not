package com.breadnot.app

import android.app.Application
import com.breadnot.app.data.AppDatabase
import com.breadnot.app.data.Prefs
import com.breadnot.app.data.Repository
import com.breadnot.app.work.CheckWorker
import com.breadnot.app.work.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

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
    }
}
