package com.breadnot.app.ui.today

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.breadnot.app.data.RoutineGroup
import com.breadnot.app.ui.Hint

private val EMOJIS = listOf("💊", "🏋️", "📚", "🧘", "💧", "🍎", "🧠", "🌙", "☀️", "🏃", "🎵", "✍️", "🧹", "💼", "❤️", "🌱")

/**
 * Rutin grubu ekleme/düzenleme: hazır listeden emoji ve başlık.
 * [onDelete] verilirse (düzenlemede) "Grubu sil" de görünür.
 */
@Composable
fun GroupDialog(
    group: RoutineGroup?,
    onSave: (RoutineGroup) -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var emoji by remember { mutableStateOf(group?.emoji ?: EMOJIS.first()) }
    var name by remember { mutableStateOf(group?.name ?: "") }
    val primary = MaterialTheme.colorScheme.primary

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (group == null) "Yeni grup" else "Grubu düzenle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // 8'erli iki düzgün satır.
                EMOJIS.chunked(8).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { e ->
                            val shape = RoundedCornerShape(10.dp)
                            Box(
                                Modifier.weight(1f).aspectRatio(1f).clip(shape)
                                    .border(2.dp, if (e == emoji) primary else Color.Transparent, shape)
                                    .clickable { emoji = e },
                                contentAlignment = Alignment.Center,
                            ) { Text(e, fontSize = 18.sp) }
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(24) },
                    label = { Text("Başlık") },
                    placeholder = { Text("ör. Takviyeler") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (onDelete != null) Hint("Silinince rutinler “🔁 Rutinler” altına döner, hiçbiri silinmez.")
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave((group ?: RoutineGroup(emoji = "", name = "")).copy(emoji = emoji, name = name.trim())) },
                enabled = name.isNotBlank(),
            ) { Text("Kaydet") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Grubu sil", color = MaterialTheme.colorScheme.error) }
                    Spacer(Modifier.size(8.dp))
                }
                TextButton(onClick = onDismiss) { Text("Vazgeç") }
            }
        },
    )
}
