package com.kora.mobile.feature.till

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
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
import java.time.Clock

/** The sale input that names where stock is counted; the page maps it from a session field. */
private const val LOCATION_INPUT = "location"

private const val LOG_TAG = "ZanaTill"
private const val STEP_CATALOG = "catalog"
private const val STEP_MANIFEST = "manifest"
private const val STEP_CURRENCY = "currency"

/** What the till route reads before it can draw: the published catalogue, the page contract and the money. */
internal sealed interface TillSetup {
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
    /** Asks the session gate again, which shows the open-till step once the till is closed. */
    val onOpenTill: () -> Unit = {},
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
    val cashierName = user.fullName.ifBlank { user.name }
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
                            cashierName = cashierName,
                        )
                    SessionGateViewModel(source, setup)
                },
        )
    Box(modifier.fillMaxSize()) {
        val onNotice: (String) -> Unit = { text -> coroutines.launch { toasts.show(text) } }
        SessionGate(gate, onLeave = links.onBack, onNotice = onNotice) { session ->
            TillWithSession(container, scope, ready, session, cashierName, toasts, links.copy(onOpenTill = gate::load))
        }
    }
}

@Composable
private fun TillWithSession(
    container: AppContainer,
    scope: Scope,
    ready: TillSetup.Ready,
    session: JSONObject,
    cashierName: String,
    toasts: ZanaSnackbarState,
    links: TillLinks,
) {
    val onBack = links.onBack
    val contract = ready.contract
    val swapName = stringResource(R.string.held_swap_name, "%s")
    val reserve = contract.operations.reserveNumbers
    val reserveInputs = reserve?.inputs?.keys.orEmpty()
    val tillField = reserveInputs.singleOrNull()?.let(contract.saleContext::get)
    val till = tillField?.let { session.textOrNull(it) }.orEmpty()
    val viewModel: TillViewModel =
        viewModel(
            key = "till|${scope.key}|$till",
            factory =
                viewModelFactory {
                    initializer {
                        val inputs = SaleInputs(ready.catalog, contract.operations.recordSale, contract.saleContext)
                        val desk = RepositoryTillDesk(container.till, scope, ready.catalog, contract, session, inputs)
                        val reserver =
                            contract.operations.reserveNumbers?.let {
                                OperationNumberReserver.of(container.till, scope, ready.catalog, it)
                            }
                        val numbers = StoreSaleNumbers(container.saleNumbers, scope, till, reserver)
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
                                cashier = cashierName,
                                swapName = swapName,
                            )
                        TillViewModel(desk, numbers, parts, saved = createSavedStateHandle())
                    }
                },
        )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val options = remember(contract, session) { cashOptions(contract.operations, contract.saleContext, session) }
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var cashOpen by rememberSaveable { mutableStateOf(false) }
    var refundOpen by rememberSaveable { mutableStateOf(false) }
    var waitingOpen by rememberSaveable { mutableStateOf(false) }
    val queue by rememberQueueState(scope)
    var shiftScreen by rememberSaveable { mutableStateOf<ShiftScreen?>(null) }
    val connection = links.connection ?: state.connection
    val heldModel = heldSalesModel(container, scope, ready, session, viewModel, till)
    val held = heldUi(heldModel)
    val refund = remember(ready) { RefundContract.resolve(ready.catalog, contract) }
    val handled =
        setOfNotNull(
            TillMenuItem.Cash,
            TillMenuItem.Held.takeIf { heldModel != null },
            TillMenuItem.Refund.takeIf { refund != null },
            TillMenuItem.Waiting.takeIf { queue.unsent > 0 },
            TillMenuItem.Report,
            TillMenuItem.Close,
        )
    val menuItems = tillMenuItems(contract, options.isNotEmpty(), handled)
    val openMenu: (() -> Unit)? = if (menuItems.isNotEmpty()) ({ menuOpen = true }) else null
    val actions =
        remember(viewModel, heldModel, onBack, menuItems.isEmpty()) {
            TillActions(
                finder =
                    FinderActions(
                        onQueryChange = viewModel::onQueryChange,
                        onFilterChange = viewModel::onFilterChange,
                        onAdd = viewModel::onAdd,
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
                onMenu = openMenu,
                onOpenHeld = {
                    viewModel.onCloseSheet()
                    heldModel?.onOpen()
                },
            )
        }
    val shift = shiftScreen
    if (shift != null) {
        val exits = CloseExits(onCancel = { shiftScreen = null }, onOpenTill = links.onOpenTill, onLeave = onBack)
        ShiftScreenRoute(shift, ShiftContext(container, scope, ready, session, till, cashierName), connection, exits)
    } else if (refundOpen && refund != null) {
        BackHandler { refundOpen = false }
        RefundRoute(
            container = container,
            scope = scope,
            catalog = ready.catalog,
            refund = refund,
            session = session,
            currency = ready.currency,
            onBack = { refundOpen = false },
            connection = links.connection,
        )
    } else if (cashOpen && options.isNotEmpty()) {
        CashPage(container, scope, ready, till, options, connection, toasts) { cashOpen = false }
    } else {
        val shown = links.connection?.let { state.copy(connection = it) } ?: state
        TillScreen(shown, actions, toasts, held = held)
    }
    val menuActions =
        TillMenuActions(
            onDismiss = { menuOpen = false },
            onCash = {
                menuOpen = false
                cashOpen = true
            },
            onRefund = {
                menuOpen = false
                refundOpen = true
            },
            onHeld = {
                menuOpen = false
                viewModel.onCloseSheet()
                heldModel?.onOpen()
            },
            onWaiting = {
                menuOpen = false
                waitingOpen = true
            },
            onReport = {
                menuOpen = false
                shiftScreen = ShiftScreen.Report
            },
            onClose = {
                menuOpen = false
                shiftScreen = ShiftScreen.Close
            },
        )
    val summary = MenuSummaryInputs(session, cashierName, ready.currency)
    val counts = MenuCounts(held?.state?.count, queue.unsent, state.sale.lines.isNotEmpty())
    MenuHost(menuOpen, summary, menuItems, menuActions, counts)
    if (waitingOpen) WaitingSalesRoute(scope) { waitingOpen = false }
}

