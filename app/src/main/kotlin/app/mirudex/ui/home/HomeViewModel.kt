package app.mirudex.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.mirudex.data.HomePreferences
import app.mirudex.data.LibraryRepository
import app.mirudex.data.TmdbRepository
import app.mirudex.model.CustomList
import app.mirudex.model.HomeCard
import app.mirudex.model.HomeFeed
import app.mirudex.model.HomeLayout
import app.mirudex.model.HomeSection
import app.mirudex.model.ImageConfig
import app.mirudex.model.MediaKey
import app.mirudex.model.MediaType
import app.mirudex.model.TitleSummary
import app.mirudex.tmdb.TmdbResult
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What a one-tap mark can be undone from the snackbar. */
sealed interface HomeUndo {
    data class Episode(
        val mediaType: MediaType,
        val tmdbId: Int,
        val season: Int,
        val episode: Int,
    ) : HomeUndo

    data class Movie(
        val mediaType: MediaType,
        val tmdbId: Int,
    ) : HomeUndo
}

data class HomeUiState(
    val feed: HomeFeed = HomeFeed(),
    val lists: List<CustomList> = emptyList(),
    val layout: HomeLayout = HomeLayout(),
    val loading: Boolean = true,
    val trending: List<TitleSummary> = emptyList(),
    val popular: List<TitleSummary> = emptyList(),
    val loadingNetwork: Boolean = true,
    val pending: Set<MediaKey> = emptySet(),
    val message: String? = null,
    val undo: HomeUndo? = null,
)

/**
 * Home is fed entirely by Room; only the two discovery rails touch TMDB. A missing key or an
 * offline radio simply hides those rails rather than replacing the library with an error.
 */
class HomeViewModel(
    private val library: LibraryRepository,
    private val repository: TmdbRepository,
    private val home: HomePreferences,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    val imageConfig: StateFlow<ImageConfig?> = repository.imageConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var networkJob: Job? = null
    private var networkLoaded = false

    init {
        viewModelScope.launch {
            library.home.observeFeed().collect { feed ->
                _state.update { it.copy(feed = feed, loading = false) }
            }
        }
        viewModelScope.launch {
            library.lists.observeLists().collect { lists ->
                _state.update { it.copy(lists = lists) }
            }
        }
        viewModelScope.launch {
            home.layout.collect { layout ->
                _state.update { it.copy(layout = layout) }
            }
        }
        viewModelScope.launch {
            repository.hasKey.collect { hasKey ->
                if (hasKey && !networkLoaded) loadNetwork() else if (!hasKey) {
                    networkLoaded = false
                    _state.update {
                        it.copy(
                            trending = emptyList(),
                            popular = emptyList(),
                            loadingNetwork = false,
                        )
                    }
                }
            }
        }
    }

    /** Marks the next aired episode, or the film itself, straight from a rail. */
    fun markNext(card: HomeCard) {
        val key = MediaKey(card.mediaType, card.tmdbId)
        if (key in _state.value.pending) return

        if (card.mediaType == MediaType.MOVIE) {
            if (card.watchedMovie) return
            viewModelScope.launch {
                _state.update { it.copy(pending = it.pending + key) }
                library.tracking.markMovie(card.mediaType, card.tmdbId)
                _state.update {
                    it.copy(
                        pending = it.pending - key,
                        message = "Marked \u201C${card.title}\u201D watched.",
                        undo = HomeUndo.Movie(card.mediaType, card.tmdbId),
                    )
                }
            }
            return
        }

        val season = card.nextSeason ?: return
        val episode = card.nextEpisode ?: return
        if (!card.isNextAired(LocalDate.now())) return

        viewModelScope.launch {
            _state.update { it.copy(pending = it.pending + key) }
            library.tracking.markEpisode(card.mediaType, card.tmdbId, season, episode)
            val label = card.nextEpisodeTitle?.let { "\u201C$it\u201D" } ?: "S$season E$episode"
            _state.update {
                it.copy(
                    pending = it.pending - key,
                    message = "Marked $label watched.",
                    undo = HomeUndo.Episode(card.mediaType, card.tmdbId, season, episode),
                )
            }
        }
    }

    fun undo() {
        val undo = _state.value.undo ?: return
        viewModelScope.launch {
            when (undo) {
                is HomeUndo.Episode -> library.tracking.unmarkEpisode(
                    undo.mediaType,
                    undo.tmdbId,
                    undo.season,
                    undo.episode,
                )

                is HomeUndo.Movie -> library.tracking.unmarkMovie(undo.mediaType, undo.tmdbId)
            }
            _state.update { it.copy(message = null, undo = null) }
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null, undo = null) }
    }

    /** Folds or unfolds one rail; Home keeps the state across restarts. */
    fun toggleCollapsed(section: HomeSection) {
        viewModelScope.launch { home.toggleCollapsed(section) }
    }

    fun retryNetwork() {
        networkLoaded = false
        loadNetwork()
    }

    private fun loadNetwork() {
        if (networkJob?.isActive == true) return
        networkLoaded = true
        networkJob = viewModelScope.launch {
            _state.update { it.copy(loadingNetwork = true) }
            val day = repository.trending(window = "day")
            val week = repository.trending(window = "week")
            _state.update { current ->
                current.copy(
                    trending = (day as? TmdbResult.Success)?.value?.results.orEmpty(),
                    popular = (week as? TmdbResult.Success)?.value?.results.orEmpty(),
                    loadingNetwork = false,
                )
            }
        }
    }

    companion object {
        fun factory(
            library: LibraryRepository,
            repository: TmdbRepository,
            home: HomePreferences,
        ) = viewModelFactory {
            initializer { HomeViewModel(library, repository, home) }
        }
    }
}
