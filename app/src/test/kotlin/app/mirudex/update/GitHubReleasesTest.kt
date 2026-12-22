package app.mirudex.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest

class GitHubReleasesTest {
    private lateinit var server: MockWebServer

    @Before
    fun start() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun stop() {
        server.shutdown()
    }

    private fun base() = server.url("/").toString().trimEnd('/')

    private fun client() = GitHubReleases(
        repo = "christo-albuquerque/MiruDex",
        apiBase = base(),
        requireHttps = false,
    )

    private fun latestJson(
        tag: String = "build-14",
        name: String = "MiruDex 1.0.1 (14)",
        notes: String = "- Fix something",
        assets: String = """[{"name":"MiruDex-1.0.1-14.apk","browser_download_url":"${base()}/MiruDex-1.0.1-14.apk","size":4,"digest":"sha256:abc"}]""",
    ) = """{"tag_name":"$tag","name":"$name","body":"$notes","assets":$assets}"""

    @Test
    fun `latest reads tag, notes, asset and digest`() {
        server.enqueue(MockResponse().setBody(latestJson()))
        val r = client().latest()
        assertEquals("/repos/christo-albuquerque/MiruDex/releases/latest", server.takeRequest().path)
        assertEquals(14, r.versionCode)
        assertEquals("build-14", r.tag)
        assertEquals("MiruDex 1.0.1 (14)", r.name)
        assertEquals("- Fix something", r.notes)
        assertEquals("MiruDex-1.0.1-14.apk", r.apkName)
        assertEquals("${base()}/MiruDex-1.0.1-14.apk", r.apkUrl)
        assertEquals(4L, r.apkSize)
        assertEquals("sha256:abc", r.digest)
    }

    @Test
    fun `release without name falls back to tag and missing digest is null`() {
        val json = Json { ignoreUnknownKeys = true }
        val o = json.parseToJsonElement(
            latestJson(
                tag = "build-3",
                name = "",
                assets = """[{"name":"MiruDex-1.0.0-3.apk","browser_download_url":"${base()}/MiruDex-1.0.0-3.apk"}]""",
            ),
        ).jsonObject
        val r = client().parseRelease(o)
        assertEquals("build-3", r.name)
        assertNull(r.digest)
        assertEquals(3, r.versionCode)
    }

    @Test
    fun `unexpected tag is rejected`() {
        server.enqueue(MockResponse().setBody(latestJson(tag = "v1.0.0")))
        try {
            client().latest()
            fail("expected BadRelease")
        } catch (e: UpdateException) {
            assertEquals(UpdateException.Kind.BadRelease, e.kind)
        }
    }

    @Test
    fun `release without apk is rejected`() {
        server.enqueue(MockResponse().setBody(latestJson(assets = "[]")))
        try {
            client().latest()
            fail("expected NoApk")
        } catch (e: UpdateException) {
            assertEquals(UpdateException.Kind.NoApk, e.kind)
        }
    }

    @Test
    fun `http errors map to kinds`() {
        server.enqueue(MockResponse().setResponseCode(404).setBody("{}"))
        try {
            client().latest()
            fail("expected NotFound")
        } catch (e: UpdateException) {
            assertEquals(UpdateException.Kind.NotFound, e.kind)
        }
    }

    @Test
    fun `rate limit maps to RateLimited`() {
        server.enqueue(MockResponse().setResponseCode(403).setBody("{}"))
        try {
            client().latest()
            fail("expected RateLimited")
        } catch (e: UpdateException) {
            assertEquals(UpdateException.Kind.RateLimited, e.kind)
        }
    }

    @Test
    fun `download verifies digest and reports progress`() {
        val bytes = "apk!".toByteArray()
        val sha = "sha256:" + MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        server.enqueue(MockResponse().setBody(String(bytes)))
        val release = Release(
            versionCode = 14, tag = "build-14", name = "MiruDex", notes = "", apkName = "update.apk",
            apkUrl = "${base()}/update.apk", apkSize = bytes.size.toLong(), digest = sha,
        )
        val dir = Files.createTempDirectory("mirudex-update").toFile()
        val dest = File(dir, "update.apk")
        val progress = mutableListOf<Float>()
        client().download(release, dest) { progress += it }
        assertTrue(dest.exists())
        assertEquals("apk!", dest.readText())
        assertEquals(1f, progress.last())
        assertEquals("/update.apk", server.takeRequest().path)
        dir.deleteRecursively()
    }

    @Test
    fun `download with wrong digest deletes the file`() {
        val bytes = "apk!".toByteArray()
        server.enqueue(MockResponse().setBody(String(bytes)))
        val release = Release(
            versionCode = 9, tag = "build-9", name = "MiruDex", notes = "", apkName = "bad.apk",
            apkUrl = "${base()}/bad.apk", apkSize = 4, digest = "sha256:deadbeef",
        )
        val dir = Files.createTempDirectory("mirudex-update").toFile()
        val dest = File(dir, "bad.apk")
        try {
            client().download(release, dest) {}
            fail("expected BadApk")
        } catch (e: UpdateException) {
            assertEquals(UpdateException.Kind.BadApk, e.kind)
        }
        assertTrue(!dest.exists())
        dir.deleteRecursively()
    }
}
