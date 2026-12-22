package app.mirudex.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** The newest published release and its APK. [versionCode] comes from the tag "build-<code>". */
data class Release(
    val versionCode: Int,
    val tag: String,
    val name: String,
    val notes: String,
    val apkName: String,
    val apkUrl: String,
    val apkSize: Long,
    /** "sha256:<hex>" when GitHub provides it. */
    val digest: String?,
)

class UpdateException(val kind: Kind, message: String? = null) : IOException(message ?: kind.name) {
    enum class Kind { NotFound, RateLimited, NoApk, BadRelease, Network, BadApk }
}

/**
 * Reads the latest release of the public GitHub repo and downloads its APK.
 * Public releases need no account or token: only the anonymous GitHub API is called.
 */
class GitHubReleases(
    private val repo: String,
    private val apiBase: String = "https://api.github.com",
    private val requireHttps: Boolean = true,
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun latest(): Release {
        val conn = open("$apiBase/repos/$repo/releases/latest", "application/vnd.github+json")
        try {
            when (conn.responseCode) {
                200 -> Unit
                403, 429 -> throw UpdateException(UpdateException.Kind.RateLimited)
                404 -> throw UpdateException(UpdateException.Kind.NotFound)
                else -> throw UpdateException(UpdateException.Kind.Network, "HTTP ${conn.responseCode}")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            return parseRelease(json.parseToJsonElement(body).jsonObject)
        } finally {
            conn.disconnect()
        }
    }

    internal fun parseRelease(o: JsonObject): Release {
        val tag = o["tag_name"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val code = TAG.matchEntire(tag)?.groupValues?.get(1)?.toIntOrNull()
            ?: throw UpdateException(UpdateException.Kind.BadRelease, "Unexpected tag $tag")
        val asset = o["assets"]?.jsonArray?.map { it.jsonObject }
            ?.firstOrNull { it["name"]?.jsonPrimitive?.contentOrNull?.endsWith(".apk", ignoreCase = true) == true }
            ?: throw UpdateException(UpdateException.Kind.NoApk)
        val apkName = asset["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val apkUrl = asset["browser_download_url"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (!isAllowed(apkUrl)) {
            throw UpdateException(UpdateException.Kind.BadRelease, "Release asset has no allowed download URL")
        }
        return Release(
            versionCode = code,
            tag = tag,
            name = o["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: tag,
            notes = o["body"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            apkName = apkName,
            apkUrl = apkUrl,
            apkSize = asset["size"]?.jsonPrimitive?.longOrNull ?: -1L,
            digest = asset["digest"]?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("sha256:") },
        )
    }

    /**
     * Downloads the APK to [dest] and verifies GitHub's SHA-256 digest when one is present.
     * The asset URL redirects to pre-signed storage; redirects carry no credentials anyway.
     */
    fun download(release: Release, dest: File, onProgress: (Float) -> Unit) {
        if (!isAllowed(release.apkUrl)) {
            throw UpdateException(UpdateException.Kind.BadRelease, "Insecure update URL")
        }
        val conn = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 60_000
            setRequestProperty("Accept", "application/octet-stream")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            when (conn.responseCode) {
                200 -> Unit
                403, 429 -> throw UpdateException(UpdateException.Kind.RateLimited)
                404 -> throw UpdateException(UpdateException.Kind.NotFound)
                else -> throw UpdateException(UpdateException.Kind.Network, "HTTP ${conn.responseCode}")
            }
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSize
            val sha = MessageDigest.getInstance("SHA-256")
            dest.parentFile?.mkdirs()
            conn.inputStream.use { input ->
                dest.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        sha.update(buf, 0, n)
                        done += n
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
            release.digest?.let { expected ->
                val actual = "sha256:" + sha.digest().joinToString("") { "%02x".format(it) }
                if (!actual.equals(expected, ignoreCase = true)) {
                    dest.delete()
                    throw UpdateException(UpdateException.Kind.BadApk, "Checksum mismatch")
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun open(url: String, accept: String): HttpURLConnection {
        if (!isAllowed(url)) throw UpdateException(UpdateException.Kind.BadRelease, "Insecure API URL")
        return (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Accept", accept)
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", USER_AGENT)
        }
    }

    private fun isAllowed(url: String): Boolean =
        if (requireHttps) url.startsWith("https://")
        else url.startsWith("https://") ||
            url.startsWith("http://127.0.0.1") ||
            url.startsWith("http://localhost")

    private companion object {
        val TAG = Regex("""build-(\d+)""")
        const val USER_AGENT = "MiruDex-updater"
    }
}
