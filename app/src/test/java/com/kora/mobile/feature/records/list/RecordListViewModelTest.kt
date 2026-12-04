package com.kora.mobile.feature.records.list

import com.kora.mobile.data.records.RecordPage
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.records.ListColumns
import com.kora.mobile.domain.records.RecordTypeDecoder
import com.kora.mobile.domain.records.Shown
import com.kora.mobile.feature.records.FakeRecordRepository
import com.kora.mobile.feature.records.Shape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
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
class RecordListViewModelTest {
    private val scope = Scope("instance", "https://example.test", "shop", "alice")
    private val scheduler = TestCoroutineScheduler()
    private val repository = FakeRecordRepository()

    @Before fun setMain() = Dispatchers.setMain(StandardTestDispatcher(scheduler))

    @After fun resetMain() = Dispatchers.resetMain()

    private fun model(type: String) =
        RecordListViewModel(scope, type, repository, locale = Locale.US).also { scheduler.runCurrent() }

    private fun RecordListUiState.firstRow() = rows.first()

    private fun RecordRow.labels() = facts.map { it.label }

    private fun answer(shape: Shape) {
        val body = shape.list()
        repository.listAnswer = { _, _ -> RecordResult.Ok(page(body.getJSONArray("data"), body.optJSONObject("meta"))) }
    }

    private fun page(
        rows: JSONArray,
        meta: JSONObject?,
        hasMore: Boolean = false,
    ) = RecordPage(
        rows = (0 until rows.length()).map { rows.getJSONObject(it) },
        total = meta?.optInt("total"),
        hasMore = hasMore,
    )

    /** Makes the Link field the only list column of the fixture type and gives the rows [values] for it. */
    private fun withLinkColumn(vararg values: String?) {
        val doctype = repository.schemas.getValue("expense").getJSONObject("doctype")
        val fields = doctype.getJSONArray("fields")
        for (i in 0 until fields.length()) {
            val field = fields.getJSONObject(i)
            field.put("in_list_view", field.getString("fieldtype") == "Link")
        }
        val rows = JSONArray()
        values.forEachIndexed { i, value ->
            val row = JSONObject()
            row.put("name", "EXPE-000$i")
            row.put("payee", "Payee $i")
            row.put("currency", value ?: JSONObject.NULL)
            rows.put(row)
        }
        val objects = (0 until rows.length()).map { rows.getJSONObject(it) }
        repository.listAnswer = { _, _ -> RecordResult.Ok(RecordPage(objects, objects.size, false)) }
    }

    private fun RecordRow.linkText() = (facts.single { it.label == "Currency" }.shown as Shown.Text).text

    @Test fun aLinkCellShowsTheLinkedRecordsTitleNotItsId() {
        withLinkColumn("CURR-0001", "CURR-0001")
        repository.records["currency" to "CURR-0001"] = JSONObject().put("name", "CURR-0001").put("code", "KES")
        val state = model("expense").state.value
        assertEquals(listOf("KES", "KES"), state.rows.map { it.linkText() })
        assertEquals("the same link is read once", 1, repository.getCalls.count { it == "currency" to "CURR-0001" })
    }

    @Test fun aLinkCellFallsBackToItsIdWhenThereIsNoTitle() {
        withLinkColumn("CURR-0001", "CURR-0002")
        repository.records["currency" to "CURR-0001"] = JSONObject().put("name", "CURR-0001").put("code", "")
        val state = model("expense").state.value
        assertEquals(listOf("CURR-0001", "CURR-0002"), state.rows.map { it.linkText() })
    }

    @Test fun bothTypesLoadTheirFirstPageInTheTypesOwnOrder() {
        for (shape in Shape.entries) {
            repository.listCalls.clear()
            answer(shape)
            val state = model(shape.type).state.value
            val type = RecordTypeDecoder.decode(shape.schema())
            val raw = shape.list().getJSONArray("data")
            assertEquals(ListBody.Rows, state.body)
            assertEquals(type.label, state.label)
            assertEquals(raw.length(), state.rows.size)
            assertEquals("${type.sortField} ${type.sortOrder.lowercase()}", repository.listCalls.single().orderBy)
            val columns = ListColumns.pick(type.titleField, type.fields)
            assertEquals(columns.columns.map { it.label }, state.firstRow().labels())
            assertEquals(raw.getJSONObject(0).getString(columns.title), state.firstRow().title)
            assertEquals(raw.getJSONObject(0).getString("name"), state.firstRow().name)
        }
    }

    @Test fun theTypesShapesGiveDifferentFacts() {
        val facts =
            Shape.entries.map { shape ->
                answer(shape)
                val state = model(shape.type).state.value
                state.firstRow().labels()
            }
        assertTrue(facts[0] != facts[1])
    }

    @Test fun anAmountReadsInTheWorkspaceCurrency() {
        answer(Shape.WithTable)
        val state = model(Shape.WithTable.type).state.value
        val amounts =
            RecordTypeDecoder
                .decode(Shape.WithTable.schema())
                .fields
                .filter { it.fieldtype == "Currency" && it.inListView }
                .map { it.label }
        val facts = state.firstRow().facts.filter { it.label in amounts }
        val shown = facts.map { it.shown }
        assertTrue(shown.isNotEmpty() && shown.all { it is Shown.Text })
    }

    @Test fun anEmptyListWithNoSearchIsEmptyAndWithASearchHasNoResults() {
        val state = model(Shape.Flat.type)
        assertEquals(ListBody.Empty, state.state.value.body)
        state.onSearch("zzz")
        scheduler.advanceTimeBy(SEARCH_MS)
        scheduler.runCurrent()
        assertEquals(ListBody.NoResults, state.state.value.body)
        state.clearSearch()
        scheduler.runCurrent()
        assertEquals(ListBody.Empty, state.state.value.body)
        assertEquals("", state.state.value.search)
    }

