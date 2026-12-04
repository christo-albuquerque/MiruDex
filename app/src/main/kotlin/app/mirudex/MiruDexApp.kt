package app.mirudex

import android.app.Application
import android.content.Context
import app.mirudex.data.Library
import app.mirudex.data.LibraryRepository
import app.mirudex.data.SecureKeyStore
import app.mirudex.data.ThemePreferences
import app.mirudex.data.TmdbPreferences
import app.mirudex.data.TmdbRepository
import app.mirudex.storage.StorageRepository
import app.mirudex.tmdb.TmdbClient
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

/** Hand-wired dependencies; the app is small enough that a DI framework would be noise. */
class AppContainer(context: Context) {
    val themePreferences = ThemePreferences(context)
    val tmdbPreferences = TmdbPreferences(context)
    val library = Library.open(context)

    private val secureKeyStore = SecureKeyStore(context)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    private val tmdbClient = TmdbClient(http = httpClient)

    val tmdbRepository = TmdbRepository(
        client = tmdbClient,
        keyStore = secureKeyStore,
        prefs = tmdbPreferences,
    )

    val libraryRepository = LibraryRepository(tmdbRepository, library)

    val storageRepository = StorageRepository(context.applicationContext, libraryRepository)
}

class MiruDexApp : Application() {

    val container: AppContainer by lazy { AppContainer(this) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()

        SingletonImageLoader.setSafe { context ->
            ImageLoader.Builder(context)
                .components { add(OkHttpNetworkFetcherFactory()) }
                .crossfade(true)
                .build()
        }

        // Debug builds only: BuildConfig.TMDB_DEV_KEY is empty in release.
        val devKey = BuildConfig.TMDB_DEV_KEY
        if (devKey.isNotBlank()) {
            appScope.launch { container.tmdbRepository.ensureDevKey(devKey) }
        }
        appScope.launch { runCatching { container.library.evictStale() } }
    }
}
