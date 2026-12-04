package com.kora.mobile.feature.records.detail

import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.records.RecordTypeDecoder
import com.kora.mobile.domain.records.Shown
import com.kora.mobile.feature.records.FakeRecordRepository
import com.kora.mobile.feature.records.Shape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class RecordViewModelTest {
    private val scope = Scope("instance", "https://example.test", "shop", "alice")
    private val repository = FakeRecordRepository()

    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    private fun open(
        shape: Shape,
        record: JSONObject = shape.record(),
    ): RecordViewModel {
        repository.records[shape.type to record.getString("name")] = record
        repository.records["currency" to LINKED] = JSONObject().put("name", LINKED).put("code", LABEL)
        return RecordViewModel(scope, shape.type, record.getString("name"), repository, locale = Locale.US)
    }

    private fun RecordUiState.items() = sections.flatMap { it.items }

    private fun RecordUiState.facts() = items().filterIsInstance<RecordItem.Fact>().map { it.fact }

    private fun RecordUiState.texts(): List<String> =
        facts()
            .map { it.shown }
            .filterIsInstance<Shown.Text>()
            .map { it.text }

    private fun RecordUiState.tables() = items().filterIsInstance<RecordItem.Rows>()

    @Test fun bothTypesShowTheirTitleAndTheirNonEmptyVisibleFields() {
        for (shape in Shape.entries) {
            val type = RecordTypeDecoder.decode(shape.schema())
            val record = shape.record()
            val state = open(shape).state.value
            assertEquals(RecordBody.Loaded, state.body)
            assertEquals(type.label, state.typeLabel)
            assertEquals(record.getString(type.titleField), state.heading)
            val labels = state.facts().map { it.label }
            assertTrue(labels.isNotEmpty())
            assertEquals(labels.distinct(), labels)
            assertTrue(state.facts().none { it.shown == Shown.Empty })
        }
    }

    @Test fun aLinkReadsAsItsLabelAndIsLookedUpOncePerDistinctValue() {
        val record = Shape.WithTable.record()
        val rows = JSONArray()
        repeat(2) { rows.put(JSONObject(record.getJSONArray("prices").getJSONObject(0).toString())) }
        val type = RecordTypeDecoder.decode(Shape.WithTable.schema())
        val table = type.fields.first { it.fieldtype == "Table" }
        record.put(table.fieldname, rows)
        val state = open(Shape.WithTable, record).state.value
        val shown = state.tables().single().rows
        assertEquals(2, shown.size)
        assertTrue(shown.all { it.title == LABEL })
        assertEquals(1, repository.getCalls.count { it == "currency" to LINKED })
    }

    @Test fun aLinkOnTheRecordItselfReadsAsItsLabel() {
        val state = open(Shape.Flat).state.value
        val texts = state.texts()
        assertTrue(LABEL in texts)
        assertFalse(LINKED in texts)
    }

    @Test fun aLinkWithNoLabelFallsBackToItsStoredName() {
        repository.records.remove("currency" to LINKED)
        val model = RecordViewModel(scope, Shape.Flat.type, "x", repository, locale = Locale.US)
        repository.records[Shape.Flat.type to "x"] = Shape.Flat.record().put("name", "x")
        model.retry()
        val texts = model.state.value.texts()
        assertTrue(LINKED in texts)
    }

    private fun RecordUiState.linkOf(label: String): RecordLink? =
        items().filterIsInstance<RecordItem.Fact>().single { it.fact.label == label }.link

    private fun RecordUiState.rowTitleLink(): RecordLink? {
        val table = tables().single()
        return table.links.single().title
    }

    private fun RecordUiState.linkCount(): Int = items().filterIsInstance<RecordItem.Fact>().count { it.link != null }

    @Test fun aLinkedValueOpensTheRecordItNamesFromTheFieldsOptions() {
        val state = open(Shape.Flat).state.value
        assertEquals(RecordLink("Currency", LINKED), state.linkOf("Currency"))
        assertEquals(1, state.linkCount())
    }

    @Test fun aLinkedValueInAChildRowOpensTheRecordItNames() {
        val state = open(Shape.WithTable).state.value
        assertEquals(RecordLink("Currency", LINKED), state.rowTitleLink())
    }

    @Test fun aLinkIsNotTappableWhenTheTypeOrTheRecordIsRefused() {
        repository.refusedSchemas += "Currency"
        val noType = open(Shape.Flat).state.value
        assertEquals(null, noType.linkOf("Currency"))
        assertEquals(null, open(Shape.WithTable).state.value.rowTitleLink())
        assertTrue(LABEL !in noType.texts())
        repository.refusedSchemas.clear()
        repository.refusedRecords += "currency" to LINKED
        assertEquals(null, open(Shape.Flat).state.value.linkOf("Currency"))
    }

    @Test fun aLinkStaysTappableWhenItsTargetCannotBeReadOffline() {
        repository.schemas.remove("Currency")
        assertEquals(RecordLink("Currency", LINKED), open(Shape.Flat).state.value.linkOf("Currency"))
    }

    @Test fun aUserFieldAndAnEmptyLinkAreNotLinks() {
        val withUser = Shape.Flat.record()
        withUser.put("recorded_by", "alice")
        withUser.put("currency", "")
        val state = open(Shape.Flat, withUser).state.value
        assertTrue(state.facts().any { it.shown == Shown.Text("alice") })
        assertEquals(0, state.linkCount())
    }

    @Test fun aTableShowsItsRowsAsTitleAndFacts() {
        val state = open(Shape.WithTable).state.value
        val table = state.tables().single()
        assertEquals(1, table.rows.size)
        val row = table.rows.single()
        assertTrue(row.facts.isNotEmpty())
    }

    @Test fun anImageIsShownAsAnImageValue() {
        val state = open(Shape.WithTable).state.value
        assertTrue(state.facts().any { it.shown is Shown.Image })
    }

    @Test fun editShowsOnlyWhenAllowedGenericAndADraft() {
        fun editable(
            write: Boolean = true,
            status: Int = 0,
            owned: Boolean = false,
        ): Boolean {
            val schema = Shape.Flat.schema()
            schema.getJSONObject("permissions").put("write", write)
            if (owned) schema.getJSONObject("doctype").put("module_owner_id", "mod_1")
            repository.schemas[Shape.Flat.type] = schema
            return open(Shape.Flat, Shape.Flat.record().put("doc_status", status)).state.value.canEdit
        }
        assertTrue(editable())
        assertFalse(editable(write = false))
        assertFalse(editable(status = 1))
        assertFalse(editable(owned = true))
    }

    @Test fun eachFailureHasItsOwnBody() {
        val cases =
            listOf(
                RecordResult.Offline to RecordBody.Offline,
                RecordResult.Refused(403) to RecordBody.Refused,
                RecordResult.NotFound to RecordBody.NotFound,
                RecordResult.Failed(KoraError("boom", "boom", 500)) to RecordBody.Failed,
            )
        for ((result, body) in cases) {
            repository.getFailure = result
            assertEquals(body, open(Shape.Flat).state.value.body)
        }
        repository.getFailure = null
        repository.schemaFailure = RecordResult.Refused(403)
        assertEquals(RecordBody.Refused, open(Shape.Flat).state.value.body)
    }

    @Test fun retryReadsAgainAfterAnOfflineStart() {
        repository.getFailure = RecordResult.Offline
        val model = open(Shape.Flat)
        assertEquals(RecordBody.Offline, model.state.value.body)
        repository.getFailure = null
        model.retry()
        assertEquals(RecordBody.Loaded, model.state.value.body)
    }

    private companion object {
        const val LINKED = "CURR-0001"
        const val LABEL = "KES"
    }
}
