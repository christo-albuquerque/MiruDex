package app.mirudex.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.mirudex.data.LibraryRepository
import app.mirudex.data.TmdbRepository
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

class SettingsViewModel(
    private val repository: TmdbRepository,
    private val library: LibraryRepository,
    private val storage: StorageRepository,
) : ViewModel() {

    private val keyStatus = MutableStateFlow<KeyStatus>(KeyStatus.Idle)
    private val dataState = MutableStateFlow(DataSettingsState())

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

    init {
        refreshData()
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

    companion object {
        fun factory(
            repository: TmdbRepository,
            library: LibraryRepository,
            storage: StorageRepository,
        ) = viewModelFactory {
            initializer { SettingsViewModel(repository, library, storage) }
        }
    }
}