    @Test fun searchWaitsForThePauseAndSendsOnlyTheLastText() {
        answer(Shape.Flat)
        val model = model(Shape.Flat.type)
        repository.listCalls.clear()
        model.onSearch("g")
        scheduler.advanceTimeBy(SEARCH_MS - 1)
        model.onSearch("gr")
        scheduler.advanceTimeBy(SEARCH_MS - 1)
        scheduler.runCurrent()
        assertTrue(repository.listCalls.isEmpty())
        scheduler.advanceTimeBy(1)
        scheduler.runCurrent()
        assertEquals(listOf("gr"), repository.listCalls.map { it.search })
        assertEquals(0, repository.listCalls.single().offset)
    }

    @Test fun theNextPageAsksFromTheRowsAlreadyShownAndAppendsWithoutRepeats() {
        val rows = Shape.Flat.list().getJSONArray("data")
        repository.listAnswer = { _, query ->
            val from = query.offset
            val slice = JSONArray().also { if (from < rows.length()) it.put(rows.getJSONObject(from)) }
            RecordResult.Ok(page(slice, null, hasMore = from + 1 < rows.length()))
        }
        val model = model(Shape.Flat.type)
        assertEquals(1, model.state.value.rows.size)
        assertTrue(model.state.value.hasMore)
        model.loadMore()
        model.loadMore()
        scheduler.runCurrent()
        assertEquals(listOf(0, 1), repository.listCalls.map { it.offset })
        assertEquals(rows.length(), model.state.value.rows.size)
        assertFalse(model.state.value.hasMore)
        model.loadMore()
        scheduler.runCurrent()
        assertEquals(2, repository.listCalls.size)
    }

    @Test fun aFailedNextPageKeepsTheRowsAndSaysSo() {
        val rows = Shape.Flat.list().getJSONArray("data")
        repository.listAnswer = { _, query ->
            if (query.offset == 0) {
                RecordResult.Ok(page(JSONArray().put(rows.getJSONObject(0)), null, hasMore = true))
            } else {
                RecordResult.Offline
            }
        }
        val model = model(Shape.Flat.type)
        model.loadMore()
        scheduler.runCurrent()
        assertEquals(1, model.state.value.rows.size)
        assertTrue(model.state.value.loadMoreFailed)
        assertFalse(model.state.value.loadingMore)
    }

    @Test fun aSaveElsewhereReloadsTheListOnlyWhenTheCountChangesAfterTheFirstLook() {
        answer(Shape.Flat)
        val model = model("expense")
        val loaded = repository.listCalls.size
        model.onRecordsChanged(4)
        scheduler.runCurrent()
        model.onRecordsChanged(4)
        scheduler.runCurrent()
        assertEquals(loaded, repository.listCalls.size)
        model.onRecordsChanged(5)
        scheduler.runCurrent()
        assertEquals(loaded + 1, repository.listCalls.size)
    }

    @Test fun refreshKeepsRowsAndAFailedRefreshOnlyFlagsIt() {
        answer(Shape.Flat)
        val model = model(Shape.Flat.type)
        val before = model.state.value.rows
        repository.listAnswer = { _, _ -> RecordResult.Offline }
        model.refresh()
        assertTrue(model.state.value.refreshing)
        scheduler.runCurrent()
        val after = model.state.value
        assertEquals(ListBody.Rows, after.body)
        assertEquals(before, after.rows)
        assertTrue(after.refreshFailed)
        assertFalse(after.refreshing)
    }

    @Test fun eachFailureHasItsOwnState() {
        val cases =
            listOf(
                RecordResult.Offline to ListBody.Offline,
                RecordResult.Refused(403) to ListBody.Refused,
                RecordResult.Failed(KoraError("boom", "boom", 500)) to ListBody.Failed,
            )
        for ((result, body) in cases) {
            repository.listAnswer = { _, _ -> result }
            assertEquals(body, model(Shape.Flat.type).state.value.body)
        }
        repository.schemaFailure = RecordResult.Refused(403)
        assertEquals(ListBody.Refused, model(Shape.Flat.type).state.value.body)
        repository.schemaFailure = RecordResult.Offline
        assertEquals(ListBody.Offline, model(Shape.Flat.type).state.value.body)
    }

    @Test fun retryLoadsAgainFromOffline() {
        repository.listAnswer = { _, _ -> RecordResult.Offline }
        val model = model(Shape.Flat.type)
        assertEquals(ListBody.Offline, model.state.value.body)
        answer(Shape.Flat)
        model.retry()
        scheduler.runCurrent()
        assertEquals(ListBody.Rows, model.state.value.body)
    }

    @Test fun newIsOfferedOnlyWhenTheTypeIsGenericAndTheSchemaAllowsCreate() {
        val none = Shape.Flat.schema().also { it.getJSONObject("permissions").put("create", false) }
        val owned = Shape.Flat.schema().also { it.getJSONObject("doctype").put("module_owner_id", "mod_1") }
        val cases = listOf(Shape.Flat.schema() to true, none to false, owned to false)
        for ((schema, offered) in cases) {
            repository.schemas["expense"] = schema
            assertEquals(offered, model("expense").state.value.canCreate)
        }
    }

    @Test fun theCountIsTheTotalOrTheRowsOnceEverythingIsLoaded() {
        assertEquals(3, RecordListUiState(total = 3).count)
        val rows = listOf(RecordRow("a", "A", emptyList()))
        assertEquals(1, RecordListUiState(body = ListBody.Rows, rows = rows).count)
        assertEquals(null, RecordListUiState(body = ListBody.Rows, rows = rows, hasMore = true).count)
    }

    private companion object {
        const val SEARCH_MS = 300L
    }
}
