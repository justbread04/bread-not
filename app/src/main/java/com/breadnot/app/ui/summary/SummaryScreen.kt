package com.breadnot.app.ui.summary

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import com.breadnot.app.BuildConfig
import com.breadnot.app.data.LogKind
import com.breadnot.app.data.Repository
import com.breadnot.app.domain.AmountStats
import com.breadnot.app.domain.Amounts
import com.breadnot.app.domain.Fmt
import com.breadnot.app.domain.GoalView
import com.breadnot.app.domain.Goals
import com.breadnot.app.domain.Streaks
import com.breadnot.app.domain.AppColors
import com.breadnot.app.ui.SectionCard
import com.breadnot.app.ui.appViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class Stat(val emoji: String, val label: String, val now: Long, val prev: Long)

/** Miktar takibi olan bir seri (ör. 📚 Kitap oku, sayfa) için ortalamalar. */
data class AmountSummary(
    val title: String,
    val unit: String,
    val today: Int,
    val week: AmountStats,
    val lastWeek: AmountStats,
    val month: AmountStats,
)

data class Badge(val emoji: String, val name: String, val desc: String, val progress: Int, val goal: Int) {
    val earned get() = progress >= goal
}

data class SummaryState(
    val stats: List<Stat> = emptyList(),
    val bestActive: Pair<String, Int>? = null,
    val badges: List<Badge> = emptyList(),
    val message: String = "",
    val amounts: List<AmountSummary> = emptyList(),
    /** Aktif hedefler ve son 7 gündeki durumları. */
    val goals: List<GoalReview> = emptyList(),
)

/** "Hedefler bu hafta" satırı. [stalledDays] doluysa hedef ⏸ durdu. */
data class GoalReview(val name: String, val progress: String?, val stalledDays: Int?)

private fun review(v: GoalView, today: LocalDate): GoalReview {
    val w = v.week
    val parts = buildList {
        if (w.steps > 0) add("${w.steps} adım")
        if (w.amount > 0) add("+${w.amount} ${v.goal.unit}".trimEnd())
        if (w.routineDays > 0) add("rutin ${w.routineDays} gün")
    }
    return GoalReview(v.goal.name, parts.joinToString(" · ").ifBlank { null }, Goals.stalledDays(v, today))
}

class SummaryViewModel(repo: Repository) : ViewModel() {
    val state = combine(
        repo.observeTodos(),
        repo.observeHabits(),
        repo.observeLogs(),
        repo.observeAmounts(),
        repo.observeGoalParts(),
    ) { todos, habits, logs, amounts, goalParts ->
        val today = LocalDate.now()
        val thisWeek = Streaks.weekStart(today)
        val lastWeek = thisWeek.minusWeeks(1)
        fun inWeek(d: LocalDate, ws: LocalDate) = !d.isBefore(ws) && d.isBefore(ws.plusWeeks(1))

        fun todosDone(ws: LocalDate) = todos.count { t -> t.doneDay?.let { inWeek(LocalDate.ofEpochDay(it), ws) } == true }.toLong()
        fun done(ws: LocalDate) = logs.values.sumOf { m ->
            m.count { (d, k) -> k == LogKind.DONE && inWeek(LocalDate.ofEpochDay(d), ws) }
        }.toLong()

        val stats = listOf(
            Stat("📌", "Biten görev", todosDone(thisWeek), todosDone(lastWeek)),
            Stat("🔁", "Yapılan rutin günü", done(thisWeek), done(lastWeek)),
        )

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
            Badge("📖", "Kitap kurdu", "Toplam 1000 sayfa/birim gir", amounts.values.sumOf { it.values.sum() }, 1000),
        )

