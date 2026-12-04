package app.mirudex.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import app.mirudex.model.MiruThemePrefs

/**
 * The only theme entry point. A changed [prefs] rebuilds the palette and the Material scheme and
 * recomposes the tree — no Activity restart, no `AppCompatDelegate`, no XML colours involved.
 *
 * System bar icon colour is flipped from Compose too, so a future light palette needs no Activity
 * changes.
 */
@Composable
fun MiruTheme(
    prefs: MiruThemePrefs = MiruThemePrefs(),
    content: @Composable () -> Unit,
) {
    val colors = remember(prefs) { miruColors(prefs) }
    val scheme = remember(colors) { miruScheme(colors) }
    ApplySystemBars(colors)
    CompositionLocalProvider(LocalMiruColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = MiruTypography, content = content)
    }
}

private fun miruScheme(colors: MiruColors) = if (colors.dark) {
    darkColorScheme(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        primaryContainer = colors.accentSoft(0.22f),
        onPrimaryContainer = colors.text,
        secondary = colors.accent,
        onSecondary = colors.onAccent,
        background = colors.page,
        onBackground = colors.text,
        surface = colors.surface,
        onSurface = colors.text,
        surfaceVariant = colors.raised,
        onSurfaceVariant = colors.textSecondary,
        surfaceContainer = colors.surface,
        surfaceContainerHigh = colors.raised,
        // Snackbars and other inverse surfaces stay inside the palette instead of Material's
        // default near-white.
        inverseSurface = colors.raised,
        inverseOnSurface = colors.text,
        inversePrimary = colors.accent,
        outline = colors.divider,
        outlineVariant = colors.divider,
        error = colors.negative,
        onError = Color.White,
    )
} else {
    lightColorScheme(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        primaryContainer = colors.accentSoft(0.18f),
        onPrimaryContainer = colors.text,
        secondary = colors.accent,
        onSecondary = colors.onAccent,
        background = colors.page,
        onBackground = colors.text,
        surface = colors.surface,
        onSurface = colors.text,
        surfaceVariant = colors.raised,
        onSurfaceVariant = colors.textSecondary,
        surfaceContainer = colors.surface,
        surfaceContainerHigh = colors.raised,
        inverseSurface = colors.raised,
        inverseOnSurface = colors.text,
        inversePrimary = colors.accent,
        outline = colors.divider,
        outlineVariant = colors.divider,
        error = colors.negative,
        onError = Color.White,
    )
}

@Composable
private fun ApplySystemBars(colors: MiruColors) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !colors.dark
            isAppearanceLightNavigationBars = !colors.dark
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
