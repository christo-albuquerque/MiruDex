package app.mirudex.update

import android.content.Context
import app.mirudex.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    /** [prompt]: an automatic check found it and the user hasn't answered yet (a dialog is shown). */
    data class Available(val release: Release, val prompt: Boolean = false) : UpdateState
    data class Downloading(val release: Release, val progress: Float) : UpdateState
    /** Android's "Install unknown apps" switch for MiruDex is off. */
    data class NeedsPermission(val release: Release) : UpdateState
    data object Installing : UpdateState
    data class Failed(val kind: UpdateException.Kind?, val detail: String?) : UpdateState
}

/**
 * Checks the public GitHub repo for a newer build and installs it in place. Runs only while the
 * app is open: there is no background job. The only network access here is the release check and
 * APK download; the library and TMDB data are never sent anywhere.
 */
class Updater(context: Context, val settings: UpdateSettings) {
    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val github = GitHubReleases(BuildConfig.UPDATE_REPO)
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private var job: Job? = null
    private val dir get() = File(app.cacheDir, "updates")

    /** Called when the app comes to the foreground. */
    fun maybeAutoCheck() {
        if (job?.isActive == true) return
        job = scope.launch {
            val p = settings.prefs.first()
            if (!p.autoCheck) return@launch
            if (System.currentTimeMillis() - p.lastCheck < p.frequency.millis) return@launch
            val r = runCheck() ?: return@launch
            if (p.autoInstall) downloadAndInstall(r) else _state.value = UpdateState.Available(r, prompt = true)
        }
    }

    fun checkNow() {
        if (job?.isActive == true) return
        job = scope.launch { runCheck() }
    }

    /** Returns the release when it's newer than this build. */
    private suspend fun runCheck(): Release? {
        _state.value = UpdateState.Checking
        return try {
            val r = withContext(Dispatchers.IO) { github.latest() }
            settings.setLastCheck(System.currentTimeMillis())
            if (r.versionCode > BuildConfig.VERSION_CODE) {
                _state.value = UpdateState.Available(r)
                r
            } else {
                _state.value = UpdateState.UpToDate
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            fail(e)
            null
        }
    }

    fun dismissPrompt() {
        (_state.value as? UpdateState.Available)?.let { _state.value = it.copy(prompt = false) }
    }

    fun install(release: Release) {
        if (job?.isActive == true) return
        job = scope.launch { downloadAndInstall(release) }
    }

    private suspend fun downloadAndInstall(release: Release) {
        if (!app.packageManager.canRequestPackageInstalls()) {
            _state.value = UpdateState.NeedsPermission(release)
            return
        }
        try {
            val apk = File(dir, "mirudex-${release.versionCode}.apk")
            _state.value = UpdateState.Downloading(release, 0f)
            withContext(Dispatchers.IO) {
                dir.listFiles()?.forEach { it.delete() }
                github.download(release, apk) { p -> _state.value = UpdateState.Downloading(release, p) }
                ApkInstaller.verify(app, apk)
            }
            _state.value = UpdateState.Installing
            withContext(Dispatchers.IO) { ApkInstaller.install(app, apk) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            fail(e)
        }
    }

    private fun fail(e: Exception) {
        _state.value = when (e) {
            is UpdateException -> UpdateState.Failed(e.kind, e.message?.takeIf { it != e.kind.name })
            is java.io.IOException -> UpdateState.Failed(UpdateException.Kind.Network, e.message)
            else -> UpdateState.Failed(null, e.message)
        }
    }

    // Results from InstallResultReceiver.
    fun awaitingConfirmation() { _state.value = UpdateState.Installing }
    fun installed() { _state.value = UpdateState.UpToDate }
    fun installCancelled() { _state.value = UpdateState.Idle }
    fun installFailed(msg: String?) { _state.value = UpdateState.Failed(UpdateException.Kind.BadApk, msg) }

    /** The user went to Android's install-permission screen; leave an install row ready to tap. */
    fun permissionRequested() {
        val s = _state.value
        if (s is UpdateState.NeedsPermission) _state.value = UpdateState.Available(s.release)
    }

    fun setAutoCheck(v: Boolean) = scope.launch { settings.setAutoCheck(v) }
    fun setFrequency(v: CheckFrequency) = scope.launch { settings.setFrequency(v) }
    fun setAutoInstall(v: Boolean) = scope.launch {
        settings.setAutoInstall(v)
        if (_state.value is UpdateState.Failed) _state.value = UpdateState.Idle
    }
}
