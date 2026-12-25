package com.breadnot.app.ui.today

import androidx.compose.foundation.background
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import com.breadnot.app.data.Frequency
import com.breadnot.app.data.Habit
import com.breadnot.app.data.Todo
import com.breadnot.app.domain.Fmt
import com.breadnot.app.domain.Reminders
import com.breadnot.app.ui.ConfirmDialog
import com.breadnot.app.ui.DayPickerDialog
import com.breadnot.app.ui.Hint
import com.breadnot.app.ui.Label
import com.breadnot.app.ui.repository
import java.time.LocalDate
import kotlinx.coroutines.launch

sealed interface AddTarget {
    data object New : AddTarget
    data class EditTodo(val todo: Todo) : AddTarget
    data class EditHabit(val habit: Habit) : AddTarget
}

private enum class When(val label: String) {
    TODAY("📌 Bugün"),
    SOON("⏳ Birkaç gün içinde"),
    LATER("📅 İleri tarih"),
    NO_DATE("🎯 Tarihsiz"),
    REPEAT("🔁 Tekrarlı"),
}

private enum class Track(val label: String) {
    CHECK("✔ Bitti işareti"),
    DAILY_AMOUNT("🔢 Günlük miktar"),
    TOTAL("📈 Toplam hedef"),
}

private fun When.tracks(): List<Track> =
    if (this == When.REPEAT) listOf(Track.CHECK, Track.DAILY_AMOUNT) else listOf(Track.CHECK, Track.TOTAL)

private fun quotaHint(goal: Int?, done: Int, w: When, todayKey: Long, soonDays: Int, laterDay: LocalDate, unit: String): String? {
    val n = goal ?: return null
    val due = when (w) {
        When.TODAY -> todayKey
        When.SOON -> todayKey + soonDays
        When.LATER -> laterDay.toEpochDay()
        else -> return null
    }
    val days = (due - todayKey + 1).toInt()
    val left = n - done
    if (left <= 0 || days <= 1) return null
    return " Günde ~${(left + days - 1) / days} ${unit.ifBlank { "birim" }} ($days gün)."
}

private val units = listOf("sayfa", "dakika", "km", "tekrar", "bölüm")

