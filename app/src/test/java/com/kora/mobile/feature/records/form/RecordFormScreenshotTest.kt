package com.kora.mobile.feature.records.form

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.components.LocalStaticSpinner
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.model.FieldSchema
import com.kora.mobile.domain.records.FieldProblem
import com.kora.mobile.domain.records.FieldProblemKind
import com.kora.mobile.domain.records.FormRules
import com.kora.mobile.domain.records.RecordType
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneOffset
import java.time.ZonedDateTime

/** The form page in its states, for a flat record type and for one with a child table and a photo. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class RecordFormScreenshotTest {
    private val now = ZonedDateTime.of(2026, 12, 4, 10, 0, 0, 0, ZoneOffset.UTC)
    private val none = RecordFormActions({ _, _ -> }, {}, {}, {}, {})
    private val linkField: FieldSlot = { args ->
        val look = LinkPickerLook(args.extras.linkLabel, args.marker, args.hint, args.error, args.enabled)
        LinkPickerField(args.field, look, LinkPickerState(), {}, false, {}, {})
    }
    private val slots = FieldSlots(link = linkField)

    private fun fresh(type: RecordType = FormFixtures.flat) =
        RecordFormUiState(
            load = FormLoad.Ready,
            type = type,
            childTypes = mapOf("Product Price" to FormFixtures.rowType),
            values = FormRules.initialValues(type.fields, now),
        )

    private fun typed(state: RecordFormUiState) =
        state.copy(
            values =
                state.values +
                    mapOf(
                        "payee" to "Fixture Supplier",
                        "amount" to "1300",
                        "reason" to "Electricity token",
                        "currency" to "CURR-0001",
                    ),
            linkLabels = mapOf("currency" to "KES"),
            dirty = true,
        )

    private fun edited(): RecordFormUiState {
        val row = FormFixtures.record("a/record.json")
        return typed(fresh()).copy(
            recordName = row.getString("name"),
            values = FieldValues.fromJson(row),
            dirty = false,
        )
    }

    private fun shot(
        name: String,
        state: RecordFormUiState,
    ) {
        captureLightAndDark("record-form__$name") {
            CompositionLocalProvider(LocalStaticSpinner provides true) {
                Screen(state)
            }
        }
    }

    @Composable
    private fun Screen(state: RecordFormUiState) {
        RecordFormScreen(state, none, slots, currency = Currency("KES", 2), animated = false)
    }

    private val problems =
        mapOf(
            "payee" to FieldIssue.Checked(FieldProblem(FieldProblemKind.Required)),
            "amount" to FieldIssue.Said("The amount must be more than zero."),
        )

    @Test fun newExpense() = shot("new", fresh())

    @Test fun errors() = shot("errors", typed(fresh()).copy(values = fresh().values, issues = problems))

    @Test fun saving() = shot("saving", typed(fresh()).copy(saving = true))

    @Test fun offline() = shot("offline", typed(fresh()).copy(offline = true))

    @Test fun edit() = shot("edit", edited())

    @Test fun unsupported() {
        val odd = FieldSchema("signature", "Signature", "Signature", reqd = true)
        val type = FormFixtures.flat.let { it.copy(fields = it.fields + odd) }
        shot("unsupported", fresh(type))
    }

    @Test fun conflictAndFailure() {
        shot("conflict", typed(fresh()).copy(notice = FormNotice.Conflict))
        shot("failed", typed(fresh()).copy(notice = FormNotice.Failed))
    }

    @Test fun newWithRows() = shot("new-rows", fresh(FormFixtures.withRows))

    @Test fun errorsWithRows() {
        val state =
            fresh(FormFixtures.withRows).copy(
                issues = mapOf("selling_price" to FieldIssue.Checked(FieldProblem(FieldProblemKind.Required))),
                tableIssues = mapOf("prices" to "Price is required."),
            )
        shot("errors-rows", state)
    }

    @Test fun loadingAndGone() {
        shot("loading", RecordFormUiState(load = FormLoad.Loading))
        shot("gone", RecordFormUiState(load = FormLoad.NotFound))
    }
}
