package com.kora.mobile.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.zanaKeyFocus

/** Scrim behind sheets and dialogs: black at 35 %, the low end of the 35-40 % range in the design book. */
internal const val SCRIM_ALPHA = 0.35f

/** The sticky main action of a [ZanaSheet]; [label] names what it does, for example "Show 3 customers". */
data class ZanaSheetAction(
    val label: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
)

/**
 * Bottom sheet over the screen: paper panel, 28 dp top corners, scrim, close button and an optional
 * sticky main action. Built on [ModalBottomSheet]; [content] scrolls, the header and the action stay put.
 *
 * Callers pass all text: [title] (the record or the task), [closeLabel] (the close button's TalkBack name).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZanaSheet(
    title: String,
    closeLabel: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    action: ZanaSheetAction? = null,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = ZanaRadius.sheet, topEnd = ZanaRadius.sheet),
        containerColor = ZanaTheme.colors.paper,
        contentColor = ZanaTheme.colors.ink,
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = SCRIM_ALPHA),
        dragHandle = null,
    ) {
        ZanaSheetPanel(
            title = title,
            closeLabel = closeLabel,
            onClose = onDismiss,
            action = action,
            content = content,
        )
    }
}

/** What the sheet shows inside its container: handle, header with close, scrolling body, sticky action. */
@Composable
internal fun ZanaSheetPanel(
    title: String,
    closeLabel: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    action: ZanaSheetAction? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth().semantics { paneTitle = title }) {
        SheetHandle()
        SheetHeader(title = title, closeLabel = closeLabel, onClose = onClose)
        Column(
            modifier =
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ZanaSpace.l),
            verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
            content = content,
        )
        if (action != null) SheetAction(action)
    }
}

@Composable
private fun SheetHandle() {
    Box(Modifier.fillMaxWidth().padding(top = ZanaSpace.l), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .width(ZanaSpace.xxl)
                .height(ZanaSpace.xs)
                .background(ZanaTheme.colors.lineStrong, RoundedCornerShape(ZanaRadius.pill)),
        )
    }
}

@Composable
private fun SheetHeader(
    title: String,
    closeLabel: String,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = ZanaSpace.l, end = ZanaSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = ZanaTheme.type.subheading,
            color = ZanaTheme.colors.ink,
            modifier = Modifier.weight(1f).padding(vertical = ZanaSpace.m),
        )
        IconButton(onClick = onClose, modifier = Modifier.size(ZanaSize.touch).zanaKeyFocus(ZanaRadius.pill)) {
            Icon(Icons.Filled.Close, contentDescription = closeLabel, tint = ZanaTheme.colors.ink)
        }
    }
}

@Composable
private fun SheetAction(action: ZanaSheetAction) {
    val colors = ZanaTheme.colors
    Button(
        onClick = action.onClick,
        enabled = action.enabled,
        shape = RoundedCornerShape(ZanaRadius.md),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = colors.action,
                contentColor = colors.paper,
                disabledContainerColor = colors.actionBusy,
                disabledContentColor = colors.paper,
            ),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = ZanaSpace.l, vertical = ZanaSpace.s)
                .height(ZanaSize.mainAction)
                .zanaKeyFocus(),
    ) {
        Text(action.label, style = ZanaTheme.type.button)
    }
}
