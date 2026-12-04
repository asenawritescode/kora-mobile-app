package com.kora.mobile.frame

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import com.kora.mobile.di.LocalAppContainer
import com.kora.mobile.feature.records.RecordPageRoute
import com.kora.mobile.feature.records.detail.RecordRoute
import com.kora.mobile.feature.records.form.RecordFormPage
import com.kora.mobile.navigation.Page
import com.kora.mobile.navigation.Record
import com.kora.mobile.navigation.RecordForm
import kotlinx.coroutines.flow.update

/** A page of the workspace: its list of records, or the "not on the phone yet" state. A row opens the record. */
@Composable
internal fun PageDestination(
    page: Page,
    navController: NavHostController,
) {
    RecordPageRoute(
        route = page.route,
        repository = LocalAppContainer.current.records,
        onOpen = { type, name -> navController.navigate(Record(type, name)) },
        onNew = { type -> navController.navigate(RecordForm(type)) },
        onBack = { navController.popBackStack() },
    )
}

/** One record. Edit opens its form; a linked value opens the record it names. */
@Composable
internal fun RecordDestination(
    record: Record,
    navController: NavHostController,
) {
    RecordRoute(
        type = record.type,
        name = record.name,
        repository = LocalAppContainer.current.records,
        onEdit = { navController.navigate(RecordForm(record.type, record.name)) },
        onBack = { navController.popBackStack() },
        onOpen = { type, name -> navController.navigate(Record(type, name)) },
    )
}

/**
 * The create or edit form. A saved record replaces the form with its page (and, after an edit, the page it was
 * opened from, so the record is read again), and tells the open lists to reload.
 */
@Composable
internal fun RecordFormDestination(
    form: RecordForm,
    navController: NavHostController,
) {
    val container = LocalAppContainer.current
    RecordFormPage(
        type = form.type,
        name = form.name,
        onSaved = { saved ->
            container.recordSaves.update { it + 1 }
            navController.navigate(Record(form.type, saved)) {
                if (form.name == null) {
                    popUpTo<RecordForm> { inclusive = true }
                } else {
                    popUpTo<Record> { inclusive = true }
                }
            }
        },
        onClose = { navController.popBackStack() },
    )
}
