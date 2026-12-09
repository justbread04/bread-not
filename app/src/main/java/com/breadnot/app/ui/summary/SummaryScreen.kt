package com.breadnot.app.ui.summary

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.breadnot.app.data.GoalParts
import com.breadnot.app.data.Habit
import com.breadnot.app.data.LogKind
import com.breadnot.app.data.Repository
import com.breadnot.app.data.RoutineGroup
import com.breadnot.app.data.Todo
import com.breadnot.app.domain.AppColors
import com.breadnot.app.domain.DayMark
import com.breadnot.app.domain.Fmt
import com.breadnot.app.domain.GoalView
import com.breadnot.app.domain.Goals
import com.breadnot.app.domain.RoutineWeek
import com.breadnot.app.domain.Streaks
import com.breadnot.app.domain.WeekReport
import com.breadnot.app.domain.Weekly
import com.breadnot.app.ui.Hint
import com.breadnot.app.ui.SectionCard
import com.breadnot.app.ui.appViewModel
import com.breadnot.app.ui.currentDay
import java.time.LocalDate
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class Stat(val emoji: String, val label: String, val now: Long, val prev: Long)

data class Badge(val emoji: String, val name: String, val desc: String, val progress: Int, val goal: Int) {
    val earned get() = progress >= goal
}

/** "Hedefler bu hafta" satırı. [stalledDays] doluysa hedef ⏸ durdu. */
data class GoalReview(val name: String, val progress: String?, val stalledDays: Int?)

data class SummaryState(
    /** 0 = bu hafta, -1 = geçen hafta... */
    val offset: Int = 0,
    val weekStart: LocalDate = Streaks.weekStart(LocalDate.now()),
    val canGoBack: Boolean = false,
    /** Sadece bu haftada gösterilir. */
    val message: String? = null,
    val stats: List<Stat> = emptyList(),
    val report: WeekReport? = null,
    /** Süre kartı ancak dakikası girilmiş bir rutin varsa görünür. */
    val showTime: Boolean = false,
    /** Karne: gruplar sırasıyla, grupsuzlar (null) en sonda. */
    val groups: List<Pair<RoutineGroup?, List<RoutineWeek>>> = emptyList(),
    val goals: List<GoalReview> = emptyList(),
    val bestActive: Pair<String, Int>? = null,
    val badges: List<Badge> = emptyList(),
) {
    val isCurrent: Boolean get() = offset == 0
}

private fun review(v: GoalView, today: LocalDate): GoalReview {
    val w = v.week
    val parts = buildList {
        if (w.amount > 0) add("+${w.amount} ${v.goal.unit}".trimEnd())
        if (w.routineDays > 0) add("rutin ${w.routineDays} gün")
    }
    return GoalReview(v.goal.name, parts.joinToString(" · ").ifBlank { null }, Goals.stalledDays(v, today))
}

private data class Data(
    val todos: List<Todo>,
    val habits: List<Habit>,
    val logs: Map<Long, Map<Long, LogKind>>,
    val amounts: Map<Long, Map<Long, Int>>,
    val goalParts: GoalParts,
)

class SummaryViewModel(repo: Repository) : ViewModel() {
    private val offset = MutableStateFlow(0)

    private val data = combine(
        repo.observeTodos(), repo.observeHabits(), repo.observeLogs(), repo.observeAmounts(), repo.observeGoalParts(), ::Data,
    )

    val state = combine(data, repo.observeGroups(), offset, currentDay()) { d, groups, off, today ->
        build(d, groups, off, today)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SummaryState())

    fun move(by: Int) {
        offset.value = (offset.value + by).coerceAtMost(0)
    }

