package com.kora.mobile.frame

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.R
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
class FrameScreenshotTest {
    private fun text(id: Int): String = ApplicationProvider.getApplicationContext<Context>().getString(id)

    @Test
    fun recordsSignedOutPage() {
        captureLightAndDark("signed-out__page") {
            SignedOutPage(
                title = text(R.string.signed_out_title),
                text = text(R.string.signed_out_text),
                actionLabel = text(R.string.sign_in_again),
                onSignIn = {},
            )
        }
    }

    @Test
    fun recordsSessionEndedCover() {
        captureLightAndDark("session-ended__cover") {
            SessionEnded(
                kicker = text(R.string.session_ended_kicker),
                title = text(R.string.session_ended_title),
                text = text(R.string.session_ended_text),
                actionLabel = text(R.string.sign_in_again),
                onSignIn = {},
            )
        }
    }
}
