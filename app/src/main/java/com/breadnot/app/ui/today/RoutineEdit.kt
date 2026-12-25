package com.breadnot.app.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.breadnot.app.data.Frequency
import com.breadnot.app.data.Habit
import com.breadnot.app.domain.AppColors
import com.breadnot.app.domain.Fmt
import com.breadnot.app.domain.Pause
import com.breadnot.app.domain.Pauses
import com.breadnot.app.domain.Streaks
import com.breadnot.app.ui.Hint
import com.breadnot.app.ui.Label
import java.time.LocalDate

private const val PAST_DAYS = 7L

/**
 * Son 7 gün (bugün hariç); dokununca işaret konur ya da kalkar.
 * [marked] gün -> girilen miktar (miktarsızsa 0). [onChange] null miktarla işareti kaldırır.
 */
@Composable
fun PastDays(habit: Habit, today: LocalDate, marked: Map<Long, Int>, onChange: (day: Long, amount: Int?) -> Unit) {
    var ask by remember { mutableStateOf<LocalDate?>(null) }
    val days = (PAST_DAYS downTo 1).map { today.minusDays(it) }
    Label("📅 Son 7 gün")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        days.forEach { day ->
            val key = day.toEpochDay()
            val done = key in marked
            val enabled = done || key >= habit.createdDay
            val missed = !done && enabled && habit.frequency != Frequency.WEEKLY && Streaks.isScheduled(habit, day)
            val line = when {
                done -> AppColors.habitColor
                missed -> AppColors.lateColor
                else -> MaterialTheme.colorScheme.outlineVariant
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                DayText(if (day == today.minusDays(1)) "Dün" else Fmt.shortDays[day.dayOfWeek.value - 1])
                Box(
                    Modifier.padding(vertical = 4.dp).size(40.dp).clip(CircleShape)
                        .background(if (done) line else MaterialTheme.colorScheme.surface.copy(alpha = 0f))
                        .border(2.dp, line, CircleShape)
                        .clickable(enabled = enabled, onClickLabel = Fmt.dayLong(day)) {
                            when {
                                done -> onChange(key, null)
                                habit.unit.isNotBlank() -> ask = day
                                else -> onChange(key, 0)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) Text("✓", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                }
                DayText("${day.dayOfMonth}")
            }
        }
    }
    Hint("Unuttuğun güne dokunup işaretle, sonra Kaydet'e bas. Seri, zincir ve rozetler yeniden hesaplanır.")

    ask?.let { day ->
        AmountDialog(
            title = habit.name,
            question = "${Fmt.dayLong(day)}: kaç ${habit.unit}?",
            unit = habit.unit,
            initial = 0,
            onSave = { onChange(day.toEpochDay(), it); ask = null },
            onDismiss = { ask = null },
        )
    }
}

@Composable
private fun DayText(text: String) =
    Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

sealed interface PauseChoice {
    data object Keep : PauseChoice
    data object None : PauseChoice
    /** Bugünden başlayarak [days] gün; null = ben açana kadar. */
    data class Days(val days: Int?) : PauseChoice

    fun applyTo(habit: Habit, today: LocalDate): Habit = when (this) {
        Keep -> habit
        None -> Pauses.resume(habit, today)
        is Days -> Pauses.start(habit, today, days)
    }
}

private val pauseOptions = listOf(3 to "3 gün", 7 to "1 hafta", 14 to "2 hafta", null to "Ben açana kadar")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PauseOptions(habit: Habit, today: LocalDate, choice: PauseChoice, onChoice: (PauseChoice) -> Unit) {
    val current = Pauses.active(habit, today)
    Label("⏸️ Ara ver")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(choice == PauseChoice.None || (choice == PauseChoice.Keep && current == null), { onChoice(PauseChoice.None) }, { Text("Ara yok") })
        if (current != null) FilterChip(choice == PauseChoice.Keep, { onChoice(PauseChoice.Keep) }, { Text(current.returnText()) })
        pauseOptions.forEach { (days, label) ->
            FilterChip(choice == PauseChoice.Days(days), { onChoice(PauseChoice.Days(days)) }, { Text(label) })
        }
    }
    val pause = Pauses.active(choice.applyTo(habit, today), today)
    Hint(
        if (pause == null) "Tatil ya da hastalıkta rutini silmeden durdur. Geçmişin ve serin kalır."
        else "${pause.returnText()}. O zamana kadar Bugün'de görünmez, hatırlatma gelmez. Serin donar, kaldığı yerden devam eder."
    )
}

fun Pause.returnText(): String = returnDay?.let { "Dönüş: ${Fmt.date(it)}" } ?: "Sen açana kadar arada"

@Composable
fun SortDialog(habits: List<Habit>, today: LocalDate, onSave: (List<Long>) -> Unit, onDismiss: () -> Unit) {
    var order by remember { mutableStateOf(habits) }
    fun move(i: Int, by: Int) {
        order = order.toMutableList().apply { add(i + by, removeAt(i)) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rutinleri sırala") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Hint("Bugün, Özet ve Zincirim'de bu sırayla görünür.")
                order.forEachIndexed { i, h ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(h.name + if (Pauses.active(h, today) != null) " · ⏸️ arada" else "", Modifier.weight(1f))
                        TextButton(onClick = { move(i, -1) }, enabled = i > 0) { Text("▲") }
                        TextButton(onClick = { move(i, 1) }, enabled = i < order.lastIndex) { Text("▼") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(order.map { it.id }) }) { Text("Tamam") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}
