package com.breadnot.app.ui.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.breadnot.app.data.Goal
import com.breadnot.app.domain.AppColors
import com.breadnot.app.domain.Fmt
import com.breadnot.app.domain.Goals
import com.breadnot.app.ui.Hint
import com.breadnot.app.ui.SectionCard
import com.breadnot.app.ui.appViewModel
import com.breadnot.app.ui.today.AmountDialog
import com.breadnot.app.ui.today.StreakFlame
import com.breadnot.app.ui.today.frequencyText
import java.time.LocalDate

@Composable
fun GoalDetailScreen(goalId: Long, onBack: () -> Unit, onEdit: (Goal) -> Unit) {
    val vm = appViewModel { GoalsViewModel(it) }
    val s by vm.state.collectAsStateWithLifecycle()
    val ask by vm.askComplete.collectAsStateWithLifecycle()
    val v = s.goals.firstOrNull { it.goal.id == goalId }
    if (v == null) {
        // Hedef silindiyse listeye dön.
        if (s.loaded) LaunchedEffect(Unit) { onBack() }
        return
    }
    val g = v.goal
    val today = s.today
    var addAmount by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("← Hedefler") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { onEdit(g) }) { Text("Düzenle") }
            }
            Text("🎯 ${g.name}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            val sub = when {
                g.archivedDay != null -> "✅ Tamamlandı · ${Fmt.dayShort(LocalDate.ofEpochDay(g.archivedDay))}"
                g.dueDay != null -> "📅 Son tarih ${Fmt.dayLong(LocalDate.ofEpochDay(g.dueDay))} · ${Goals.dueText(g.dueDay, today)}"
                else -> null
            }
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // ---- Sayı ----
        if (g.target > 0) {
            item {
                SectionCard(accent = AppColors.goalColor) {
                    Text("🔢 Sayı", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${v.amount} / ${g.target} ${g.unit}".trimEnd(),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        if (!v.archived) Button(onClick = { addAmount = true }) { Text("+ Ekle") }
                    }
                    val left = g.target - v.amount
                    GoalProgress(v, barHeight = 10.dp, trailing = if (left > 0) "$left kaldı" else null)
                }
            }
        }

        // ---- Bağlı rutinler ----
        if (v.routines.isNotEmpty()) {
            item {
                SectionCard(accent = AppColors.habitColor) {
                    Text("🔁 Bağlı rutinler", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    v.routines.forEach { (h, info) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(h.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(
                                    h.frequencyText() + if (info.doneToday) " · bugün yapıldı ✓" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StreakFlame(info)
                        }
                    }
                    Hint(
                        "Rutini her gün Bugün ekranından işaretlersin.",
                    )
                }
            }
        }

        if (!v.archived && g.target == 0 && v.routines.isEmpty()) {
            item {
                Text(
                    "İstersen “Düzenle”den son tarih, sayı (ör. 300 sayfa) ya da bağlı bir rutin ekleyebilirsin.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Hedef bittiğinde (sayısı olmasa da) elle arşive kaldırılır.
        if (!v.archived) {
            item {
                OutlinedButton(onClick = { vm.setArchived(g, true) }, modifier = Modifier.fillMaxWidth()) {
                    Text("🎉 Tamamladım, arşive kaldır")
                }
            }
        }
        if (v.archived) {
            item {
                OutlinedButton(onClick = { vm.setArchived(g, false) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Arşivden çıkar")
                }
            }
        }
    }

    if (addAmount) {
        AmountDialog(
            title = g.name,
            question = "Kaç ${g.unit.ifBlank { "tane" }} ekleyelim? (${v.amount} / ${g.target})",
            unit = g.unit,
            initial = 0,
            onSave = { addAmount = false; vm.addAmount(g, it) },
            onDismiss = { addAmount = false },
        )
    }
    ask?.let { goal ->
        CompleteGoalDialog(goal, onYes = { vm.setArchived(goal, true) }, onDismiss = { vm.askComplete.value = null })
    }
}
