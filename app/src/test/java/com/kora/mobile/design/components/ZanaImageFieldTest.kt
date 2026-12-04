package com.kora.mobile.design.components

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.theme.ZanaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Which button does what in each state, and that offline switches both ways to add a photo off. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaImageFieldTest {
    @get:Rule
    val rule = createComposeRule()

    private val texts =
        ZanaImageTexts(
            choose = "Choose",
            takePhoto = "Take",
            replace = "Replace",
            remove = "Remove",
            retry = "Retry",
            uploading = "Uploading",
            failedTitle = "Failed",
            offlineTitle = "Offline",
            offlineMessage = "Later",
            imageDescription = "Photo",
        )
    private val painter = ColorPainter(Color.Gray)
    private val calls = mutableListOf<String>()
    private val current = mutableStateOf<ZanaImageState>(ZanaImageState.Empty)
    private var started = false

    /** Shows [state]; the content is set once per test and later calls only change the state. */
    private fun show(state: ZanaImageState) {
        calls.clear()
        current.value = state
        if (started) return
        started = true
        rule.setContent {
            ZanaTheme {
                ZanaImageField(
                    state = current.value,
                    label = "Photo field",
                    texts = texts,
                    onPick = { calls += "pick" },
                    onTakePhoto = { calls += "take" },
                    onRemove = { calls += "remove" },
                    onRetry = { calls += "retry" },
                )
            }
        }
    }

    @Test
    fun eachStateOffersItsOwnActions() {
        val cases =
            listOf(
                Triple(ZanaImageState.Empty, listOf("Choose" to "pick", "Take" to "take"), "empty"),
                Triple(
                    ZanaImageState.Done(painter, "a.jpg"),
                    listOf("Replace" to "pick", "Remove" to "remove"),
                    "done",
                ),
                Triple(ZanaImageState.Failed("Too big."), listOf("Retry" to "retry", "Choose" to "pick"), "failed"),
            )
        for ((state, buttons, name) in cases) {
            for ((label, expected) in buttons) {
                show(state)
                rule.onNodeWithText(label).assertHeightIsAtLeast(48.dp).performClick()
                assertEquals("$name: $label", listOf(expected), calls)
            }
        }
    }

    @Test
    fun offlineTurnsBothWaysToAddOffAndSaysWhy() {
        show(ZanaImageState.Offline)
        rule.onNodeWithText("Later", substring = true).assertExists()
        rule.onNodeWithText("Choose").assertIsNotEnabled()
        rule.onNodeWithText("Take").assertIsNotEnabled()
    }

    @Test
    fun uploadingShowsProgressInWordsAndNoActions() {
        show(ZanaImageState.Uploading(0.4f))
        rule.onNodeWithText("Uploading 40%").assertExists()
        rule.onNodeWithText("Choose").assertDoesNotExist()
    }

    @Test
    fun requiredAndOptionalAreMarkedInWords() {
        rule.setContent {
            ZanaTheme {
                ZanaImageField(ZanaImageState.Empty, "Photo field", texts, {}, {}, {}, {}, required = true)
            }
        }
        rule.onNodeWithText("Photo field (required)", substring = true).assertExists()
    }
}
