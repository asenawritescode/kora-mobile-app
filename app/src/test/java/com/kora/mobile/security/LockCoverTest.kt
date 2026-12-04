package com.kora.mobile.security

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kora.mobile.design.theme.ZanaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LockCoverTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun offersUnlockAndSignOutAndEachDoesOnlyItsOwnThing() {
        var unlocked = 0
        var signedOut = 0
        compose.setContent {
            ZanaTheme(dark = false) {
                LockCover(
                    title = "Zana is locked",
                    text = "Unlock to carry on.",
                    unlockLabel = "Unlock",
                    signOutLabel = "Sign out",
                    onUnlock = { unlocked++ },
                    onSignOut = { signedOut++ },
                )
            }
        }
        compose.onNodeWithText("Zana is locked").assertIsDisplayed()
        compose.onNodeWithText("Unlock").performClick()
        assertEquals(1 to 0, unlocked to signedOut)
        compose.onNodeWithText("Sign out").performClick()
        assertEquals(1 to 1, unlocked to signedOut)
    }
}
