package app.mirudex.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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
import java.util.Locale

@Composable
fun SettingsScreen(
    prefs: MiruThemePrefs,
    versionName: String,
    tmdbState: TmdbSettingsState,
    dataState: DataSettingsState,
    debugBuild: Boolean,
    onSaveKey: (String) -> Unit,
    onClearKey: () -> Unit,
    onDismissKeyStatus: () -> Unit,
    onLanguage: (String) -> Unit,
    onRegion: (String) -> Unit,
    onAccent: (AccentPref) -> Unit,
    onCustomAccent: (Long) -> Unit,
    onOpenStats: () -> Unit,
    onOpenLicences: () -> Unit,
    onClearCache: () -> Unit,
    onClearAll: () -> Unit,
    onLoadDemo: () -> Unit,
    onDismissMessage: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalMiruColors.current
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(dataState.message) {
        val message = dataState.message ?: return@LaunchedEffect
        snackbar.showSnackbar(message)
        onDismissMessage()
    }

    Box(modifier = Modifier.fillMaxSize()) {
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
                item { SectionLabel("TMDB", Modifier.padding(top = 6.dp)) }
                item {
                    TmdbCard(
                        state = tmdbState,
                        onSaveKey = onSaveKey,
                        onClearKey = onClearKey,
                        onDismissKeyStatus = onDismissKeyStatus,
                        onLanguage = onLanguage,
                        onRegion = onRegion,
                    )
                }

                item { SectionLabel("Your data", Modifier.padding(top = 14.dp)) }
                item {
                    DataCard(
                        state = dataState,
                        onOpenStats = onOpenStats,
                        onClearCache = onClearCache,
                        onClearAll = onClearAll,
                    )
                }

                item { SectionLabel("Appearance", Modifier.padding(top = 14.dp)) }
                item { AppearanceCard(prefs, onAccent, onCustomAccent) }

                item { SectionLabel("Backup & Restore", Modifier.padding(top = 14.dp)) }
                item { BackupCard() }

                item { SectionLabel("Notifications", Modifier.padding(top = 14.dp)) }
                item { NotificationsCard() }

                item { SectionLabel("About", Modifier.padding(top = 14.dp)) }
                item { AboutCard(versionName, onOpenLicences) }

                if (debugBuild) {
                    item { SectionLabel("Developer", Modifier.padding(top = 14.dp)) }
                    item {
                        DebugCard(
                            busy = dataState.busy,
                            onLoadDemo = onLoadDemo,
                            onOpenStats = onOpenStats,
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/** Data card actions that need a confirmation before they touch anything. */
private enum class DataAction { ClearCache, ClearAll }

@Composable
private fun DataCard(
    state: DataSettingsState,
    onOpenStats: () -> Unit,
    onClearCache: () -> Unit,
    onClearAll: () -> Unit,
) {
    val colors = LocalMiruColors.current
    var confirm by remember { mutableStateOf<DataAction?>(null) }
    val usage = state.usage

    MiruCard {
        SettingsRow(
            title = "Viewing stats",
            subtitle = "This week and all time",
            icon = Icons.Rounded.BarChart,
            onClick = onOpenStats,
        )
        RowDivider()
        SettingsRow(
            title = "On this phone",
            detail = usage?.let { formatBytes(it.totalBytes) } ?: "\u2026",
            enabled = false,
        )
        RowDivider()
        SettingsRow(
            title = "Library",
            subtitle = usage?.let {
                "${it.tracked} tracked \u00B7 ${it.episodes} episodes cached"
            } ?: "Reading\u2026",
            detail = usage?.let { "${it.titles} titles" },
            enabled = false,
        )
        RowDivider()
        SettingsRow(
            title = "Artwork cache",
            detail = usage?.let { formatBytes(it.artworkBytes) } ?: "\u2026",
            enabled = false,
        )
        RowDivider()
        SettingsRow(
            title = "Clear cached details",
            subtitle = "Keeps your library and progress",
            enabled = !state.busy,
            onClick = { confirm = DataAction.ClearCache },
        )
        RowDivider()
        SettingsRow(
            title = "Clear all data",
            subtitle = "Removes every title, mark and cached detail",
            enabled = !state.busy,
            danger = true,
            onClick = { confirm = DataAction.ClearAll },
            trailing = {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = colors.negative,
                    modifier = Modifier.size(20.dp),
                )
            },
        )
    }

    when (confirm) {
        DataAction.ClearCache -> AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Clear cached details?") },
            text = {
                Text(
                    "Artwork and details for titles outside your library are removed. " +
                        "Your watchlist, progress and TMDB key stay.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    onClearCache()
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )

        DataAction.ClearAll -> AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Clear all data?") },
            text = {
                Text(
                    "Every tracked title, episode mark and cached detail is removed from this phone. " +
                        "The TMDB key and appearance settings stay. This cannot be undone.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    onClearAll()
                }) {
                    Text("Erase", color = colors.negative)
                }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )

        null -> Unit
    }
}

@Composable
private fun DebugCard(busy: Boolean, onLoadDemo: () -> Unit, onOpenStats: () -> Unit) {
    MiruCard {
        SettingsRow(
            title = "Load demo library",
            subtitle = "Synthetic titles with progress, no network needed",
            enabled = !busy,
            onClick = onLoadDemo,
        )
        RowDivider()
        SettingsRow(title = "Open stats", onClick = onOpenStats)
        RowDivider()
        SettingsRow(title = "Build", detail = "debug", enabled = false)
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.getDefault(), "%.0f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.getDefault(), "%.1f MB", mb)
    return String.format(Locale.getDefault(), "%.2f GB", mb / 1024.0)
}

@Composable
private fun TmdbCard(
    state: TmdbSettingsState,
    onSaveKey: (String) -> Unit,
    onClearKey: () -> Unit,
    onDismissKeyStatus: () -> Unit,
    onLanguage: (String) -> Unit,
    onRegion: (String) -> Unit,
) {
    val colors = LocalMiruColors.current
    var keyDialog by remember { mutableStateOf(false) }
    var languageDialog by remember { mutableStateOf(false) }
    var regionDialog by remember { mutableStateOf(false) }

    MiruCard {
        SettingsRow(
            title = "API key",
            subtitle = "Bring your own TMDB key. No shared key, no account.",
            detail = if (state.hasKey) "Saved" else "Not set",
            onClick = { keyDialog = true },
        )
        if (state.hasKey) {
            RowDivider()
            SettingsRow(
                title = "Remove key",
                subtitle = "Search stops until a key is added again.",
                onClick = onClearKey,
            )
        }
        RowDivider()
        SettingsRow(
            title = "Language",
            detail = languageLabel(state.language),
            onClick = { languageDialog = true },
        )
        RowDivider()
        SettingsRow(
            title = "Region",
            detail = regionLabel(state.region),
            onClick = { regionDialog = true },
        )
        RowDivider()
        Text(
            text = "This product uses the TMDB API but is not endorsed or certified by TMDB.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.padding(16.dp),
        )
    }

    if (keyDialog) {
        KeyDialog(
            state = state,
            onSave = onSaveKey,
            onDismiss = {
                keyDialog = false
                onDismissKeyStatus()
            },
        )
    }

    if (languageDialog) {
        ChoiceDialog(
            title = "Language",
            options = LANGUAGES,
            selected = state.language,
            onSelect = {
                onLanguage(it)
                languageDialog = false
            },
            onDismiss = { languageDialog = false },
        )
    }

    if (regionDialog) {
        ChoiceDialog(
            title = "Region",
            options = REGIONS,
            selected = state.region,
            onSelect = {
                onRegion(it)
                regionDialog = false
            },
            onDismiss = { regionDialog = false },
        )
    }
}

@Composable
private fun KeyDialog(
    state: TmdbSettingsState,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalMiruColors.current
    var draft by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val status = state.keyStatus
    val busy = status == KeyStatus.Testing

    LaunchedEffect(status) {
        if (status == KeyStatus.Saved) onDismiss()
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (state.hasKey) "Replace TMDB key" else "TMDB API key") },
        text = {
            Column {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    label = { Text("Key") },
                    placeholder = { Text("32-character v3 key or v4 token") },
                    visualTransformation = if (visible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (visible) "Hide key" else "Show key",
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                when (status) {
                    KeyStatus.Testing -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = colors.accent,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Checking with TMDB\u2026",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }

                    KeyStatus.Saved -> Text(
                        text = "Key verified and saved.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.positive,
                    )

                    is KeyStatus.Failed -> Text(
                        text = keyErrorText(status.error, status.message),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.negative,
                    )

                    KeyStatus.Idle -> Text(
                        text = "The key is stored encrypted on this phone and never leaves it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(draft) },
                enabled = draft.isNotBlank() && !busy,
            ) {
                Text(if (state.hasKey) "Replace" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        },
    )
}

@Composable
private fun ChoiceDialog(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalMiruColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                options.forEach { (code, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(code) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = code == selected,
                            onClick = { onSelect(code) },
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.text,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}

private fun keyErrorText(error: app.mirudex.model.LoadError, message: String?): String = when (error) {
    app.mirudex.model.LoadError.NoKey -> "Add a key first."
    app.mirudex.model.LoadError.InvalidKey -> message ?: "TMDB rejected that key."
    app.mirudex.model.LoadError.Offline -> "No connection. Check your network and try again."
    app.mirudex.model.LoadError.RateLimited -> "TMDB is limiting requests. Wait a moment and try again."
    app.mirudex.model.LoadError.NotFound -> "TMDB could not find that key."
    app.mirudex.model.LoadError.Server -> "TMDB did not answer. Try again shortly."
}

private fun languageLabel(code: String): String =
    LANGUAGES.firstOrNull { it.first == code }?.second ?: code

private fun regionLabel(code: String): String =
    REGIONS.firstOrNull { it.first == code }?.second ?: code

private val LANGUAGES = listOf(
    "en-US" to "English (US)",
    "en-GB" to "English (UK)",
    "ja-JP" to "Japanese",
    "ko-KR" to "Korean",
    "zh-CN" to "Chinese (Simplified)",
    "es-ES" to "Spanish",
    "fr-FR" to "French",
    "de-DE" to "German",
    "pt-BR" to "Portuguese (Brazil)",
    "it-IT" to "Italian",
)

private val REGIONS = listOf(
    "AUTO" to "Automatic",
    "US" to "United States",
    "GB" to "United Kingdom",
    "CA" to "Canada",
    "AU" to "Australia",
    "JP" to "Japan",
    "KR" to "South Korea",
    "CN" to "China",
    "BR" to "Brazil",
    "MX" to "Mexico",
    "DE" to "Germany",
    "FR" to "France",
    "ES" to "Spain",
    "IT" to "Italy",
    "IN" to "India",
)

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
                text = "Recolours the app immediately \u2014 no restart.",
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
                text = "S1 E4 \u00B7 The Long Night",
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
private fun AboutCard(versionName: String, onOpenLicences: () -> Unit) {
    val colors = LocalMiruColors.current
    MiruCard {
        SettingsRow(title = "Version", detail = versionName, enabled = false)
        RowDivider()
        SettingsRow(
            title = "Licences and attribution",
            detail = "MIT \u00B7 Apache 2.0",
            onClick = onOpenLicences,
        )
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
