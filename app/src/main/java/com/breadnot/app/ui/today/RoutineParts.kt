package com.breadnot.app.ui.today

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.breadnot.app.data.Frequency
import com.breadnot.app.data.Habit
import com.breadnot.app.domain.AppColors
import com.breadnot.app.domain.Fmt
import com.breadnot.app.domain.StreakInfo

/** Rutinlerin Bugün ekranındaki parçaları: işaret düğmesi, seri alevi, miktar girişi. */

fun Habit.frequencyText(): String = when (frequency) {
    Frequency.DAILY -> "Her gün"
    Frequency.WEEKLY -> "Haftada $timesPerWeek kez"
    Frequency.DAYS -> Fmt.shortDays.filterIndexed { i, _ -> daysMask and (1 shl i) != 0 }.joinToString(" · ")
    Frequency.INTERVAL -> if (intervalDays <= 1) "Her gün" else "$intervalDays günde bir"
}

/** Büyük, dokunması keyifli işaret düğmesi. */
@Composable
private fun CheckButton(done: Boolean, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val scale by animateFloatAsState(if (done) 1.08f else 1f, spring(dampingRatio = 0.35f), label = "s")
    val bg by animateColorAsState(if (done) AppColors.habitColor else Color.Transparent, label = "c")
    Box(
        Modifier
            .size(46.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(bg, CircleShape)
            .border(2.dp, AppColors.habitColor, CircleShape)
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(if (done) "✓" else "", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * Rutin işaret düğmesi. Miktar takibi olan rutinlerde (ör. kitap -> sayfa)
 * işaretlerken önce "kaç sayfa?" diye sorar.
 */
@Composable
fun HabitCheck(habit: Habit, done: Boolean, amount: Int, onToggle: () -> Unit, onAmount: (Int) -> Unit) {
    var ask by remember { mutableStateOf(false) }
    CheckButton(done) { if (!done && habit.unit.isNotBlank()) ask = true else onToggle() }
    if (ask) HabitAmountDialog(habit, amount, onSave = { ask = false; onAmount(it) }, onDismiss = { ask = false })
}

/** Rutinin altında: "📏 Bugün 25 sayfa · değiştir" ya da "📏 Bugün kaç sayfa? Gir". */
@Composable
fun AmountLine(habit: Habit, amount: Int, onAmount: (Int) -> Unit) {
    if (habit.unit.isBlank()) return
    var ask by remember { mutableStateOf(false) }
    Text(
        if (amount > 0) "📏 Bugün $amount ${habit.unit} · değiştir" else "📏 Bugün kaç ${habit.unit}? Gir",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = AppColors.accentColor,
        modifier = Modifier.clickable { ask = true }.padding(vertical = 4.dp),
    )
    if (ask) HabitAmountDialog(habit, amount, onSave = { ask = false; onAmount(it) }, onDismiss = { ask = false })
}

/** 🔥 seri (gün) ve altında bu haftanın durumu. */
@Composable
fun StreakFlame(info: StreakInfo) {
    Column(horizontalAlignment = Alignment.End) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (info.current > 0) "🔥" else "🌑", fontSize = 18.sp)
            Spacer(Modifier.width(2.dp))
            Text(
                "${info.current}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (info.current > 0) AppColors.habitColor else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text("gün", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Haftanın gereken günleri dolana kadar sayaç, dolunca ✓ ve ekstra günler.
        Text(
            if (!info.weekOk) "hafta ${info.doneThisWeek}/${info.needed}"
            else if (info.extra > 0) "✓ +${info.extra} ekstra" else "✓ hafta tamam",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (info.weekOk) FontWeight.SemiBold else FontWeight.Normal,
            color = if (info.weekOk) AppColors.goodColor else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HabitAmountDialog(habit: Habit, initial: Int, onSave: (Int) -> Unit, onDismiss: () -> Unit) =
    AmountDialog(habit.name, "Bugün kaç ${habit.unit}?", habit.unit, initial, onSave, onDismiss)

/** "Bugün kaç sayfa?" penceresi (rutinler ve toplam hedefli görevler için). */
@Composable
fun AmountDialog(title: String, question: String, unit: String, initial: Int, onSave: (Int) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(if (initial > 0) initial.toString() else "") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val n = text.toIntOrNull()?.takeIf { it > 0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(question)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit).take(5) },
                    singleLine = true,
                    suffix = { Text(unit) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { n?.let(onSave) }),
                    modifier = Modifier.focusRequester(focus),
                )
            }
        },
        confirmButton = { TextButton(onClick = { n?.let(onSave) }, enabled = n != null) { Text("Kaydet") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}
