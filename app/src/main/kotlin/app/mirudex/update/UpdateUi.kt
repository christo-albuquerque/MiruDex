package app.mirudex.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mirudex.BuildConfig
import app.mirudex.ui.components.MiruCard
import app.mirudex.ui.components.RowDivider
import app.mirudex.ui.components.SettingsRow
import app.mirudex.ui.theme.LocalMiruColors

/** Settings -> Updates. */
@Composable
fun UpdatesCard(updater: Updater) {
    val ctx = LocalContext.current
    val colors = LocalMiruColors.current
    val state by updater.state.collectAsStateWithLifecycle()
    val prefs by updater.settings.prefs.collectAsStateWithLifecycle(initialValue = null)
    val p = prefs ?: return
    var showFrequency by remember { mutableStateOf(false) }
    val busy = state is UpdateState.Checking || state is UpdateState.Downloading || state is UpdateState.Installing

    MiruCard {
        SettingsRow(
            title = "Check for updates",
            subtitle = statusText(state, p.lastCheck),
            icon = Icons.Rounded.Update,
            enabled = !busy,
            onClick = updater::checkNow,
        )
        when (val s = state) {
            is UpdateState.Available -> {
                RowDivider()
                SettingsRow(
                    title = "Install ${s.release.name}",
                    subtitle = s.release.notes.take(240).ifBlank { null },
                    icon = Icons.Rounded.SystemUpdate,
                    onClick = { updater.install(s.release) },
                )
            }
            is UpdateState.NeedsPermission -> {
                RowDivider()
                SettingsRow(
                    title = "Install ${s.release.name}",
                    subtitle = "Allow MiruDex to install apps first",
                    icon = Icons.Rounded.SystemUpdate,
                    onClick = {
                        openInstallPermission(ctx)
                        updater.permissionRequested()
                    },
                )
            }
            is UpdateState.Downloading -> {
                RowDivider()
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(
                        text = "Downloading ${s.release.name} \u00B7 ${(s.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { s.progress },
                        color = colors.accent,
                        trackColor = colors.raised,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            UpdateState.Installing -> {
                RowDivider()
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(
                        text = "Installing update\u2026",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        color = colors.accent,
                        trackColor = colors.raised,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            else -> Unit
        }
        RowDivider()
        SettingsRow(
            title = "Check automatically",
            subtitle = "Only while MiruDex is open",
            icon = Icons.Rounded.Autorenew,
            trailing = {
                Switch(
                    checked = p.autoCheck,
                    onCheckedChange = { updater.setAutoCheck(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = colors.accent),
                )
            },
        )
        if (p.autoCheck) {
            RowDivider()
            SettingsRow(
                title = "How often",
                detail = frequencyLabel(p.frequency),
                icon = Icons.Rounded.Schedule,
                onClick = { showFrequency = true },
            )
            RowDivider()
            SettingsRow(
                title = "Install automatically",
                subtitle = "Download and install without asking first",
                icon = Icons.Rounded.Download,
                trailing = {
                    Switch(
                        checked = p.autoInstall,
                        onCheckedChange = { updater.setAutoInstall(it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.accent),
                    )
                },
            )
        }
    }

    if (BuildConfig.DEBUG) {
        Text(
            text = "Debug build: updates are release builds and install as the release app, not over this one.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        )
    }

    if (showFrequency) {
        FrequencyDialog(
            selected = p.frequency,
            onSelect = {
                updater.setFrequency(it)
                showFrequency = false
            },
            onDismiss = { showFrequency = false },
        )
    }
}

/** Shown over any screen when an automatic check finds an update or needs the install permission. */
@Composable
fun UpdatePromptDialog(updater: Updater) {
    val ctx = LocalContext.current
    val state by updater.state.collectAsStateWithLifecycle()
    when (val s = state) {
        is UpdateState.Available -> if (s.prompt) AlertDialog(
            onDismissRequest = updater::dismissPrompt,
            title = { Text("Update available") },
            text = {
                Text(
                    s.release.name + if (s.release.notes.isNotBlank()) "\n\n" + s.release.notes.take(600) else "",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    updater.dismissPrompt()
                    updater.install(s.release)
                }) { Text("Update") }
            },
            dismissButton = { TextButton(onClick = updater::dismissPrompt) { Text("Later") } },
        )
        is UpdateState.NeedsPermission -> AlertDialog(
            onDismissRequest = updater::installCancelled,
            title = { Text("Update available") },
            text = {
                Text(
                    "To install updates, Android needs you to allow MiruDex to install apps. " +
                        "Turn on \"Allow from this source\", come back, and install again.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    openInstallPermission(ctx)
                    updater.permissionRequested()
                }) { Text("Open settings") }
            },
            dismissButton = { TextButton(onClick = updater::installCancelled) { Text("Later") } },
        )
        else -> Unit
    }
}

@Composable
private fun FrequencyDialog(
    selected: CheckFrequency,
    onSelect: (CheckFrequency) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalMiruColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("How often") },
        text = {
            Column {
                CheckFrequency.entries.forEach { f ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(f) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = f == selected, onClick = { onSelect(f) })
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = frequencyLabel(f),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.text,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

private fun openInstallPermission(ctx: Context) {
    ctx.startActivity(
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")),
    )
}

private fun frequencyLabel(f: CheckFrequency): String = when (f) {
    CheckFrequency.OnLaunch -> "Every launch"
    CheckFrequency.Daily -> "Daily"
    CheckFrequency.Weekly -> "Weekly"
}

@Composable
private fun statusText(s: UpdateState, lastCheck: Long): String = when (s) {
    UpdateState.Checking -> "Checking\u2026"
    UpdateState.UpToDate -> "Up to date \u00B7 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
    is UpdateState.Available -> "${s.release.name} is available"
    is UpdateState.NeedsPermission -> "${s.release.name} is available"
    is UpdateState.Downloading -> "Downloading\u2026 ${(s.progress * 100).toInt()}%"
    UpdateState.Installing -> "Installing\u2026"
    is UpdateState.Failed -> when (s.kind) {
        UpdateException.Kind.NotFound -> "No release found on GitHub"
        UpdateException.Kind.RateLimited -> "GitHub is rate-limiting; try again later"
        UpdateException.Kind.NoApk -> "The latest release has no APK"
        UpdateException.Kind.BadRelease -> "The latest release isn't a MiruDex build"
        UpdateException.Kind.Network -> "Couldn't reach GitHub"
        UpdateException.Kind.BadApk, null -> "Update failed"
    } + (s.detail?.let { " ($it)" } ?: "")
    UpdateState.Idle -> if (lastCheck > 0) {
        "Last checked ${DateUtils.getRelativeTimeSpanString(lastCheck)}"
    } else {
        "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
    }
}
