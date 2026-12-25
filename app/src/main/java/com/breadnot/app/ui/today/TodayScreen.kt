package com.breadnot.app.ui.today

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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.breadnot.app.data.Frequency
import com.breadnot.app.data.Goal
import com.breadnot.app.data.Habit
import com.breadnot.app.data.RoutineGroup
import com.breadnot.app.data.LogKind
import com.breadnot.app.data.Repository
import com.breadnot.app.data.Todo
import com.breadnot.app.domain.AppColors
import com.breadnot.app.domain.Fmt
import com.breadnot.app.domain.Reminders
import com.breadnot.app.domain.StreakInfo
import com.breadnot.app.domain.Streaks
import com.breadnot.app.domain.TodoBucket
import com.breadnot.app.domain.Todos
import com.breadnot.app.ui.EmptyHint
import com.breadnot.app.ui.ScreenTitle
import com.breadnot.app.ui.SectionCard
import com.breadnot.app.ui.appViewModel
import com.breadnot.app.ui.currentDay
import com.breadnot.app.ui.goals.CompleteGoalDialog
import androidx.compose.runtime.produceState
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class Routine(val habit: Habit, val info: StreakInfo, val amount: Int)

private data class Inputs(
    val todos: List<Todo>,
    val habits: List<Habit>,
    val logs: Map<Long, Map<Long, LogKind>>,
    val amounts: Map<Long, Map<Long, Int>>,
    val groups: List<RoutineGroup>,
)

data class TodayState(
    /** Gecikenler en üstte, sonra bugünküler, en altta bugün bitenler. */
    val tasks: List<Todo> = emptyList(),
    val routines: List<Routine> = emptyList(),
    /** Bugünkü rutinler gruplarına göre; grupsuzlar (null) en sonda. */
    val routineGroups: List<Pair<RoutineGroup?, List<Routine>>> = emptyList(),
    /** Başlangıç günü gelmemiş tek seferlik görevler (rutinler burada görünmez). */
    val upcoming: List<Todo> = emptyList(),
    val today: LocalDate = LocalDate.now(),
    val loaded: Boolean = false,
)

class TodayViewModel(private val repo: Repository) : ViewModel() {
    private val data = combine(
        repo.observeTodos(),
        repo.observeHabits(),
        repo.observeLogs(),
        repo.observeAmounts(),
        repo.observeGroups(),
        ::Inputs,
    )

    val state = combine(data, currentDay()) { (todos, habits, logs, amounts, groups), today ->
        val key = today.toEpochDay()
        val byBucket = todos.groupBy { Todos.bucket(it, today) }
        val routines = habits.map { h ->
            Routine(h, Streaks.compute(h, logs[h.id].orEmpty(), today), amounts[h.id]?.get(key) ?: 0)
        }.filter { it.info.scheduledToday || it.info.doneToday }
        // Silinmiş bir gruba işaret eden rutin de grupsuz sayılır.
        val byGroup = routines.groupBy { r -> groups.firstOrNull { it.id == r.habit.groupId } }
        TodayState(
            tasks = byBucket[TodoBucket.OVERDUE].orEmpty().sortedBy { it.dueDay } +
                byBucket[TodoBucket.TODAY].orEmpty().sortedWith(compareBy(nullsLast()) { it.dueDay }) +
                byBucket[TodoBucket.DONE_TODAY].orEmpty(),
            routines = routines,
            routineGroups = groups.mapNotNull { g -> byGroup[g]?.let { g to it } } +
                listOfNotNull(byGroup[null]?.let { null to it }),
            upcoming = byBucket[TodoBucket.UPCOMING].orEmpty().sortedBy { it.startDay },
            today = today,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TodayState())

    /** Bağlı rutinin miktarı hedefi tamamladıysa "🎉 Hedefi tamamladın mı?" sorulur. */
    val askComplete = MutableStateFlow<Goal?>(null)

    fun archive(goal: Goal) = viewModelScope.launch { repo.setArchived(goal, true) }

    fun toggle(t: Todo) = viewModelScope.launch { repo.toggleTodo(t) }
    fun addProgress(t: Todo, n: Int) = viewModelScope.launch { repo.addProgress(t, n) }
    fun toggle(h: Habit) = viewModelScope.launch { repo.toggleToday(h) }
    fun saveGroup(g: RoutineGroup) = viewModelScope.launch { repo.saveGroup(g) }
    fun deleteGroup(g: RoutineGroup) = viewModelScope.launch { repo.deleteGroup(g) }

    fun setAmount(h: Habit, n: Int) = viewModelScope.launch {
        repo.setTodayAmount(h, n)?.let { askComplete.value = it }
    }
}

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Günaydın ☀️"
    in 12..17 -> "İyi günler 🌤️"
    in 18..22 -> "İyi akşamlar 🌙"
    else -> "Gece kuşu 🦉"
}

