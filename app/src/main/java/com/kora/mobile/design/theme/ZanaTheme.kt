package com.kora.mobile.design.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/**
 * Root theme of the redesigned app. Every new screen and component is wrapped in it.
 *
 * Scaffold only: ticket A2 replaces the Material defaults with the ws tokens
 * (docs/redesign/ARCHITECTURE.md, "Theme").
 */
@Composable
fun ZanaTheme(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (dark) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}
