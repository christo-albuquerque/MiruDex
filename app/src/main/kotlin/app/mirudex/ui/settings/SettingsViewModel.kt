package app.mirudex.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.mirudex.backup.BackupFailure
import app.mirudex.backup.BackupManager
import app.mirudex.backup.BackupOpened
import app.mirudex.data.LibraryRepository
import app.mirudex.data.TmdbRepository
import app.mirudex.data.backup.BackupPreview
import app.mirudex.data.backup.RestoreMode
import app.mirudex.demo.DemoLibrary
import app.mirudex.model.LoadError
import app.mirudex.storage.StorageRepository
import app.mirudex.storage.StorageUsage
import app.mirudex.tmdb.TmdbResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface KeyStatus {
    data object Idle : KeyStatus
    data object Testing : KeyStatus
    data object Saved : KeyStatus
    data class Failed(val error: LoadError, val message: String?) : KeyStatus
}

data class TmdbSettingsState(
    val hasKey: Boolean = false,
    val language: String = "en-US",
    val region: String = "AUTO",
    val keyStatus: KeyStatus = KeyStatus.Idle,
)

/** What the data card shows and the one-shot message its action produced. */
data class DataSettingsState(
    val usage: StorageUsage? = null,
    val busy: Boolean = false,
    val message: String? = null,
)

/** The Backup & Restore card: folder, schedule, last run and the pending import preview. */
data class BackupState(
    val folderName: String? = null,
    val autoEnabled: Boolean = false,
    val lastBackupAt: Long? = null,
    val busy: Boolean = false,
    val message: String? = null,
    val preview: BackupPreview? = null,
    val pendingText: String? = null,
)

