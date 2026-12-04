package app.mirudex.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.mirudex.data.LibraryRepository
import app.mirudex.model.LibrarySnapshot
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class StatsViewModel(library: LibraryRepository) : ViewModel() {

    val snapshot: StateFlow<LibrarySnapshot?> = library.stats.observeSnapshot()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        fun factory(library: LibraryRepository) = viewModelFactory {
            initializer { StatsViewModel(library) }
        }
    }
}
