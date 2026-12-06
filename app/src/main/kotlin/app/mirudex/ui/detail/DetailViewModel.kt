package app.mirudex.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.mirudex.data.LibraryRepository
import app.mirudex.model.CustomList
import app.mirudex.model.Episode
import app.mirudex.model.EpisodeKey
import app.mirudex.model.ImageConfig
import app.mirudex.model.LoadError
import app.mirudex.model.MediaType
import app.mirudex.model.TitleDetail
import app.mirudex.model.TrackedTitle
import app.mirudex.model.WatchStatus
import app.mirudex.tmdb.TmdbResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DetailUiState(
    val detail: TitleDetail? = null,
    val loading: Boolean = true,
    val error: LoadError? = null,
    val errorMessage: String? = null,
    val tracked: TrackedTitle? = null,
    val watched: Set<EpisodeKey> = emptySet(),
    val watchedMovie: Boolean = false,
    val progress: Float = 0f,
    val nextEpisode: Episode? = null,
    val addingToWatchlist: Boolean = false,
    val seasonProgress: Pair<Int, Int>? = null,
    val lists: List<CustomList> = emptyList(),
    val listIds: Set<Long> = emptySet(),
    val listNotice: String? = null,
    val message: String? = null,
) {
    val onWatchlist: Boolean get() = tracked != null
}

/**
 * The detail screen keeps two sources in sync: TMDB for metadata and Room for tracking. Every
 * mutation goes through the repositories; the screen only ever renders what the database says.
 */
class DetailViewModel(
    private val library: LibraryRepository,
    private val mediaType: MediaType,
    private val tmdbId: Int,
) : ViewModel() {

    private val _state = MutableStateFlow(DetailUiState())
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    val imageConfig: StateFlow<ImageConfig?> = library.imageConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var observeJob: Job? = null
    private var detailJob: Job? = null

    init {
        load()
        viewModelScope.launch {
            library.lists.observeLists().collect { lists ->
                _state.value = _state.value.copy(lists = lists)
            }
        }
        viewModelScope.launch {
            library.lists.observeMembership(mediaType, tmdbId).collect { ids ->
                _state.value = _state.value.copy(listIds = ids)
            }
        }
    }

    fun load() {
        _state.value = _state.value.copy(loading = true, error = null, errorMessage = null)
        viewModelScope.launch {
            when (val result = library.openDetail(mediaType, tmdbId)) {
                is TmdbResult.Success -> {
                    _state.value = _state.value.copy(detail = result.value, loading = false)
                    observeCachedDetail()
                    observeTracking()
                }

                is TmdbResult.Failure -> _state.value = _state.value.copy(
                    loading = false,
                    error = result.error,
                    errorMessage = result.message,
                )
            }
        }
    }

    /**
     * The screen renders whatever the database holds, so episodes that arrive from a background
     * season fetch appear without a manual refresh.
     */
    private fun observeCachedDetail() {
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            library.catalog.observeDetail(mediaType, tmdbId).collect { cached ->
                if (cached == null) return@collect
                _state.value = _state.value.copy(detail = cached)
            }
        }
    }

    /** Re-reads a title that is already cached, then refreshes metadata in the background. */
    private fun observeTracking() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            library.tracking.observeTrackedState(mediaType, tmdbId).collect { tracked ->
                _state.value = _state.value.copy(
                    tracked = tracked.tracked,
                    watched = tracked.watched,
                    watchedMovie = tracked.watchedMovie,
                    progress = tracked.progress,
                    nextEpisode = tracked.nextEpisode,
                )
            }
        }
    }

    fun toggleWatchlist() {
        val detail = _state.value.detail ?: return
        if (_state.value.onWatchlist) {
            viewModelScope.launch {
                library.tracking.remove(mediaType, tmdbId)
                _state.value = _state.value.copy(
                    message = "Removed \u201C${detail.title}\u201D from your watchlist.",
                )
            }
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(
                addingToWatchlist = true,
                seasonProgress = null,
            )
            library.addTitle(detail) { done, total ->
                _state.value = _state.value.copy(seasonProgress = done to total)
            }
            _state.value = _state.value.copy(
                addingToWatchlist = false,
                seasonProgress = null,
                message = "Added \u201C${detail.title}\u201D to your watchlist.",
            )
        }
    }

    /** The primary action: mark the next aired episode, or the film itself. */
    fun markNext() {
        viewModelScope.launch {
            if (mediaType == MediaType.MOVIE) {
                library.tracking.markMovie(mediaType, tmdbId)
                _state.value = _state.value.copy(message = "Marked as watched.")
            } else {
                val next = _state.value.nextEpisode ?: return@launch
                library.tracking.markEpisode(mediaType, tmdbId, next.seasonNumber, next.episodeNumber)
            }
        }
    }

    fun toggleEpisode(season: Int, episode: Int) {
        val key = EpisodeKey(season, episode)
        viewModelScope.launch {
            if (key in _state.value.watched) {
                library.tracking.unmarkEpisode(mediaType, tmdbId, season, episode)
            } else {
                library.tracking.markEpisode(mediaType, tmdbId, season, episode)
            }
        }
    }

    fun markSeason(season: Int) {
        viewModelScope.launch { library.tracking.markSeason(mediaType, tmdbId, season) }
    }

    fun markThrough(season: Int, episode: Int) {
        viewModelScope.launch {
            library.tracking.markThrough(mediaType, tmdbId, season, episode)
        }
    }

    fun setStatus(status: WatchStatus) {
        viewModelScope.launch { library.tracking.setStatus(mediaType, tmdbId, status) }
    }

    fun unmarkMovie() {
        viewModelScope.launch { library.tracking.unmarkMovie(mediaType, tmdbId) }
    }

    /** Toggles this title in one list; the membership flow redraws the sheet's checks. */
    fun toggleList(listId: Long) {
        viewModelScope.launch { library.lists.toggle(listId, mediaType, tmdbId) }
    }

    fun createList(name: String, color: Long) {
        viewModelScope.launch {
            val id = library.lists.createAndAdd(name, color, mediaType, tmdbId)
            _state.value = _state.value.copy(
                listNotice = if (id == null) {
                    "That list name is already taken."
                } else {
                    "Created \u201C${name.trim()}\u201D."
                },
            )
        }
    }

    fun clearListNotice() {
        _state.value = _state.value.copy(listNotice = null)
    }

    /** Pulls a season on demand when the user expands it before an add has finished. */
    fun ensureSeasonLoaded(season: Int) {
        val detail = _state.value.detail ?: return
        if (detail.seasons.firstOrNull { it.seasonNumber == season }?.episodes.orEmpty().isNotEmpty()) {
            return
        }
        viewModelScope.launch {
            when (val result = library.loadSeason(mediaType, tmdbId, season)) {
                is TmdbResult.Success -> Unit
                is TmdbResult.Failure -> _state.value = _state.value.copy(
                    message = result.message ?: "Could not load that season.",
                )
            }
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }

    companion object {
        fun factory(
            library: LibraryRepository,
            mediaType: MediaType,
            tmdbId: Int,
        ) = viewModelFactory {
            initializer { DetailViewModel(library, mediaType, tmdbId) }
        }
    }
}
