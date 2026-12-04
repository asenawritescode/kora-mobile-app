package com.kora.mobile.feature.records.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.components.ZanaFieldMarker
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.model.FieldSchema
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** One screenshot per field type: the field as it starts, then the same field with a sentence under it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class FieldEditorScreenshotTest {
    private val flat = FormFixtures.flat.fields.associateBy { it.fieldname }
    private val rows = FormFixtures.withRows.fields.associateBy { it.fieldname }
    private val kes = Currency("KES", 2)

    /** A link slot that draws the closed field, so no view model is needed. */
    private val linkField: FieldSlot = { args ->
        val look = LinkPickerLook(args.extras.linkLabel, args.marker, args.hint, args.error, args.enabled)
        LinkPickerField(args.field, look, LinkPickerState(), {}, false, {}, {})
    }
    private val slots = FieldSlots(link = linkField)

    @Composable
    private fun Editor(
        field: FieldSchema,
        value: Any?,
        problem: String? = null,
        extras: SlotExtras = SlotExtras(),
        readOnly: Boolean = false,
    ) {
        FieldEditor(
            field = field,
            value = value,
            onChange = {},
            problem = problem,
            enabled = true,
            slots = slots,
            required = field.reqd,
            readOnly = readOnly,
            currency = kes,
            extras = extras,
        )
    }

    private fun shot(
        name: String,
        field: FieldSchema,
        value: Any?,
        errorValue: Any? = null,
        problem: String = "Fill this in.",
        extras: SlotExtras = SlotExtras(),
    ) {
        captureLightAndDark("record-field__$name") {
            Column(Modifier.padding(ZanaSpace.l), verticalArrangement = Arrangement.spacedBy(ZanaSpace.l)) {
                Editor(field, value, extras = extras)
                Editor(field, errorValue, problem, extras)
            }
        }
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/record-field__${name}__${theme}__phone.png").exists())
        }
    }

    private fun field(
        name: String,
        from: Map<String, FieldSchema> = flat,
    ): FieldSchema = checkNotNull(from[name]) { "the fixture has no $name" }

    private fun synthetic(
        type: String,
        label: String,
        options: String? = null,
    ) = FieldSchema(fieldname = type.lowercase(), label = label, fieldtype = type, options = options)

    @Test fun data() = shot("data", field("payee"), "Fixture Supplier")

    @Test fun text() = shot("text", field("reason"), "Electricity token", problem = "Say what it was for.")

    @Test fun int() = shot("int", field("favourite_position", rows), "3", problem = "Use a whole number.")

    @Test fun float() = shot("float", field("exchange_rate"), 129.5, "0", "The rate must be more than zero.")

    @Test fun percent() = shot("percent", synthetic("Percent", "Discount"), "12.5", problem = "That is too large.")

    @Test fun currency() = shot("currency", field("amount"), 1300.0, "-5", "The amount must be more than zero.")

    @Test fun select() = shot("select", field("category"), "Utilities", problem = "Choose one.")

    @Test fun check() = shot("check", synthetic("Check", "Paid in full"), true)

    @Test fun date() = shot("date", field("expense_date"), "2026-12-04", problem = "Pick a date.")

    @Test fun datetime() =
        shot("datetime", synthetic("Datetime", "Due at"), "2026-12-04T10:00:00Z", problem = "Pick a time.")

    @Test fun link() = shot("link", field("currency"), "CURR-0001", extras = SlotExtras("KES"))

    @Test fun user() = shot("user", synthetic("User", "Approved by"), "usr_1", extras = SlotExtras("Grace Wanjiku"))

    @Test fun readOnly() {
        captureLightAndDark("record-field__read-only") {
            Column(Modifier.padding(ZanaSpace.l), verticalArrangement = Arrangement.spacedBy(ZanaSpace.l)) {
                Editor(field("base_amount"), 1300.0, readOnly = true)
                Editor(field("recorded_by"), "usr_1", extras = SlotExtras("Grace Wanjiku"), readOnly = true)
                Editor(synthetic("Section Break", "Payment"), null)
                Editor(synthetic("Signature", "Signed"), "On file")
                Editor(
                    FieldSchema("signature", "Signature", "Signature", reqd = true),
                    null,
                )
            }
        }
    }

    @Test fun slotsNobodyHasFilledYetShowTheFinishRow() {
        captureLightAndDark("record-field__slot-defaults") {
            Column(Modifier.padding(ZanaSpace.l), verticalArrangement = Arrangement.spacedBy(ZanaSpace.l)) {
                FieldEditor(field("prices", rows), emptyList<Any>(), {}, null, true, FieldSlots())
                FieldEditor(field("image", rows), null, {}, null, true, FieldSlots())
            }
        }
    }

    @Test fun markersSayRequiredOrOptional() {
        assertTrue(markerFor(true) == ZanaFieldMarker.Required && markerFor(false) == ZanaFieldMarker.Optional)
    }
}
