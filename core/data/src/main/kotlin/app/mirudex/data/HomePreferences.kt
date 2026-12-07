package app.mirudex.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import app.mirudex.model.HomeLayout
import app.mirudex.model.HomeSection
import app.mirudex.model.encodeHomeSections
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * The Home layout: rail order, hidden rails and folded rails. It sits next to the theme so the
 * home screen reopens exactly as the user left it; nothing here is secret.
 */
class HomePreferences(context: Context) {

    private val store = context.applicationContext.settingsDataStore

    val layout: Flow<HomeLayout> = store.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { stored ->
            HomeLayout(
                order = HomeSection.orderFrom(stored[Keys.ORDER]),
                hidden = HomeSection.setFrom(stored[Keys.HIDDEN]),
                collapsed = HomeSection.setFrom(stored[Keys.COLLAPSED]),
            )
        }

    suspend fun move(section: HomeSection, delta: Int) {
        store.edit { stored ->
            val order = HomeSection.orderFrom(stored[Keys.ORDER]).toMutableList()
            val from = order.indexOf(section)
            if (from < 0) return@edit
            val to = (from + delta).coerceIn(0, order.lastIndex)
            if (to == from) return@edit
            order.add(to, order.removeAt(from))
            stored[Keys.ORDER] = encodeHomeSections(order)
        }
    }

    suspend fun setVisible(section: HomeSection, visible: Boolean) {
        store.edit { stored ->
            val hidden = HomeSection.setFrom(stored[Keys.HIDDEN]).toMutableSet()
            if (visible) hidden.remove(section) else hidden.add(section)
            stored[Keys.HIDDEN] = encodeHomeSections(hidden)
        }
    }

    suspend fun toggleCollapsed(section: HomeSection) {
        store.edit { stored ->
            val collapsed = HomeSection.setFrom(stored[Keys.COLLAPSED]).toMutableSet()
            if (!collapsed.add(section)) collapsed.remove(section)
            stored[Keys.COLLAPSED] = encodeHomeSections(collapsed)
        }
    }

    /** Applies a layout carried inside a backup, if that backup has one. */
    suspend fun restore(order: String?, hidden: String?, collapsed: String?) {
        if (order.isNullOrBlank() && hidden.isNullOrBlank() && collapsed.isNullOrBlank()) return
        store.edit { stored ->
            if (!order.isNullOrBlank()) stored[Keys.ORDER] = order
            if (!hidden.isNullOrBlank()) stored[Keys.HIDDEN] = hidden
            if (!collapsed.isNullOrBlank()) stored[Keys.COLLAPSED] = collapsed
        }
    }

    suspend fun reset() {
        store.edit { stored ->
            stored.remove(Keys.ORDER)
            stored.remove(Keys.HIDDEN)
            stored.remove(Keys.COLLAPSED)
        }
    }

    private object Keys {
        val ORDER = stringPreferencesKey("home_section_order")
        val HIDDEN = stringPreferencesKey("home_section_hidden")
        val COLLAPSED = stringPreferencesKey("home_section_collapsed")
    }
}
