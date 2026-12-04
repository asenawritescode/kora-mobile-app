package com.kora.mobile.design.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

/** What the person chose in preferences: follow the phone, or force one theme. */
enum class ZanaThemeMode {
    System,
    Light,
    Dark,
    ;

    /** True when this mode shows the dark theme; [System] follows the phone. */
    @Composable
    fun isDark(): Boolean =
        when (this) {
            System -> isSystemInDarkTheme()
            Light -> false
            Dark -> true
        }

    companion object {
        /** Maps a stored value ("light", "dark", anything else) to a mode. */
        fun parse(value: String?): ZanaThemeMode =
            when (value?.lowercase()) {
                "light" -> Light
                "dark" -> Dark
                else -> System
            }
    }
}

/** Material 3 light colour scheme built from the Zana tokens. */
val ZanaLight: ColorScheme = zanaColorScheme(ZanaLightColors, dark = false)

/** Material 3 dark colour scheme built from the Zana tokens. */
val ZanaDark: ColorScheme = zanaColorScheme(ZanaDarkColors, dark = true)

/** Material 3 shapes from [ZanaRadius]: small 8, medium 12, large 16, extra large 28. */
val ZanaShapes =
    Shapes(
        extraSmall = RoundedCornerShape(ZanaRadius.xs),
        small = RoundedCornerShape(ZanaRadius.md),
        medium = RoundedCornerShape(ZanaRadius.lg),
        large = RoundedCornerShape(ZanaRadius.xl),
        extraLarge = RoundedCornerShape(ZanaRadius.sheet),
    )

/**
 * Root theme of the redesigned app. Every new screen and component is wrapped in it.
 *
 * It sets the Material 3 scheme, typography and shapes from the tokens and provides
 * [ZanaTheme.colors] and [ZanaTheme.type] for tokens Material has no slot for.
 */
@Composable
fun ZanaTheme(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (dark) ZanaDarkColors else ZanaLightColors
    CompositionLocalProvider(
        LocalZanaColors provides colors,
        LocalZanaType provides DefaultZanaType,
    ) {
        MaterialTheme(
            colorScheme = if (dark) ZanaDark else ZanaLight,
            typography = zanaTypography(DefaultZanaType),
            shapes = ZanaShapes,
            content = content,
        )
    }
}

/** Reads the current Zana tokens inside a [ZanaTheme]. */
object ZanaTheme {
    val colors: ZanaColors
        @Composable get() = LocalZanaColors.current

    val type: ZanaType
        @Composable get() = LocalZanaType.current
}

@Suppress("LongMethod")
private fun zanaColorScheme(
    c: ZanaColors,
    dark: Boolean,
): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c.action,
        onPrimary = c.paper,
        primaryContainer = c.sel,
        onPrimaryContainer = c.ink,
        secondary = c.slate,
        onSecondary = c.paper,
        secondaryContainer = c.sel,
        onSecondaryContainer = c.ink,
        tertiary = c.accent,
        onTertiary = c.onAccent,
        tertiaryContainer = c.infoTint,
        onTertiaryContainer = c.infoInk,
        background = c.surface,
        onBackground = c.ink,
        surface = c.paper,
        onSurface = c.ink,
        surfaceVariant = c.surface2,
        onSurfaceVariant = c.ink3,
        surfaceTint = Color.Transparent,
        inverseSurface = c.ink,
        inverseOnSurface = c.paper,
        inversePrimary = c.accent,
        error = c.red,
        onError = c.paper,
        errorContainer = c.redTint,
        onErrorContainer = c.redInk,
        outline = c.lineControl,
        outlineVariant = c.line,
        scrim = c.shade3,
        surfaceBright = c.paper,
        surfaceDim = c.canvas,
        surfaceContainerLowest = c.paper,
        surfaceContainerLow = c.paper,
        surfaceContainer = c.surface2,
        surfaceContainerHigh = c.surface2,
        surfaceContainerHighest = c.canvas,
    )
}

private fun zanaTypography(t: ZanaType): Typography =
    Typography(
        displayLarge = t.title,
        displayMedium = t.title,
        displaySmall = t.title,
        headlineLarge = t.title,
        headlineMedium = t.pageTitle,
        headlineSmall = t.heading,
        titleLarge = t.pageTitle,
        titleMedium = t.subheading,
        titleSmall = t.bodyStrong,
        bodyLarge = t.body,
        bodyMedium = t.body,
        bodySmall = t.small,
        labelLarge = t.button,
        labelMedium = t.caption,
        labelSmall = t.tabLabel,
    )
