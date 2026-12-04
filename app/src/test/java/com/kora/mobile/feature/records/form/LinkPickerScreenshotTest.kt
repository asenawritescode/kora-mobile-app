package com.kora.mobile.feature.records.form

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import com.kora.mobile.data.records.LinkOption
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.components.ZanaFieldMarker
import com.kora.mobile.design.components.ZanaSheetPanel
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.domain.model.FieldSchema
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The picker's sheet in its states, drawn inline (the capture cannot reach a sheet's own window). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class LinkPickerScreenshotTest {
    private val field = FieldSchema("currency", "Currency", "Link", options = "Currency")
    private val options =
        listOf(
            LinkOption("CURR-0001", "KES"),
            LinkOption("CURR-0002", "USD"),
            LinkOption("CURR-0003", "TZS"),
        )

    private fun sheet(
        name: String,
        state: LinkPickerState,
        canClear: Boolean = false,
    ) {
        captureLightAndDark("link-picker__$name") {
            ZanaSheetPanel(title = field.label, closeLabel = "Close the search", onClose = {}) {
                LinkPickerBody(field, state, canClear, {}, {})
            }
        }
    }

    @Test fun open() = sheet("open", LinkPickerState(options = options, status = LinkStatus.Ready), canClear = true)

    @Test fun search() = sheet("search", LinkPickerState("us", options.subList(1, 2), LinkStatus.Ready))

    @Test fun none() = sheet("none", LinkPickerState("zzz", emptyList(), LinkStatus.Ready))

    @Test fun offline() = sheet("offline", LinkPickerState(status = LinkStatus.Offline))

    @Test fun closedFieldShowsTheChosenLabel() {
        captureLightAndDark("link-picker__field") {
            Column(Modifier.padding(ZanaSpace.l)) {
                val hint = "Leave empty for the base currency."
                val look = FieldLook(null, true, ZanaFieldMarker.Optional, hint, false)
                LinkPickerField(field, "KES", look, LinkPickerState(), {}, false, {}, {})
            }
        }
    }
}
