// Zana skeleton: grey placeholder bars that hold the shape of content while it loads.
// Spec `skeleton` (DS-Specs): fill `skeleton`, shimmer to `skeletonHi` over 1.2 s, static when
// the system has animations turned off. Screen-reader name comes from the caller ("Loading sales").
package com.kora.mobile.design.components

import android.animation.ValueAnimator
import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.kora.mobile.design.theme.ZanaMotion
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/** A grey bar in the shape of content still loading. Size it with [modifier]. */
@Composable
fun ZanaSkeleton(
    label: String,
    modifier: Modifier = Modifier,
    animated: Boolean = zanaAnimationsEnabled(),
) {
    Box(
        modifier =
            modifier
                .semantics {
                    contentDescription = label
                    liveRegion = LiveRegionMode.Polite
                }.zanaPlaceholder(animated = animated),
    )
}

/**
 * Placeholder fill with an optional shimmer sweep. Use it on any shape that stands in for content.
 * With [animated] false the fill is static.
 */
@Composable
fun Modifier.zanaPlaceholder(
    shape: Shape = RoundedCornerShape(ZanaRadius.sm),
    animated: Boolean = zanaAnimationsEnabled(),
): Modifier {
    val colors = ZanaTheme.colors
    val sweep: State<Float>? = if (animated) rememberShimmerSweep() else null
    return this.clip(shape).drawBehind {
        drawRect(colors.skeleton)
        val position = sweep?.value ?: return@drawBehind
        val width = size.width
        val start = -width + 2f * width * position
        drawRect(
            brush =
                Brush.linearGradient(
                    colors = listOf(colors.skeleton, colors.skeletonHi, colors.skeleton),
                    start = Offset(start, 0f),
                    end = Offset(start + width, 0f),
                ),
        )
    }
}

@Composable
private fun rememberShimmerSweep(): State<Float> =
    rememberInfiniteTransition(label = "zanaShimmer").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = ZanaMotion.SHIMMER_MILLIS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        label = "zanaShimmerSweep",
    )

/** False when the system has "Remove animations" on (animator duration scale 0). */
fun zanaAnimationsEnabled(): Boolean = ValueAnimator.areAnimatorsEnabled()

@Preview(name = "Skeleton light")
@Composable
private fun ZanaSkeletonLightPreview() = ZanaSkeletonPreview(dark = false)

@Preview(name = "Skeleton dark", uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun ZanaSkeletonDarkPreview() = ZanaSkeletonPreview(dark = true)

@Composable
private fun ZanaSkeletonPreview(dark: Boolean) {
    ZanaTheme(dark = dark) {
        ZanaSkeleton(label = "Loading sales", modifier = Modifier.fillMaxWidth().height(ZanaSpace.xxl))
    }
}
