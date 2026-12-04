package com.breadnot.app.ui.goals

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.breadnot.app.data.Goal
import com.breadnot.app.data.GoalStep
import com.breadnot.app.domain.AppColors
import com.breadnot.app.domain.Fmt
import com.breadnot.app.domain.Goals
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
    var newStep by rememberSaveable { mutableStateOf("") }
    var addAmount by remember { mutableStateOf(false) }

    fun submitStep() {
        if (newStep.isNotBlank()) vm.addStep(g.id, newStep)
        newStep = ""
    }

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

        // ---- Adımlar ----
        item {
            SectionCard(accent = AppColors.goalColor) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("☑ Adımlar", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (v.steps.isNotEmpty()) Text("${v.stepsDone}/${v.steps.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                v.steps.forEach { st ->
                    StepRow(
                        st, today, editable = !v.archived,
                        onToggle = { vm.toggleStep(st, g) },
                        onPick = { vm.pickToday(st) },
                        onDelete = { vm.deleteStep(st) },
                    )
                }
                if (!v.archived) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newStep,
                            onValueChange = { newStep = it.take(80) },
                            placeholder = { Text("Yeni adım, ör. Kurs seç") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitStep() }),
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { submitStep() }, enabled = newStep.isNotBlank()) { Text("Ekle") }
                    }
                    Text(
                        "📌 Bugün dediğin adım Bugün ekranına düşer, bitirene kadar orada kalır.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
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
                    Text(
                        "Rutini her gün Bugün ekranından işaretlersin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (!v.archived && v.steps.isEmpty() && g.target == 0 && v.routines.isEmpty()) {
            item {
                Text(
                    "İstersen “Düzenle”den son tarih, sayı (ör. 300 sayfa) ya da bağlı bir rutin ekleyebilirsin.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Daha önce "Henüz değil" denmiş ama hedef tamam görünüyorsa elle arşivlenebilir.
        if (!v.archived && v.complete) {
            item {
                OutlinedButton(onClick = { vm.setArchived(g, true) }, modifier = Modifier.fillMaxWidth()) {
                    Text("🎉 Tamamlandı, arşive kaldır")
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

@Composable
private fun StepRow(
    st: GoalStep,
    today: LocalDate,
    editable: Boolean,
    onToggle: () -> Unit,
    onPick: () -> Unit,
    onDelete: () -> Unit,
) {
    val picked = st.todayDay != null && st.todayDay <= today.toEpochDay()
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        StepCheck(st.done, enabled = editable, onClick = onToggle)
        Spacer(Modifier.width(12.dp))
        Text(
            st.text,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            textDecoration = if (st.done) TextDecoration.LineThrough else null,
            color = if (st.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        if (editable && !st.done) {
            FilterChip(selected = picked, onClick = onPick, label = { Text(if (picked) "📌 Bugün" else "Bugün yap") })
        }
        if (editable) TextButton(onClick = onDelete) { Text("✕", color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Adım işaret dairesi (Bugün ekranında da kullanılır). */
@Composable
fun StepCheck(done: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val bg by animateColorAsState(if (done) AppColors.goalColor else Color.Transparent, label = "step")
    Box(
        Modifier.size(32.dp).clip(CircleShape).background(bg, CircleShape).border(2.dp, AppColors.goalColor, CircleShape)
            .clickable(enabled = enabled) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        if (done) Text("✓", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}
