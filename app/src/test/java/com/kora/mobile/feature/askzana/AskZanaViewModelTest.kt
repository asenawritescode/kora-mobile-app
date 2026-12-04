package com.kora.mobile.feature.askzana

import com.kora.mobile.data.AskContext
import com.kora.mobile.data.AskProblemKind
import com.kora.mobile.data.EngineAskZanaSource
import com.kora.mobile.domain.model.KoraError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val CHAT = "/api/v1/ai/chat"
private const val APPROVALS = "/api/v1/ai/approvals"
private const val GRANT = "$APPROVALS/01KB6Z5S1A2B3C4D5E6F7G8H9J/grant"

/** Ask Zana over the Engine's real answers: the restored transcript, a turn, each failure, and the approvals. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AskZanaViewModelTest {
    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    private val fx = AskZanaFixtures

    private fun engine() =
        FakeEngine()
            .read(CHAT) { fx.data("chat_get_empty") }
            .read(APPROVALS) { fx.data("approvals_empty") }
            .write(CHAT) { fx.data("chat_post_reply") }
            .write(GRANT) { org.json.JSONObject() }

    private fun model(
        engine: FakeEngine,
        context: AskContext = AskContext("/workspace/customers"),
    ) = AskZanaViewModel(EngineAskZanaSource(engine), fx.scope, context).also { it.onOpen() }

    private fun AskZanaViewModel.ui() = state.value

    private fun offline() =
        KoraError("network_error", "Could not reach example.test. Check your connection.", retryable = true)

    private fun AskZanaViewModel.ask(text: String) {
        onDraft(text)
        onSend()
    }

    @Test fun openingRestoresTheTranscriptOfThisPageAndAsksTheEngineForThatContext() {
        val engine = engine().read(CHAT) { fx.data("chat_get_transcript") }
        val vm = model(engine, AskContext("/workspace/customers/CUST-0007", "customers", "CUST-0007"))
        val state = vm.ui()
        assertEquals(AskLoad.Ready, state.load)
        assertEquals(listOf(true, false), state.messages.map { it.fromUser })
        assertEquals("Who owes me more than 1,000?", state.messages[0].text)
        assertEquals(
            mapOf(
                "pathname" to "/workspace/customers/CUST-0007",
                "doctype" to "customers",
                "documentName" to "CUST-0007",
            ),
            engine.queries[CHAT],
        )
    }

    @Test fun anEmptyTranscriptIsReadyNotAnError() {
        val state = model(engine()).state.value
        assertEquals(AskLoad.Ready, state.load)
        assertTrue(state.messages.isEmpty())
        assertNull(state.loadError)
    }

    @Test fun aTurnSendsOnlyTheNewTextWithThePageAndAddsBothSidesToTheTranscript() {
        val engine = engine()
        val vm = model(engine)
        vm.ask("  How many customers owe me?  ")
        val sent = engine.lastBody!!
        assertEquals("How many customers owe me?", sent.getString("message"))
        assertEquals("/workspace/customers", sent.getJSONObject("context").getString("pathname"))
        assertEquals(120_000, engine.lastTimeout)
        val state = vm.ui()
        assertEquals("", state.draft)
        assertNull(state.sending)
        assertEquals("I found **3 customers** with an open balance.", state.messages.last().text)
        assertEquals("listed 3 customers", state.done)
    }

    @Test fun aSendWithBlankTextDoesNothing() {
        val engine = engine()
        val vm = model(engine)
        vm.ask("   ")
        assertTrue(engine.calls.none { it == "POST $CHAT" })
    }

    @Test fun whenAiIsOffTheEnginesOwnWordsShowAndTheTextComesBack() {
        val vm = model(engine().write(CHAT) { throw fx.failure("chat_post_ai_off_500", 500) })
        vm.ask("hello")
        val state = vm.ui()
        assertEquals(AskProblemKind.AiOff, state.problem!!.kind)
        assertEquals("Zana Cloud does not have a shared AI provider configured.", state.problem!!.message)
        assertEquals("hello", state.draft)
        assertNull(state.sending)
        assertTrue(state.messages.isEmpty())
    }

    @Test fun whenTheBudgetIsUsedUpTheEnginesWordsShow() {
        val vm = model(engine().write(CHAT) { throw fx.failure("chat_post_budget_400", 400) })
        vm.ask("hello")
        assertEquals(AskProblemKind.BudgetUsedUp, vm.ui().problem!!.kind)
        assertEquals("AI request exceeds the configured token budget.", vm.ui().problem!!.message)
    }

    @Test fun anyOtherProviderErrorShowsTheEnginesMessageAsItIs() {
        val vm = model(engine().write(CHAT) { throw KoraError("http_502", "AI provider returned 502", 502) })
        vm.ask("hello")
        assertEquals(AskProblemKind.Provider, vm.ui().problem!!.kind)
        assertEquals("AI provider returned 502", vm.ui().problem!!.message)
    }

    @Test fun offlineKeepsTheTypedTextAndALaterSendWorks() {
        var online = false
        val vm =
            model(
                engine().write(CHAT) {
                    if (!online) throw offline()
                    fx.data("chat_post_reply")
                },
            )
        vm.ask("Remind me")
        assertEquals(AskProblemKind.Offline, vm.ui().problem!!.kind)
        assertEquals("Remind me", vm.ui().draft)
        online = true
        vm.onSend()
        assertNull(vm.ui().problem)
        assertEquals("", vm.ui().draft)
        assertEquals(2, vm.ui().messages.size)
    }

    @Test fun aWaitingApprovalShowsAndApprovingGrantsItThenReadsTheListAgain() {
        var waiting = true
        val engine =
            engine()
                .read(APPROVALS) { if (waiting) fx.data("approvals_pending") else fx.data("approvals_empty") }
                .write(GRANT) {
                    waiting = false
                    org.json.JSONObject()
                }
        val vm = model(engine)
        val waitingCard = vm.ui().approvals.single()
        assertEquals("customer_update", waitingCard.tool)
        assertNull(waitingCard.expiresAt)
        assertEquals(mapOf("state" to "pending_approval"), engine.queries[APPROVALS])
        vm.onApprove("01KB6Z5S1A2B3C4D5E6F7G8H9J")
        assertTrue(engine.calls.contains("POST $GRANT"))
        assertTrue(vm.ui().approvals.isEmpty())
    }

    @Test fun aFailedApprovalShowsTheEnginesWordsAndKeepsTheCard() {
        val expired = KoraError("http_409", "This approval has expired", 409)
        val engine =
            engine()
                .read(APPROVALS) { fx.data("approvals_pending") }
                .write(GRANT) { throw expired }
        val vm = model(engine)
        vm.onApprove("01KB6Z5S1A2B3C4D5E6F7G8H9J")
        assertEquals("This approval has expired", vm.ui().approvalError)
        assertEquals(1, vm.ui().approvals.size)
        assertNull(vm.ui().approving)
    }

    @Test fun cancelGrantsNothingAndTheCardStaysGoneAfterTheListIsReadAgain() {
        val engine = engine().read(APPROVALS) { fx.data("approvals_pending") }
        val vm = model(engine)
        vm.onCancel("01KB6Z5S1A2B3C4D5E6F7G8H9J")
        vm.ask("hello")
        assertTrue(engine.calls.none { it.endsWith("/grant") })
        assertTrue(vm.ui().approvals.isEmpty())
    }

    @Test fun aFailedTranscriptReadShowsTheEnginesWordsAndRetryRecovers() {
        var fail = true
        val failure = KoraError("http_500", "Unable to load AI conversation.", 500)
        val engine =
            engine().read(CHAT) {
                if (fail) throw failure
                fx.data("chat_get_transcript")
            }
        val vm = model(engine)
        assertEquals(AskLoad.Failed, vm.ui().load)
        assertEquals("Unable to load AI conversation.", vm.ui().loadError)
        fail = false
        vm.onOpen()
        assertEquals(AskLoad.Ready, vm.ui().load)
        assertEquals(2, vm.ui().messages.size)
    }
}
