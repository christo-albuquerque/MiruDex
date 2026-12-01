package app.mirudex.model

/**
 * An accent stored in settings. [CUSTOM] uses [MiruThemePrefs.customAccent]; every other entry has
 * a fixed colour in `:core:ui`.
 */
enum class AccentPref {
    CRIMSON,
    BLUE,
    VIOLET,
    GREEN,
    AMBER,
    PINK,
    GRAPHITE,
    CUSTOM,
}

/**
 * Everything the theme needs, persisted in DataStore. It is deliberately a plain model: the UI
 * package turns it into colours, and a future light palette only changes that mapping.
 *
 * [dark] stays here even though the app ships dark-only, so adding a light theme later does not
 * touch storage.
 */
data class MiruThemePrefs(
    val dark: Boolean = true,
    val accent: AccentPref = AccentPref.CRIMSON,
    val customAccent: Long = 0xFFE50914,
)
