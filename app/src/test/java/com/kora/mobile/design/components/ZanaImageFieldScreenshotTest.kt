package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BrushPainter
import androidx.compose.ui.graphics.painter.Painter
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

/** Records the five states of the image field, light and dark. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaImageFieldScreenshotTest {
    private val photo: Painter =
        BrushPainter(Brush.linearGradient(listOf(Color(0xFFFFE8C2), Color(0xFFE0E8FF))))

    private val texts =
        ZanaImageTexts(
            choose = "Choose a photo",
            takePhoto = "Take one",
            replace = "Replace",
            remove = "Remove",
            retry = "Try again",
            uploading = "Uploading photo",
            failedTitle = "Photo not added",
            offlineTitle = "You're offline",
            offlineMessage = "Add the photo when you're back online.",
            imageDescription = "Photo",
        )

    @Composable
    private fun Field(state: ZanaImageState) {
        Column(Modifier.padding(ZanaSpace.l)) {
            ZanaImageField(
                state = state,
                label = "Product photo",
                texts = texts,
                onPick = {},
                onTakePhoto = {},
                onRemove = {},
                onRetry = {},
                hint = "JPG, PNG or WebP, up to 10 MB.",
            )
        }
    }

    @Test
    fun recordsImageFieldStates() {
        val states =
            mapOf(
                "empty" to ZanaImageState.Empty,
                "uploading" to ZanaImageState.Uploading(0.4f, photo),
                "done" to ZanaImageState.Done(photo, "unga-2kg.jpg"),
                "failed" to ZanaImageState.Failed("That file is too large to upload."),
                "offline" to ZanaImageState.Offline,
            )
        for ((name, state) in states) {
            captureLightAndDark("image-field__$name") {
                CompositionLocalProvider(LocalStaticSpinner provides true) { Field(state) }
            }
        }
        for (name in states.keys) {
            for (theme in listOf("light", "dark")) {
                assertTrue(File("src/test/screenshots/image-field__${name}__${theme}__phone.png").exists())
            }
        }
    }
}
