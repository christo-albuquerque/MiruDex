package app.mirudex.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.mirudex.data.LibraryRepository
import app.mirudex.data.TmdbRepository
import app.mirudex.model.ImageConfig
import app.mirudex.model.LoadError
import app.mirudex.model.MediaKey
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
    val trackedKeys: Set<MediaKey> = emptySet(),
    val pendingKeys: Set<MediaKey> = emptySet(),
    val message: String? = null,
)

/**
 * Search is a small state machine: a 300 ms debounce cancels the previous job, results page in
 * through the same coroutine, and the empty state is filled with trending once.
 */
class SearchViewModel(
    private val repository: TmdbRepository,
    private val library: LibraryRepository,
) : ViewModel() {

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
        viewModelScope.launch {
            library.tracking.observeTrackedKeys().collect { keys ->
                _state.update { it.copy(trackedKeys = keys) }
            }
        }
    }

    /** Adds or removes a result from the watchlist without leaving search. */
    fun toggleWatchlist(summary: TitleSummary) {
        val key = MediaKey(summary.mediaType, summary.tmdbId)
        if (key in _state.value.pendingKeys) return
        viewModelScope.launch {
            _state.update { it.copy(pendingKeys = it.pendingKeys + key) }
            if (key in _state.value.trackedKeys) {
                library.tracking.remove(summary.mediaType, summary.tmdbId)
                _state.update {
                    it.copy(
                        pendingKeys = it.pendingKeys - key,
                        message = "Removed \u201C${summary.title}\u201D from your watchlist.",
                    )
                }
            } else {
                val result = library.quickAdd(summary.mediaType, summary.tmdbId)
                _state.update {
                    it.copy(
                        pendingKeys = it.pendingKeys - key,
                        message = when (result) {
                            is TmdbResult.Success ->
                                "Added \u201C${summary.title}\u201D to your watchlist."

                            is TmdbResult.Failure ->
                                result.message ?: "Could not add that title."
                        },
                    )
                }
                if (result is TmdbResult.Success) {
                    // Seasons are fetched quietly; the detail screen shows them as they land.
                    library.fillSeasons(summary.mediaType, summary.tmdbId)
                }
            }
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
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

        fun factory(repository: TmdbRepository, library: LibraryRepository) = viewModelFactory {
            initializer { SearchViewModel(repository, library) }
        }
    }
}
