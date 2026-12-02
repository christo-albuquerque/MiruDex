package app.mirudex.tmdb

/**
 * TMDB accepts two key styles. v3 keys travel as `api_key`; v4 tokens are JWTs sent as a bearer
 * header. Both are treated as secrets and never logged.
 */
sealed interface TmdbCredentials {
    data class ApiKey(val value: String) : TmdbCredentials

    data class Bearer(val token: String) : TmdbCredentials

    companion object {
        fun parse(raw: String): TmdbCredentials? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            if (trimmed.startsWith("Bearer ", ignoreCase = true)) {
                return parse(trimmed.substring(7))
            }
            return when {
                trimmed.startsWith("eyJ", ignoreCase = true) && trimmed.count { it == '.' } == 2 ->
                    Bearer(trimmed)
                trimmed.length == 32 && trimmed.all { it.isLetterOrDigit() } ->
                    ApiKey(trimmed)
                else -> null
            }
        }
    }
}
