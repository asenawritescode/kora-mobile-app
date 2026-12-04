package com.kora.mobile.feature.states

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.theme.ZanaSpace
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ProblemPagesScreenshotTest {
    @Test
    fun recordsNoAccess() {
        captureLightAndDark("problem__no-access") {
            Column(modifier = Modifier.padding(ZanaSpace.l)) {
                NoAccessPage(
                    pageName = "Profit and loss",
                    signedInAs = "Joseph Kariuki, Cashier",
                    wayOutLabel = "Go to start page",
                    onWayOut = {},
                )
            }
        }
        assertRecorded("problem__no-access")
    }

    @Test
    fun recordsLoadError() {
        captureLightAndDark("problem__load-error") {
            Column(modifier = Modifier.padding(ZanaSpace.l)) {
                LoadErrorPage(code = "ERR-4F2A · 11:20", onRetry = {})
            }
        }
        assertRecorded("problem__load-error")
    }

    private fun assertRecorded(name: String) {
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/${name}__${theme}__phone.png").exists())
        }
    }
}
