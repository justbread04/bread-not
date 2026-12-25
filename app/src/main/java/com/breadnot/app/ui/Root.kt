package com.breadnot.app.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.breadnot.app.data.Goal
import com.breadnot.app.ui.goals.GoalDetailScreen
import com.breadnot.app.ui.goals.GoalSheet
import com.breadnot.app.ui.goals.GoalsScreen
import com.breadnot.app.ui.settings.SettingsScreen
import com.breadnot.app.ui.summary.ChainScreen
import com.breadnot.app.ui.summary.SummaryScreen
import com.breadnot.app.ui.today.AddSheet
import com.breadnot.app.ui.today.AddTarget
import com.breadnot.app.ui.today.TodayScreen
import kotlinx.coroutines.launch

private data class GoalEdit(val goal: Goal?)

private data class Tab(val route: String, val emoji: String, val label: String)

private val tabs = listOf(
    Tab("today", "🏠", "Bugün"),
    Tab("goals", "🎯", "Hedefler"),
    Tab("summary", "📊", "Özet"),
)

@Composable
fun BreadNotRoot(pendingRoute: String?, onRouteHandled: () -> Unit) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var sheet by remember { mutableStateOf<AddTarget?>(null) }
    var goalSheet by remember { mutableStateOf<GoalEdit?>(null) }
    val openGoal: (Long) -> Unit = { nav.navigate("goal/$it") { launchSingleTop = true } }
    val openSettings = { nav.navigate("settings") { launchSingleTop = true } }

    LaunchedEffect(pendingRoute) {
        if (pendingRoute != null) {
            nav.goTab(if (tabs.any { it.route == pendingRoute }) pendingRoute else "today")
            onRouteHandled()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = route == tab.route || (tab.route == "goals" && route == "goal/{id}") ||
                            (tab.route == "summary" && route == "chain"),
                        onClick = {
                            // Ayarlar ve Zincirim sekmenin kayıtlı durumuna girmesin; yoksa sekmeye dönünce yine onlar açılır.
                            if (route == "settings" || route == "chain") nav.popBackStack()
                            nav.goTab(tab.route)
                        },
                        icon = { Text(tab.emoji, fontSize = 20.sp) },
                        label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    )
                }
            }
        },
        floatingActionButton = {
            when (route) {
                "today" -> ExtendedFloatingActionButton(
                    onClick = { sheet = AddTarget.New },
                    text = { Text("Ekle") },
                    icon = { Text("＋", fontSize = 20.sp) },
                )
                "goals" -> ExtendedFloatingActionButton(
                    onClick = { goalSheet = GoalEdit(null) },
                    text = { Text("Hedef ekle") },
                    icon = { Text("🎯", fontSize = 20.sp) },
                )
            }
        },
    ) { padding ->
        NavHost(
            nav,
            startDestination = "today",
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable("today") {
                TodayScreen(
                    onEdit = { sheet = it },
                    onSettings = openSettings,
                    onUndoable = { msg, undo ->
                        scope.launch {
                            val result = snackbar.showSnackbar(msg, actionLabel = "Geri al", duration = SnackbarDuration.Short)
                            if (result == SnackbarResult.ActionPerformed) undo()
                        }
                    },
                )
            }
            composable("goals") { GoalsScreen(onOpen = openGoal, onSettings = openSettings) }
            composable("goal/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                GoalDetailScreen(
                    goalId = entry.arguments?.getLong("id") ?: 0L,
                    onBack = { nav.popBackStack() },
                    onEdit = { goalSheet = GoalEdit(it) },
                )
            }
            composable("summary") { SummaryScreen(onSettings = openSettings, onChain = { nav.navigate("chain") { launchSingleTop = true } }) }
            composable("chain") { ChainScreen(onBack = { nav.popBackStack() }) }
            composable("settings") { SettingsScreen(onBack = { nav.popBackStack() }) }
        }
    }

    sheet?.let { target ->
        AddSheet(
            target = target,
            onDismiss = { sheet = null },
            onSaved = { msg ->
                sheet = null
                scope.launch { snackbar.showSnackbar(msg) }
            },
        )
    }

    goalSheet?.let { edit ->
        GoalSheet(
            goal = edit.goal,
            onDismiss = { goalSheet = null },
            onSaved = { id, msg ->
                goalSheet = null
                if (edit.goal == null) openGoal(id)
                scope.launch { snackbar.showSnackbar(msg) }
            },
        )
    }
}

fun NavHostController.goTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
