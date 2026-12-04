package com.breadnot.app.ui.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.breadnot.app.data.Goal
import com.breadnot.app.domain.Fmt
import com.breadnot.app.ui.ConfirmDialog
import com.breadnot.app.ui.repository
import com.breadnot.app.ui.today.Hint
import com.breadnot.app.ui.today.Label
import com.breadnot.app.ui.today.UnitChips
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Hedef ekleme/düzenleme. Zorunlu olan tek şey ad; son tarih, sayı ve bağlı rutinler isteğe bağlı.
 * Adımlar hedefin detayında eklenir.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GoalSheet(goal: Goal?, onDismiss: () -> Unit, onSaved: (id: Long, message: String) -> Unit) {
    val repo = repository()
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val habits by repo.observeHabits().collectAsState(initial = emptyList())

    var name by remember { mutableStateOf(goal?.name ?: "") }
    var due by remember { mutableStateOf(goal?.dueDay?.let(LocalDate::ofEpochDay)) }
    var pickDate by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf(goal?.target?.takeIf { it > 0 }?.toString() ?: "") }
    var unit by remember { mutableStateOf(goal?.unit ?: "") }
    /** null = henüz kullanıcı dokunmadı; o zaman kayıttaki bağlantılar geçerli. */
    var picked by remember { mutableStateOf<Set<Long>?>(null) }
    val linked = picked ?: habits.filter { goal != null && it.goalId == goal.id }.map { it.id }.toSet()
    var confirmDelete by remember { mutableStateOf(false) }

    fun save() = scope.launch {
        val base = goal ?: Goal(name = "", createdDay = 0)
        val n = target.toIntOrNull()?.takeIf { it > 0 } ?: 0
        val id = repo.saveGoal(
            base.copy(name = name, dueDay = due?.toEpochDay(), target = n, unit = if (n > 0) unit else ""),
            linked,
        )
        onSaved(id, if (goal == null) "🎯 Hedef eklendi" else "Kaydedildi")
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 24.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (goal == null) "Hedef ekle" else "Hedefi düzenle",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                )
                if (goal != null) TextButton(onClick = { confirmDelete = true }) { Text("Sil") }
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                label = { Text("Hedefin adı") },
                placeholder = { Text("ör. İngilizce B2, 4 kitap bitir") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Hint("Aşağıdakiler isteğe bağlı. Doldurmadığın alan kartta hiç görünmez.")

            // ---- Son tarih ----
            Label("📅 Son tarih")
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { pickDate = true }) {
                    Text(due?.let { Fmt.dayLong(it) } ?: "Tarih seç")
                }
                if (due != null) TextButton(onClick = { due = null }) { Text("Kaldır") }
            }

            // ---- Sayı ----
            Label("🔢 Sayı")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it.filter(Char::isDigit).take(7) },
                    label = { Text("Hedef sayı") },
                    placeholder = { Text("ör. 300") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it.take(15) },
                    label = { Text("Birim") },
                    placeholder = { Text("sayfa, TL…") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            UnitChips(unit) { unit = it }
            Hint("Kartta “120 / 300 sayfa” diye görünür. Hedefin detayından “+ Ekle” ile girersin.")

            // ---- Bağlı rutinler ----
            Label("🔁 Bağlı rutin")
            if (habits.isEmpty()) {
                Hint("Henüz rutinin yok. Bugün ekranında Ekle → 🔁 Tekrarlı ile ekleyip sonra buradan bağlayabilirsin.")
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    habits.forEach { h ->
                        FilterChip(
                            selected = h.id in linked,
                            onClick = { picked = if (h.id in linked) linked - h.id else linked + h.id },
                            label = { Text(h.name) },
                        )
                    }
                }
                Hint("Bağladığın rutinin serisi 🔥 hedefin kartında görünür.")
            }

            Button(
                onClick = { save() },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(if (goal == null) "Hedefi ekle" else "Kaydet", fontSize = 16.sp) }
        }
    }

    if (pickDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (due ?: today.plusMonths(1)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isBefore(today)
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { due = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    pickDate = false
                }) { Text("Tamam") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Vazgeç") } },
        ) { DatePicker(state) }
    }

    if (confirmDelete && goal != null) {
        ConfirmDialog(
            title = "Hedef silinsin mi?",
            text = "“${goal.name}”, adımları ve girilen sayılar silinecek. Bağlı rutinler ve serileri kalır.",
            onConfirm = {
                scope.launch {
                    repo.deleteGoal(goal)
                    onSaved(goal.id, "🗑️ Hedef silindi")
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}
