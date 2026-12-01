package app.mirudex

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.mirudex.data.ThemePreferences
import app.mirudex.model.AccentPref
import app.mirudex.model.MiruThemePrefs
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * One ViewModel for the shell. `null` means DataStore has not answered yet, so the first painted
 * frame uses the stored accent instead of flashing the default one.
 */
class MainViewModel(private val themePreferences: ThemePreferences) : ViewModel() {

    val themePrefs: StateFlow<MiruThemePrefs?> = themePreferences.prefs
        .map { prefs -> prefs as MiruThemePrefs? }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setAccent(accent: AccentPref) {
        viewModelScope.launch { themePreferences.setAccent(accent) }
    }

    fun setCustomAccent(argb: Long) {
        viewModelScope.launch { themePreferences.setCustomAccent(argb) }
    }

    companion object {
        fun factory(themePreferences: ThemePreferences) = viewModelFactory {
            initializer { MainViewModel(themePreferences) }
        }
    }
}