/** What the till menu's shift summary is read from. */
private class MenuSummaryInputs(
    val session: JSONObject,
    val cashierName: String,
    val currency: Currency,
)

/** What the menu rows show: held sales, waiting sales, and whether closing is blocked by an open sale. */
private class MenuCounts(
    val held: Int?,
    val waiting: Int,
    val closeBlocked: Boolean,
)

/** The till menu sheet, drawn only while [open]; "Close till" is blocked while a sale has lines. */
@Composable
private fun MenuHost(
    open: Boolean,
    inputs: MenuSummaryInputs,
    items: List<TillMenuItem>,
    actions: TillMenuActions,
    counts: MenuCounts,
) {
    if (!open) return
    val summary = tillMenuSummary(inputs.session, inputs.cashierName, inputs.currency, Clock.systemDefaultZone())
    TillMenu(summary, items, actions, counts.held, counts.waiting, counts.closeBlocked)
}

/** The cash in and out step with the till header above it; back or a recorded movement returns to the till. */
@Composable
private fun CashPage(
    container: AppContainer,
    scope: Scope,
    ready: TillSetup.Ready,
    till: String,
    options: List<CashOption>,
    connection: TillConnection,
    toasts: ZanaSnackbarState,
    onClose: () -> Unit,
) {
    val viewModel: CashMovementViewModel =
        viewModel(
            key = "cash|${scope.key}|$till",
            factory =
                factoryOf {
                    CashMovementViewModel(
                        RepositoryCashDrawer(container.till, scope, ready.catalog),
                        options,
                        ready.currency,
                        approvalPartsOf(container.till, scope, ready.catalog, ready.contract, options),
                    )
                },
        )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recorded = state.recorded?.let { recordedText(it, ready.currency) }
    LaunchedEffect(recorded) {
        if (recorded != null) {
            viewModel.onRecordedShown()
            onClose()
            toasts.show(recorded)
        }
    }
    BackHandler(onBack = onClose)
    LaunchedEffect(viewModel) {
        viewModel.onRefresh()
        newestNotice(container.notifications, scope).collect(viewModel::onNotice)
    }
    val actions =
        remember(viewModel, onClose) {
            CashMovementActions(
                onBack = onClose,
                onDirection = viewModel::onDirection,
                onAmount = viewModel::onAmount,
                onReason = viewModel::onReason,
                onNote = viewModel::onNote,
                onRecord = viewModel::onRecord,
                onAsk = viewModel::onAsk,
                onCancelRequest = viewModel::onCancelRequest,
                onRefresh = viewModel::onRefresh,
            )
        }
    Column(Modifier.fillMaxSize().background(ZanaTheme.colors.paper)) {
        TillHeader(connection = connection, onBack = onClose)
        CashMovement(state, actions, Modifier.weight(1f))
    }
}

/** The held list's view model, or null when the Engine publishes no held list (or its lines) for this user. */
@Composable
private fun heldSalesModel(
    container: AppContainer,
    scope: Scope,
    ready: TillSetup.Ready,
    session: JSONObject,
    till: TillViewModel,
    tillNumber: String,
): HeldSalesViewModel? {
    val contract = ready.contract
    val query = contract.heldSales
    if (query == null || contract.saleItems == null) return null
    val model: HeldSalesViewModel =
        viewModel(
            key = "held|${scope.key}|$tillNumber",
            factory =
                factoryOf {
                    val inputs = SaleInputs(ready.catalog, contract.operations.recordSale, contract.saleContext)
                    val desk = RepositoryTillDesk(container.till, scope, ready.catalog, contract, session, inputs)
                    val deletable = contract.operations.deleteHeldSale != null
                    HeldSalesViewModel(desk, till, ready.currency, query.pageLimit, deleteOffered = deletable)
                },
        )
    return model
}

@Composable
private fun heldUi(model: HeldSalesViewModel?): HeldSalesUi? {
    if (model == null) return null
    val state by model.state.collectAsStateWithLifecycle()
    val actions = HeldSalesActions(model::onClose, model::onRecall, model::onDelete, model::onMessageShown)
    return HeldSalesUi(state, actions, model::onOpen)
}
