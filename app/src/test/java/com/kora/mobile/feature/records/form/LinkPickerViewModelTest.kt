package com.kora.mobile.feature.records.form

import com.kora.mobile.data.records.LinkOption
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.domain.model.FieldSchema
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class LinkPickerViewModelTest {
    private val field = FieldSchema("currency", "Currency", "Link", options = "Currency")
    private val kes = LinkOption("CURR-0001", "KES")
    private val usd = LinkOption("CURR-0002", "USD")

    @After fun resetMain() = Dispatchers.resetMain()

    private fun TestScope.picker(source: LinkSource): LinkPickerViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        return LinkPickerViewModel(field, source)
    }

    @Test fun nothingIsAskedUntilThePickerOpens() =
        runTest {
            val source = FakeLinkSource()
            val vm = picker(source)
            runCurrent()
            assertEquals(LinkStatus.Idle, vm.state.value.status)
            assertTrue(source.searches.isEmpty())
        }

    @Test fun openingShowsTheFirstPage() =
        runTest {
            val source = FakeLinkSource(RecordResult.Ok(listOf(kes, usd)))
            val vm = picker(source)
            vm.onOpen()
            runCurrent()
            assertEquals(listOf(""), source.searches)
            assertEquals(listOf(kes, usd), vm.state.value.options)
            assertEquals(LinkStatus.Ready, vm.state.value.status)
        }

    @Test fun searchStartsAtTwoLettersAfterAShortPause() =
        runTest {
            val source = FakeLinkSource(RecordResult.Ok(listOf(kes)))
            val vm = picker(source)
            vm.onOpen()
            runCurrent()
            vm.onQuery("K")
            runCurrent()
            assertEquals("one letter shows the first page again", listOf("", ""), source.searches)
            vm.onQuery("KE")
            advanceTimeBy(LinkPickerViewModel.DEBOUNCE_MILLIS - 1)
            runCurrent()
            assertEquals(listOf("", ""), source.searches)
            advanceTimeBy(2)
            runCurrent()
            assertEquals(listOf("", "", "KE"), source.searches)
            assertEquals("KE", vm.state.value.query)
        }

    @Test fun typingFastSearchesOnlyTheLastText() =
        runTest {
            val source = FakeLinkSource(RecordResult.Ok(listOf(kes)))
            val vm = picker(source)
            vm.onQuery("KE")
            advanceTimeBy(50)
            vm.onQuery("KES")
            advanceTimeBy(LinkPickerViewModel.DEBOUNCE_MILLIS + 1)
            runCurrent()
            assertEquals(listOf("KES"), source.searches)
        }

    @Test fun noMatchIsAReadyListWithNothingInIt() =
        runTest {
            val source = FakeLinkSource(RecordResult.Ok(emptyList()))
            val vm = picker(source)
            vm.onQuery("zzz")
            advanceTimeBy(LinkPickerViewModel.DEBOUNCE_MILLIS + 1)
            runCurrent()
            val ui = vm.state.value
            assertEquals(LinkStatus.Ready, ui.status)
            assertTrue(ui.options.isEmpty())
        }

    @Test fun offlineAndFailureAreTheirOwnStates() =
        runTest {
            val source = FakeLinkSource(RecordResult.Offline)
            val vm = picker(source)
            vm.onOpen()
            runCurrent()
            assertEquals(LinkStatus.Offline, vm.state.value.status)
            source.options = RecordResult.Refused(403)
            vm.onOpen()
            runCurrent()
            assertEquals(LinkStatus.Failed, vm.state.value.status)
            source.options = RecordResult.Ok(listOf(usd))
            vm.onOpen()
            runCurrent()
            assertEquals(LinkStatus.Ready, vm.state.value.status)
        }

    @Test fun anAnswerThatArrivesAfterANewerSearchIsDropped() =
        runTest {
            val gates = mutableListOf<CompletableDeferred<List<LinkOption>>>()
            val source =
                object : LinkSource {
                    override suspend fun search(
                        field: FieldSchema,
                        term: String,
                    ): RecordResult<List<LinkOption>> {
                        val gate = CompletableDeferred<List<LinkOption>>()
                        gates += gate
                        return RecordResult.Ok(withContext(NonCancellable) { gate.await() })
                    }

                    override suspend fun fetch(
                        field: FieldSchema,
                        name: String,
                    ): LinkedRecord? = null
                }
            val vm = picker(source)
            vm.onOpen()
            runCurrent()
            val first = gates.single()
            vm.onQuery("US")
            advanceTimeBy(LinkPickerViewModel.DEBOUNCE_MILLIS + 1)
            runCurrent()
            gates[1].complete(listOf(usd))
            runCurrent()
            first.complete(listOf(kes))
            runCurrent()
            assertEquals(listOf(usd), vm.state.value.options)
        }
}
