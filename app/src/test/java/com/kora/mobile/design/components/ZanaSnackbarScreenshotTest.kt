package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.ui.Alignment
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private class FakeSnackbarData(
    message: String,
    actionLabel: String?,
) : SnackbarData {
    override val visuals =
        object : SnackbarVisuals {
            override val message = message
            override val actionLabel = actionLabel
            override val withDismissAction = false
            override val duration = SnackbarDuration.Indefinite
        }

    override fun performAction() = Unit

    override fun dismiss() = Unit
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaSnackbarScreenshotTest {
    @Test
    fun recordsUndoToast() {
        capture("snackbar__undo", FakeSnackbarData("Phone changed for Akinyi Otieno", "Undo"))
    }

    @Test
    fun recordsPlainToast() {
        capture("snackbar__message", FakeSnackbarData("Note added to Grace Wanjiku", null))
    }

    private fun capture(
        name: String,
        data: SnackbarData,
    ) {
        captureLightAndDark(name) {
            // A Box drops the min-size constraints Surface passes down, as a real SnackbarHost does.
            Box(contentAlignment = Alignment.BottomCenter) { ZanaSnackbar(data) }
        }
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/${name}__${theme}__phone.png").exists())
        }
    }
}
