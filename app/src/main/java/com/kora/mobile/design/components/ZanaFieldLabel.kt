package com.kora.mobile.design.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.kora.mobile.design.theme.ZanaTheme

/** Label above a field: 13/600 ink, with the [marker] word after it in ink3. */
@Composable
fun ZanaFieldLabel(
    text: String,
    modifier: Modifier = Modifier,
    marker: ZanaFieldMarker = ZanaFieldMarker.None,
) {
    val colors = ZanaTheme.colors
    val markerText = marker.text?.let { stringResource(it) }
    Text(
        text =
            buildAnnotatedString {
                append(text)
                if (markerText != null) {
                    withStyle(SpanStyle(color = colors.ink3, fontWeight = FontWeight.Normal)) {
                        append(" ")
                        append(markerText)
                    }
                }
            },
        style = ZanaTheme.type.smallStrong,
        color = colors.ink,
        modifier = modifier.fillMaxWidth(),
    )
}
