package com.kora.mobile.frame

import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.NavigationModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class MenuPageSemanticsTest {
    @get:Rule
    val rule = createComposeRule()

    private val opened = mutableListOf<String>()
    private var profileOpened = 0

    private fun show(case: String) {
        val frame = MenuFixtures.frame(case)
        rule.setContent {
            ZanaTheme {
                MenuPage(
                    model = frame,
                    workspaceName = "Mama Njeri Duka",
                    onOpen = { opened += it },
                    onOpenProfile = { profileOpened++ },
                    onClose = {},
                    modifier = Modifier,
                )
            }
        }
    }

    @Test
    fun ownerSeesApprovalsAndSettingsGroup() {
        show("owner")
        rule.onAllNodesWithText("Approvals").assertCountEquals(1)
        rule.onAllNodesWithText("Module settings").assertCountEquals(1)
        rule.onAllNodesWithText("Profile").assertCountEquals(1)
    }

    @Test
    fun cashierHasNoApprovalsOrSettingsRows() {
        show("cashier")
        rule.onAllNodesWithText("Approvals").assertCountEquals(0)
        rule.onAllNodesWithText("Module settings").assertCountEquals(0)
        rule.onNodeWithText("Customers").performClick()
        rule.onNodeWithText("Profile").performClick()
        assertEquals(listOf("/workspace/customer"), opened)
        assertEquals(1, profileOpened)
    }

    @Test
    fun approvalsRowOpensTheRequestsRoute() {
        show("owner")
        rule.onNodeWithText("Approvals").performClick()
        assertEquals(listOf(NavigationModel.APPROVALS_ROUTE), opened)
    }
}
