package app.mirudex.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

/**
 * One DataStore file for the whole app. Android only allows a single active DataStore per file,
 * so every preference class goes through this delegate.
 */
internal val Context.settingsDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "mirudex_settings")
