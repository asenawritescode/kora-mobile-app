package com.kora.mobile.feature.records.list

import com.kora.mobile.data.records.RecordPage
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.feature.records.FakeRecordRepository
import com.kora.mobile.feature.records.Shape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class RecordListScreenshotTest {
    private val scope = Scope("instance", "https://example.test", "shop", "alice")
    private val repository = FakeRecordRepository()

    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    /** The state the view model reaches for a fixture type, so the picture shows real Engine shapes. */
    private fun loaded(shape: Shape): RecordListUiState {
        val body = shape.list()
        val rows = body.getJSONArray("data")
        repository.listAnswer = { _, _ ->
            RecordResult.Ok(RecordPage((0 until rows.length()).map(rows::getJSONObject), rows.length(), false))
        }
        return RecordListViewModel(scope, shape.type, repository, locale = Locale.US).state.value
    }

    private fun capture(
        name: String,
        state: RecordListUiState,
    ) = captureLightAndDark("record-list__$name") {
        RecordListScreen(
            state = state,
            title = state.label,
            signedInAs = "alice",
            actions = RecordListActions(),
            animated = false,
        )
    }

    @Test fun rowsOfTheFlatType() = capture("rows-flat", loaded(Shape.Flat))

    @Test fun rowsOfTheTypeWithATable() = capture("rows-table", loaded(Shape.WithTable))

    @Test fun loading() = capture("loading", RecordListUiState(label = "Expense"))

    @Test fun empty() = capture("empty", RecordListUiState("Expense", ListBody.Empty, canCreate = true))

    @Test fun emptyWithoutCreate() = capture("empty-no-create", RecordListUiState("Expense", ListBody.Empty))

    @Test fun noResults() = capture("no-results", RecordListUiState("Expense", ListBody.NoResults, search = "rentt"))

    @Test fun offline() = capture("offline", RecordListUiState("Expense", ListBody.Offline))

    @Test fun refused() = capture("refused", RecordListUiState("Expense", ListBody.Refused))

    @Test fun failed() = capture("failed", RecordListUiState("Expense", ListBody.Failed))

    @Test fun refreshFailed() = capture("refresh-failed", loaded(Shape.Flat).copy(refreshFailed = true))

    @Test fun loadingMore() = capture("loading-more", loaded(Shape.Flat).copy(hasMore = true, loadingMore = true))
}
