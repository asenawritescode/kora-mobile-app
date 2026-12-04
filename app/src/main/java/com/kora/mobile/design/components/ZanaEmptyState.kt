// Zana empty state: says why there is nothing here and offers one next step.
// Spec `empty` (DS-Specs) and WS-App `empty`, `no-results`, `notifications-empty`: a dashed
// optional frame, an icon, a title that names the situation, one sentence, one action button.
package com.kora.mobile.design.components

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

private const val DASH_ON = 10f
private const val DASH_OFF = 8f

/**
 * An empty list or page: a dashed frame with an icon, [title], [text] and one [actionLabel] button.
 * All text is passed in.
 */
@Composable
fun ZanaEmptyState(
    kind: ZanaEmptyKind,
    title: String,
    text: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    val type = ZanaTheme.type
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRoundRect(
                        color = colors.lineStrong,
                        cornerRadius = CornerRadius(ZanaRadius.lg.toPx()),
                        style = Stroke(width = 1.dp.toPx(), pathEffect = dashed()),
                    )
                }.padding(ZanaSpace.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        Icon(
            imageVector = iconFor(kind),
            contentDescription = null,
            tint = colors.ink3,
            modifier = Modifier.size(ZanaSpace.xxl),
        )
        Text(
            text = title,
            style = type.subheading,
            color = colors.ink,
            textAlign = TextAlign.Center,
        )
        Text(
            text = text,
            style = type.body,
            color = colors.ink3,
            textAlign = TextAlign.Center,
        )
        Button(
            onClick = onAction,
            modifier = Modifier.heightIn(min = ZanaSize.mainAction),
            shape = RoundedCornerShape(ZanaRadius.md),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = colors.action,
                    contentColor = colors.paper,
                ),
        ) {
            Text(text = actionLabel, style = type.button)
        }
    }
}

private fun iconFor(kind: ZanaEmptyKind): ImageVector =
    when (kind) {
        ZanaEmptyKind.FirstUse -> Icons.Outlined.TableChart
        ZanaEmptyKind.NoResults -> Icons.Outlined.SearchOff
        ZanaEmptyKind.NothingInFilter -> Icons.Outlined.FilterAlt
        ZanaEmptyKind.NoAccess -> Icons.Outlined.Lock
    }

private fun dashed(): PathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH_ON, DASH_OFF))

@Preview(name = "Empty light")
@Composable
private fun ZanaEmptyStateLightPreview() = ZanaEmptyStatePreview(dark = false)

@Preview(name = "Empty dark", uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun ZanaEmptyStateDarkPreview() = ZanaEmptyStatePreview(dark = true)

@Composable
private fun ZanaEmptyStatePreview(dark: Boolean) {
    ZanaTheme(dark = dark) {
        ZanaEmptyState(
            kind = ZanaEmptyKind.FirstUse,
            title = "Nothing here yet",
            text = "Records you add show here as a list you can sort and filter.",
            actionLabel = "New supplier",
            onAction = {},
        )
    }
}
