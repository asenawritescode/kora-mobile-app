package com.kora.mobile.feature.records.form

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kora.mobile.domain.Currency

/**
 * The create ([name] null) and edit ([name] set) page of a record type, the entry point other pages open.
 * [onSaved] gets the record's name once it is saved; [onClose] leaves the page (the page asks first when typed
 * changes would be lost). [slots] carries the table and image controls; the link control is built here.
 */
@Composable
fun RecordFormRoute(
    target: FormTarget,
    services: FormServices,
    onSaved: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    slots: FieldSlots = FieldSlots(),
    currency: Currency = Currency.PLAIN,
) {
    val viewModel: RecordFormViewModel =
        viewModel(
            key = "record-form|${target.scope.key}|${target.type}|${target.name.orEmpty()}",
            factory =
                viewModelFactory {
                    initializer { RecordFormViewModel(target, services, createSavedStateHandle()) }
                },
        )
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.savedName.collect(onSaved) }
    val wired =
        remember(slots, services.links, viewModel) {
            slots.copy(link = linkSlot(services.links, viewModel::onLinkPicked))
        }
    val actions =
        remember(viewModel, onClose) {
            RecordFormActions(viewModel::onChange, viewModel::save, viewModel::reload, viewModel::load, onClose)
        }
    RecordFormScreen(state, actions, wired, modifier, currency)
}
