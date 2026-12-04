package com.kora.mobile.security

import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class LockCoverScreenshotTest {
    @Test
    fun recordsLockCoverLightAndDark() {
        captureLightAndDark("lock__cover") {
            LockCover(
                title = "Zana is locked",
                text = "You were away for a while. Your sale in progress is kept. Unlock to carry on.",
                unlockLabel = "Unlock",
                signOutLabel = "Sign out",
                onUnlock = {},
                onSignOut = {},
            )
        }
    }
}