    private fun build(d: Data, groups: List<RoutineGroup>, off: Int, today: LocalDate): SummaryState {
        val (todos, habits, logs, amounts, goalParts) = d
        val weekStart = Streaks.weekStart(today).plusWeeks(off.toLong())
        val prevStart = weekStart.minusWeeks(1)
        val end = Weekly.cutoff(weekStart, today)
        fun inWeek(day: Long, ws: LocalDate) = day >= ws.toEpochDay() && day <= Weekly.weekEnd(ws).toEpochDay()

        fun todosDone(ws: LocalDate) = todos.count { t -> t.doneDay?.let { inWeek(it, ws) } == true }.toLong()
        fun routineDays(ws: LocalDate) = logs.values.sumOf { m -> m.count { (day, k) -> k == LogKind.DONE && inWeek(day, ws) } }.toLong()
        val stats = listOf(
            Stat("📌", "Biten görev", todosDone(weekStart), todosDone(prevStart)),
            Stat("🔁", "Yapılan rutin günü", routineDays(weekStart), routineDays(prevStart)),
        )

        // En eski kayıttan önceki haftalara gidilmez.
        val earliest = (habits.map { it.createdDay } + logs.values.flatMap { it.keys } + todos.mapNotNull { it.doneDay })
            .minOrNull() ?: today.toEpochDay()
        val canGoBack = weekStart.isAfter(Streaks.weekStart(LocalDate.ofEpochDay(earliest)))

        val report = Weekly.report(habits, logs, amounts, weekStart, today)
        val byGroup = report.routines.groupBy { r -> groups.firstOrNull { it.id == r.habit.groupId } }
        val grouped = groups.mapNotNull { g -> byGroup[g]?.let { g to it } } + listOfNotNull(byGroup[null]?.let { null to it })

        val message = if (off != 0) null else {
            val positives = stats.count { it.now > it.prev }
            when {
                stats.all { it.now == 0L } -> "Yeni bir hafta, temiz bir sayfa. Küçük bir adım bile başlangıçtır. 🍞"
                positives >= 2 -> "Harika bir hafta geçiriyorsun! Geçen haftayı iki alanda da geçtin. 🚀"
                positives >= 1 -> "İyi gidiyorsun, bir alanda geçen haftanın önündesin. 💪"
                else -> "Hafta bitmedi; bugün tek bir adım bile farkı kapatır. 🌱"
            }
        }

        val infos = habits.map { h -> h to Streaks.compute(h, logs[h.id].orEmpty(), today) }
        val bestActive = infos.maxByOrNull { (_, i) -> if (i.weekly) i.current * 7 else i.current }
            ?.takeIf { it.second.current > 0 }
            ?.let { (h, i) -> "${h.emoji} ${h.name}" to i.current }
        val bestEver = infos.maxOfOrNull { (_, i) -> if (i.weekly) i.best * 7 else i.best } ?: 0
        val badges = listOf(
            Badge("🌱", "İlk adım", "İlk görevini bitir", todos.count { it.done }, 1),
            Badge("🔥", "Bir hafta", "7 günlük seri yap", bestEver, 7),
            Badge("🌕", "Bir ay", "30 günlük seri yap", bestEver, 30),
            Badge("💯", "Yüz gün", "100 günlük seri yap", bestEver, 100),
            Badge("✅", "İş bitirici", "20 görevi bitir", todos.count { it.done }, 20),
            Badge("🎯", "Hedef avcısı", "Bir toplam hedefi tamamla", todos.count { it.isProgress && it.done }, 1),
            Badge("🏆", "Binlik kulüp", "Rutinlere toplam 1000 birim gir", amounts.values.sumOf { it.values.sum() }, 1000),
        )

        val goals = if (off != 0) emptyList() else Goals.build(goalParts.goals, goalParts.entries, habits, logs, today)
            .filter { !it.archived }
            .map { review(it, today) }

        return SummaryState(
            offset = off,
            weekStart = weekStart,
            canGoBack = canGoBack,
            message = message,
            stats = stats,
            report = report,
            showTime = habits.any { it.minutes > 0 && it.createdDay <= end.toEpochDay() },
            groups = grouped,
            goals = goals,
            bestActive = if (off == 0) bestActive else null,
            badges = badges,
        )
    }
}

