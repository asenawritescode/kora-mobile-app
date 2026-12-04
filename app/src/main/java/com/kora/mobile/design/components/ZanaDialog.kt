package com.kora.mobile.design.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.kora.mobile.design.theme.ZanaShapes
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.zanaKeyFocus

/**
 * Asks for a decision before something important happens. Built on [AlertDialog]: [title] is a question
 * or the action ("Delete 3 customers?"), [text] says what follows, [confirmLabel] repeats the verb
 * ("Delete 3 customers") and [dismissLabel] backs out.
 * [destructive] makes the confirm button red; its label must then name what is lost.
 * Material stacks the two buttons when a label is long.
 */
@Composable
fun ZanaDialog(
    title: String,
    text: String,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    confirmEnabled: Boolean = true,
) {
    val colors = ZanaTheme.colors
    val confirmColor = if (destructive) colors.red else colors.action
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        shape = ZanaShapes.extraLarge,
        containerColor = colors.paper,
        titleContentColor = colors.ink,
        textContentColor = colors.ink2,
        tonalElevation = 0.dp,
        title = { Text(title, style = ZanaTheme.type.dialogTitle) },
        text = {
            DialogScrim()
            Text(text, style = ZanaTheme.type.body)
        },
        confirmButton = {
            DialogButton(confirmLabel, onConfirm, confirmColor, confirmEnabled)
        },
        dismissButton = {
            DialogButton(dismissLabel, onDismiss, colors.ink, true)
        },
    )
}

@Composable
private fun DialogButton(
    label: String,
    onClick: () -> Unit,
    color: Color,
    enabled: Boolean,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        colors =
            ButtonDefaults.textButtonColors(
                contentColor = color,
                disabledContentColor = ZanaTheme.colors.ink3,
            ),
        modifier = Modifier.heightIn(min = ZanaSize.touch).widthIn(min = ZanaSize.touch).zanaKeyFocus(),
    ) {
        Text(label, style = ZanaTheme.type.button)
    }
}

/** Sets the dim behind the dialog window to the design's scrim (35 %). */
@Composable
private fun DialogScrim() {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect { window?.setDimAmount(SCRIM_ALPHA) }
}
