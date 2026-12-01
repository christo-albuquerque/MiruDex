package app.mirudex.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.mirudex.model.AccentPref
import app.mirudex.model.MiruThemePrefs
import app.mirudex.ui.components.AccentSwatches
import app.mirudex.ui.components.MiruCard
import app.mirudex.ui.components.RowDivider
import app.mirudex.ui.components.SectionLabel
import app.mirudex.ui.components.SettingsRow
import app.mirudex.ui.components.SoonChip
import app.mirudex.ui.theme.LocalMiruColors
import app.mirudex.ui.theme.customAccentFromHue
import app.mirudex.ui.theme.hueOf

@Composable
fun SettingsScreen(
    prefs: MiruThemePrefs,
    versionName: String,
    onAccent: (AccentPref) -> Unit,
    onCustomAccent: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalMiruColors.current
    Column(modifier = Modifier.fillMaxSize().background(colors.page)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.text,
                )
            }
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.text,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { SectionLabel("Appearance", Modifier.padding(top = 6.dp)) }
            item { AppearanceCard(prefs, onAccent, onCustomAccent) }

            item { SectionLabel("TMDB", Modifier.padding(top = 14.dp)) }
            item { TmdbCard() }

            item { SectionLabel("Backup & Restore", Modifier.padding(top = 14.dp)) }
            item { BackupCard() }

            item { SectionLabel("Notifications", Modifier.padding(top = 14.dp)) }
            item { NotificationsCard() }

            item { SectionLabel("About", Modifier.padding(top = 14.dp)) }
            item { AboutCard(versionName) }
        }
    }
}

@Composable
private fun AppearanceCard(
    prefs: MiruThemePrefs,
    onAccent: (AccentPref) -> Unit,
    onCustomAccent: (Long) -> Unit,
) {
    val colors = LocalMiruColors.current
    MiruCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Accent",
                style = MaterialTheme.typography.titleMedium,
                color = colors.text,
            )
            Text(
                text = "Recolours the app immediately — no restart.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(14.dp))
            AccentSwatches(
                selected = prefs.accent,
                customAccent = prefs.customAccent,
                onSelect = onAccent,
            )
            if (prefs.accent == AccentPref.CUSTOM) {
                Spacer(Modifier.height(8.dp))
                HueSlider(prefs.customAccent, onCustomAccent)
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "PREVIEW",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(8.dp))
            ContinueWatchingPreview()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HueSlider(customAccent: Long, onCustomAccent: (Long) -> Unit) {
    val colors = LocalMiruColors.current
    var hue by remember { mutableFloatStateOf(hueOf(customAccent)) }
    val hueTrack = remember {
        listOf(
            Color(0xFFE50914),
            Color(0xFFF59E0B),
            Color(0xFF22C55E),
            Color(0xFF06B6D4),
            Color(0xFF3B82F6),
            Color(0xFF8B5CF6),
            Color(0xFFEC4899),
            Color(0xFFE50914),
        )
    }
    Column {
        Slider(
            value = hue,
            onValueChange = { value ->
                hue = value
                onCustomAccent(customAccentFromHue(value))
            },
            valueRange = 0f..360f,
            colors = SliderDefaults.colors(
                thumbColor = Color.Transparent,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent,
            ),
            track = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(hueTrack)),
                )
            },
            thumb = {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .border(2.dp, colors.text, CircleShape),
                )
            },
        )
        Text(
            text = "Drag to choose a hue",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
private fun ContinueWatchingPreview() {
    val colors = LocalMiruColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(colors.raised, colors.surface))),
    ) {
        Column(
            modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
        ) {
            Text(
                text = "S1 E4 · The Long Night",
                style = MaterialTheme.typography.labelLarge,
                color = colors.text,
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.text.copy(alpha = 0.16f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.46f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(colors.accent),
                )
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(colors.accent),
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = colors.onAccent,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun TmdbCard() {
    val colors = LocalMiruColors.current
    MiruCard {
        SettingsRow(
            title = "API key",
            subtitle = "Bring your own TMDB key. No shared key, no account.",
            detail = "Soon",
            enabled = false,
        )
        RowDivider()
        SettingsRow(title = "Language", detail = "English (US)", enabled = false)
        RowDivider()
        SettingsRow(title = "Region", detail = "Automatic", enabled = false)
        RowDivider()
        Text(
            text = "This product uses the TMDB API but is not endorsed or certified by TMDB.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun BackupCard() {
    val colors = LocalMiruColors.current
    MiruCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Keep a copy of your library",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                )
                Text(
                    text = "Local files or a Google Drive folder.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
            SoonChip()
        }
        RowDivider()
        SettingsRow(title = "Export backup", enabled = false)
        RowDivider()
        SettingsRow(title = "Import backup", enabled = false)
        RowDivider()
        SettingsRow(title = "Backup folder", detail = "Not set", enabled = false)
        RowDivider()
        SettingsRow(title = "Automatic backup", detail = "Off", enabled = false)
        RowDivider()
        SettingsRow(title = "Last backup", detail = "Never", enabled = false)
    }
}

@Composable
private fun NotificationsCard() {
    val colors = LocalMiruColors.current
    MiruCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "New episode reminders",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                )
                Text(
                    text = "Airing alerts on this device. Not built yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
            SoonChip()
        }
    }
}

@Composable
private fun AboutCard(versionName: String) {
    val colors = LocalMiruColors.current
    MiruCard {
        SettingsRow(title = "Version", detail = versionName, enabled = false)
        RowDivider()
        SettingsRow(title = "Licence", detail = "MIT", enabled = false)
        RowDivider()
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "All your data stays on this phone. MiruDex has no accounts and talks only to TMDB.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Metadata and artwork provided by TMDB.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary.copy(alpha = 0.8f),
            )
        }
    }
}
