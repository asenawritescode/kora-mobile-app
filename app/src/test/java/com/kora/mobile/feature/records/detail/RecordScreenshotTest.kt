package com.kora.mobile.feature.records.detail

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
import org.json.JSONObject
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
class RecordScreenshotTest {
    private val scope = Scope("instance", "https://example.test", "shop", "alice")
    private val repository = FakeRecordRepository()

    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    /** The state the view model reaches for a fixture record, so the picture shows real Engine shapes. */
    private fun loaded(
        shape: Shape,
        write: Boolean = true,
    ): RecordUiState {
        val schema = shape.schema().also { it.getJSONObject("permissions").put("write", write) }
        repository.schemas[shape.type] = schema
        val record = shape.record()
        repository.records[shape.type to record.getString("name")] = record
        repository.records["currency" to "CURR-0001"] = JSONObject().put("name", "CURR-0001").put("code", "KES")
        val model = RecordViewModel(scope, shape.type, record.getString("name"), repository, locale = Locale.US)
        return model.state.value
    }

    private fun capture(
        name: String,
        state: RecordUiState,
    ) = captureLightAndDark("record__$name") {
        RecordScreen(state = state, signedInAs = "alice", actions = RecordActions(), animated = false)
    }

    @Test fun read() = capture("read", loaded(Shape.Flat))

    @Test fun withRows() = capture("with-rows", loaded(Shape.WithTable))

    @Test fun noEdit() = capture("no-edit", loaded(Shape.Flat, write = false))

    @Test fun offline() = capture("offline", RecordUiState(RecordBody.Offline, typeLabel = "Expense"))

    @Test fun loading() = capture("loading", RecordUiState(typeLabel = "Expense"))

    @Test fun notFound() = capture("not-found", RecordUiState(RecordBody.NotFound, typeLabel = "Expense"))

    @Test fun refused() = capture("refused", RecordUiState(RecordBody.Refused, typeLabel = "Expense"))

    @Test fun failed() = capture("failed", RecordUiState(RecordBody.Failed, typeLabel = "Expense"))
}
