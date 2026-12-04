package com.kora.mobile.feature.approvals

import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.data.requests.Answer
import com.kora.mobile.data.requests.Inbox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The approvals list and one request: what they read, and what happens when the person answers. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ApprovalsViewModelTest {
    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    private fun list(fake: FakeRequests) = ApprovalsViewModel(fake, ApprovalsFixtures.scope) { ApprovalsFixtures.NOW }

    private fun detail(fake: FakeRequests) =
        ApprovalDetailViewModel(fake, ApprovalsFixtures.scope, "req_01") { ApprovalsFixtures.NOW }

    @Test fun theListShowsWhatWaitsAndWhoMayAnswer() {
        val vm = list(FakeRequests())
        vm.onRefresh()
        val state = vm.state.value
        assertEquals(listOf("req_01", "req_02"), state.requests.map { it.id })
        assertTrue(state.requests[0].canDecide)
        assertFalse(state.requests[1].canDecide)
        assertFalse(state.loading)
        assertNull(state.loadProblem)
        assertEquals(ApprovalsFixtures.NOW, state.now)
    }

    @Test fun anEmptyInboxIsNotAProblem() {
        val vm = list(FakeRequests(inbox = RecordResult.Ok(Inbox(emptyList(), more = false))))
        vm.onRefresh()
        val shown = vm.state.value
        assertTrue(shown.requests.isEmpty())
        assertNull(vm.state.value.loadProblem)
        assertFalse(vm.state.value.loading)
    }

    @Test fun readFailuresSayWhy() {
        val cases =
            mapOf(
                RecordResult.Offline to LoadProblem.NeedsConnection,
                RecordResult.Refused(403) to LoadProblem.NoAccess,
                RecordResult.NotFound to LoadProblem.Failed,
            )
        for ((result, problem) in cases) {
            val vm = list(FakeRequests(inbox = result))
            vm.onRefresh()
            assertEquals(problem, vm.state.value.loadProblem)
            assertFalse(vm.state.value.loading)
            assertFalse(vm.state.value.refreshing)
        }
    }

    @Test fun approvingSendsOneAnswerThenReadsTheListAgain() {
        val fake = FakeRequests()
        val vm = list(fake)
        vm.onRefresh()
        fake.inbox = RecordResult.Ok(Inbox(ApprovalsFixtures.inbox.drop(1), more = false))
        vm.onApprove("req_01")
        assertEquals(listOf("req_01" to Answer.Approve), fake.sent.map { it.id to it.answer })
        assertEquals(2, fake.reads)
        val left = vm.state.value.requests
        assertEquals(listOf("req_02"), left.map { it.id })
        assertEquals(Answered(Answer.Approve, "Travel advance for Joseph"), vm.state.value.done)
        assertNull(vm.state.value.deciding)
    }

    @Test fun rejectingOpensASheetAndSendsTheOptionalNote() {
        val fake = FakeRequests()
        val vm = list(fake)
        vm.onRefresh()
        vm.onReject("req_01")
        val sheet = vm.state.value.rejecting
        assertEquals("req_01", sheet?.id)
        assertTrue(fake.sent.isEmpty())
        vm.onNote(" Not this month ")
        vm.onRejectConfirm()
        assertEquals(Answer.Reject, fake.sent.single().answer)
        assertEquals("Not this month", fake.sent.single().comment)
        assertNull(vm.state.value.rejecting)
        assertEquals("", vm.state.value.note)
    }

    @Test fun rejectingNeedsNoNote() {
        val fake = FakeRequests()
        val vm = list(fake)
        vm.onRefresh()
        vm.onReject("req_01")
        vm.onRejectConfirm()
        assertEquals("", fake.sent.single().comment)
    }

    @Test fun aRequestTheEngineWillNotLetThemAnswerOpensNothing() {
        val fake = FakeRequests()
        val vm = list(fake)
        vm.onRefresh()
        vm.onReject("req_02")
        vm.onApprove("req_02")
        assertNull(vm.state.value.rejecting)
        assertNull(vm.state.value.deciding)
        assertTrue(fake.sent.isEmpty())
    }

    @Test fun aLostReplyIsRetriedUnderTheSameKey() {
        val fake = FakeRequests(answer = RecordResult.Offline)
        val vm = list(fake)
        vm.onRefresh()
        vm.onApprove("req_01")
        assertEquals(AnswerProblem.NeedsConnection, vm.state.value.problem)
        assertNull(vm.state.value.done)
        assertEquals(1, fake.reads)
        fake.answer = RecordResult.Ok(Unit)
        vm.onApprove("req_01")
        assertEquals(2, fake.sent.size)
        assertEquals(fake.sent[0].key, fake.sent[1].key)
        assertNull(vm.state.value.problem)
    }

    @Test fun aRequestThatChangedIsReadAgainAndExplained() {
        val fake = FakeRequests(answer = RecordResult.Conflict)
        val vm = list(fake)
        vm.onRefresh()
        vm.onApprove("req_01")
        assertEquals(AnswerProblem.Changed, vm.state.value.problem)
        assertEquals(2, fake.reads)
        assertNull(vm.state.value.done)
    }

    @Test fun aRefusalAndAVanishedRequestAreExplained() {
        val cases =
            mapOf(
                RecordResult.Refused(403) to AnswerProblem.NotAllowed,
                RecordResult.NotFound to AnswerProblem.Changed,
            )
        for ((result, problem) in cases) {
            val vm = list(FakeRequests(answer = result))
            vm.onRefresh()
            vm.onApprove("req_01")
            assertEquals(problem, vm.state.value.problem)
        }
    }

    @Test fun notificationsRefreshOnlyAfterTheFirstOne() {
        val fake = FakeRequests()
        val vm = list(fake)
        vm.onNotice("n1")
        assertEquals(0, fake.reads)
        vm.onNotice("n2")
        assertEquals(1, fake.reads)
    }

    @Test fun oneRequestShowsItsDetailsAndTheAnswersAllowed() {
        val vm = detail(FakeRequests())
        vm.onRefresh()
        val request = vm.state.value.request
        assertNotNull(request)
        assertEquals("Joseph Kariuki", request!!.requester)
        assertTrue(request.canDecide)
        assertFalse(vm.state.value.loading)
    }

    @Test fun anAnsweredRequestOffersNothingAndCannotBeAnsweredAgain() {
        val fake = FakeRequests(detail = RecordResult.Ok(ApprovalsFixtures.resolved))
        val vm = detail(fake)
        vm.onRefresh()
        vm.onApprove()
        vm.onReject()
        assertTrue(fake.sent.isEmpty())
        assertFalse(vm.state.value.rejecting)
    }

    @Test fun approvingOneRequestReadsItAgain() {
        val fake = FakeRequests()
        val vm = detail(fake)
        vm.onRefresh()
        fake.detail = RecordResult.Ok(ApprovalsFixtures.resolved)
        vm.onApprove()
        assertEquals(Answer.Approve, fake.sent.single().answer)
        assertEquals(2, fake.detailReads)
        val shown = vm.state.value
        assertFalse(shown.request!!.canDecide)
        assertEquals(Answer.Approve, shown.done?.answer)
    }

    @Test fun rejectingOneRequestTakesAnOptionalReason() {
        val fake = FakeRequests()
        val vm = detail(fake)
        vm.onRefresh()
        vm.onReject()
        assertTrue(vm.state.value.rejecting)
        vm.onNote("Too late")
        vm.onRejectConfirm()
        assertEquals("Too late", fake.sent.single().comment)
        assertFalse(vm.state.value.rejecting)
    }

    @Test fun aRequestThatCannotBeReadSaysWhy() {
        val cases =
            mapOf(
                RecordResult.Offline to LoadProblem.NeedsConnection,
                RecordResult.Refused(401) to LoadProblem.NoAccess,
                RecordResult.NotFound to LoadProblem.Failed,
            )
        for ((result, problem) in cases) {
            val vm = detail(FakeRequests(detail = result))
            vm.onRefresh()
            assertEquals(problem, vm.state.value.loadProblem)
            assertFalse(vm.state.value.loading)
        }
    }
}
