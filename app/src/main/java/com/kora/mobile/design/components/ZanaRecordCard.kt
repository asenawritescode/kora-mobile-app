// Zana record card: one row of a phone record list. Spec `card-list` (DS-Specs) and WS-App `customers`/`cards`:
// a bordered card, an initials tile, the title, then the facts, and a status badge or sync marker at the foot.
package com.kora.mobile.design.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/** A status pill on a card: the words and how they are toned. */
data class ZanaRecordBadge(
    val text: String,
    val tone: ZanaBadgeTone = ZanaBadgeTone.Neutral,
)

/** A queued-record mark on a card, such as "Waiting". */
data class ZanaRecordMarker(
    val state: ZanaSyncState,
    val label: String,
)

/**
 * The taps inside a read-only card: [title] opens the record the title names, [lines] opens the record a line's value
 * names (by the line's index). [labelOf] is what a screen reader says for a tap, given the text that was tapped.
 */
data class ZanaRecordLinks(
    val labelOf: (String) -> String,
    val title: (() -> Unit)? = null,
    val lines: Map<Int, () -> Unit> = emptyMap(),
)

/**
 * A tappable record row. [lines] are label and value pairs in the same order on every row; text wraps, so a long
 * name or an amount is never cut, even at the largest font size. With [onClick] the whole card is one button of at
 * least 48 dp; with null it is a plain read-only row, which may hold [links] to other records.
 */
@Composable
fun ZanaRecordCard(
    title: String,
    lines: List<Pair<String, String>>,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    badge: ZanaRecordBadge? = null,
    marker: ZanaRecordMarker? = null,
    links: ZanaRecordLinks? = null,
) {
    val colors = ZanaTheme.colors
    val shape = RoundedCornerShape(ZanaRadius.lg)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = colors.surface,
        border = BorderStroke(ZanaBorder.hairline, colors.line),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick))
                    .heightIn(min = ZanaSize.touch)
                    .padding(ZanaSpace.m)
                    .then(if (links == null) Modifier.semantics(mergeDescendants = true) {} else Modifier),
            horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m),
        ) {
            InitialsTile(title)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs),
            ) {
                CardTitle(title, links)
                lines.forEachIndexed { index, (label, value) ->
                    FactLine(label, value, links?.let { l -> l.lines[index]?.let { it to l.labelOf(value) } })
                }
                if (badge != null || marker != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        badge?.let { ZanaBadge(text = it.text, tone = it.tone) }
                        marker?.let { ZanaSyncMarker(state = it.state, label = it.label) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CardTitle(
    title: String,
    links: ZanaRecordLinks?,
) {
    val open = links?.title
    if (open == null) {
        Text(text = title, style = ZanaTheme.type.bodyStrong, color = ZanaTheme.colors.ink)
    } else {
        ZanaLinkText(
            text = title,
            onClick = open,
            onClickLabel = links.labelOf(title),
            style = ZanaTheme.type.bodyStrong,
        )
    }
}

@Composable
private fun InitialsTile(title: String) {
    val colors = ZanaTheme.colors
    Box(
        modifier =
            Modifier
                .size(ZanaSize.avatarLarge)
                .background(colors.surface2, RoundedCornerShape(ZanaRadius.md)),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = title.initials(), style = ZanaTheme.type.smallStrong, color = colors.ink, maxLines = 1)
    }
}

/** The value is measured first, so it keeps its width and the label gives way and wraps. */
@Composable
private fun FactLine(
    label: String,
    value: String,
    link: Pair<() -> Unit, String>? = null,
) {
    val colors = ZanaTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        Text(
            text = label,
            style = ZanaTheme.type.small,
            color = colors.ink3,
            modifier = Modifier.weight(1f, fill = true),
        )
        if (link == null) {
            Text(text = value, style = ZanaTheme.type.smallStrong, color = colors.ink, textAlign = TextAlign.End)
        } else {
            ZanaLinkText(
                text = value,
                onClick = link.first,
                onClickLabel = link.second,
                style = ZanaTheme.type.smallStrong,
                textAlign = TextAlign.End,
            )
        }
    }
}
