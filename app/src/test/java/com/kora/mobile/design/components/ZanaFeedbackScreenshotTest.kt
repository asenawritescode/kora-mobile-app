package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
class ZanaFeedbackScreenshotTest {
    @Test
    fun skeletonTableRows() {
        captureLightAndDark("skeleton__table-rows") {
            Column(
                modifier = Modifier.fillMaxWidth().padding(ZanaSpace.l),
                verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
            ) {
                repeat(4) { index ->
                    ZanaSkeleton(
                        label = "Loading sales",
                        modifier = Modifier.fillMaxWidth(if (index % 2 == 0) 0.7f else 0.45f).height(ZanaSpace.l),
                        animated = false,
                    )
                }
            }
        }
    }

    @Test
    fun emptyStateEveryKind() {
        for (kind in ZanaEmptyKind.entries) {
            captureLightAndDark("empty__${kind.name.lowercase()}") {
                Column(modifier = Modifier.fillMaxWidth().padding(ZanaSpace.l)) {
                    ZanaEmptyState(
                        kind = kind,
                        title = "Nothing here yet",
                        text = "Records you add show here as a list you can sort and filter.",
                        actionLabel = "New supplier",
                        onAction = {},
                    )
                }
            }
        }
    }

    @Test
    fun progressInstalling() {
        captureLightAndDark("progress__installing") {
            Column(modifier = Modifier.fillMaxWidth().padding(ZanaSpace.l)) {
                ZanaProgress(
                    progress = 0.4f,
                    label = "Installing Buying module",
                    animated = false,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}
