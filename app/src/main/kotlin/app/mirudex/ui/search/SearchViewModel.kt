package app.mirudex.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.mirudex.data.TmdbRepository
import app.mirudex.model.ImageConfig
import app.mirudex.model.LoadError
import app.mirudex.model.TitleSummary
import app.mirudex.tmdb.TmdbResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val results: List<TitleSummary> = emptyList(),
    val trending: List<TitleSummary> = emptyList(),
    val loading: Boolean = false,
    val loadingTrending: Boolean = false,
    val loadingMore: Boolean = false,
    val error: LoadError? = null,
    val errorMessage: String? = null,
    val page: Int = 0,
    val totalPages: Int = 0,
)

/**
 * Search is a small state machine: a 300 ms debounce cancels the previous job, results page in
 * through the same coroutine, and the empty state is filled with trending once.
 */
class SearchViewModel(private val repository: TmdbRepository) : ViewModel() {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    val recentSearches: StateFlow<List<String>> = repository.recentSearches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val imageConfig: StateFlow<ImageConfig?> = repository.imageConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val hasKey: StateFlow<Boolean> = repository.hasKey
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    private var searchJob: Job? = null

    init {
        loadTrending()
    }

    fun onQueryChange(value: String) {
        _state.update { it.copy(query = value, error = null, errorMessage = null) }
        searchJob?.cancel()
        if (value.isBlank()) {
            _state.update {
                it.copy(results = emptyList(), loading = false, loadingMore = false, page = 0, totalPages = 0)
            }
            return
        }
        searchJob = viewModelScope.launch {
            delay(DEBOUNCE_MS)
            runSearch(value.trim(), page = 1, append = false)
        }
    }

    /** Runs immediately, used by the keyboard action and by tapping a recent search. */
    fun submit(query: String = _state.value.query) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch { runSearch(clean, page = 1, append = false) }
    }

    fun openRecent(query: String) {
        _state.update { it.copy(query = query) }
        submit(query)
    }

    fun loadMore() {
        val current = _state.value
        if (current.loading || current.loadingMore) return
        if (current.query.isBlank()) return
        if (current.page <= 0 || current.page >= current.totalPages) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            runSearch(current.query.trim(), page = current.page + 1, append = true)
        }
    }

    fun retry() {
        if (_state.value.query.isBlank()) {
            loadTrending()
        } else {
            submit()
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { repository.clearRecentSearches() }
    }

    private fun loadTrending() {
        viewModelScope.launch {
            _state.update { it.copy(loadingTrending = true) }
            when (val result = repository.trending()) {
                is TmdbResult.Success -> _state.update {
                    it.copy(trending = result.value.results, loadingTrending = false)
                }

                is TmdbResult.Failure -> _state.update {
                    if (it.query.isBlank()) {
                        it.copy(
                            loadingTrending = false,
                            error = result.error,
                            errorMessage = result.message,
                        )
                    } else {
                        it.copy(loadingTrending = false)
                    }
                }
            }
        }
    }

    private suspend fun runSearch(query: String, page: Int, append: Boolean) {
        _state.update {
            it.copy(
                loading = !append,
                loadingMore = append,
                error = null,
                errorMessage = null,
            )
        }
        when (val result = repository.search(query, page)) {
            is TmdbResult.Success -> _state.update { current ->
                val merged = if (append) {
                    (current.results + result.value.results)
                        .distinctBy { summary -> summary.mediaType to summary.tmdbId }
                } else {
                    result.value.results
                }
                current.copy(
                    results = merged,
                    page = result.value.page,
                    totalPages = result.value.totalPages,
                    loading = false,
                    loadingMore = false,
                    error = null,
                    errorMessage = null,
                )
            }

            is TmdbResult.Failure -> _state.update { current ->
                current.copy(
                    results = if (append) current.results else emptyList(),
                    loading = false,
                    loadingMore = false,
                    error = result.error,
                    errorMessage = result.message,
                )
            }
        }
    }

    companion object {
        private const val DEBOUNCE_MS = 300L

        fun factory(repository: TmdbRepository) = viewModelFactory {
            initializer { SearchViewModel(repository) }
        }
    }
}
