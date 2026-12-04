package com.breadnot.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import com.breadnot.app.ui.BreadNotRoot
import com.breadnot.app.ui.theme.BreadNotTheme
import com.breadnot.app.work.Notifier
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    /** Bildirime dokunulunca açılacak ekran. */
    private val pendingRoute = mutableStateOf<String?>(null)

    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingRoute.value = intent?.getStringExtra(Notifier.EXTRA_ROUTE)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifier.canNotify(this)) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            BreadNotTheme {
                BreadNotRoot(
                    pendingRoute = pendingRoute.value,
                    onRouteHandled = { pendingRoute.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(Notifier.EXTRA_ROUTE)?.let { pendingRoute.value = it }
    }

    override fun onResume() {
        super.onResume()
        // Uygulamaya her dönüşte kaçırılan günleri güncelle.
        val app = application as BreadNotApp
        app.appScope.launch {
            app.repo.reconcileStreaks()
        }
    }
}
