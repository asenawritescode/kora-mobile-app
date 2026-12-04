package com.kora.mobile.design.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Records every state of the dialog spec, light and dark. Dialogs are windows, so this class owns an activity. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaDialogScreenshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun recordsStandard() {
        captureDialog("dialog__standard") {
            ZanaDialog("Change plan?", "Your next bill changes.", "Change plan", "Cancel", {}, {})
        }
    }

    @Test
    fun recordsDanger() {
        captureDialog("dialog__danger") {
            ZanaDialog(
                title = "Delete 3 customers?",
                text = "Their 41 sales stay, without a name. This can't be undone.",
                confirmLabel = "Delete 3 customers",
                dismissLabel = "Cancel",
                onConfirm = {},
                onDismiss = {},
                destructive = true,
            )
        }
    }

    @Test
    fun recordsConfirmDisabled() {
        captureDialog("dialog__confirm-disabled") {
            ZanaDialog("Change plan?", "Pick a reason first.", "Change plan", "Cancel", {}, {}, confirmEnabled = false)
        }
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun captureDialog(
        name: String,
        dialog: @Composable () -> Unit,
    ) {
        var dark by mutableStateOf(false)
        rule.setContent {
            ZanaTheme(dark = dark) {
                Box(
                    modifier = Modifier.fillMaxSize().background(ZanaTheme.colors.surface),
                    contentAlignment = Alignment.TopStart,
                ) {
                    Text("Customers", modifier = Modifier.padding(ZanaSpace.l))
                }
                dialog()
            }
        }
        for (isDark in listOf(false, true)) {
            dark = isDark
            rule.waitForIdle()
            val theme = if (isDark) "dark" else "light"
            val path = "src/test/screenshots/${name}__${theme}__phone.png"
            captureScreenRoboImage(path)
            assertTrue(File(path).exists())
        }
    }
}
