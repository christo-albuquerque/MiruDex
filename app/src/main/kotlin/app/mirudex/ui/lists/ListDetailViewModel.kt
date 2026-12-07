package app.mirudex.ui.lists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.mirudex.data.LibraryRepository
import app.mirudex.model.CustomListDetail
import app.mirudex.model.ImageConfig
import app.mirudex.model.ListEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ListDetailUiState(
    val detail: CustomListDetail? = null,
    val loading: Boolean = true,
    val message: String? = null,
    val deleted: Boolean = false,
)

class ListDetailViewModel(
    private val library: LibraryRepository,
    private val listId: Long,
) : ViewModel() {

    private val _state = MutableStateFlow(ListDetailUiState())
    val state: StateFlow<ListDetailUiState> = _state.asStateFlow()

    val imageConfig: StateFlow<ImageConfig?> = library.imageConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            library.lists.observeList(listId).collect { detail ->
                _state.value = _state.value.copy(detail = detail, loading = false)
            }
        }
    }

    fun rename(name: String) {
        viewModelScope.launch {
            if (!library.lists.rename(listId, name)) {
                _state.value = _state.value.copy(
                    message = "That name is already used by another list.",
                )
            }
        }
    }

    fun recolor(color: Long) {
        viewModelScope.launch { library.lists.recolor(listId, color) }
    }

    fun delete() {
        viewModelScope.launch {
            library.lists.delete(listId)
            _state.value = _state.value.copy(deleted = true)
        }
    }

    fun remove(entry: ListEntry) {
        viewModelScope.launch {
            library.lists.remove(listId, entry.mediaType, entry.tmdbId)
            _state.value = _state.value.copy(
                message = "Removed \u201C${entry.displayTitle}\u201D from the list.",
            )
        }
    }

    /** Saves the order a drag ended on. */
    fun reorder(ordered: List<ListEntry>) {
        viewModelScope.launch {
            library.lists.reorderItems(listId, ordered.map { it.key })
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }

    companion object {
        fun factory(library: LibraryRepository, listId: Long) = viewModelFactory {
            initializer { ListDetailViewModel(library, listId) }
        }
    }
}
