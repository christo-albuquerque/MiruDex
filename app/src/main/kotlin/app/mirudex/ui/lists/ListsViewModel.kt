package app.mirudex.ui.lists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.mirudex.data.LibraryRepository
import app.mirudex.model.CustomList
import app.mirudex.model.ImageConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ListsUiState(
    val lists: List<CustomList> = emptyList(),
    val loading: Boolean = true,
    val message: String? = null,
    /** One-shot: the screen opens a freshly created list. */
    val createdId: Long? = null,
)

class ListsViewModel(private val library: LibraryRepository) : ViewModel() {

    private val _state = MutableStateFlow(ListsUiState())
    val state: StateFlow<ListsUiState> = _state.asStateFlow()

    val imageConfig: StateFlow<ImageConfig?> = library.imageConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            library.lists.observeLists().collect { lists ->
                _state.value = _state.value.copy(lists = lists, loading = false)
            }
        }
    }

    fun create(name: String, color: Long) {
        viewModelScope.launch {
            val id = library.lists.create(name, color)
            _state.value = _state.value.copy(
                createdId = id,
                message = if (id == null) "A list with that name already exists." else null,
            )
        }
    }

    fun rename(list: CustomList, name: String) {
        viewModelScope.launch {
            if (!library.lists.rename(list.id, name)) {
                _state.value = _state.value.copy(
                    message = "That name is already used by another list.",
                )
            }
        }
    }

    fun recolor(list: CustomList, color: Long) {
        viewModelScope.launch { library.lists.recolor(list.id, color) }
    }

    fun delete(list: CustomList) {
        viewModelScope.launch {
            library.lists.delete(list.id)
            _state.value = _state.value.copy(message = "Deleted \u201C${list.name}\u201D.")
        }
    }

    /** Saves the order a drag ended on; Home's My Lists rail reads the same order. */
    fun reorder(orderedIds: List<Long>) {
        viewModelScope.launch { library.lists.reorderLists(orderedIds) }
    }

    fun consumeCreated() {
        _state.value = _state.value.copy(createdId = null)
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }

    companion object {
        fun factory(library: LibraryRepository) = viewModelFactory {
            initializer { ListsViewModel(library) }
        }
    }
}