@Composable
fun SummaryScreen(onSettings: () -> Unit) {
    val vm = appViewModel { SummaryViewModel(it) }
    val s by vm.state.collectAsStateWithLifecycle()
    val report = s.report

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            WeekHeader(s, onBack = { vm.move(-1) }, onNext = { vm.move(1) }, onSettings = onSettings)
            s.message?.let { Text(it, Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        item { StatsCard(s.stats) }
        if (report != null && s.showTime) item { TimeCard(report) }
        if (report != null) highlights(report).takeIf { it.isNotEmpty() }?.let { lines -> item { HighlightsCard(lines) } }
        if (s.groups.isNotEmpty()) {
            item {
                Column(Modifier.padding(top = 8.dp)) {
                    Text("📋 Rutin karnesi", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Hint("● yaptın · ○ kaçırdın · soluk halka: henüz gelmedi · küçük nokta: o gün yok")
                }
            }
            s.groups.forEach { (group, routines) ->
                item(key = "karne-${group?.id}") { GroupCard(group?.title ?: "🔁 Rutinler", routines, s.isCurrent) }
            }
        }
        if (s.goals.isNotEmpty()) item { GoalsWeekCard(s.goals) }
        s.bestActive?.let { (name, n) ->
            item {
                SectionCard(accent = AppColors.habitColor) {
                    Text("En uzun aktif rutin serin", style = MaterialTheme.typography.labelLarge)
                    Text("$name · 🔥 $n", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Text(
                "Rozetler  ${s.badges.count { it.earned }}/${s.badges.size}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        s.badges.chunked(3).forEach { row ->
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { b -> BadgeTile(b, Modifier.weight(1f)) }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** "‹ Bu hafta ›" ve tarih aralığı; ‹ geçmiş haftalara gider. */
@Composable
private fun WeekHeader(s: SummaryState, onBack: () -> Unit, onNext: () -> Unit, onSettings: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, enabled = s.canGoBack) { Arrow("‹", s.canGoBack) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(Weekly.weekTitle(s.offset), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(Weekly.rangeText(s.weekStart), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onNext, enabled = !s.isCurrent) { Arrow("›", !s.isCurrent) }
        IconButton(onClick = onSettings) { Text("⚙️", fontSize = 22.sp) }
    }
}

@Composable
private fun Arrow(text: String, enabled: Boolean) = Text(
    text,
    fontSize = 30.sp,
    color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
)

@Composable
private fun StatsCard(stats: List<Stat>) {
    SectionCard {
        stats.forEach { st ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(st.emoji, fontSize = 22.sp)
                Spacer(Modifier.width(12.dp))
                Text(st.label, Modifier.weight(1f))
                Text(st.now.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Delta(st)
            }
        }
        Text(
            "Oklar bir önceki haftayla kıyaslar.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TimeCard(r: WeekReport) {
    SectionCard(accent = AppColors.habitColor) {
        Text("⏱ Rutinlere ayırdığın süre", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(Weekly.duration(r.minutes), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        val top = r.routines.filter { it.minutes > 0 }.maxByOrNull { it.minutes }
        val diff = r.minutes - r.prevMinutes
        val compare = when {
            r.prevMinutes == 0 && r.minutes == 0 -> null
            diff > 0 -> "önceki haftadan ▲ ${Weekly.duration(diff)} fazla"
            diff < 0 -> "önceki haftadan ▼ ${Weekly.duration(-diff)} az"
            else -> "önceki haftayla aynı"
        }
        val line = listOfNotNull(top?.let { "En çok: ${it.habit.name} · ${Weekly.duration(it.minutes)}" }, compare).joinToString(" · ")
        Hint(line.ifBlank { "Rutinlere girdiğin ortalama dakikalarla hesaplanır." })
    }
}

/** En verimli gün, aksatılmayan ve kaçırılan rutinler. */
private fun highlights(r: WeekReport): List<String> = buildList {
    r.bestDay?.let { (day, n) -> add("📅 En verimli günün ${Weekly.dayName(day)} ($n rutin)") }
    val perfect = r.routines.filter { it.planned > 0 && it.missed == 0 && it.done >= it.planned && (it.weekly || it.planned >= 2) }
    if (perfect.isNotEmpty()) add("👏 Aksatmadıkların: " + perfect.joinToString(", ") { it.habit.name })
    val missed = r.routines.filter { it.missed > 0 }.sortedByDescending { it.missed }
    if (missed.isNotEmpty()) add("⚠️ Kaçırdıkların: " + missed.joinToString(", ") { "${it.habit.name} (${it.missed})" })
}

@Composable
private fun HighlightsCard(lines: List<String>) {
    SectionCard(accent = AppColors.habitColor) {
        Text("✨ Haftanın öne çıkanları", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        lines.forEach { Text(it, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium) }
    }
}

private val DOT = 14.dp
private val DOT_GAP = 5.dp
private val DAY_LETTERS = listOf("P", "S", "Ç", "P", "C", "C", "P")

/** Bir grubun karnesi: başlıkta grup puanı, her rutin için 7 günlük noktalar. */
@Composable
private fun GroupCard(title: String, routines: List<RoutineWeek>, current: Boolean) {
    val done = routines.sumOf { it.done }
    val planned = routines.sumOf { it.planned }
    SectionCard(accent = AppColors.habitColor) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "$done / $planned" + if (planned > 0) " · %${(done * 100 / planned).coerceAtMost(100)}" else "",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(DOT_GAP)) {
            DAY_LETTERS.forEach {
                Text(
                    it, Modifier.width(DOT), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        routines.forEach { RoutineRow(it, current) }
    }
}

@Composable
private fun RoutineRow(r: RoutineWeek, current: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                r.habit.name + if (r.weekly) " · haftada ${r.habit.timesPerWeek} kez" else "",
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(DOT_GAP)) {
                r.marks.forEach { DayDot(it) }
            }
            if (r.habit.unit.isNotBlank()) {
                val diff = r.avgDiff?.takeIf { abs(it) > 0.05 }
                    ?.let { if (it > 0) " · ▲ +${Fmt.decimal(it)}" else " · ▼ −${Fmt.decimal(-it)}" } ?: ""
                Text(
                    "${if (current) "Bu hafta" else "O hafta"} ${r.amount} ${r.habit.unit} · günde ort. ${Fmt.decimal(r.dailyAvg)}$diff",
                    Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Text(
            "${r.done} / ${r.planned}" + if (r.weekly) " kez" else "",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun DayDot(mark: DayMark) {
    val c = AppColors.habitColor
    Box(Modifier.size(DOT), contentAlignment = Alignment.Center) {
        when (mark) {
            DayMark.DONE -> Box(Modifier.size(DOT).background(c, CircleShape))
            DayMark.MISSED -> Box(Modifier.size(DOT).border(2.dp, AppColors.lateColor, CircleShape))
            DayMark.PENDING -> Box(Modifier.size(DOT).border(1.5.dp, c.copy(alpha = 0.35f), CircleShape))
            DayMark.OFF -> Box(Modifier.size(5.dp).background(c.copy(alpha = 0.3f), CircleShape))
        }
    }
}

@Composable
private fun GoalsWeekCard(goals: List<GoalReview>) {
    SectionCard(accent = AppColors.goalColor) {
        Text("🎯 Hedefler bu hafta", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        goals.forEach { g ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(g.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Hint(
                        when {
                            g.stalledDays != null -> "${g.stalledDays} gündür ilerleme yok"
                            g.progress != null -> g.progress
                            else -> "Bu hafta henüz ilerleme yok"
                        },
                    )
                }
                when {
                    g.stalledDays != null -> Text("⏸ durdu", color = AppColors.lateColor, fontWeight = FontWeight.SemiBold)
                    g.progress != null -> Text("✅ ilerledi", color = AppColors.goodColor, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Text(
            "Son 7 gün. Sayı girmek ya da bağlı rutini yapmak ilerleme sayılır.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Delta(st: Stat) {
    val diff = st.now - st.prev
    if (diff == 0L) {
        Text("＝", color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Text(
        if (diff > 0) "▲" else "▼",
        color = if (diff > 0) AppColors.goodColor else MaterialTheme.colorScheme.error,
    )
}

@Composable
private fun BadgeTile(b: Badge, modifier: Modifier) {
    Column(
        modifier
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(if (b.earned) b.emoji else "🔒", fontSize = 30.sp, modifier = Modifier.alpha(if (b.earned) 1f else 0.6f))
        Spacer(Modifier.height(4.dp))
        Text(b.name, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 1)
        Text(
            if (b.earned) "Kazanıldı" else "${b.progress.coerceAtMost(b.goal)}/${b.goal}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            b.desc,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
        )
    }
}
