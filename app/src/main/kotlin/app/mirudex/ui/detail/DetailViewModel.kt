package app.mirudex.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.mirudex.data.TmdbRepository
import app.mirudex.model.ImageConfig
import app.mirudex.model.LoadError
import app.mirudex.model.MediaType
import app.mirudex.model.TitleDetail
import app.mirudex.tmdb.TmdbResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailUiState(
    val detail: TitleDetail? = null,
    val loading: Boolean = true,
    val error: LoadError? = null,
    val errorMessage: String? = null,
)

class DetailViewModel(
    private val repository: TmdbRepository,
    private val mediaType: MediaType,
    private val tmdbId: Int,
) : ViewModel() {

    private val _state = MutableStateFlow(DetailUiState())
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    val imageConfig: StateFlow<ImageConfig?> = repository.imageConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null, errorMessage = null) }
        viewModelScope.launch {
            _state.value = when (val result = repository.detail(mediaType, tmdbId)) {
                is TmdbResult.Success -> DetailUiState(detail = result.value, loading = false)
                is TmdbResult.Failure -> DetailUiState(
                    loading = false,
                    error = result.error,
                    errorMessage = result.message,
                )
            }
        }
    }

    companion object {
        fun factory(
            repository: TmdbRepository,
            mediaType: MediaType,
            tmdbId: Int,
        ) = viewModelFactory {
            initializer { DetailViewModel(repository, mediaType, tmdbId) }
        }
    }
}
