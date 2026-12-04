package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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

/** Records every state of the select, radio and combobox specs, light and dark. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaPickersScreenshotTest {
    @Test
    fun recordsSelectStates() {
        captureLightAndDark("select__closed-states") {
            Stack {
                ZanaSelect(Roles, "cashier", {}, "Role", Texts, hint = "What this person can do")
                ZanaSelect(
                    Roles,
                    null,
                    {},
                    "Role",
                    Texts,
                    marker = ZanaFieldMarker.Required,
                    placeholder = "Choose a role",
                )
                ZanaSelect(Roles, null, {}, "Role", Texts, error = "Choose a role.")
                ZanaSelect(Roles, "owner", {}, "Role", Texts, enabled = false)
            }
        }
        captureLightAndDark("select__menu-rows") {
            Stack {
                Roles.forEach { SelectMenuRow(it, it.id == "cashier") {} }
            }
        }
        captureLightAndDark("select__long-list-sheet") {
            SheetOver { SelectListBody(Cities, "c3", Texts) {} }
        }
        assertRecorded("select__closed-states", "select__menu-rows", "select__long-list-sheet")
    }

    @Test
    fun recordsRadioStates() {
        captureLightAndDark("radio__stacked") {
            Stack {
                ZanaRadioGroup("When a phone number is already in Zana", Duplicates, "skip", {})
                ZanaRadioGroup(
                    "Paid by",
                    Duplicates,
                    null,
                    {},
                    marker = ZanaFieldMarker.Required,
                    error = "Choose one.",
                )
            }
        }
        assertRecorded("radio__stacked")
    }

    @Test
    fun recordsComboboxStates() {
        captureLightAndDark("combobox__closed") {
            Stack {
                ZanaCombobox(People, People[0], {}, "", {}, "Customer", ComboTexts, hint = "Search by name or phone")
                ZanaCombobox(People, null, {}, "", {}, "Customer", ComboTexts, placeholder = "Name or phone")
            }
        }
        captureLightAndDark("combobox__open-with-results") {
            SheetOver { ComboboxBody(People, "p1", "an", {}, ComboTexts, AddNew) {} }
        }
        captureLightAndDark("combobox__no-match-add-new") {
            SheetOver { ComboboxBody(emptyList(), null, "Jo Kamau", {}, ComboTexts, AddNew) {} }
        }
        captureLightAndDark("combobox__no-match") {
            SheetOver { ComboboxBody(emptyList(), null, "Jo Kamau", {}, ComboTexts, null) {} }
        }
        assertRecorded(
            "combobox__closed",
            "combobox__open-with-results",
            "combobox__no-match-add-new",
            "combobox__no-match",
        )
    }

    @Composable
    private fun Stack(content: @Composable () -> Unit) {
        Column(Modifier.padding(ZanaSpace.l), verticalArrangement = Arrangement.spacedBy(ZanaSpace.l)) { content() }
    }

    @Composable
    private fun SheetOver(body: @Composable ColumnScope.() -> Unit) {
        Box(Modifier.fillMaxWidth()) { ZanaSheetPanel("Customer", "Close", {}, content = body) }
    }

    private fun assertRecorded(vararg names: String) {
        for (name in names) {
            for (theme in listOf("light", "dark")) {
                assertTrue(File("src/test/screenshots/${name}__${theme}__phone.png").exists())
            }
        }
    }
}

internal val Roles =
    listOf(ZanaOption("owner", "Owner"), ZanaOption("manager", "Manager"), ZanaOption("cashier", "Cashier"))
internal val Texts = ZanaListTexts(closeLabel = "Close", searchLabel = "Search", noMatch = "Nothing matches")
internal val Cities =
    listOf("Nairobi", "Mombasa", "Kisumu", "Nakuru", "Eldoret", "Thika", "Malindi", "Kitale", "Garissa")
        .mapIndexed { i, name -> ZanaOption("c$i", name) }
internal val Duplicates = listOf(ZanaOption("skip", "Skip the row"), ZanaOption("update", "Update the customer"))
internal val People =
    listOf(
        ZanaComboboxItem("p1", "Grace Wanjiku", "0712 345 678", "C-0041"),
        ZanaComboboxItem("p2", "Peter Mwangi", "0722 111 222", "C-0042"),
        ZanaComboboxItem("p3", "Anne Njeri", "0733 987 654", "C-0107"),
    )
internal val ComboTexts =
    ZanaComboboxTexts("Customer", "Close", "Search customers", "Name or phone", "No customer matches")
internal val AddNew = ZanaComboboxAddNew("Add \"Jo Kamau\" as a new customer") {}
