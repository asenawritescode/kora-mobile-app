package com.kora.mobile.design.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaShapes
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Records every state of the drawer and popover specs, light and dark. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaOverlaysScreenshotTest {
    @Test
    fun recordsSheetStates() {
        captureLightAndDark("sheet__filter") {
            SheetOverBackdrop(action = ZanaSheetAction("Show 3 customers", onClick = {})) { FilterRows() }
        }
        captureLightAndDark("sheet__details") { SheetOverBackdrop(action = null) { FilterRows() } }
        captureLightAndDark("sheet__action-disabled") {
            SheetOverBackdrop(action = ZanaSheetAction("Show 3 customers", onClick = {}, enabled = false)) {
                FilterRows()
            }
        }
        assertRecorded("sheet__filter", "sheet__details", "sheet__action-disabled")
    }

    @Test
    fun recordsMenuStates() {
        captureLightAndDark("menu__account") {
            Box(Modifier.padding(ZanaSpace.l)) {
                Surface(
                    shape = ZanaShapes.medium,
                    color = ZanaTheme.colors.paper,
                    border = BorderStroke(1.dp, ZanaTheme.colors.line),
                ) {
                    Column {
                        ZanaMenuRow(ZanaMenuItem("Your profile", onClick = {}, icon = Icons.Filled.Person), {})
                        ZanaMenuRow(ZanaMenuItem("Archive", onClick = {}, enabled = false), {})
                        ZanaMenuSeparator()
                        ZanaMenuRow(
                            ZanaMenuItem(
                                "Sign out",
                                onClick = {},
                                icon = Icons.AutoMirrored.Filled.Logout,
                                destructive = true,
                            ),
                            {},
                        )
                    }
                }
            }
        }
        assertRecorded("menu__account")
    }

    private fun assertRecorded(vararg names: String) {
        for (name in names) {
            for (theme in listOf("light", "dark")) {
                assertTrue(File("src/test/screenshots/${name}__${theme}__phone.png").exists())
            }
        }
    }
}

@Composable
private fun SheetOverBackdrop(
    action: ZanaSheetAction?,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxWidth().height(SCENE_HEIGHT).background(ZanaTheme.colors.surface)) {
        Text("Customers", modifier = Modifier.padding(ZanaSpace.l))
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = SCRIM_ALPHA)))
        Surface(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            shape = RoundedCornerShape(topStart = ZanaRadius.sheet, topEnd = ZanaRadius.sheet),
            color = ZanaTheme.colors.paper,
        ) {
            ZanaSheetPanel("Filter customers", "Close", onClose = {}, action = action, content = content)
        }
    }
}

@Composable
private fun FilterRows() {
    repeat(2) { index ->
        Surface(shape = ZanaShapes.large, color = ZanaTheme.colors.surface2, modifier = Modifier.fillMaxWidth()) {
            val label = if (index == 0) "Owes is more than KES 1,000" else "Group is any of Retail, Wholesale"
            Text(label, modifier = Modifier.padding(ZanaSpace.m))
        }
    }
}

private val SCENE_HEIGHT = 560.dp
