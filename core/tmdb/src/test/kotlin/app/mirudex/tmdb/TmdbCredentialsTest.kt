package app.mirudex.tmdb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TmdbCredentialsTest {

    @Test
    fun `32 character key becomes an api key`() {
        val parsed = TmdbCredentials.parse("0123456789abcdef0123456789abcdef")
        assertTrue(parsed is TmdbCredentials.ApiKey)
    }

    @Test
    fun `jwt becomes a bearer token`() {
        val parsed = TmdbCredentials.parse("eyJhbGciOiJIUzI1NiJ9.payload.signature")
        assertTrue(parsed is TmdbCredentials.Bearer)
    }

    @Test
    fun `bearer prefix is accepted`() {
        val parsed = TmdbCredentials.parse("Bearer eyJhbGciOiJIUzI1NiJ9.payload.signature")
        assertTrue(parsed is TmdbCredentials.Bearer)
    }

    @Test
    fun `surrounding whitespace is ignored`() {
        val parsed = TmdbCredentials.parse("  0123456789abcdef0123456789abcdef  ")
        assertEquals("0123456789abcdef0123456789abcdef", (parsed as TmdbCredentials.ApiKey).value)
    }

    @Test
    fun `garbage is rejected`() {
        assertNull(TmdbCredentials.parse(""))
        assertNull(TmdbCredentials.parse("too-short"))
        assertNull(TmdbCredentials.parse("0123456789abcdef0123456789abcde!"))
    }
}