class SettingsViewModel(
    private val repository: TmdbRepository,
    private val library: LibraryRepository,
    private val storage: StorageRepository,
    private val backups: BackupManager,
) : ViewModel() {

    private val keyStatus = MutableStateFlow<KeyStatus>(KeyStatus.Idle)
    private val dataState = MutableStateFlow(DataSettingsState())
    private val backupState = MutableStateFlow(BackupState())

    val state: StateFlow<TmdbSettingsState> = combine(
        repository.hasKey,
        repository.language,
        repository.region,
        keyStatus,
    ) { hasKey, language, region, status ->
        TmdbSettingsState(
            hasKey = hasKey,
            language = language,
            region = region,
            keyStatus = status,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TmdbSettingsState())

    val data: StateFlow<DataSettingsState> = dataState.asStateFlow()
    val backup: StateFlow<BackupState> = backupState.asStateFlow()

    init {
        refreshData()
        refreshBackup()
    }

    fun saveKey(raw: String) {
        if (keyStatus.value == KeyStatus.Testing) return
        keyStatus.value = KeyStatus.Testing
        viewModelScope.launch {
            keyStatus.value = when (val result = repository.saveKey(raw)) {
                is TmdbResult.Success -> KeyStatus.Saved
                is TmdbResult.Failure -> KeyStatus.Failed(result.error, result.message)
            }
        }
    }

    fun clearKey() {
        viewModelScope.launch {
            repository.clearKey()
            keyStatus.value = KeyStatus.Idle
        }
    }

    fun dismissKeyStatus() {
        keyStatus.value = KeyStatus.Idle
    }

    fun setLanguage(language: String) {
        viewModelScope.launch { repository.setLanguage(language) }
    }

    fun setRegion(region: String) {
        viewModelScope.launch { repository.setRegion(region) }
    }

    fun refreshData() {
        viewModelScope.launch {
            runCatching { storage.usage() }.onSuccess { usage ->
                dataState.update { it.copy(usage = usage) }
            }
        }
    }

    fun clearCache() {
        if (dataState.value.busy) return
        viewModelScope.launch {
            dataState.update { it.copy(busy = true) }
            val removed = storage.clearCache()
            val usage = storage.usage()
            dataState.update {
                it.copy(
                    usage = usage,
                    busy = false,
                    message = if (removed == 0) {
                        "Nothing cached to clear."
                    } else {
                        "Cleared $removed cached ${if (removed == 1) "title" else "titles"}."
                    },
                )
            }
        }
    }

    fun clearAll() {
        if (dataState.value.busy) return
        viewModelScope.launch {
            dataState.update { it.copy(busy = true) }
            storage.clearAll()
            val usage = storage.usage()
            dataState.update {
                it.copy(usage = usage, busy = false, message = "Library cleared.")
            }
        }
    }

    /** Debug builds only: fills an empty install with titles and progress for screenshots. */
    fun loadDemo() {
        if (dataState.value.busy) return
        viewModelScope.launch {
            dataState.update { it.copy(busy = true) }
            DemoLibrary.populate(library)
            val usage = storage.usage()
            dataState.update {
                it.copy(usage = usage, busy = false, message = "Demo library loaded.")
            }
        }
    }

    fun dismissMessage() {
        dataState.update { it.copy(message = null) }
    }

    // --- Backup & Restore ---------------------------------------------------------

    fun suggestedBackupName(): String = backups.suggestedName()

    fun suggestedCsvName(): String = backups.suggestedCsvName()

    fun refreshBackup() {
        viewModelScope.launch {
            val folder = runCatching { backups.folderName() }.getOrNull()
            val auto = runCatching { backups.autoEnabled() }.getOrDefault(false)
            val last = runCatching { backups.lastBackupAt() }.getOrNull()
            backupState.update {
                it.copy(folderName = folder, autoEnabled = auto, lastBackupAt = last)
            }
        }
    }

    fun exportBackup(uri: Uri) {
        if (backupState.value.busy) return
        viewModelScope.launch {
            backupState.update { it.copy(busy = true) }
            val message = runCatching { backups.writeTo(uri) }
                .fold(
                    onSuccess = { "Backup saved." },
                    onFailure = { "Could not write that file." },
                )
            backupState.update { it.copy(busy = false, message = message) }
        }
    }

    fun exportCsv(uri: Uri) {
        if (backupState.value.busy) return
        viewModelScope.launch {
            backupState.update { it.copy(busy = true) }
            val message = runCatching { backups.writeCsvTo(uri) }
                .fold(
                    onSuccess = { "CSV saved." },
                    onFailure = { "Could not write that file." },
                )
            backupState.update { it.copy(busy = false, message = message) }
        }
    }

    fun openBackup(uri: Uri) {
        if (backupState.value.busy) return
        viewModelScope.launch {
            backupState.update { it.copy(busy = true) }
            when (val opened = backups.open(uri)) {
                is BackupOpened.Ok -> backupState.update {
                    it.copy(
                        busy = false,
                        preview = opened.preview,
                        pendingText = opened.text,
                    )
                }

                is BackupOpened.Failed -> backupState.update {
                    it.copy(busy = false, message = opened.reason.message())
                }
            }
        }
    }

    /** Opens the newest file already in the chosen folder, skipping the picker. */
    fun openLatestBackup() {
        if (backupState.value.busy) return
        viewModelScope.launch {
            backupState.update { it.copy(busy = true) }
            val uri = runCatching { backups.latest() }.getOrNull()
            if (uri == null) {
                backupState.update { it.copy(busy = false, message = "No backups in that folder.") }
            } else {
                backupState.update { it.copy(busy = false) }
                openBackup(uri)
            }
        }
    }

    fun confirmRestore(mode: RestoreMode) {
        val text = backupState.value.pendingText ?: return
        if (backupState.value.busy) return
        viewModelScope.launch {
            backupState.update { it.copy(busy = true) }
            val outcome = runCatching { backups.restore(text, mode) }.getOrNull()
            val message = if (outcome == null) {
                "That backup could not be read."
            } else {
                "Restored ${outcome.titles} ${if (outcome.titles == 1) "title" else "titles"}."
            }
            backupState.update {
                it.copy(
                    busy = false,
                    preview = null,
                    pendingText = null,
                    message = message,
                )
            }
            refreshData()
            if (outcome != null) {
                viewModelScope.launch { backups.enrichImported() }
            }
        }
    }

    fun dismissPreview() {
        backupState.update { it.copy(preview = null, pendingText = null) }
    }

    fun chooseFolder(uri: Uri) {
        if (backupState.value.busy) return
        viewModelScope.launch {
            backupState.update { it.copy(busy = true) }
            val saved = runCatching { backups.setFolder(uri) }.getOrDefault(false)
            backupState.update {
                it.copy(
                    busy = false,
                    message = if (saved) "Automatic backups are on." else "That folder is unavailable.",
                )
            }
            refreshBackup()
        }
    }

    fun clearFolder() {
        viewModelScope.launch {
            backups.clearFolder()
            backupState.update {
                it.copy(message = "Backup folder removed.", autoEnabled = false, folderName = null)
            }
        }
    }

    fun setAutoBackup(enabled: Boolean) {
        viewModelScope.launch {
            val ok = backups.setAuto(enabled)
            backupState.update {
                it.copy(
                    autoEnabled = ok && enabled,
                    message = when {
                        ok -> if (enabled) "Automatic backups are on." else "Automatic backups are off."
                        else -> "Choose a backup folder first."
                    },
                )
            }
        }
    }

    fun backupNow() {
        if (backupState.value.busy) return
        viewModelScope.launch {
            backupState.update { it.copy(busy = true) }
            val ok = runCatching { backups.backupNow() }.getOrDefault(false)
            backupState.update {
                it.copy(
                    busy = false,
                    message = if (ok) "Backed up to your folder." else "Could not write to the folder.",
                )
            }
            refreshBackup()
        }
    }

    fun dismissBackupMessage() {
        backupState.update { it.copy(message = null) }
    }

    companion object {
        fun factory(
            repository: TmdbRepository,
            library: LibraryRepository,
            storage: StorageRepository,
            backups: BackupManager,
        ) = viewModelFactory {
            initializer { SettingsViewModel(repository, library, storage, backups) }
        }
    }
}

private fun BackupFailure.message(): String = when (this) {
    BackupFailure.UNREADABLE -> "That file could not be opened."
    BackupFailure.INVALID -> "That is not a MiruDex or Watchloom backup."
    BackupFailure.NEWER -> "That backup was made by a newer version of MiruDex."
    BackupFailure.EMPTY -> "That backup has no titles in it."
}
