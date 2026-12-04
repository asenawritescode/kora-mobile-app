package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.theme.ZanaSpace
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaRecordCardScreenshotTest {
    private val facts = listOf("Paid to" to "Fixture Supplier", "Date" to "4 Dec 2026", "Amount" to "KES 1,300")

    @Composable
    private fun Stack(content: @Composable () -> Unit) =
        Column(Modifier.padding(ZanaSpace.l), verticalArrangement = Arrangement.spacedBy(ZanaSpace.s)) { content() }

    @Test
    fun recordsDefault() =
        captureLightAndDark("record-card__default") {
            Stack {
                ZanaRecordCard(title = "Electricity token", lines = facts, onClick = {})
                ZanaRecordCard(title = "Monthly rent", lines = facts.take(2), onClick = {})
            }
        }

    @Test
    fun recordsLongText() =
        captureLightAndDark("record-card__long") {
            Stack {
                ZanaRecordCard(
                    title = "Wholesale delivery of mixed dry goods for the Kisumu road branch, second batch",
                    lines =
                        listOf(
                            "Paid to" to "Fixture Supplier of Imported Household Goods and Packaging Ltd",
                            "Amount" to "KES 1,234,567.89",
                        ),
                    onClick = {},
                )
            }
        }

    @Test
    fun recordsBadgeAndMarker() =
        captureLightAndDark("record-card__badge") {
            Stack {
                ZanaRecordCard(
                    title = "Grace Wanjiku",
                    lines = listOf("Owes" to "KES 2,728"),
                    onClick = {},
                    badge = ZanaRecordBadge("Owes", ZanaBadgeTone.Warning),
                )
                ZanaRecordCard(
                    title = "Peter Mwangi",
                    lines = listOf("Owes" to "KES 0"),
                    onClick = {},
                    badge = ZanaRecordBadge("Paid", ZanaBadgeTone.Success),
                    marker = ZanaRecordMarker(ZanaSyncState.Waiting, "Waiting"),
                )
            }
        }

    @Test
    fun recordsLargestFontScale() =
        captureLightAndDark("record-card__largest") {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                Stack {
                    ZanaRecordCard(
                        title = "Electricity token",
                        lines = listOf("Paid to" to "Fixture Supplier", "Amount" to "KES 1,234,567.89"),
                        onClick = {},
                        badge = ZanaRecordBadge("Owes", ZanaBadgeTone.Warning),
                    )
                }
            }
        }
}
