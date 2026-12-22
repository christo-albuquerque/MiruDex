package app.mirudex.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.IntentCompat
import androidx.core.content.pm.PackageInfoCompat
import app.mirudex.MiruDexApp
import java.io.File

/** Installs a downloaded release over this app with the PackageInstaller session API. */
object ApkInstaller {
    /** Throws [UpdateException] (BadApk) unless the file is this app, newer, and signed with our key. */
    fun verify(context: Context, apk: File) {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val archive = pm.getPackageArchiveInfo(apk.path, flags)
            ?: throw UpdateException(UpdateException.Kind.BadApk, "Not an APK")
        val installed = pm.getPackageInfo(context.packageName, flags)
        if (archive.packageName != context.packageName) {
            throw UpdateException(UpdateException.Kind.BadApk, "Different app (${archive.packageName})")
        }
        if (PackageInfoCompat.getLongVersionCode(archive) <= PackageInfoCompat.getLongVersionCode(installed)) {
            throw UpdateException(UpdateException.Kind.BadApk, "Not newer than the installed version")
        }
        if (signatures(archive) != signatures(installed)) {
            throw UpdateException(UpdateException.Kind.BadApk, "Signed with a different key")
        }
    }

    @Suppress("DEPRECATION")
    private fun signatures(p: PackageInfo): Set<String> =
        if (Build.VERSION.SDK_INT >= 28) {
            val s = p.signingInfo ?: return emptySet()
            (if (s.hasMultipleSigners()) s.apkContentsSigners else s.signingCertificateHistory)
                .map { it.toCharsString() }
                .toSet()
        } else {
            p.signatures.orEmpty().map { it.toCharsString() }.toSet()
        }

    fun install(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            // Lets Android 12+ update without a prompt once MiruDex is its own installer of record.
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val intent = Intent(context, InstallResultReceiver::class.java).setPackage(context.packageName)
            // Mutable: the installer adds the status extras. The intent is explicit, so this is safe.
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pending = PendingIntent.getBroadcast(context, id, intent, flags)
            session.commit(pending.intentSender)
        }
    }
}

/** Receives the install result; shows Android's confirmation screen when it asks for one. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val updater = (context.applicationContext as? MiruDexApp)?.container?.updater ?: return
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(confirm) }.onFailure { updater.installFailed(it.message) }
                    updater.awaitingConfirmation()
                } else {
                    updater.installFailed(null)
                }
            }
            PackageInstaller.STATUS_SUCCESS -> updater.installed()
            PackageInstaller.STATUS_FAILURE_ABORTED -> updater.installCancelled()
            else -> updater.installFailed(intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "status $status")
        }
    }
}
