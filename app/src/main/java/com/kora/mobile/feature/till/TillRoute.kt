package com.kora.mobile.feature.till

import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kora.mobile.R
import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.data.OperationNumberReserver
import com.kora.mobile.data.SessionState
import com.kora.mobile.data.SessionUser
import com.kora.mobile.data.textOrNull
import com.kora.mobile.design.components.ZanaSnackbarState
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.di.AppContainer
import com.kora.mobile.di.LocalAppContainer
import com.kora.mobile.di.factoryOf
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.NavigationModel
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.SaleInputs
import com.kora.mobile.domain.till.TillContract
import com.kora.mobile.domain.till.TillContractResolver
import com.kora.mobile.domain.till.TillContractResult
import com.kora.mobile.domain.till.code
import com.kora.mobile.feature.states.LoadErrorPage
import kotlinx.coroutines.launch
import org.json.JSONObject

/** The sale input that names where stock is counted; the page maps it from a session field. */
private const val LOCATION_INPUT = "location"

private const val LOG_TAG = "ZanaTill"
private const val STEP_CATALOG = "catalog"
private const val STEP_MANIFEST = "manifest"
private const val STEP_CURRENCY = "currency"

/** What the till route reads before it can draw: the published catalogue, the page contract and the money. */
private sealed interface TillSetup {
    data object Loading : TillSetup

    /** [detail] says what failed: the first contract problem's code, or the step and status/kind of a failed call. */
    data class Failed(
        val detail: String?,
    ) : TillSetup

    data class Ready(
        val catalog: EngineApplicationCatalog,
        val contract: TillContract,
        val currency: Currency,
    ) : TillSetup
}

private suspend fun loadSetup(
    container: AppContainer,
    scope: Scope,
    route: String,
): TillSetup {
    var step = STEP_CATALOG
    return try {
        val catalog = container.workspace.publishedCatalog(scope)
        step = STEP_MANIFEST
        val manifestRoute = NavigationModel.manifestRoute(route)
        Log.w(LOG_TAG, "manifest route=$manifestRoute (navigation route=$route)")
        val manifest = container.workspace.pageManifest(scope, manifestRoute)
        when (val resolved = TillContractResolver.resolve(manifest, catalog)) {
            is TillContractResult.Resolved -> {
                resolved.skipped.forEach { Log.w(LOG_TAG, "hidden: $it") }
                step = STEP_CURRENCY
                TillSetup.Ready(catalog, resolved.contract, container.currencySource.formatting(scope))
            }
            is TillContractResult.Unresolved -> {
                resolved.problems.forEach { Log.w(LOG_TAG, "unresolved: $it") }
                TillSetup.Failed(resolved.problems.firstOrNull()?.code)
            }
        }
    } catch (error: KoraError) {
        Log.w(LOG_TAG, "$step failed: ${error.code}")
        TillSetup.Failed("$step ${error.status ?: error.code}")
    } catch (error: IllegalArgumentException) {
        Log.w(LOG_TAG, "$step answer not understood: ${error.message}")
        TillSetup.Failed("$step invalid")
    }
}

/** How the till leaves ([onBack]) and, when the frame knows it, the [connection] its header chip shows. */
private data class TillLinks(
    val onBack: () -> Unit,
    val connection: TillConnection?,
)

/**
 * The till for the register page at [route]: opens the session first (or shows only the open-till step), then the
 * sale screen. [onBack] leaves the till. Draws nothing while no one is signed in. A non-null [connection] (the
 * frame's connection state) decides the header chip; null leaves it to what the till itself saw.
 */
@Composable
fun TillRoute(
    route: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    connection: TillConnection? = null,
) {
    val container = LocalAppContainer.current
    val session by container.session.state.collectAsStateWithLifecycle()
    val signedIn = session as? SessionState.SignedIn ?: return
    var attempt by remember { mutableIntStateOf(0) }
    var setup by remember(signedIn.scope.key, route, attempt) { mutableStateOf<TillSetup>(TillSetup.Loading) }
    LaunchedEffect(signedIn.scope.key, route, attempt) {
        setup = loadSetup(container, signedIn.scope, route)
    }
    when (val ready = setup) {
        TillSetup.Loading ->
            Box(modifier.fillMaxSize().padding(ZanaSpace.xl), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.till_open_checking),
                    style = ZanaTheme.type.body,
                    color = ZanaTheme.colors.ink2,
                )
            }
        is TillSetup.Failed -> {
            val base = stringResource(R.string.till_setup_check_code)
            LoadErrorPage(ready.detail?.let { "$base · $it" } ?: base, { attempt++ }, modifier)
        }
        is TillSetup.Ready ->
            ReadyTill(container, signedIn.scope, signedIn.user, route, ready, TillLinks(onBack, connection), modifier)
    }
}

