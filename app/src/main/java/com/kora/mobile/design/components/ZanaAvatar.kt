package com.kora.mobile.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.kora.mobile.design.theme.ZanaColors
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaTheme

/** Avatar diameters from the design board. */
enum class ZanaAvatarSize(
    val diameter: Dp,
) {
    Small(ZanaSize.avatarSmall),
    Medium(ZanaSize.avatarMedium),
    Large(ZanaSize.avatarLarge),
    XLarge(ZanaSize.avatarXLarge),
}

/** Fill set of an avatar. [pick] gives the same tone for the same name every time. */
internal enum class ZanaAvatarTone(
    val fill: (ZanaColors) -> Color,
    val ink: (ZanaColors) -> Color,
) {
    Accent({ it.accent }, { it.onAccent }),
    Info({ it.infoTint }, { it.infoInk }),
    Amber({ it.amberTint }, { it.amberInk }),
    Slate({ it.slateTint }, { it.slate }),
    ;

    companion object {
        fun pick(name: String): ZanaAvatarTone {
            val slot = Math.floorMod(name.trim().lowercase().hashCode(), entries.size)
            return entries[slot]
        }
    }
}

/** Up to two initials from the first letters of the first two words, upper case; "?" when there are none. */
internal fun String.initials(): String {
    val letters =
        trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .map { it.first().uppercaseChar() }
    return if (letters.isEmpty()) "?" else letters.joinToString("")
}

/**
 * A person's initials in a circle; [name] sets the initials and the fill. Pass [contentDescription] when the
 * avatar stands alone, or leave it null when the name is written beside it.
 */
@Composable
fun ZanaAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: ZanaAvatarSize = ZanaAvatarSize.Medium,
    contentDescription: String? = null,
) {
    val colors = ZanaTheme.colors
    val type = ZanaTheme.type
    val tone = ZanaAvatarTone.pick(name)
    val labelling =
        if (contentDescription != null) {
            Modifier.semantics { this.contentDescription = contentDescription }
        } else {
            Modifier.clearAndSetSemantics {}
        }
    val initialsStyle =
        when (size) {
            ZanaAvatarSize.Small -> type.caption
            ZanaAvatarSize.Medium -> type.smallStrong
            ZanaAvatarSize.Large -> type.bodyStrong
            ZanaAvatarSize.XLarge -> type.heading
        }
    Box(
        modifier =
            modifier
                .size(size.diameter)
                .background(tone.fill(colors), CircleShape)
                .then(labelling),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = name.initials(), style = initialsStyle, color = tone.ink(colors), maxLines = 1)
    }
}