@Composable
fun TodayScreen(onEdit: (AddTarget) -> Unit, onSettings: () -> Unit) {
    val vm = appViewModel { TodayViewModel(it) }
    val s by vm.state.collectAsStateWithLifecycle()
    val ask by vm.askComplete.collectAsStateWithLifecycle()
    var editGroup by remember { mutableStateOf<RoutineGroup?>(null) }
    val today = s.today
    val total = s.tasks.size + s.routines.size
    val done = s.tasks.count { Todos.doneForToday(it, today) } + s.routines.count { it.info.doneToday }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(Modifier.padding(top = 8.dp, bottom = 4.dp)) {
                ScreenTitle(greeting(), onSettings)
                Text(
                    Fmt.dayLong(today) + if (total > 0) "  ·  $done / $total bitti" else "",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (s.loaded && total == 0 && s.upcoming.isEmpty()) {
            item {
                EmptyHint(
                    "🍞", "Bugün boş",
                    "Aşağıdaki “Ekle” düğmesiyle bir görev, ileri tarihli bir iş ya da her gün yapacağın bir rutin ekle.",
                )
            }
        }

        // ---- Görevler ----
        if (s.tasks.isNotEmpty()) {
            item {
                SectionCard(accent = AppColors.todoColor) {
                    val left = s.tasks.count { !Todos.doneForToday(it, today) }
                    Header("📌 Yapılacaklar", if (left == 0) "🎉 hepsi bitti" else "$left kaldı")
                    Spacer(Modifier.height(4.dp))
                    // Sıra: bitmemiş görevler, en altta bugün bitenler.
                    s.tasks.sortedBy { Todos.doneForToday(it, today) }.forEach { t ->
                        TaskRow(t, today, onToggle = { vm.toggle(t) }, onProgress = { vm.addProgress(t, it) }, onEdit = { onEdit(AddTarget.EditTodo(t)) })
                    }
                }
            }
        }

        // ---- Rutinler: her grup kendi kartında, grupsuzlar "🔁 Rutinler"de ----
        s.routineGroups.forEach { (group, routines) ->
            item(key = "group-${group?.id}") {
                SectionCard(accent = AppColors.habitColor) {
                    val left = routines.count { !it.info.doneToday }
                    Header(
                        group?.title ?: "🔁 Rutinler",
                        if (left == 0) "🎉 tamam" else "$left kaldı",
                        onClick = group?.let { { editGroup = it } },
                    )
                    routines.forEach { r ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            HabitCheck(r.habit, r.info.doneToday, r.amount, onToggle = { vm.toggle(r.habit) }, onAmount = { vm.setAmount(r.habit, it) })
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f).clickable { onEdit(AddTarget.EditHabit(r.habit)) }) {
                                Text(r.habit.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                val weekly = r.habit.frequency == Frequency.WEEKLY
                                val at = r.habit.reminderMinute
                                val now = rememberNowMinute()
                                val passed = at != null && now >= at && r.info.scheduledToday && !r.info.doneToday &&
                                    !(weekly && r.info.doneThisWeek >= r.habit.timesPerWeek)
                                Text(
                                    (if (weekly) "Bu hafta ${r.info.doneThisWeek}/${r.habit.timesPerWeek}" else r.habit.frequencyText()) +
                                        (if (r.habit.minutes > 0) " · ⏱ ${r.habit.minutes} dk" else "") +
                                        (if (at != null && !passed) " · ⏰ ${Fmt.time(at)}" else ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (passed) TimeLine(at!!, passed = true)
                                AmountLine(r.habit, r.amount) { vm.setAmount(r.habit, it) }
                            }
                            StreakFlame(r.info)
                        }
                    }
                }
            }
        }

        // ---- Yaklaşan ----
        if (s.upcoming.isNotEmpty()) {
            item {
                SectionCard {
                    Header("📅 Yaklaşan", null)
                    Spacer(Modifier.height(4.dp))
                    s.upcoming.forEach { t ->
                        val day = LocalDate.ofEpochDay(t.startDay)
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { onEdit(AddTarget.EditTodo(t)) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("📌", fontSize = 16.sp)
                            Spacer(Modifier.width(10.dp))
                            Text(t.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                if (day == today.plusDays(1)) "Yarın" else Fmt.dayShort(day),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    ask?.let { goal ->
        CompleteGoalDialog(goal, onYes = { vm.archive(goal) }, onDismiss = { vm.askComplete.value = null })
    }
    editGroup?.let { g ->
        GroupDialog(
            group = g,
            onSave = { vm.saveGroup(it); editGroup = null },
            onDismiss = { editGroup = null },
            onDelete = { vm.deleteGroup(g); editGroup = null },
        )
    }
}

@Composable
private fun Header(title: String, trailing: String?, onClick: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            if (onClick != null) Modifier.clip(MaterialTheme.shapes.small).clickable(onClick = onClick) else Modifier,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            // Düzenlenebilir grup başlığı küçük bir kalemle belli olur.
            if (onClick != null) Text("  ✎", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.weight(1f))
        if (trailing != null) Text(trailing, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Tek seferlik görev satırı. Toplam hedefli görevde (ör. 300 sayfa) yuvarlak düğme
 * "bugün kaç sayfa?" diye sorar ve altta ilerleme çubuğu görünür.
 */
@Composable
private fun TaskRow(t: Todo, today: LocalDate, onToggle: () -> Unit, onProgress: (Int) -> Unit, onEdit: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    var ask by remember { mutableStateOf(false) }
    val late = Todos.bucket(t, today) == TodoBucket.OVERDUE
    val color = if (late) AppColors.lateColor else AppColors.todoColor
    val quota = Todos.dailyQuota(t, today)
    val todayN = Todos.todayAmount(t, today)
    val dayDone = Todos.dailyDone(t, today)
    val bg by animateColorAsState(if (t.done || dayDone) color else Color.Transparent, label = "todo")
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(32.dp).clip(CircleShape).background(bg, CircleShape).border(2.dp, color, CircleShape)
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (t.isProgress && !t.done) ask = true else onToggle()
                },
            contentAlignment = Alignment.Center,
        ) {
            when {
                t.done || dayDone -> Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
                t.isProgress -> Text("+", color = color, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).clickable(onClick = onEdit)) {
            Text(
                t.text,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (t.done) TextDecoration.LineThrough else null,
                color = if (t.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            if (t.isProgress) {
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (t.progress.toFloat() / t.target).coerceIn(0f, 1f) },
                    color = color,
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                )
                Text(
                    "${t.progress} / ${t.target} ${t.unit} · %${(t.progress * 100 / t.target).coerceAtMost(100)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (quota != null) {
                    Text(
                        if (dayDone) "✓ Bugünlük tamam ($todayN / $quota ${t.unit})".replace(" )", ")")
                        else "Bugün $todayN / $quota ${t.unit}".trimEnd(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (dayDone) AppColors.goodColor else color,
                    )
                }
            }
            if (!t.done) Todos.dueText(t, today)?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (late) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (late) AppColors.lateColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!t.done) t.reminderMinute?.let { at ->
                TimeLine(at, passed = Reminders.todoPending(t, today) && rememberNowMinute() >= at)
            }
        }
    }
    if (ask) {
        AmountDialog(
            title = t.text,
            question = "Bugün kaç ${t.unit} ekleyelim? (${t.progress} / ${t.target}" +
                (quota?.let { " · bugünkü pay $todayN / $it" } ?: "") + ")",
            unit = t.unit,
            initial = 0,
            onSave = { ask = false; onProgress(it) },
            onDismiss = { ask = false },
        )
    }
}

private fun nowMinute(): Int = LocalTime.now().let { it.hour * 60 + it.minute }

/** Şu anki dakika; ekran açıkken saat geçince "saati geçti" kendiliğinden görünsün diye yarım dakikada bir güncellenir. */
@Composable
private fun rememberNowMinute(): Int {
    val now by produceState(nowMinute()) {
        while (true) {
            delay(30_000)
            value = nowMinute()
        }
    }
    return now
}

/** "⏰ 09:00", saati geçmiş ve yapılmamışsa kırmızı "⏰ 09:00 · saati geçti". */
@Composable
private fun TimeLine(minute: Int, passed: Boolean) {
    Text(
        "⏰ ${Fmt.time(minute)}" + if (passed) " · saati geçti" else "",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (passed) FontWeight.SemiBold else FontWeight.Normal,
        color = if (passed) AppColors.lateColor else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
