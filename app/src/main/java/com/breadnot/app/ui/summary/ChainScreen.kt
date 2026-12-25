package com.breadnot.app.ui.summary

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.breadnot.app.data.Habit
import com.breadnot.app.data.Repository
import com.breadnot.app.domain.AppColors
import com.breadnot.app.domain.Chain
import com.breadnot.app.domain.Ring
import com.breadnot.app.domain.Streaks
import com.breadnot.app.ui.Hint
import com.breadnot.app.ui.SectionCard
import com.breadnot.app.ui.appViewModel
import com.breadnot.app.ui.currentDay
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ChainState(
    val habits: List<Habit>,
    val habit: Habit,
    val year: Int,
    val rings: List<Ring>,
    /** Bu haftanın pazartesisi. */
    val currentWeek: LocalDate,
    val canGoBack: Boolean,
    val canGoNext: Boolean,
) {
    val closed: Int get() = rings.count { it.closed }
    val thisWeek: Ring? get() = rings.firstOrNull { it.monday == currentWeek }
}

/** Özet'teki kart ve Zincirim ekranı aynı seçimi (Prefs'teki rutini) gösterir. */
class ChainViewModel(private val repo: Repository) : ViewModel() {
    private val yearOffset = MutableStateFlow(0)

    /** Hiç rutin yoksa null. */
    val state = combine(
        repo.observeHabits(), repo.observeLogs(), repo.prefs.chainHabit, yearOffset, currentDay(),
    ) { habits, logs, chosen, offset, today ->
        val habit = habits.firstOrNull { it.id == chosen } ?: habits.firstOrNull() ?: return@combine null
        val days = logs[habit.id].orEmpty()
        val thisYear = Chain.yearOf(today)
        val firstYear = Chain.yearOf(LocalDate.ofEpochDay(minOf(habit.createdDay, days.keys.minOrNull() ?: habit.createdDay)))
        val year = (thisYear + offset).coerceIn(minOf(firstYear, thisYear), thisYear)
        ChainState(
            habits = habits,
            habit = habit,
            year = year,
            rings = Chain.rings(habit, days, year),
            currentWeek = Streaks.weekStart(today),
            canGoBack = year > firstYear,
            canGoNext = year < thisYear,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun select(habit: Habit) {
        yearOffset.value = 0
        repo.prefs.setChainHabit(habit.id)
    }

    fun moveYear(by: Int) {
        yearOffset.value += by
    }
}

/** Özet'teki küçük kart; dokununca Zincirim ekranı açılır. */
@Composable
fun ChainCard(s: ChainState, onOpen: () -> Unit) {
    SectionCard(Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onOpen), accent = AppColors.goalColor) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "⛓️ Zincirim ${s.year}", Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
            )
            Hint("büyüt ›")
        }
        Hint(s.habit.name)
        ChainView(s.rings, s.currentWeek, detailed = false, Modifier.padding(vertical = 8.dp))
        Counts(s)
    }
}

/** Yılın zinciri tarihleriyle; rutin ve yıl buradan seçilir. */
@Composable
fun ChainScreen(onBack: () -> Unit) {
    val vm = appViewModel { ChainViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("←", style = MaterialTheme.typography.headlineSmall) }
                Text(
                    "Zincirim", Modifier.weight(1f), maxLines = 1,
                    style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                )
                state?.let { s ->
                    IconButton(onClick = { vm.moveYear(-1) }, enabled = s.canGoBack) { Arrow("‹", s.canGoBack) }
                    Text("${s.year}", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = { vm.moveYear(1) }, enabled = s.canGoNext) { Arrow("›", s.canGoNext) }
                }
            }
        }
        val s = state ?: return@LazyColumn
        item {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                s.habits.forEach { h ->
                    FilterChip(selected = h.id == s.habit.id, onClick = { vm.select(h) }, label = { Text(h.name) })
                }
            }
        }
        item { Counts(s) }
        item { ChainView(s.rings, s.currentWeek, detailed = true, Modifier.widthIn(max = 340.dp)) }
        item { Legend(s) }
    }
}

@Composable
private fun Counts(s: ChainState) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("${s.closed}", color = AppColors.goalColor, fontWeight = FontWeight.Bold)
        Text(" halka kapandı", Modifier.weight(1f))
        s.thisWeek?.let { Hint("Bu hafta ${it.done} / ${it.goal} gün") }
    }
}

/** Halkanın nasıl dolduğu; seyrek rutinlerde gereken gün sayısına göre kısalır. */
@Composable
private fun Legend(s: ChainState) {
    val monday = s.currentWeek
    val goal = Streaks.needed(s.habit, monday).coerceAtLeast(1)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            val samples = (1..goal).map { "$it gün" to it } + ("${goal + 1}+ gün" to goal + 3)
            samples.forEach { (label, done) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(38.dp)) { RingSample(Ring(monday, done, goal), Modifier.fillMaxSize()) }
                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text(
            "Her halka bir hafta, sayı o haftanın pazartesisi. Haftada $goal gün yapınca halka kapanır. " +
                "Yarım kalan hafta yarım kalır, sıradaki halkadan devam et.",
            Modifier.padding(top = 10.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
