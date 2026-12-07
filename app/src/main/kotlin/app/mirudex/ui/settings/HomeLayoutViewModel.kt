package app.mirudex.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.mirudex.data.HomePreferences
import app.mirudex.model.HomeLayout
import app.mirudex.model.HomeSection
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeLayoutViewModel(private val home: HomePreferences) : ViewModel() {

    val layout: StateFlow<HomeLayout> = home.layout.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        HomeLayout(),
    )

    fun move(section: HomeSection, delta: Int) {
        viewModelScope.launch { home.move(section, delta) }
    }

    fun setVisible(section: HomeSection, visible: Boolean) {
        viewModelScope.launch { home.setVisible(section, visible) }
    }

    fun reset() {
        viewModelScope.launch { home.reset() }
    }

    companion object {
        fun factory(home: HomePreferences) = viewModelFactory {
            initializer { HomeLayoutViewModel(home) }
        }
    }
}
