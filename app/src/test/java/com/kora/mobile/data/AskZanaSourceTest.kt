package com.kora.mobile.data

import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.feature.askzana.AskZanaFixtures
import com.kora.mobile.feature.askzana.FakeEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val CHAT = "/api/v1/ai/chat"

/** The Engine's real answer shapes for Ask Zana: parsed, and sorted into what the person is told. */
@RunWith(RobolectricTestRunner::class)
class AskZanaSourceTest {
    private val fx = AskZanaFixtures

    private fun available(answer: () -> Any) =
        runBlocking { EngineAskZanaSource(FakeEngine().read(CHAT, answer)).available(fx.scope) }

    private fun failing(error: KoraError) = available { throw error }

    @Test fun chatIsAvailableWhenTheEngineAnswers() {
        assertTrue(available { fx.data("chat_get_empty") })
    }

    @Test fun chatIsHiddenOnlyWhenTheEngineRefusesOrHasNoChat() {
        for (status in listOf(403, 404, 501)) assertFalse("$status", failing(KoraError("http_$status", "no", status)))
    }

    @Test fun anUnknownAnswerKeepsTheButton() {
        assertTrue(failing(KoraError("network_error", "offline", retryable = true)))
        assertTrue(failing(KoraError("http_401", "authentication required", 401)))
        assertTrue(failing(KoraError("http_500", "boom", 500)))
    }

    @Test fun theTranscriptKeepsUserAndAssistantTurnsInOrder() {
        val rows = parseTranscript(fx.data("chat_get_transcript"))
        assertEquals(listOf(true, false), rows.map { it.fromUser })
        assertTrue(rows[1].text.startsWith("**2 customers**"))
    }

    @Test fun theCapturedEmptyTranscriptHasNoTurns() {
        assertTrue(parseTranscript(fx.data("chat_get_empty")).isEmpty())
    }

    @Test fun aReplyCarriesItsTextAndTheActionDone() {
        val reply = parseReply(fx.data("chat_post_reply"))
        assertEquals("I found **3 customers** with an open balance.", reply.text)
        assertEquals("listed 3 customers", reply.action)
    }

    @Test fun anApprovalCarriesItsToolAndTheZeroTimeMeansNoExpiry() {
        val approval = parseApprovals(fx.data("approvals_pending")).single()
        assertEquals("01KB6Z5S1A2B3C4D5E6F7G8H9J", approval.id)
        assertEquals("customer_update", approval.tool)
        assertEquals(null, approval.expiresAt)
        assertTrue(parseApprovals(fx.data("approvals_empty")).isEmpty())
    }

    @Test fun theCapturedAiOffAnswerIsUnwrappedToTheEnginesInnerMessage() {
        val problem = askProblemOf(fx.failure("chat_post_ai_off_500", 500))
        assertEquals(AskProblemKind.AiOff, problem.kind)
        assertEquals("Zana Cloud does not have a shared AI provider configured.", problem.message)
    }

    @Test fun aNetworkErrorIsOffline() {
        val problem = askProblemOf(KoraError("network_error", "Could not reach example.test.", retryable = true))
        assertEquals(AskProblemKind.Offline, problem.kind)
    }
}
