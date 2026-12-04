package com.kora.mobile.feature.approvals

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.components.LocalStaticSpinner
import com.kora.mobile.design.components.SCRIM_ALPHA
import com.kora.mobile.design.components.ZanaSheetAction
import com.kora.mobile.design.components.ZanaSheetPanel
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.frame.ZanaTopBar
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The approvals list and one request, light and dark, phone width. No board draws them: they are made of Zana's
 * button, badge, alert and sheet on the pay-out approvals card style.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ApprovalsScreenshotTest {
    private val actions = ApprovalsActions()
    private val list =
        ApprovalsUiState(
            loading = false,
            requests = ApprovalsFixtures.inbox,
            more = true,
            now = ApprovalsFixtures.NOW,
        )
    private val one =
        ApprovalDetailUiState(loading = false, request = ApprovalsFixtures.inbox.first(), now = ApprovalsFixtures.NOW)

    @Test fun list() = record("requests-inbox__list") { ListPage(list) }

    @Test fun listAnswering() = record("requests-inbox__answering") { ListPage(list.copy(deciding = "req_01")) }

    @Test fun listEmpty() {
        val none = list.copy(requests = emptyList(), more = false)
        record("requests-inbox__empty") { ListPage(none) }
    }

    @Test fun listLoading() = record("requests-inbox__loading") { ListPage(ApprovalsUiState()) }

    @Test fun listOffline() =
        record("requests-inbox__offline") {
            ListPage(list.copy(requests = emptyList(), loadProblem = LoadProblem.NeedsConnection))
        }

    @Test fun listFailed() =
        record("requests-inbox__failed") {
            ListPage(list.copy(requests = emptyList(), loadProblem = LoadProblem.Failed))
        }

    @Test fun listAnswerNotSaved() =
        record("requests-inbox__not-saved") { ListPage(list.copy(problem = AnswerProblem.NeedsConnection)) }

    @Test fun rejectSheet() =
        record("requests-inbox__reject-sheet") {
            Box(Modifier.fillMaxSize()) {
                ListPage(list)
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = SCRIM_ALPHA)))
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = ZanaRadius.sheet, topEnd = ZanaRadius.sheet))
                        .background(ZanaTheme.colors.paper),
                ) {
                    ZanaSheetPanel(
                        title = "Reject Travel advance for Joseph",
                        closeLabel = "Close",
                        onClose = {},
                        action = ZanaSheetAction("Reject request", {}),
                    ) { RejectBody("Not this month, ask again in January", false, null, actions) }
                }
            }
        }

    @Test fun detail() = record("request-detail__waiting") { DetailPage(one) }

    @Test fun detailAnswering() = record("request-detail__answering") { DetailPage(one.copy(deciding = true)) }

    @Test fun detailAnswered() =
        record("request-detail__approved") {
            DetailPage(one.copy(request = ApprovalsFixtures.resolved))
        }

    @Test fun detailNotYours() =
        record("request-detail__not-yours") { DetailPage(one.copy(request = ApprovalsFixtures.inbox[1])) }

    @Test fun detailFailed() =
        record("request-detail__failed") {
            DetailPage(ApprovalDetailUiState(loading = false, loadProblem = LoadProblem.Failed))
        }

    @Test fun detailOffline() =
        record("request-detail__offline") {
            DetailPage(ApprovalDetailUiState(loading = false, loadProblem = LoadProblem.NeedsConnection))
        }

    @Composable
    private fun ListPage(state: ApprovalsUiState) =
        Column(Modifier.fillMaxSize().background(ZanaTheme.colors.paper)) {
            ZanaTopBar(title = "Approvals")
            Approvals(state, actions, Modifier.weight(1f), animated = false)
        }

    @Composable
    private fun DetailPage(state: ApprovalDetailUiState) =
        Column(Modifier.fillMaxSize().background(ZanaTheme.colors.paper)) {
            ZanaTopBar(title = "Request", onBack = {})
            ApprovalDetail(state, actions, Modifier.weight(1f), animated = false)
        }

    private fun record(
        name: String,
        content: @Composable () -> Unit,
    ) {
        captureLightAndDark(name) { CompositionLocalProvider(LocalStaticSpinner provides true) { content() } }
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/${name}__${theme}__phone.png").length() > 0)
        }
    }
}
