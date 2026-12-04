package com.kora.mobile.design

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.github.takahirom.roborazzi.captureRoboImage
import com.kora.mobile.design.theme.ZanaTheme
import org.robolectric.RuntimeEnvironment

/** Phone frame of the design boards: 390 px wide at 1x, the size of the phone shots in the design export. */
const val PHONE_QUALIFIERS = "w390dp-h844dp-mdpi"

/**
 * Captures [content] in light and dark at phone width.
 *
 * Writes `app/src/test/screenshots/<name>__light__phone.png` and `…__dark__phone.png`.
 * The test class must use `@RunWith(RobolectricTestRunner::class)`,
 * `@GraphicsMode(GraphicsMode.Mode.NATIVE)` and `@Config(qualifiers = PHONE_QUALIFIERS)`.
 * [name] is `<component>__<state>`, for example `button__primary-busy`.
 */
fun captureLightAndDark(name: String, content: @Composable () -> Unit) {
    for (dark in listOf(false, true)) {
        RuntimeEnvironment.setQualifiers(if (dark) "+night" else "+notnight")
        val theme = if (dark) "dark" else "light"
        captureRoboImage(filePath = "src/test/screenshots/${name}__${theme}__phone.png") {
            ZanaTheme(dark = dark) {
                Surface(modifier = Modifier.fillMaxWidth(), content = content)
            }
        }
    }
}
