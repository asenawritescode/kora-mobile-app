package com.kora.mobile.feature.askzana

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kora.mobile.data.AskApproval
import com.kora.mobile.data.AskProblem
import com.kora.mobile.data.AskProblemKind
import com.kora.mobile.data.parseTranscript
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.components.LocalStaticSpinner
import com.kora.mobile.design.components.ZanaIconButton
import com.kora.mobile.frame.LocalAskZana
import com.kora.mobile.frame.ZanaTopBar
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val NO_ACTIONS = AskZanaActions({}, {}, {}, {}, {}, {})

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class AskZanaScreenshotTest {
    private val transcript =
        parseTranscript(AskZanaFixtures.data("chat_get_transcript"))

    private fun panel(
        name: String,
        state: AskZanaUiState,
    ) = captureLightAndDark("ask-zana__$name") {
        CompositionLocalProvider(LocalStaticSpinner provides true) {
            Box(Modifier.fillMaxWidth().height(SHEET_HEIGHT.dp)) { AskZanaPanel(state, NO_ACTIONS, animated = false) }
        }
    }

    @Test
    fun theSheetInEachStateLightAndDark() {
        val ready = AskZanaUiState(load = AskLoad.Ready)
        panel("empty", ready)
        panel("transcript", ready.copy(messages = transcript, draft = "Yes, draft it"))
        panel("approval", ready.copy(messages = transcript, approvals = parseApprovalsFixture()))
        panel("working", ready.copy(messages = transcript, sending = "Remind them both"))
        panel(
            "ai-off",
            ready.copy(
                draft = "Who owes me money?",
                problem = AskProblem(AskProblemKind.AiOff, "Zana Cloud does not have a shared AI provider configured."),
            ),
        )
        panel(
            "offline",
            ready.copy(
                draft = "Who owes me money?",
                problem = AskProblem(AskProblemKind.Offline, OFFLINE),
            ),
        )
        panel(
            "budget",
            ready.copy(problem = AskProblem(AskProblemKind.BudgetUsedUp, BUDGET)),
        )
        panel("loading", AskZanaUiState())
    }

    @Test
    fun theTopBarWithTheAskZanaButtonLightAndDark() {
        captureLightAndDark("ask-zana__top-bar") {
            CompositionLocalProvider(LocalAskZana provides {}) { ZanaTopBar(title = "Customers", actions = { bar() }) }
        }
    }

    @Composable
    private fun bar() {
        ZanaIconButton(Icons.Outlined.Search, "Search", {})
        ZanaIconButton(Icons.Outlined.Notifications, "Notifications", {})
    }

    private fun parseApprovalsFixture(): List<AskApproval> =
        listOf(AskApproval("01KB6Z5S1A2B3C4D5E6F7G8H9J", "customer_update", null))

    private companion object {
        const val SHEET_HEIGHT = 780
        const val OFFLINE = "Could not reach shop.example.test. Check your connection."
        const val BUDGET = "AI request exceeds the configured token budget."
    }
}
