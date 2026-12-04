package com.kora.mobile.feature.records.form

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.components.LocalStaticSpinner
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.model.FieldSchema
import com.kora.mobile.domain.records.FieldProblem
import com.kora.mobile.domain.records.FieldProblemKind
import com.kora.mobile.domain.records.FormRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneOffset
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class RecordFormScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val now = ZonedDateTime.of(2026, 12, 4, 10, 0, 0, 0, ZoneOffset.UTC)
    private var saves = 0
    private val actions = RecordFormActions({ _, _ -> }, { saves++ }, {}, {}, {})

    private fun fresh() =
        RecordFormUiState(
            load = FormLoad.Ready,
            type = FormFixtures.flat,
            values = FormRules.initialValues(FormFixtures.flat.fields, now),
        )

    private fun show(state: RecordFormUiState) =
        rule.setContent {
            ZanaTheme(dark = false) {
                CompositionLocalProvider(LocalStaticSpinner provides true) {
                    RecordFormScreen(state, actions, FieldSlots(), animated = false)
                }
            }
        }

    private fun shows(text: String): Boolean {
        val nodes = rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes()
        return nodes.isNotEmpty()
    }

    @Test fun aNewFormShowsItsTitleItsFieldsAndAWorkingSave() {
        show(fresh())
        assertTrue(shows("New Expense"))
        assertTrue(shows("Paid to"))
        rule.onNodeWithText("Save").assertIsEnabled().performClick()
        assertEquals(1, saves)
    }

    @Test fun offlineKeepsTheFormAndTheSaveWaits() {
        show(fresh().copy(offline = true))
        assertTrue(shows("You are offline."))
        rule.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test fun aFieldThePhoneCannotFillHidesSaveAndSaysWhy() {
        val odd = FieldSchema("signature", "Signature", "Signature", reqd = true)
        show(fresh().copy(type = FormFixtures.flat.let { it.copy(fields = it.fields + odd) }))
        assertTrue(shows("Finish this one on a computer"))
        rule.onNodeWithText("Save").assertDoesNotExist()
    }

    @Test fun aRefusedSaveCountsTheFieldsToFix() {
        val issues = mapOf("payee" to FieldIssue.Checked(FieldProblem(FieldProblemKind.Required)))
        show(fresh().copy(issues = issues))
        assertTrue(shows("Check 1 field"))
        assertTrue(shows("Fill this in."))
    }

    private fun problem(vararg names: String) =
        names.associateWith { FieldIssue.Checked(FieldProblem(FieldProblemKind.Required)) }

    @Test fun aBlockedSaveFocusesTheFirstMissingFieldAndRecountsTheBanner() {
        var state by mutableStateOf(fresh().copy(issues = problem("payee", "reason"), refusedSaves = 1))
        rule.setContent {
            ZanaTheme(dark = false) {
                CompositionLocalProvider(LocalStaticSpinner provides true) {
                    RecordFormScreen(state, actions, FieldSlots(), animated = false)
                }
            }
        }
        rule.waitForIdle()
        assertTrue(shows("Check 2 fields"))
        rule.onNode(isFocused() and hasSetTextAction()).assertExists()

        // The person fixed "payee" and saved again: only "reason" is missing, and the page moves to it.
        state = state.copy(issues = problem("reason"), refusedSaves = 2)
        rule.waitForIdle()
        assertTrue(shows("Check 1 field"))
        assertTrue(!shows("Check 2 fields"))
        rule.onNode(isFocused() and hasSetTextAction()).assertExists()
    }
}
