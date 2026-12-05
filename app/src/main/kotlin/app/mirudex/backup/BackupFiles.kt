package app.mirudex.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * Small SAF helpers. Everything here works on document URIs from the system picker, so a Google
 * Drive folder behaves exactly like a local one.
 */
object BackupFiles {

    /** A library this large is not a backup; refusing keeps a wrong pick from filling memory. */
    private const val MAX_BYTES = 64L * 1024 * 1024

    private const val AUTO_PREFIX = "mirudex-auto-"
    private const val BACKUP_PREFIX = "mirudex-"

    fun read(context: Context, uri: Uri): String {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Cannot open the file")
        return stream.use {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val read = it.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_BYTES) throw IOException("That file is too large")
                out.write(buffer, 0, read)
            }
            out.toByteArray().decodeToString()
        }
    }

    fun write(context: Context, uri: Uri, text: String) {
        val stream = context.contentResolver.openOutputStream(uri, "w")
            ?: throw IOException("Cannot write the file")
        stream.use { it.write(text.toByteArray()) }
    }

    /** Creates `name` inside a tree folder and returns its document URI. */
    fun create(context: Context, tree: Uri, name: String): Uri? {
        val folder = DocumentFile.fromTreeUri(context, tree) ?: return null
        return folder.createFile("application/json", name)?.uri
    }

    fun folderName(context: Context, tree: Uri): String? =
        DocumentFile.fromTreeUri(context, tree)?.name

    /** The most recent `mirudex-*.json` in the folder, by the timestamp in its name. */
    fun newest(context: Context, tree: Uri): Uri? {
        val folder = DocumentFile.fromTreeUri(context, tree) ?: return null
        return folder.listFiles()
            .filter { it.isFile && it.name?.let(::isBackupName) == true }
            .maxByOrNull { sortKey(it.name.orEmpty()) }
            ?.uri
    }

    fun takePermission(context: Context, tree: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                tree,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
    }

    /** Deletes the oldest automatic backups once there are more than [keep]. */
    fun prune(context: Context, tree: Uri, keep: Int = 10) {
        val folder = DocumentFile.fromTreeUri(context, tree) ?: return
        folder.listFiles()
            .filter { it.isFile && it.name?.startsWith(AUTO_PREFIX) == true }
            .sortedByDescending { it.name.orEmpty() }
            .drop(keep)
            .forEach { runCatching { it.delete() } }
    }

    /** Names are timestamped, so string order is chronological order. */
    private fun isBackupName(name: String): Boolean =
        name.startsWith(BACKUP_PREFIX) && name.endsWith(".json")

    private val autoStamp = Regex("^mirudex-auto-(\\d{8})-(\\d{4})\\.json$")
    private val manualStamp = Regex("^mirudex-backup-(\\d{8})\\.json$")

    /**
     * `yyyyMMddHHmm` as a number. Manual files have no time, so they sort at midnight and a
     * same-day automatic backup wins; provider `lastModified` is unreliable on Drive.
     */
    private fun sortKey(name: String): Long {
        autoStamp.matchEntire(name)?.let { match ->
            val (day, time) = match.destructured
            return (day + time).toLongOrNull() ?: 0L
        }
        manualStamp.matchEntire(name)?.let { match ->
            return (match.groupValues[1] + "0000").toLongOrNull() ?: 0L
        }
        return 0L
    }
}
