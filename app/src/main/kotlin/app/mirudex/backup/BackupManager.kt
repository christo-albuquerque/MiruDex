package app.mirudex.backup

import android.content.Context
import android.net.Uri
import app.mirudex.data.BackupPreferences
import app.mirudex.data.HomePreferences
import app.mirudex.data.LibraryRepository
import app.mirudex.data.ThemePreferences
import app.mirudex.data.TmdbRepository
import app.mirudex.data.backup.BackupParse
import app.mirudex.data.backup.BackupPreview
import app.mirudex.data.backup.BackupSettings
import app.mirudex.data.backup.CsvParse
import app.mirudex.data.backup.RestoreMode
import app.mirudex.data.backup.RestoreOutcome
import app.mirudex.data.backup.WatchloomParse
import app.mirudex.model.AccentPref
import app.mirudex.model.encodeHomeSections
import kotlinx.coroutines.flow.first

/** The file's first line of defence: what the picker gave us before anything is written. */
sealed interface BackupOpened {
    data class Ok(val text: String, val preview: BackupPreview) : BackupOpened
    data class Failed(val reason: BackupFailure) : BackupOpened
}

enum class BackupFailure { UNREADABLE, INVALID, NEWER, EMPTY }

/**
 * Glue between the Settings screen and the data layer: reads and writes SAF documents, keeps the
 * backup folder preference, and applies the settings carried inside a MiruDex backup.
 */
class BackupManager(
    private val context: Context,
    private val library: LibraryRepository,
    private val tmdb: TmdbRepository,
    private val theme: ThemePreferences,
    private val home: HomePreferences,
    private val prefs: BackupPreferences,
) {

    fun suggestedName(): String = library.backup.fileName()

    fun suggestedCsvName(): String = library.backup.csvFileName()

    suspend fun exportText(): String {
        val appearance = theme.prefs.first()
        val layout = home.layout.first()
        return library.backup.export(
            BackupSettings(
                language = tmdb.language.first(),
                region = tmdb.region.first(),
                accent = appearance.accent.name,
                customAccent = appearance.customAccent,
                homeOrder = encodeHomeSections(layout.order),
                homeHidden = encodeHomeSections(layout.hidden),
                homeCollapsed = encodeHomeSections(layout.collapsed),
            ),
        )
    }

    suspend fun exportCsvText(): String = library.backup.exportCsv()

    /** Manual export: the user already chose the destination document. */
    suspend fun writeTo(uri: Uri) {
        BackupFiles.write(context, uri, exportText())
    }

    /** Manual CSV export: a flat file for a spreadsheet, not a full restore point. */
    suspend fun writeCsvTo(uri: Uri) {
        BackupFiles.write(context, uri, exportCsvText())
    }

    suspend fun open(uri: Uri): BackupOpened {
        val text = runCatching { BackupFiles.read(context, uri) }
            .getOrElse { return BackupOpened.Failed(BackupFailure.UNREADABLE) }
        return when (val own = library.backup.parse(text)) {
            is BackupParse.Ok -> BackupOpened.Ok(text, library.backup.preview(own.envelope))
            BackupParse.Newer -> BackupOpened.Failed(BackupFailure.NEWER)
            BackupParse.Empty -> BackupOpened.Failed(BackupFailure.EMPTY)
            BackupParse.Invalid -> when (val watchloom = library.backup.parseWatchloom(text)) {
                is WatchloomParse.Ok -> BackupOpened.Ok(text, watchloom.data.preview)
                WatchloomParse.Newer -> BackupOpened.Failed(BackupFailure.NEWER)
                WatchloomParse.Empty -> BackupOpened.Failed(BackupFailure.EMPTY)
                WatchloomParse.Invalid -> when (val csv = library.backup.parseCsv(text)) {
                    is CsvParse.Ok -> BackupOpened.Ok(
                        text,
                        library.backup.previewCsv(csv.rows, csv.exportedAt),
                    )
                    CsvParse.Invalid -> BackupOpened.Failed(BackupFailure.INVALID)
                    CsvParse.Empty -> BackupOpened.Failed(BackupFailure.EMPTY)
                }
            }
        }
    }

    /** Restores either format; the parser decides which one the text is. */
    suspend fun restore(text: String, mode: RestoreMode): RestoreOutcome? {
        val own = library.backup.parse(text)
        if (own is BackupParse.Ok) {
            val outcome = library.backup.restore(own.envelope, mode)
            applySettings(own.envelope.settings)
            return outcome
        }
        val watchloom = library.backup.parseWatchloom(text)
        if (watchloom is WatchloomParse.Ok) {
            return library.backup.importLibrary(watchloom.data, mode)
        }
        val csv = library.backup.parseCsv(text)
        if (csv is CsvParse.Ok) {
            return library.backup.importCsv(csv.rows, mode)
        }
        return null
    }

    private suspend fun applySettings(settings: BackupSettings) {
        runCatching { tmdb.setLanguage(settings.language) }
        runCatching { tmdb.setRegion(settings.region) }
        AccentPref.entries.firstOrNull { it.name == settings.accent }?.let { theme.setAccent(it) }
        if (settings.customAccent != 0L) theme.setCustomAccent(settings.customAccent)
        runCatching {
            home.restore(settings.homeOrder, settings.homeHidden, settings.homeCollapsed)
        }
    }

    // --- Folder and automatic backups ---------------------------------------------

    suspend fun folder(): String? = prefs.folderUri.first()

    suspend fun folderName(): String? = prefs.folderName.first()

    suspend fun autoEnabled(): Boolean = prefs.autoEnabled.first()

    suspend fun lastBackupAt(): Long? = prefs.lastBackupAt.first()

    /** The newest backup already in the chosen folder, ready for the preview dialog. */
    suspend fun latest(): Uri? {
        val folder = prefs.folderUri.first() ?: return null
        return BackupFiles.newest(context, Uri.parse(folder))
    }

    /** Best-effort metadata refresh after an import; the library is already usable without it. */
    suspend fun enrichImported() {
        runCatching { library.enrichImported() }
    }

    suspend fun setFolder(uri: Uri): Boolean {
        val name = BackupFiles.folderName(context, uri) ?: return false
        BackupFiles.takePermission(context, uri)
        prefs.setFolder(uri.toString(), name)
        prefs.setAutoEnabled(true)
        AutoBackup.schedule(context, true)
        return true
    }

    suspend fun clearFolder() {
        prefs.setFolder(null, null)
        prefs.setAutoEnabled(false)
        AutoBackup.schedule(context, false)
    }

    suspend fun setAuto(enabled: Boolean): Boolean {
        if (enabled && prefs.folderUri.first() == null) return false
        prefs.setAutoEnabled(enabled)
        AutoBackup.schedule(context, enabled)
        return true
    }

    /** Writes one automatic backup into the chosen folder and prunes the oldest. */
    suspend fun backupNow(): Boolean {
        val folder = prefs.folderUri.first() ?: return false
        val tree = Uri.parse(folder)
        val uri = BackupFiles.create(context, tree, library.backup.autoFileName()) ?: return false
        BackupFiles.write(context, uri, exportText())
        BackupFiles.prune(context, tree, keep = 10)
        prefs.setLastBackupAt(System.currentTimeMillis())
        return true
    }
}
