// Zana link text: a value that opens another record. WS-Micro marks a referenced name with an accent underline;
// the text takes the accent's readable ink (infoInk) so it keeps its contrast in light and dark.
package com.kora.mobile.design.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaTheme

/**
 * [text] drawn as a link: underlined, in the link ink, one button of at least 48 dp. [onClickLabel] is what a screen
 * reader says the tap does (for example "Open Supplier").
 */
@Composable
fun ZanaLinkText(
    text: String,
    onClick: () -> Unit,
    onClickLabel: String,
    modifier: Modifier = Modifier,
    style: TextStyle = ZanaTheme.type.body,
    textAlign: TextAlign? = null,
) {
    Box(
        modifier =
            modifier
                .defaultMinSize(minHeight = ZanaSize.touch, minWidth = ZanaSize.touch)
                .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = text,
            style = style,
            color = ZanaTheme.colors.infoInk,
            textAlign = textAlign,
            textDecoration = TextDecoration.Underline,
        )
    }
}
