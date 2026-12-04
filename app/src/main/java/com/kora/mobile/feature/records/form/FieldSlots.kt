package com.kora.mobile.feature.records.form

import androidx.compose.runtime.Composable
import com.kora.mobile.design.components.ZanaFieldMarker
import com.kora.mobile.domain.model.FieldSchema
import com.kora.mobile.domain.records.RecordType

/** Draws one field of a child row: the field, its value, the change callback and the problem text, if any. */
typealias RowEditor = @Composable (FieldSchema, Any?, (Any?) -> Unit, String?) -> Unit

/**
 * Everything a slot needs to draw and change one field.
 *
 * [value] is what the form holds: for a Table field a `List<Map<String, Any?>>` of rows (a new row's `name` starts
 * with `local:`, what `FormPayloadSerializer` expects); for an Attach Image field the stored path as a `String?`;
 * for a Link or User field the chosen record's name. Call [onChange] with the new value of the same shape.
 */
class FieldSlotArgs(
    val field: FieldSchema,
    val value: Any?,
    val onChange: (Any?) -> Unit,
    val look: FieldLook,
    val extras: SlotExtras = SlotExtras(),
)

/** How a field is drawn: its problem sentence, whether it can be used, its marker, help line and need. */
class FieldLook(
    val problem: String?,
    val enabled: Boolean,
    val marker: ZanaFieldMarker,
    val hint: String?,
    val required: Boolean,
)

/**
 * What only some slots need. [linkLabel] is the words for the chosen record of a Link or User field (its stored
 * value is the record's name). [childType] is a Table's child record type once loaded (null before, or when it
 * could not be read); [rowEditor] draws one field of a row with the same editors the form uses.
 */
class SlotExtras(
    val linkLabel: String? = null,
    val childType: RecordType? = null,
    val rowEditor: RowEditor? = null,
)

/** A control the form editor does not own: it is filled by another ticket's composable. */
typealias FieldSlot = @Composable (FieldSlotArgs) -> Unit

/**
 * The three controls that other tickets provide. Every default shows the "Finish this one on a computer" row, so a
 * form with no slot wired never crashes or hides the field. R15 replaces [table], R16 [image]; R11 provides [link].
 */
data class FieldSlots(
    val link: FieldSlot = FinishOnComputerSlot,
    val table: FieldSlot = FinishOnComputerSlot,
    val image: FieldSlot = FinishOnComputerSlot,
)

/** The default slot: tells the person to finish this field on a computer. */
val FinishOnComputerSlot: FieldSlot = { args -> FinishOnComputerRow(args.field.label) }
