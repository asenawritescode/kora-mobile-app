package com.kora.mobile.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.kora.mobile.design.theme.ZanaColors
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/** Meaning of a status badge. The label carries the meaning; the tone only supports it. */
enum class ZanaBadgeTone {
    Neutral,
    Info,
    Success,
    Warning,
    Danger,
}

/** Tint fill and ink of each tone, from the theme tokens. */
internal object BadgePalette {
    fun of(
        tone: ZanaBadgeTone,
        colors: ZanaColors,
    ): Pair<Color, Color> =
        when (tone) {
            ZanaBadgeTone.Neutral -> colors.slateTint to colors.slate
            ZanaBadgeTone.Info -> colors.infoTint to colors.infoInk
            ZanaBadgeTone.Success -> colors.successTint to colors.successInk
            ZanaBadgeTone.Warning -> colors.amberTint to colors.amberInk
            ZanaBadgeTone.Danger -> colors.redTint to colors.redInk
        }
}

/**
 * Status badge: a short pill that shows a record's state, such as Paid or Overdue.
 * It is not focusable and not a button; use a chip for anything that acts.
 */
@Composable
fun ZanaBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: ZanaBadgeTone = ZanaBadgeTone.Neutral,
) {
    val (fill, ink) = BadgePalette.of(tone, ZanaTheme.colors)
    Row(
        modifier =
            modifier
                .height(ZanaSize.badge)
                .background(fill, RoundedCornerShape(ZanaRadius.pill))
                .padding(horizontal = ZanaSpace.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = text, style = ZanaTheme.type.caption, color = ink, maxLines = 1)
    }
}
