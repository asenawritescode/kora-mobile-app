// Zana progress bar: a known-length task (install, import, upload).
// Spec `progress` (DS-Specs): track lineFaint, fill accent, 6-8 dp high, width moves 300-400 ms,
// static when animations are off. Announced as a progress bar with its label.
package com.kora.mobile.design.components

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.theme.ZanaMotion
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

private const val PROGRESS_MILLIS = 350

/**
 * A bar filled to [progress] (0 to 1, clamped). [label] says what is happening, for example
 * "Installing Buying module".
 */
@Composable
fun ZanaProgress(
    progress: Float,
    label: String,
    modifier: Modifier = Modifier,
    animated: Boolean = zanaAnimationsEnabled(),
) {
    val colors = ZanaTheme.colors
    val shown by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (animated) tween(PROGRESS_MILLIS, easing = ZanaMotion.easing) else snap(),
        label = "zanaProgress",
    )
    LinearProgressIndicator(
        progress = { shown },
        modifier =
            modifier
                .fillMaxWidth()
                .height(8.dp)
                .semantics { contentDescription = label },
        color = colors.accent,
        trackColor = colors.lineFaint,
    )
}

@Preview(name = "Progress light")
@Composable
private fun ZanaProgressLightPreview() = ZanaProgressPreview(dark = false)

@Preview(name = "Progress dark", uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun ZanaProgressDarkPreview() = ZanaProgressPreview(dark = true)

@Composable
private fun ZanaProgressPreview(dark: Boolean) {
    ZanaTheme(dark = dark) {
        ZanaProgress(progress = 0.4f, label = "Installing Buying module", modifier = Modifier.padding(ZanaSpace.l))
    }
}
