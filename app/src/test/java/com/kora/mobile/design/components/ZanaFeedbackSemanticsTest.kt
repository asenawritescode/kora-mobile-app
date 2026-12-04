package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.theme.ZanaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaFeedbackSemanticsTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun skeletonIsAnnouncedPoliteWithItsLabel() {
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaSkeleton(label = "Loading sales", animated = false)
            }
        }
        rule
            .onNodeWithContentDescription("Loading sales")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun emptyStateActionIsAtLeastTouchSizeForEveryKind() {
        rule.setContent {
            ZanaTheme(dark = false) {
                Column {
                    for (kind in ZanaEmptyKind.entries) {
                        ZanaEmptyState(
                            kind = kind,
                            title = "No customers match these filters",
                            text = "Clear the filters to see everyone.",
                            actionLabel = "Clear filters",
                            onAction = {},
                        )
                    }
                }
            }
        }
        rule.onAllNodesWithText("Clear filters").assertCountEquals(ZanaEmptyKind.entries.size)
        for (index in ZanaEmptyKind.entries.indices) {
            rule.onAllNodesWithText("Clear filters")[index].assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun progressExposesLabelAndValue() {
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaProgress(progress = 0.4f, label = "Installing Buying module", animated = false)
            }
        }
        rule
            .onNodeWithContentDescription("Installing Buying module")
            .assertExists()
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ProgressBarRangeInfo,
                    ProgressBarRangeInfo(0.4f, 0f..1f),
                ),
            )
    }

    @Test
    fun progressClampsOutOfRangeValues() {
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaProgress(progress = 1.7f, label = "Importing", animated = false)
            }
        }
        rule
            .onNodeWithContentDescription("Importing")
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ProgressBarRangeInfo,
                    ProgressBarRangeInfo(1f, 0f..1f),
                ),
            )
    }
}
