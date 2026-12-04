package com.kora.mobile.feature.records.form

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kora.mobile.core.network.decodeError
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.components.LocalStaticSpinner
import com.kora.mobile.design.components.SCRIM_ALPHA
import com.kora.mobile.design.components.ZanaSheetAction
import com.kora.mobile.design.components.ZanaSheetPanel
import com.kora.mobile.design.components.ZanaSnackbarState
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.records.SaveFailure
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Records the child rows control in its four states, from the product type's real Table field and child type. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ChildRowsScreenshotTest {
    private val parent = ChildRowFixtures.type("b/schema.json")
    private val child = ChildRowFixtures.type("b/child-schema.json")
    private val table = parent.fields.first { it.fieldtype == "Table" }
    private val rows = ChildRowFixtures.priceRows() + (ChildRowFixtures.priceRows().single() + ("price" to 12))

    /** The Engine's refusal of a row missing its price, sorted onto the table the way the form does. */
    private val tableProblem: String =
        run {
            val body = JSONObject(checkNotNull(javaClass.getResource("/records/b/create-error-child.json")).readText())
            SaveFailure.from(decodeError(400, body), parent).byTable.getValue(table.fieldname)
        }

    @Composable
    private fun Rows(
        shown: List<ChildRow>,
        problem: String? = null,
    ) {
        Box(Modifier.padding(ZanaSpace.l)) {
            ChildRows(
                tableField = table,
                childType = child,
                rows = shown,
                onRowsChange = {},
                editor = testFieldEditor,
                toasts = ZanaSnackbarState(),
                problem = problem,
            )
        }
    }

    @Test
    fun recordsChildRowsStates() {
        captureLightAndDark("child-rows__empty") { Rows(emptyList()) }
        captureLightAndDark("child-rows__rows") { Rows(rows) }
        captureLightAndDark("child-rows__error") { Rows(rows, tableProblem) }
        captureLightAndDark("child-rows__editor") {
            CompositionLocalProvider(LocalStaticSpinner provides true) { EditorOverBackdrop() }
        }
        for (name in listOf("empty", "rows", "error", "editor")) {
            for (theme in listOf("light", "dark")) {
                assertTrue(File("src/test/screenshots/child-rows__${name}__${theme}__phone.png").exists())
            }
        }
    }

    @Test
    fun theTableErrorIsTheEnginesOwnSentence() {
        assertEquals("Price is required.", tableProblem)
    }

    @Composable
    private fun EditorOverBackdrop() {
        Box(Modifier.fillMaxWidth().height(640.dp).background(ZanaTheme.colors.surface)) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = SCRIM_ALPHA)))
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                shape = RoundedCornerShape(topStart = ZanaRadius.sheet, topEnd = ZanaRadius.sheet),
                color = ZanaTheme.colors.paper,
            ) {
                ZanaSheetPanel(
                    title = "CURR-0001",
                    closeLabel = "Close",
                    onClose = {},
                    action = ZanaSheetAction("Done", {}),
                ) {
                    ChildRowForm(
                        childType = child,
                        row = rows.first(),
                        problems = mapOf("price" to "Fill this in."),
                        editor = testFieldEditor,
                        onChange = { _, _ -> },
                    )
                }
            }
        }
    }
}
