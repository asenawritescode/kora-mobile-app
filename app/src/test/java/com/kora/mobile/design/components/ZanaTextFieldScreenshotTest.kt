package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
class ZanaTextFieldScreenshotTest {
    private fun record(
        state: String,
        content: @Composable () -> Unit,
    ) {
        captureLightAndDark("text-field__$state") {
            Column(
                modifier = Modifier.padding(ZanaSpace.l),
                verticalArrangement = Arrangement.spacedBy(ZanaSpace.l),
            ) { content() }
        }
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/text-field__${state}__${theme}__phone.png").exists())
        }
    }

    @Test
    fun recordsDefaultStates() =
        record("default") {
            ZanaTextField("Mama Njeri Duka", {}, "Business name", hint = "On receipts and the website")
            ZanaTextField("", {}, "Phone", marker = ZanaFieldMarker.Optional, placeholder = "0712 345 678")
            ZanaTextField("Locked", {}, "Branch", marker = ZanaFieldMarker.Required, enabled = false)
        }

    @Test
    fun recordsFocus() =
        record("focus") {
            val requester = remember { FocusRequester() }
            LaunchedEffect(Unit) { requester.requestFocus() }
            // The cursor blinks; hide it so the golden does not depend on the moment of capture.
            CompositionLocalProvider(LocalHiddenCaret provides true) {
                ZanaTextField("Mama Njeri", {}, "Business name", Modifier.focusRequester(requester))
            }
        }

    @Test
    fun recordsError() =
        record("error") {
            ZanaTextField(
                "20,0o0",
                {},
                "Credit limit",
                marker = ZanaFieldMarker.Required,
                error = "Enter an amount, like 20,000.",
            )
        }

    @Test
    fun recordsCounterLevels() =
        record("counter") {
            ZanaTextField("Mama", {}, "Short name", hint = "Shown on the till", maxLength = 70)
            ZanaTextField("M".repeat(63), {}, "Short name", maxLength = 70)
            ZanaTextField("M".repeat(75), {}, "Short name", error = "Use 70 characters or fewer.", maxLength = 70)
        }

    @Test
    fun recordsTextArea() =
        record("textarea") {
            ZanaTextArea(
                "",
                {},
                "Note",
                marker = ZanaFieldMarker.Optional,
                hint = "What the note is used for",
                maxLength = 200,
            )
            ZanaTextArea("Customer asked us to deliver after 5 pm.\nGate is blue.", {}, "Note", maxLength = 60)
            ZanaTextArea("Too long ".repeat(10), {}, "Reason", error = "Shorten the reason.", maxLength = 60)
        }
}
