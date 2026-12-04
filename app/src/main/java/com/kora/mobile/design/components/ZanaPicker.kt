package com.kora.mobile.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/** One choice in a select or a radio group: [id] is what the caller stores, [label] is what the person reads. */
data class ZanaOption(
    val id: String,
    val label: String,
    val hint: String? = null,
)

/** What a read-only picker field shows: the chosen text (or the placeholder) and its trailing icon. */
internal class PickerDisplay(
    val valueText: String,
    val placeholder: String?,
    val enabled: Boolean,
    val icon: ImageVector,
)

/** The arrow of a select: down when closed, up while its list is open. */
internal fun selectArrow(expanded: Boolean): ImageVector =
    if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown

/**
 * A field that looks like [ZanaTextField] (label, 48 dp box, hint or error) but holds a choice, not typed
 * text. The box is read-only; a transparent layer on top carries the tap, the role and the focus look, and
 * the whole thing is one TalkBack node: label, hint, then the chosen value as its state.
 * [trigger] builds that layer's behaviour: a menu anchor, or a plain click that opens a sheet.
 */
@Composable
internal fun ZanaPickerField(
    spec: FieldSpec,
    display: PickerDisplay,
    modifier: Modifier,
    trigger: @Composable (MutableInteractionSource) -> Modifier,
) {
    ZanaFieldFrame(spec = spec, modifier = modifier) { fieldModifier, isError, interactionSource ->
        val spoken = display.valueText.ifEmpty { display.placeholder.orEmpty() }
        Box(
            fieldModifier.semantics(mergeDescendants = true) {
                role = Role.DropdownList
                if (!display.enabled) disabled()
                if (spoken.isNotEmpty()) stateDescription = spoken
            },
        ) {
            ZanaFieldInput(
                value = display.valueText,
                onValueChange = {},
                decoration =
                    FieldDecoration(
                        placeholder = display.placeholder,
                        trailingIcon = { Icon(display.icon, contentDescription = null) },
                    ),
                mode =
                    FieldMode(
                        singleLine = true,
                        minLines = 1,
                        maxLines = 1,
                        enabled = display.enabled,
                        readOnly = true,
                    ),
                isError = isError,
                keyboardOptions = KeyboardOptions.Default,
                keyboardActions = KeyboardActions.Default,
                visualTransformation = VisualTransformation.None,
                textStyle = ZanaTheme.type.input,
                interactionSource = interactionSource,
                modifier = Modifier.fillMaxWidth().heightIn(min = ZanaSize.touch).clearAndSetSemantics {},
            )
            if (display.enabled) Box(Modifier.matchParentSize().then(trigger(interactionSource)))
        }
    }
}

/** What sits left of a [ZanaPickerRow]'s text. */
internal typealias RowSlot = @Composable () -> Unit

/**
 * One row of a picker list, 48 dp at least: the label (and an optional hint line), a [leading] slot, and a
 * [trailing] slot. The picked row has the sel fill and a heavier label. It is a radio-button node, so
 * TalkBack says "selected" and "not selected" and reads the list as a group.
 */
@Composable
internal fun ZanaPickerRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
    leading: RowSlot? = null,
    trailing: RowSlot? = null,
) {
    val colors = ZanaTheme.colors
    val shape = RoundedCornerShape(ZanaRadius.md)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = ZanaSize.touch)
                .clip(shape)
                .then(if (selected) Modifier.background(colors.sel) else Modifier)
                .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
                .padding(horizontal = ZanaSpace.m, vertical = ZanaSpace.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        leading?.invoke()
        Box(Modifier.weight(1f)) {
            Column {
                Text(
                    text = label,
                    style = if (selected) ZanaTheme.type.bodyStrong else ZanaTheme.type.body,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hint != null) Text(hint, style = ZanaTheme.type.small, color = colors.ink3)
            }
        }
        trailing?.invoke()
    }
}

/** The check that marks the picked row of a select list. */
@Composable
internal fun PickedCheck() {
    Icon(Icons.Filled.Check, contentDescription = null, tint = ZanaTheme.colors.ink)
}

/** The sel fill of the picked row. */
@Composable
internal fun Modifier.selectedFill(): Modifier = background(ZanaTheme.colors.sel)

/**
 * The tap layer of a picker that opens a sheet. It adds no TalkBack node of its own: its click action and focus
 * merge into the field's node, so the field stays one "dropdown list" with its label and value.
 */
internal fun Modifier.opensSheet(
    source: MutableInteractionSource,
    onOpen: () -> Unit,
): Modifier =
    this
        .focusable(interactionSource = source)
        .pointerInput(onOpen) { detectTapGestures { onOpen() } }
        .semantics {
            onClick {
                onOpen()
                true
            }
        }
