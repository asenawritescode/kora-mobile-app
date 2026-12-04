// The file is named for the composable it holds; the tone is its only type.
@file:Suppress("MatchingDeclarationName")

package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/** How serious an alert is; sets its tint, text colour and default icon. */
enum class ZanaAlertTone {
    Danger,
    Warning,
    Info,
    Success,
}

/**
 * Inline alert and banner: a tinted box with an icon, a bold summary (what happened) and a next step.
 *
 * [announce] is true for a problem that just appeared (read out at once, like `role="alert"`) and false
 * for a state that was already there (read politely, like `role="status"`). [action] is an optional
 * normal button, shown under the text.
 */
@Composable
fun ZanaAlert(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    tone: ZanaAlertTone = ZanaAlertTone.Info,
    icon: ImageVector = tone.defaultIcon(),
    announce: Boolean = false,
    action: (@Composable () -> Unit)? = null,
) {
    val (tint, ink) = tone.colors()
    val type = ZanaTheme.type
    val mode = if (announce) LiveRegionMode.Assertive else LiveRegionMode.Polite
    Surface(
        modifier = modifier.fillMaxWidth().semantics { liveRegion = mode },
        shape = RoundedCornerShape(ZanaRadius.lg),
        color = tint,
        contentColor = ink,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = ZanaSpace.comfy, vertical = ZanaSpace.compact),
            horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m),
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(ZanaSize.iconBanner))
            Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
                Text(
                    text =
                        buildAnnotatedString {
                            withStyle(type.compactStrong.toSpanStyle()) { append(title) }
                            if (message.isNotEmpty()) append(" $message")
                        },
                    style = type.compact,
                    color = ink,
                )
                action?.invoke()
            }
        }
    }
}

@Composable
private fun ZanaAlertTone.colors(): Pair<Color, Color> {
    val c = ZanaTheme.colors
    return when (this) {
        ZanaAlertTone.Danger -> c.redWash to c.redInk
        ZanaAlertTone.Warning -> c.amberTint to c.amberInk
        ZanaAlertTone.Info -> c.infoTint to c.infoInk
        ZanaAlertTone.Success -> c.successTint to c.successInk
    }
}

private fun ZanaAlertTone.defaultIcon(): ImageVector =
    when (this) {
        ZanaAlertTone.Danger -> Icons.Outlined.ErrorOutline
        ZanaAlertTone.Warning -> Icons.Outlined.Warning
        ZanaAlertTone.Info -> Icons.Outlined.Info
        ZanaAlertTone.Success -> Icons.Outlined.CheckCircle
    }
