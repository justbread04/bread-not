package com.breadnot.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.breadnot.app.BuildConfig
import com.breadnot.app.domain.TextSize
import com.breadnot.app.domain.ThemeMode
import com.breadnot.app.ui.SectionCard
import com.breadnot.app.ui.repository

private const val GITHUB_URL = "https://github.com/justbread04/bread-not"

/** Ayarlar: Görünüm (tema, renkler), Stil (yazı boyutu), Hakkında. */
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val prefs = repository().prefs
    val mode by prefs.themeMode.collectAsState()
    val size by prefs.textSize.collectAsState()
    val uri = LocalUriHandler.current

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("←", style = MaterialTheme.typography.headlineSmall) }
                Text("Ayarlar", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
        }

        item { Group("Görünüm") {
            Text("🌗 Tema", style = MaterialTheme.typography.titleMedium)
            Choice(ThemeMode.entries, mode, { it.label }, prefs::setThemeMode)
            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            Text("🎨 Renkler", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            PalettePicker(prefs::setPalette)
        } }

        item { Group("Stil") {
            Text("🔠 Yazı boyutu", style = MaterialTheme.typography.titleMedium)
            Choice(TextSize.entries, size, { it.label }, prefs::setTextSize)
            Text(
                "Örnek: Kitap oku · Her gün · 15 dk",
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } }

        item { Group("Hakkında") {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text("ℹ️ Sürüm", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text(BuildConfig.VERSION_NAME, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Row(Modifier.fillMaxWidth().clickable { uri.openUri(GITHUB_URL) }.padding(vertical = 4.dp)) {
                Text("🔗 GitHub sayfası", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium)
            }
        } }
    }
}

/** Başlıklı ayar grubu (not uygulamalarındaki gibi). */
@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) = Column {
    Text(
        title,
        Modifier.padding(start = 4.dp, top = 12.dp, bottom = 6.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    SectionCard(content = content)
}

/** Seçeneklerden birini seçtiren bölmeli düğme (Sistem | Açık | Koyu gibi). */
@Composable
private fun <T> Choice(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        options.forEachIndexed { i, o ->
            SegmentedButton(
                selected = o == selected,
                onClick = { onSelect(o) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                icon = {},
            ) { Text(label(o)) }
        }
    }
}
