package com.breadnot.app.ui.goals

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.breadnot.app.data.Goal
import com.breadnot.app.data.Repository
import com.breadnot.app.domain.AppColors
import com.breadnot.app.domain.Fmt
import com.breadnot.app.domain.GoalView
import com.breadnot.app.domain.Goals
import com.breadnot.app.ui.EmptyHint
import com.breadnot.app.ui.ScreenTitle
import com.breadnot.app.ui.SectionCard
import com.breadnot.app.ui.appViewModel
import com.breadnot.app.ui.currentDay
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GoalsState(
    val goals: List<GoalView> = emptyList(),
    val today: LocalDate = LocalDate.now(),
    val loaded: Boolean = false,
)

/** Hedefler sekmesi ve hedef detayı için ortak ViewModel. */
class GoalsViewModel(private val repo: Repository) : ViewModel() {
    val state = combine(repo.observeGoalParts(), repo.observeHabits(), repo.observeLogs(), currentDay()) { p, habits, logs, today ->
        GoalsState(Goals.build(p.goals, p.entries, habits, logs, today), today, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GoalsState())

    /** Dolunca "🎉 Hedefi tamamladın mı?" sorulur. */
    val askComplete = MutableStateFlow<Goal?>(null)

    fun addAmount(goal: Goal, n: Int) = viewModelScope.launch {
        if (repo.addGoalAmount(goal, n)) askComplete.value = goal
    }
    fun setArchived(goal: Goal, archived: Boolean) = viewModelScope.launch { repo.setArchived(goal, archived) }
}

@Composable
fun GoalsScreen(onOpen: (Long) -> Unit, onSettings: () -> Unit) {
    val vm = appViewModel { GoalsViewModel(it) }
    val s by vm.state.collectAsStateWithLifecycle()
    var showArchive by rememberSaveable { mutableStateOf(false) }
    val active = s.goals.filter { !it.archived }
    val archived = s.goals.filter { it.archived }.sortedByDescending { it.goal.archivedDay }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(Modifier.padding(top = 8.dp, bottom = 4.dp)) {
                ScreenTitle("Hedefler", onSettings)
                if (active.isNotEmpty()) {
                    Text("${active.size} aktif hedef", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (s.loaded && active.isEmpty()) {
            item {
                EmptyHint(
                    "🎯", "Henüz hedef yok",
                    "Aşağıdaki “Hedef ekle” ile bir hedef koy. Son tarih, sayı ya da bağlı rutin eklemek isteğe bağlı.",
                )
            }
        }
        items(active, key = { it.goal.id }) { v -> GoalCard(v, s.today) { onOpen(v.goal.id) } }
        if (archived.isNotEmpty()) {
            item {
                TextButton(onClick = { showArchive = !showArchive }) {
                    Text("📦 Arşiv (${archived.size})  " + if (showArchive) "▲" else "▼")
                }
            }
            if (showArchive) items(archived, key = { it.goal.id }) { v -> GoalCard(v, s.today) { onOpen(v.goal.id) } }
        }
    }
}

/** Sade hedef kartı: sadece doldurulan alanlar görünür. */
@Composable
fun GoalCard(v: GoalView, today: LocalDate, onClick: () -> Unit) {
    SectionCard(Modifier.clickable(onClick = onClick), accent = if (v.archived) null else AppColors.goalColor) {
        Text("🎯 ${v.goal.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        goalLines(v, today).forEach {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        GoalProgress(v, barHeight = 6.dp)
    }
}

/** Sayılı hedefte tamamlanma çubuğu ve "%40 tamamlandı"; sağda isteğe bağlı ek yazı. */
@Composable
fun GoalProgress(v: GoalView, barHeight: Dp, trailing: String? = null) {
    val pct = v.percent ?: return
    val color = if (pct >= 100) AppColors.goodColor else AppColors.goalColor
    Spacer(Modifier.height(8.dp))
    LinearProgressIndicator(
        progress = { pct / 100f },
        color = color,
        trackColor = color.copy(alpha = 0.18f),
        drawStopIndicator = {},
        gapSize = 0.dp,
        modifier = Modifier.fillMaxWidth().height(barHeight).clip(CircleShape),
    )
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("%$pct tamamlandı", Modifier.weight(1f), color = color, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

fun goalLines(v: GoalView, today: LocalDate): List<String> = buildList {
    val g = v.goal
    when {
        g.archivedDay != null -> add("✅ ${Fmt.dayShort(LocalDate.ofEpochDay(g.archivedDay))} tamamlandı")
        g.dueDay != null -> add("📅 ${Fmt.dayShort(LocalDate.ofEpochDay(g.dueDay))} · ${Goals.dueText(g.dueDay, today)}")
    }
    if (g.target > 0) add("🔢 ${v.amount} / ${g.target} ${g.unit}".trimEnd())
    v.routines.forEach { (h, info) -> add("🔁 ${h.name} · 🔥 ${info.current} ${info.unit}") }
}

@Composable
fun CompleteGoalDialog(goal: Goal, onYes: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🎉 Hedefi tamamladın mı?") },
        text = { Text("“${goal.name}” için sayıya ulaştın. Evet dersen hedef arşive gider.") },
        confirmButton = { TextButton(onClick = { onYes(); onDismiss() }) { Text("Evet, tamamladım") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Henüz değil") } },
    )
}
