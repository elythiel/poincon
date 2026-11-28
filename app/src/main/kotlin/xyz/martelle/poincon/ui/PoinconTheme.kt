package xyz.martelle.poincon.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.materialkolor.dynamiccolor.DynamicColor
import com.materialkolor.dynamiccolor.MaterialDynamicColors
import com.materialkolor.hct.Hct
import com.materialkolor.scheme.SchemeTonalSpot

/**
 * Material You: with no [seed], the colors come from the phone's wallpaper; with one, the whole
 * scheme is derived from it the way Android derives it from the wallpaper (tonal spot).
 */
@Composable
fun PoinconTheme(seed: Int?, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val colorScheme = when (seed) {
        null -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        else -> remember(seed, dark) { seededColorScheme(seed, dark) }
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}

fun seededColorScheme(seed: Int, dark: Boolean): ColorScheme {
    val scheme = SchemeTonalSpot(Hct.fromInt(seed), dark, 0.0)
    val colors = MaterialDynamicColors()
    fun DynamicColor.color() = Color(getArgb(scheme))
    // Every role set from the generated scheme: the light defaults only provide the type.
    return lightColorScheme().copy(
        primary = colors.primary().color(),
        onPrimary = colors.onPrimary().color(),
        primaryContainer = colors.primaryContainer().color(),
        onPrimaryContainer = colors.onPrimaryContainer().color(),
        inversePrimary = colors.inversePrimary().color(),
        secondary = colors.secondary().color(),
        onSecondary = colors.onSecondary().color(),
        secondaryContainer = colors.secondaryContainer().color(),
        onSecondaryContainer = colors.onSecondaryContainer().color(),
        tertiary = colors.tertiary().color(),
        onTertiary = colors.onTertiary().color(),
        tertiaryContainer = colors.tertiaryContainer().color(),
        onTertiaryContainer = colors.onTertiaryContainer().color(),
        background = colors.background().color(),
        onBackground = colors.onBackground().color(),
        surface = colors.surface().color(),
        onSurface = colors.onSurface().color(),
        surfaceVariant = colors.surfaceVariant().color(),
        onSurfaceVariant = colors.onSurfaceVariant().color(),
        surfaceTint = colors.surfaceTint().color(),
        inverseSurface = colors.inverseSurface().color(),
        inverseOnSurface = colors.inverseOnSurface().color(),
        error = colors.error().color(),
        onError = colors.onError().color(),
        errorContainer = colors.errorContainer().color(),
        onErrorContainer = colors.onErrorContainer().color(),
        outline = colors.outline().color(),
        outlineVariant = colors.outlineVariant().color(),
        scrim = colors.scrim().color(),
        surfaceBright = colors.surfaceBright().color(),
        surfaceContainer = colors.surfaceContainer().color(),
        surfaceContainerHigh = colors.surfaceContainerHigh().color(),
        surfaceContainerHighest = colors.surfaceContainerHighest().color(),
        surfaceContainerLow = colors.surfaceContainerLow().color(),
        surfaceContainerLowest = colors.surfaceContainerLowest().color(),
        surfaceDim = colors.surfaceDim().color(),
        primaryFixed = colors.primaryFixed().color(),
        primaryFixedDim = colors.primaryFixedDim().color(),
        onPrimaryFixed = colors.onPrimaryFixed().color(),
        onPrimaryFixedVariant = colors.onPrimaryFixedVariant().color(),
        secondaryFixed = colors.secondaryFixed().color(),
        secondaryFixedDim = colors.secondaryFixedDim().color(),
        onSecondaryFixed = colors.onSecondaryFixed().color(),
        onSecondaryFixedVariant = colors.onSecondaryFixedVariant().color(),
        tertiaryFixed = colors.tertiaryFixed().color(),
        tertiaryFixedDim = colors.tertiaryFixedDim().color(),
        onTertiaryFixed = colors.onTertiaryFixed().color(),
        onTertiaryFixedVariant = colors.onTertiaryFixedVariant().color(),
    )
}
