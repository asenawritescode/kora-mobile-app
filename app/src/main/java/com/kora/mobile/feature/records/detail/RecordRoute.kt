package com.kora.mobile.feature.records.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kora.mobile.data.SessionState
import com.kora.mobile.data.records.RecordRepository
import com.kora.mobile.di.LocalAppContainer
import com.kora.mobile.di.factoryOf
import com.kora.mobile.domain.Currency
import com.kora.mobile.feature.records.CurrencySupplier

/**
 * The record [name] of type [type] for the signed-in workspace. [repository] is the app's record repository (the
 * frame passes it). [onEdit] runs from the top bar's Edit button, which shows only when the person may edit.
 * [onOpen] opens the record a linked value names.
 * Draws nothing while no one is signed in.
 */
@Composable
fun RecordRoute(
    type: String,
    name: String,
    repository: RecordRepository,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onOpen: (type: String, name: String) -> Unit = { _, _ -> },
) {
    val container = LocalAppContainer.current
    val session by container.session.state.collectAsStateWithLifecycle()
    val scope = (session as? SessionState.SignedIn)?.scope ?: return
    val viewModel: RecordViewModel =
        viewModel(
            key = "${scope.key}|$type|$name",
            factory =
                factoryOf {
                    val currency = CurrencySupplier { container.currency.currency(scope) ?: Currency.PLAIN }
                    RecordViewModel(scope, type, name, repository, currency)
                },
        )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions =
        remember(viewModel, onEdit, onBack, onOpen) {
            RecordActions(onEdit, viewModel::retry, onBack) { onOpen(it.type, it.name) }
        }
    RecordScreen(state = state, signedInAs = scope.userId, actions = actions, modifier = modifier)
}