private val quickTimes = listOf(480, 540, 720, 1080, 1260)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddSheet(target: AddTarget, onDismiss: () -> Unit, onSaved: (String) -> Unit) {
    val repo = repository()
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val todayKey = today.toEpochDay()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val todo = (target as? AddTarget.EditTodo)?.todo
    val habit = (target as? AddTarget.EditHabit)?.habit

    var text by remember { mutableStateOf(todo?.text ?: habit?.name ?: "") }
    var whenMode by remember {
        mutableStateOf(
            when {
                habit != null -> When.REPEAT
                todo == null -> When.TODAY
                todo.startDay > todayKey -> When.LATER
                todo.dueDay == null -> When.NO_DATE
                todo.dueDay <= todayKey -> When.TODAY
                todo.isProgress && todo.dueDay > todayKey + 7 -> When.LATER
                else -> When.SOON
            }
        )
    }
    /** Düzenlemede "ne zaman" değişmediyse görevin tarihleri olduğu gibi kalır (gecikmiş görev gecikmiş kalır). */
    var whenTouched by remember { mutableStateOf(false) }
    var soonDays by remember {
        mutableIntStateOf(todo?.dueDay?.let { (it - todayKey).toInt() }?.takeIf { it > 0 } ?: 2)
    }
    var laterDay by remember {
        mutableStateOf(
            (todo?.startDay?.takeIf { it > todayKey } ?: todo?.takeIf { it.isProgress }?.dueDay?.takeIf { it > todayKey })
                ?.let(LocalDate::ofEpochDay) ?: today.plusDays(7)
        )
    }
    var pickDate by remember { mutableStateOf(false) }

    var frequency by remember { mutableStateOf(habit?.frequency ?: Frequency.DAILY) }
    var daysMask by remember { mutableIntStateOf(habit?.daysMask?.takeIf { habit.frequency == Frequency.DAYS } ?: 0b0011111) }
    var times by remember { mutableIntStateOf(habit?.timesPerWeek ?: 4) }
    var interval by remember { mutableIntStateOf(habit?.intervalDays?.coerceAtLeast(2) ?: 2) }
    var reminder by remember { mutableStateOf(habit?.reminderMinute ?: todo?.reminderMinute) }
    val groups by repo.observeGroups().collectAsState(emptyList())
    var groupId by remember { mutableStateOf(habit?.groupId) }
    var newGroup by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }

    var track by remember {
        mutableStateOf(
            when {
                habit != null && habit.unit.isNotBlank() -> Track.DAILY_AMOUNT
                todo != null && todo.isProgress -> Track.TOTAL
                else -> Track.CHECK
            }
        )
    }
    var unit by remember { mutableStateOf(habit?.unit ?: todo?.unit ?: "") }
    var goal by remember { mutableStateOf(todo?.target?.takeIf { it > 0 }?.toString() ?: "") }
    var minutes by remember { mutableStateOf(habit?.minutes?.takeIf { it > 0 }?.toString() ?: "") }
    val pastEdits = remember { mutableStateMapOf<Long, Int?>() }
    var pause by remember { mutableStateOf<PauseChoice>(PauseChoice.Keep) }
    val logs by repo.observeLogs().collectAsState(emptyMap())
    var confirmDelete by remember { mutableStateOf(false) }

    val goalN = goal.toIntOrNull()?.takeIf { it > 0 }
    val valid = text.isNotBlank() &&
        (track == Track.CHECK || unit.isNotBlank()) &&
        (track != Track.TOTAL || goalN != null) &&
        (whenMode != When.REPEAT || frequency != Frequency.DAYS || daysMask != 0)

    fun save() = scope.launch {
        if (whenMode == When.REPEAT) {
            val base = habit?.let { pause.applyTo(it, today) } ?: Habit(name = "", createdDay = 0)
            repo.saveHabit(
                base.copy(
                    name = text.trim(),
                    frequency = frequency,
                    daysMask = if (frequency == Frequency.DAYS) daysMask else 0b1111111,
                    timesPerWeek = times,
                    intervalDays = if (frequency == Frequency.INTERVAL) interval else 1,
                    reminderMinute = reminder,
                    unit = if (track == Track.DAILY_AMOUNT) unit.trim() else "",
                    minutes = minutes.toIntOrNull()?.takeIf { it > 0 } ?: 0,
                    groupId = groupId,
                )
            )
            if (habit != null) pastEdits.forEach { (day, amount) ->
                if (amount == null) repo.unmarkDay(habit, day) else repo.markDay(habit, amount, day)
            }
            onSaved(if (habit == null) "🔁 Rutin eklendi" else "Kaydedildi")
        } else {
            val base = todo ?: Todo(text = "", createdAt = 0)
            val keepDates = todo != null && !whenTouched
            repo.saveTodo(
                base.copy(
                    text = text,
                    // Toplam hedefte ileri tarih son tarihtir: görev bugünden başlar, o güne kadar paylaştırılır.
                    startDay = if (keepDates) base.startDay else if (whenMode == When.LATER && track != Track.TOTAL) laterDay.toEpochDay() else 0,
                    dueDay = if (keepDates) base.dueDay else when (whenMode) {
                        When.TODAY -> todayKey
                        When.SOON -> todayKey + soonDays
                        When.LATER -> laterDay.toEpochDay()
                        else -> null
                    },
                    unit = if (track == Track.TOTAL) unit.trim() else "",
                    target = if (track == Track.TOTAL) goalN ?: 0 else 0,
                    reminderMinute = reminder,
                )
            )
            onSaved(
                when {
                    todo != null -> "Kaydedildi"
                    whenMode == When.LATER -> "📅 ${Fmt.dayShort(laterDay)} için eklendi"
                    else -> "✅ Eklendi"
                }
            )
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 24.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (target == AddTarget.New) "Ekle" else "Düzenle",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                )
                if (target != AddTarget.New) TextButton(onClick = { confirmDelete = true }) { Text("Sil") }
            }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Ne yapacaksın?") },
                placeholder = { Text("ör. CV'yi güncelle, Kitap oku, Omega-3 al") },
                modifier = Modifier.fillMaxWidth(),
            )

            if (habit != null) {
                val saved = logs[habit.id].orEmpty()
                val marked = (saved - pastEdits.keys).associateWith { 0 } +
                    pastEdits.mapNotNull { (day, n) -> n?.let { day to it } }
                PastDays(habit, today, marked) { day, n ->
                    // Kayıtlı işareti kaldırıp yeniden koymadıkça eski miktarı korunur.
                    if (n == null && day !in saved) pastEdits.remove(day) else pastEdits[day] = n
                }
                PauseOptions(habit, today, pause) { pause = it }
            }

            if (habit == null) {
                Label("Ne zaman?")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    When.entries.filter { todo == null || it != When.REPEAT }.forEach { w ->
                        FilterChip(
                            selected = whenMode == w,
                            onClick = {
                                whenMode = w; whenTouched = true
                                if (track !in w.tracks()) track = Track.CHECK
                            },
                            label = { Text(w.label) },
                        )
                    }
                }
            }
            when (whenMode) {
                When.TODAY -> Hint("Bugün yapılacaklarda görünür. Bitmezse yarın “gecikti” olarak üstte kalır.")
                When.SOON -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (listOf(2, 3, 5, 7) + soonDays).distinct().sorted().forEach { n ->
                            FilterChip(soonDays == n, { soonDays = n; whenTouched = true }, { Text(if (n == 7) "1 hafta" else "$n gün") })
                        }
                    }
                    Hint("Son gün: ${Fmt.dayLong(today.plusDays(soonDays.toLong()))}. O güne kadar her gün Bugün'de, kalan günle görünür.")
                }
                When.LATER -> {
                    OutlinedButton(onClick = { pickDate = true }) { Text("📅 ${Fmt.dayLong(laterDay)}") }
                    Hint(
                        if (track == Track.TOTAL) "Son tarih. Bugünden başlar, o güne kadar her gün payını gösterir."
                        else "O güne kadar “Yaklaşan”da bekler, günü gelince Bugün'e düşer."
                    )
                }
                When.NO_DATE -> Hint("Acelesi olmayan hedef. Bitirene kadar Bugün'de durur.")
                When.REPEAT -> RepeatOptions(
                    frequency, { frequency = it }, daysMask, { daysMask = it },
                    times, { times = it }, interval, { interval = it },
                    isNew = habit == null,
                )
            }

            if (whenMode == When.REPEAT) {
                Label("🗂 Grup")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(groupId == null, { groupId = null }, { Text("Yok") })
                    groups.forEach { g -> FilterChip(groupId == g.id, { groupId = g.id }, { Text(g.title) }) }
                    AssistChip(onClick = { newGroup = true }, label = { Text("+ Yeni grup") })
                }
                Hint(
                    groups.firstOrNull { it.id == groupId }?.let { "Bugün'de “${it.title}” başlığı altında görünür." }
                        ?: "Bugün'de “🔁 Rutinler” altında görünür."
                )
            }

            Label("Nasıl takip edilsin?")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                whenMode.tracks().forEach { t ->
                    FilterChip(
                        selected = track == t,
                        onClick = {
                            track = t
                            if (t != Track.CHECK && unit.isBlank() && text.contains("kitap", ignoreCase = true)) unit = "sayfa"
                        },
                        label = { Text(t.label) },
                    )
                }
            }
            when (track) {
                Track.CHECK -> Hint("Tek dokunuşla “bitti” işaretlersin.")
                Track.DAILY_AMOUNT -> {
                    UnitField(unit) { unit = it }
                    Hint("İşaretlerken “bugün kaç ${unit.ifBlank { "birim" }}?” diye sorarım; Özet'te günlük ortalamasını görürsün.")
                }
                Track.TOTAL -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = goal,
                            onValueChange = { goal = it.filter(Char::isDigit).take(6) },
                            label = { Text("Hedef") },
                            placeholder = { Text("ör. 300") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = unit,
                            onValueChange = { unit = it.take(15) },
                            label = { Text("Birim") },
                            placeholder = { Text("sayfa") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    UnitChips(unit) { unit = it }
                    Hint(
                        "Her gün yaptığın kadarını eklersin, toplam ${goalN ?: "…"} ${unit.ifBlank { "birim" }} olunca biter." +
                            (quotaHint(goalN, todo?.progress ?: 0, whenMode, todayKey, soonDays, laterDay, unit) ?: "") +
                            (todo?.takeIf { it.isProgress }?.let { " Şu an: ${it.progress}." } ?: "")
                    )
                }
            }

            if (whenMode == When.REPEAT) {
                Label("⏱ Ortalama süre")
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter(Char::isDigit).take(3) },
                    label = { Text("Dakika") },
                    placeholder = { Text("ör. 20") },
                    suffix = { Text("dk") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Hint("İsteğe bağlı. Bugün ekranında rutinin altında görünür.")
            }

            Label("⏰ Saat kaçta yapacaksın?")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(reminder == null, { reminder = null }, { Text("Saat yok") })
                (quickTimes + listOfNotNull(reminder)).distinct().sorted().forEach { m ->
                    FilterChip(reminder == m, { reminder = m }, { Text(Fmt.time(m)) })
                }
                AssistChip(onClick = { pickTime = true }, label = { Text("🕐 Başka saat…") })
            }
            val at = reminder
            if (at == null) {
                Hint("İsteğe bağlı. Saat seçersen o saatte hâlâ yapılmadıysa sana hatırlatırım.")
            } else {
                Hint(
                    "Saat ${Fmt.time(at)} olduğunda hâlâ yapılmadıysa sana özel bir bildirim gönderirim" +
                        if (whenMode == When.REPEAT) " (planlı günlerde)." else " (bitirene kadar her gün)."
                )
                if (text.isNotBlank()) {
                    val m = Reminders.message(text, habit?.emoji, habit?.id ?: todo?.id ?: 0, todayKey)
                    Column(
                        Modifier.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.medium)
                            .padding(12.dp)
                    ) {
                        Text("Bildirim örneği", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(m.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text(m.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Button(
                onClick = { save() },
                enabled = valid,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(if (target == AddTarget.New) "Ekle" else "Kaydet", fontSize = 16.sp) }
        }
    }

    if (pickDate) {
        DayPickerDialog(
            initial = laterDay,
            earliest = today.plusDays(1),
            onPick = { laterDay = it; whenTouched = true },
            onDismiss = { pickDate = false },
        )
    }

    if (pickTime) {
        val state = rememberTimePickerState((reminder ?: 540) / 60, (reminder ?: 540) % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = { TextButton(onClick = { reminder = state.hour * 60 + state.minute; pickTime = false }) { Text("Tamam") } },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Vazgeç") } },
            text = { TimePicker(state) },
        )
    }

    if (newGroup) {
        GroupDialog(
            group = null,
            onSave = { g -> scope.launch { groupId = repo.saveGroup(g); newGroup = false } },
            onDismiss = { newGroup = false },
        )
    }
    if (confirmDelete) {
        val name = todo?.text ?: habit?.name ?: ""
        ConfirmDialog(
            title = "Silinsin mi?",
            text = if (habit != null) "“$name” rutini ve seri geçmişi silinecek." else "“$name” listeden kaldırılacak.",
            onConfirm = {
                scope.launch {
                    todo?.let { repo.deleteTodo(it) }
                    habit?.let { repo.deleteHabit(it) }
                    onSaved("🗑️ Silindi")
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepeatOptions(
    frequency: Frequency, onFrequency: (Frequency) -> Unit,
    daysMask: Int, onDaysMask: (Int) -> Unit,
    times: Int, onTimes: (Int) -> Unit,
    interval: Int, onInterval: (Int) -> Unit,
    isNew: Boolean,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Frequency.DAILY to "Her gün",
            Frequency.DAYS to "Belirli günler",
            Frequency.INTERVAL to "Birkaç günde bir",
            Frequency.WEEKLY to "Haftada X kez",
        ).forEach { (f, label) -> FilterChip(frequency == f, { onFrequency(f) }, { Text(label) }) }
    }
    when (frequency) {
        Frequency.DAYS -> FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Fmt.shortDays.forEachIndexed { i, d ->
                val bit = 1 shl i
                FilterChip(daysMask and bit != 0, { onDaysMask(daysMask xor bit) }, { Text(d) })
            }
        }
        Frequency.INTERVAL -> Stepper("$interval günde bir", { if (interval > 2) onInterval(interval - 1) }, { if (interval < 30) onInterval(interval + 1) })
        Frequency.WEEKLY -> Stepper("Haftada $times kez", { if (times > 1) onTimes(times - 1) }, { if (times < 7) onTimes(times + 1) })
        Frequency.DAILY -> Unit
    }
    Hint(
        when (frequency) {
            Frequency.DAILY -> "Her gün Bugün'de çıkar."
            Frequency.DAYS -> "Sadece seçtiğin günlerde çıkar."
            Frequency.INTERVAL -> (if (isNew) "İlk günü bugün" else "Eklediğin günden itibaren sayılır") + "."
            Frequency.WEEKLY -> "Hafta boyunca çıkar."
        } + " Haftada en az 4 gün yaparsan 🔥 serin sürer, fazlası ekstra puan kazandırır. Daha seyrek planladıysan planlı günlerin hepsi yeter."
    )
}

@Composable
private fun Stepper(label: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = onMinus) { Text("−") }
        Text(label, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = onPlus) { Text("+") }
    }
}

@Composable
private fun UnitField(unit: String, onUnit: (String) -> Unit) {
    OutlinedTextField(
        value = unit,
        onValueChange = { onUnit(it.take(15)) },
        label = { Text("Birim") },
        placeholder = { Text("ör. sayfa") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    UnitChips(unit, onUnit)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UnitChips(unit: String, onUnit: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        units.forEach { u -> FilterChip(unit == u, { onUnit(u) }, { Text(u) }) }
    }
}
