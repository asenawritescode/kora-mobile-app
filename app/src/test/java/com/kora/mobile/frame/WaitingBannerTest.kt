package com.kora.mobile.frame

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kora.mobile.design.components.ZanaConnection
import com.kora.mobile.design.theme.ZanaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Tapping the offline banner opens the list of what is waiting, only while something is. */
@RunWith(RobolectricTestRunner::class)
class WaitingBannerTest {
    @get:Rule
    val rule = createComposeRule()

    private var opened = 0

    private fun show(connection: ConnectionState) {
        rule.setContent {
            ZanaTheme(dark = false) {
                FrameBody(Chrome(topBar = true), connection, onTryNow = {}, onOpenWaiting = { opened++ }) {
                    Text("Page")
                }
            }
        }
    }

    @Test
    fun tappingTheBannerOpensTheList() {
        show(ConnectionState(ZanaConnection.Offline, waiting = 3))
        rule.onNodeWithText("3 changes are waiting", substring = true).performClick()
        assertEquals(1, opened)
    }

    @Test
    fun withNothingWaitingTheBannerDoesNotOpenAList() {
        show(ConnectionState(ZanaConnection.Offline, waiting = 0))
        rule.onNodeWithText("You’re offline.", substring = true).performClick()
        assertEquals(0, opened)
    }
}
