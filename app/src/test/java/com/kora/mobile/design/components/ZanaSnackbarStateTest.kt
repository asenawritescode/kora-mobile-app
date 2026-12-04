package com.kora.mobile.design.components

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ZanaSnackbarStateTest {
    private fun ZanaSnackbarState.shownMessage(): String? = hostState.currentSnackbarData?.visuals?.message

    @Test
    fun plainToastLastsThreePointTwoSeconds() =
        runTest {
            val state = ZanaSnackbarState()
            var result: ZanaToastResult? = null
            launch { result = state.show("Saved.") }
            runCurrent()
            assertEquals("Saved.", state.shownMessage())
            advanceTimeBy(ZanaSnackbarState.SHORT_MILLIS - 1)
            assertNotNull(state.hostState.currentSnackbarData)
            advanceTimeBy(2)
            runCurrent()
            assertNull(state.hostState.currentSnackbarData)
            assertEquals(ZanaToastResult.Dismissed, result)
        }

    @Test
    fun undoToastLastsSixSeconds() =
        runTest {
            val state = ZanaSnackbarState()
            launch { state.show("Phone changed.", "Undo") }
            runCurrent()
            advanceTimeBy(ZanaSnackbarState.SHORT_MILLIS + 1)
            assertNotNull(state.hostState.currentSnackbarData)
            advanceTimeBy(ZanaSnackbarState.UNDO_MILLIS - ZanaSnackbarState.SHORT_MILLIS)
            runCurrent()
            assertNull(state.hostState.currentSnackbarData)
        }

    @Test
    fun tappingUndoReportsTheAction() =
        runTest {
            val state = ZanaSnackbarState()
            var result: ZanaToastResult? = null
            launch { result = state.show("Phone changed.", "Undo") }
            runCurrent()
            state.hostState.currentSnackbarData?.performAction()
            runCurrent()
            assertEquals(ZanaToastResult.ActionPerformed, result)
        }

    @Test
    fun aNewToastReplacesTheCurrentOne() =
        runTest {
            val state = ZanaSnackbarState()
            var first: ZanaToastResult? = null
            launch { first = state.show("First.", "Undo") }
            runCurrent()
            launch { state.show("Second.") }
            runCurrent()
            assertEquals(ZanaToastResult.Dismissed, first)
            assertEquals("Second.", state.shownMessage())
        }
}