        val positives = stats.count { it.now > it.prev }
        val message = when {
            stats.all { it.now == 0L } -> "Yeni bir hafta, temiz bir sayfa. Küçük bir adım bile başlangıçtır. 🍞"
            positives >= 2 -> "Harika bir hafta geçiriyorsun! Geçen haftayı iki alanda da geçtin. 🚀"
            positives >= 1 -> "İyi gidiyorsun, bir alanda geçen haftanın önündesin. 💪"
            else -> "Hafta bitmedi; bugün tek bir adım bile farkı kapatır. 🌱"
        }
        val monthStart = today.withDayOfMonth(1)
        val amountSummaries = habits.filter { it.unit.isNotBlank() }.map { h ->
            val a = amounts[h.id].orEmpty()
            AmountSummary(
                title = "${h.emoji} ${h.name}",
                unit = h.unit,
                today = a[today.toEpochDay()] ?: 0,
                week = Amounts.stats(a, thisWeek, today, h.createdDay),
                lastWeek = Amounts.stats(a, lastWeek, thisWeek.minusDays(1), h.createdDay),
                month = Amounts.stats(a, monthStart, today, h.createdDay),
            )
        }
        val goals = Goals.build(goalParts.goals, goalParts.steps, goalParts.entries, habits, logs, today)
            .filter { !it.archived }
            .map { review(it, today) }
        SummaryState(stats, bestActive, badges, message, amountSummaries, goals)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SummaryState())
}

@Composable
fun SummaryScreen() {
    val vm = appViewModel { SummaryViewModel(it) }
    val s by vm.state.collectAsStateWithLifecycle()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Bu hafta", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(s.message, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            SectionCard {
                s.stats.forEach { st ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(st.emoji, fontSize = 22.sp)
                        Spacer(Modifier.width(12.dp))
                        Text(st.label, Modifier.weight(1f))
                        Text(
                            st.now.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(8.dp))
                        Delta(st)
                    }
                }
                Text(
                    "Oklar geçen haftayla kıyaslar.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (s.goals.isNotEmpty()) item { GoalsWeekCard(s.goals) }
        if (s.amounts.isNotEmpty()) {
            item {
                Text(
                    "📏 Günlük ortalamalar",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            s.amounts.forEach { a -> item { AmountCard(a) } }
        }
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
        item { PaletteCard() }
        item {
            Text(
                "Just Bread v${BuildConfig.VERSION_NAME}",
                Modifier.fillMaxWidth().padding(top = 16.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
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
                    Text(
                        when {
                            g.stalledDays != null -> "${g.stalledDays} gündür ilerleme yok"
                            g.progress != null -> g.progress
                            else -> "Bu hafta henüz ilerleme yok"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                when {
                    g.stalledDays != null -> Text("⏸ durdu", color = AppColors.lateColor, fontWeight = FontWeight.SemiBold)
                    g.progress != null -> Text("✅ ilerledi", color = AppColors.goodColor, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Text(
            "Son 7 gün. Adım bitirmek, sayı girmek ya da bağlı rutini yapmak ilerleme sayılır.",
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

@Composable
private fun AmountCard(a: AmountSummary) {
    SectionCard(accent = AppColors.habitColor) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(a.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "Bugün ${a.today} ${a.unit}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AvgPill("Bu hafta", a.week, a.unit, Modifier.weight(1f))
            AvgPill("Geçen hafta", a.lastWeek, a.unit, Modifier.weight(1f))
            AvgPill("Bu ay", a.month, a.unit, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        val diff = a.week.dailyAvg - a.lastWeek.dailyAvg
        Text(
            when {
                a.lastWeek.days == 0 -> "Günlük ortalama = toplam ÷ gün sayısı (girmediğin günler 0 sayılır)."
                diff > 0.05 -> "▲ Geçen haftadan günde ${Fmt.decimal(diff)} ${a.unit} fazla. Harika! 🚀"
                diff < -0.05 -> "▼ Geçen haftadan günde ${Fmt.decimal(-diff)} ${a.unit} az. Bugün telafi edebilirsin."
                else -> "Geçen haftayla aynı tempodasın."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AvgPill(label: String, st: AmountStats, unit: String, modifier: Modifier) {
    Column(
        modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.medium)
            .padding(10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            if (st.days == 0) "–" else Fmt.decimal(st.dailyAvg),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text("$unit/gün", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "toplam ${st.total}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
