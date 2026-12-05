package app.mirudex.backup

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.mirudex.MiruDexApp
import java.util.concurrent.TimeUnit

/**
 * One daily automatic backup. It runs only with a network because the chosen folder may be on
 * Google Drive; the data itself is already on the phone.
 */
class AutoBackupWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? MiruDexApp ?: return Result.failure()
        val manager = app.container.backupManager
        return try {
            if (!manager.autoEnabled() || manager.folder() == null) return Result.success()
            if (manager.backupNow()) Result.success() else Result.retry()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

object AutoBackup {

    private const val UNIQUE = "mirudex-auto-backup"

    fun schedule(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(UNIQUE)
            return
        }
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(24, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setInitialDelay(1, TimeUnit.HOURS)
            .build()
        workManager.enqueueUniquePeriodicWork(
            UNIQUE,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }
}
