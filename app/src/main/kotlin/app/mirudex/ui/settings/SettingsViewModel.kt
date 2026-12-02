package app.mirudex.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.mirudex.data.TmdbRepository
import app.mirudex.model.LoadError
import app.mirudex.tmdb.TmdbResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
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

class SettingsViewModel(private val repository: TmdbRepository) : ViewModel() {

    private val keyStatus = MutableStateFlow<KeyStatus>(KeyStatus.Idle)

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

    companion object {
        fun factory(repository: TmdbRepository) = viewModelFactory {
            initializer { SettingsViewModel(repository) }
        }
    }
}