@Composable
private fun ReadyTill(
    container: AppContainer,
    scope: Scope,
    user: SessionUser,
    route: String,
    ready: TillSetup.Ready,
    links: TillLinks,
    modifier: Modifier,
) {
    val toasts = remember { ZanaSnackbarState() }
    val coroutines = rememberCoroutineScope()
    val key = "${scope.key}|$route"
    val gate: SessionGateViewModel =
        viewModel(
            key = "gate|$key",
            factory =
                factoryOf {
                    val source = RepositoryTillOpening(container.till, scope, ready.catalog, ready.contract)
                    val contract = ready.contract
                    val setup =
                        OpeningSetup(
                            open = contract.operations.open,
                            lastCloseInputs = contract.lastClose?.inputs.orEmpty(),
                            currency = ready.currency,
                            cashierName = user.fullName.ifBlank { user.name },
                        )
                    SessionGateViewModel(source, setup)
                },
        )
    Box(modifier.fillMaxSize()) {
        val onNotice: (String) -> Unit = { text -> coroutines.launch { toasts.show(text) } }
        SessionGate(gate, onLeave = links.onBack, onNotice = onNotice) { session ->
            TillWithSession(container, scope, ready, session, toasts, links)
        }
    }
}

@Composable
private fun TillWithSession(
    container: AppContainer,
    scope: Scope,
    ready: TillSetup.Ready,
    session: JSONObject,
    toasts: ZanaSnackbarState,
    links: TillLinks,
) {
    val onBack = links.onBack
    val contract = ready.contract
    val reserve = contract.operations.reserveNumbers
    val reserveInputs = reserve?.inputs?.keys.orEmpty()
    val tillField = reserveInputs.singleOrNull()?.let(contract.saleContext::get)
    val till = tillField?.let { session.textOrNull(it) }.orEmpty()
    val viewModel: TillViewModel =
        viewModel(
            key = "till|${scope.key}|$till",
            factory =
                factoryOf {
                    val desk = RepositoryTillDesk(container.till, scope, ready.catalog, contract)
                    val reserver =
                        contract.operations.reserveNumbers?.let {
                            OperationNumberReserver.of(container.till, scope, ready.catalog, it)
                        }
                    val numbers = StoreSaleNumbers(container.saleNumbers, scope, till, reserver)
                    val inputs = SaleInputs(ready.catalog, contract.operations.recordSale, contract.saleContext)
                    val location = contract.saleContext[LOCATION_INPUT]
                    val parts =
                        TillParts(
                            currency = ready.currency,
                            session = session,
                            inputs = inputs,
                            recordSale = contract.operations.recordSale,
                            holdSale = contract.operations.holdSale,
                            bindings = contract.finderBindings,
                            locationField = location,
                        )
                    TillViewModel(desk, numbers, parts)
                },
        )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions =
        remember(viewModel, onBack) {
            TillActions(
                finder =
                    FinderActions(
                        onQueryChange = viewModel::onQueryChange,
                        onTabChange = viewModel::onTabChange,
                        onAdd = viewModel::onAdd,
                        onOpenCategory = viewModel::onOpenCategory,
                        onAllCategories = viewModel::onAllCategories,
                        onShowMore = viewModel::onShowMore,
                        onToggleInStock = viewModel::onToggleInStock,
                        onUseSuggestion = viewModel::onUseSuggestion,
                    ),
                onReview = viewModel::onReview,
                onCloseSheet = viewModel::onCloseSheet,
                onHold = viewModel::onHold,
                onSetQuantity = viewModel::onSetQuantity,
                onRemove = viewModel::onRemove,
                onTakePayment = viewModel::onTakePayment,
                onCashGiven = viewModel::onCashGiven,
                onTakeCash = viewModel::onTakeCash,
                onNewSale = viewModel::onNewSale,
                onRetry = viewModel::load,
                onMessageShown = viewModel::onMessageShown,
                onBack = onBack,
            )
        }
    TillScreen(links.connection?.let { state.copy(connection = it) } ?: state, actions, toasts)
}
