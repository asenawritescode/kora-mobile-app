package com.kora.mobile.frame

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kora.mobile.BuildConfig
import com.kora.mobile.R
import com.kora.mobile.data.AskContext
import com.kora.mobile.data.SessionState
import com.kora.mobile.data.SessionUser
import com.kora.mobile.design.components.ZanaIconButton
import com.kora.mobile.design.components.ZanaSkeleton
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.ZanaThemeMode
import com.kora.mobile.di.AppContainer
import com.kora.mobile.di.LocalAppContainer
import com.kora.mobile.di.factoryOf
import com.kora.mobile.domain.FrameModel
import com.kora.mobile.domain.GroupKind
import com.kora.mobile.domain.NavigationModel
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.startRoute
import com.kora.mobile.feature.approvals.ApprovalDetailRoute
import com.kora.mobile.feature.approvals.ApprovalsRoute
import com.kora.mobile.feature.askzana.AskZanaRoute
import com.kora.mobile.feature.signin.SignInLinks
import com.kora.mobile.feature.signin.SignInRoute
import com.kora.mobile.feature.states.LoadErrorPage
import com.kora.mobile.feature.states.NoAccessPage
import com.kora.mobile.feature.states.ProblemKind
import com.kora.mobile.feature.till.PayOutApprovalsRoute
import com.kora.mobile.feature.till.TillRoute
import com.kora.mobile.feature.till.WaitingSalesRoute
import com.kora.mobile.feature.till.rememberPayOutApprovalsOffered
import com.kora.mobile.feature.today.TodayRoute
import com.kora.mobile.navigation.ApprovalRequestPage
import com.kora.mobile.navigation.FramePages
import com.kora.mobile.navigation.Menu
import com.kora.mobile.navigation.Notifications
import com.kora.mobile.navigation.PayOutApprovalsPage
import com.kora.mobile.navigation.Profile
import com.kora.mobile.navigation.RecordForm
import com.kora.mobile.navigation.Search
import com.kora.mobile.navigation.Today
import com.kora.mobile.navigation.ZanaNavHost
import com.kora.mobile.navigation.startDestination
import com.kora.mobile.security.IdleLock
import com.kora.mobile.security.IdleLockGate
import com.kora.mobile.security.bootCount
import com.kora.mobile.security.deviceCanUnlock
import com.kora.mobile.security.lastActiveStore
import kotlinx.coroutines.launch

private const val CODE_NAVIGATION = "NAV-1"
private const val CODE_PAGE = "PAGE-1"
private const val IDLE_LOCK_KEY = "idle-lock"

/**
 * The whole signed-in and signed-out app. Not signed in: sign-in (or the signed-out page right after signing out).
 * Signed in: the workspace frame with the top bar, the navigation bar, Menu, Profile and notifications.
 */
@Composable
fun AppFrame(modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val session by container.session.state.collectAsStateWithLifecycle()
    var wasSignedIn by rememberSaveable { mutableStateOf(false) }
    val current = session
    LaunchedEffect(current is SessionState.SignedIn) { if (current is SessionState.SignedIn) wasSignedIn = true }
    Surface(modifier = modifier.fillMaxSize(), color = ZanaTheme.colors.paper) {
        when (landingOf(current, wasSignedIn)) {
            Landing.Workspace ->
                SignedInFrame(
                    scope = (current as SessionState.SignedIn).scope,
                    user = current.user,
                    container = container,
                    // Leaving for sign-in must not show the signed-out page, which is for a chosen sign-out.
                    onLeave = { wasSignedIn = false },
                )
            Landing.SignedOut ->
                SignedOutPage(
                    title = stringResource(R.string.signed_out_title),
                    text = stringResource(R.string.signed_out_text),
                    actionLabel = stringResource(R.string.sign_in_again),
                    onSignIn = { wasSignedIn = false },
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
                )
            Landing.SignIn -> SignInRoute()
        }
    }
}

@Composable
private fun SignedInFrame(
    scope: Scope,
    user: SessionUser,
    container: AppContainer,
    onLeave: () -> Unit,
) {
    val viewModel: FrameViewModel =
        viewModel(
            key = scope.key,
            factory =
                factoryOf {
                    FrameViewModel(
                        scope = scope,
                        sources = container.frameSources,
                        notifications = container.notifications,
                        network = container.connectivity,
                        outbox = container.connectivity,
                    ) { container.session.signOut() }
                },
        )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel) { viewModel.open() }
    LaunchedEffect(viewModel) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.follow() } }
    val context = LocalContext.current.applicationContext
    val idleLock: IdleLock =
        viewModel(
            key = IDLE_LOCK_KEY,
            factory =
                factoryOf {
                    IdleLock(
                        now = SystemClock::elapsedRealtime,
                        canLock = { deviceCanUnlock(context) },
                        store = lastActiveStore(context),
                        bootCount = bootCount(context),
                    )
                },
        )
    // Leaving covered must not leave the next sign-in covered.
    val signInAgain = {
        idleLock.unlock()
        onLeave()
        viewModel.signOut()
    }
    // Only the screen is covered when idle: the page, the sale in progress and the offline queue are kept.
    IdleLockGate(
        lock = idleLock,
        onSignOut = {
            idleLock.unlock()
            viewModel.signOut()
        },
    ) {
        when (val load = state.load) {
            FrameLoad.Loading -> LoadingPage()
            // The Engine no longer accepts this session (for example one restored after an upgrade).
            FrameLoad.SessionEnded ->
                SessionEnded(
                    kicker = stringResource(R.string.session_ended_kicker),
                    title = stringResource(R.string.session_ended_title),
                    text = stringResource(R.string.session_ended_text),
                    actionLabel = stringResource(R.string.sign_in_again),
                    onSignIn = { signInAgain() },
                )
            FrameLoad.Unavailable ->
                LoadErrorPage(
                    code = CODE_NAVIGATION,
                    onRetry = viewModel::reload,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
                    onSignIn = { signInAgain() },
                )
            is FrameLoad.Ready -> ReadyFrame(scope, user, load.model, state, viewModel, container)
        }
    }
}

@Composable
private fun ReadyFrame(
    scope: Scope,
    user: SessionUser,
    model: FrameModel,
    frame: FrameUiState,
    viewModel: FrameViewModel,
    container: AppContainer,
) {
    val navController = rememberNavController()
    var waitingOpen by rememberSaveable { mutableStateOf(false) }
    val start = remember { startDestination(SessionState.SignedIn(scope, user), startRoute(model)) }
    val feed by viewModel.feed.collectAsStateWithLifecycle()
    val theme by container.preferences.themeMode.collectAsStateWithLifecycle(ZanaThemeMode.System)
    val uri = LocalUriHandler.current
    val coroutines = rememberCoroutineScope()
    val workspace = scope.siteRef?.let(NavigationModel::humanize)?.ifBlank { null }
    val wording = notificationWording()
    val pages =
        FramePages(
            today = { actions -> todayPage(model, navController, actions) },
            till = { till ->
                TillRoute(
                    route = till.route,
                    onBack = { navController.openTab(Today) },
                    connection = frame.connection.till(),
                )
            },
            page = { page -> PageDestination(page, navController) },
            record = { record -> RecordDestination(record, navController) },
            recordForm = { form -> RecordFormDestination(form, navController) },
            approvals = { ApprovalsRoute(onOpen = { navController.navigate(ApprovalRequestPage(it)) }) },
            approvalRequest = { ApprovalDetailRoute(it.id) },
            payOutApprovals = { PayOutApprovalsRoute() },
            menu = {
                val payOuts = rememberPayOutApprovalsOffered()
                MenuPage(
                    model = model,
                    workspaceName = workspace ?: stringResource(R.string.shell_workspace_fallback),
                    onOpen = { navController.openLeaving<Menu>(destinationFor(model, it)) },
                    onOpenPayOutApprovals =
                        if (payOuts) ({ navController.openLeaving<Menu>(PayOutApprovalsPage) }) else null,
                    onOpenProfile = { navController.navigate(Profile) },
                    onClose = { navController.popBackStack() },
                )
            },
            profile = {
                ProfilePage(
                    state =
                        ProfileUiState(
                            name = user.fullName.ifBlank { user.name },
                            email = user.email,
                            role = NavigationModel.humanize(user.roles.firstOrNull().orEmpty()),
                            themeMode = theme,
                        ),
                    onThemeSelect = { mode -> coroutines.launch { container.preferences.setThemeMode(mode) } },
                    onHelp = { uri.openUri(SignInLinks.of(BuildConfig.CLOUD_BASE_URL).help) },
                    onSignOut = viewModel::signOut,
                )
            },
            notifications = {
                var filter by rememberSaveable { mutableStateOf(NotificationFilter.All) }
                val settings = model.menu.firstOrNull { it.kind == GroupKind.Settings }
                NotificationsPage(
                    rows = feed.map { it.toRow(wording) },
                    filter = filter,
                    onFilterChange = { filter = it },
                    onOpen = viewModel::markRead,
                    onMarkAllRead = viewModel::markAllRead,
                    onOpenSettings =
                        settings?.items?.firstOrNull()?.let { first ->
                            { navController.navigate(destinationFor(model, first.route)) }
                        },
                )
            },
            search = {
                SearchPage(
                    model = model,
                    onOpen = { navController.openLeaving<Search>(destinationFor(model, it)) },
                    onBack = { navController.popBackStack() },
                )
            },
            problem = { problem ->
                when (ProblemKind.fromRoute(problem.kind)) {
                    ProblemKind.NoAccess ->
                        NoAccessPage(
                            pageName = stringResource(R.string.shell_this_page),
                            signedInAs = user.fullName.ifBlank { user.name },
                            wayOutLabel = stringResource(R.string.shell_way_out),
                            onWayOut = { navController.openTab(Today) },
                        )
                    ProblemKind.LoadError, null ->
                        LoadErrorPage(code = CODE_PAGE, onRetry = { navController.popBackStack() })
                }
            },
        )
    // The Ask Zana button shows unless the Engine refuses this person the assistant; the page is read when it opens.
    var askAvailable by remember(scope.key) { mutableStateOf(true) }
    LaunchedEffect(scope.key) { askAvailable = container.askZana.available(scope) }
    var askFrom by remember { mutableStateOf<AskContext?>(null) }
    CompositionLocalProvider(
        LocalAskZana provides
            if (askAvailable) ({ askFrom = navController.currentBackStackEntry.askContext() }) else null,
    ) {
        FrameScaffold(
            model = model,
            navController = navController,
            startDestination = start,
            creatable = frame.creatable,
            hasUnread = feed.any { !it.read },
            onCheckCreate = viewModel::checkCreate,
            pages = pages,
            connection = frame.connection,
            onTryNow = viewModel::tryNow,
            onOpenWaiting = { waitingOpen = true },
        )
    }
    askFrom?.let { AskZanaRoute(scope, it) { askFrom = null } }
    if (waitingOpen) WaitingSalesRoute(scope) { waitingOpen = false }
}

@Composable
private fun todayPage(
    model: FrameModel,
    navController: NavHostController,
    topBarActions: @Composable RowScope.() -> Unit,
) {
    TodayRoute(
        onOpenPage = { navController.navigate(destinationFor(model, it)) },
        onOpenRequest = { navController.navigate(ApprovalRequestPage(it)) },
        onOpenApp = { navController.navigate(Menu) { launchSingleTop = true } },
        topBarActions = topBarActions,
    )
}

@Composable
private fun notificationWording(): NotificationWording {
    val title = stringResource(R.string.shell_notification_title_fallback)
    val detail = stringResource(R.string.shell_notification_detail_fallback)
    return remember(title, detail) {
        NotificationWording(title, detail) { relativeTime(it, System.currentTimeMillis()) }
    }
}

/**
 * The frame around the pages: top bar, navigation bar and the New button where [chromeOf] says, with the
 * destinations in the middle. It holds no workspace state: the caller gives the [model] and what it knows.
 */
@Composable
internal fun FrameScaffold(
    model: FrameModel,
    navController: NavHostController,
    startDestination: Any,
    creatable: Map<String, String>,
    hasUnread: Boolean,
    onCheckCreate: (route: String) -> Unit,
    pages: FramePages,
    modifier: Modifier = Modifier,
    connection: ConnectionState = ConnectionState(),
    onTryNow: () -> Unit = {},
    onOpenWaiting: (() -> Unit)? = null,
) {
    val entry by navController.currentBackStackEntryAsState()
    val chrome = chromeOf(entry?.destination)
    val pageRoute = entry?.pageRoute()
    LaunchedEffect(pageRoute) { pageRoute?.let(onCheckCreate) }
    val newType = pageRoute?.let(creatable::get)
    val tabs = barTabs(model, stringResource(R.string.shell_today))
    val approvals = stringResource(R.string.frame_tab_approvals)
    val title = pageRoute?.let { pageTitle(model, it, approvals) } ?: fixedTitle(entry?.destination)
    Scaffold(
        modifier = modifier,
        containerColor = ZanaTheme.colors.paper,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            if (chrome.topBar) {
                ZanaTopBar(
                    title = title,
                    onBack = if (chrome.back) ({ navController.popBackStack() }) else null,
                    actions = { if (chrome.actions) TopBarActions(navController, hasUnread) },
                )
            }
        },
        bottomBar = {
            if (chrome.bar) {
                ZanaNavigationBar(
                    tabs = tabs,
                    currentRoute = entry?.barRoute(),
                    onTab = { navController.openTab(destinationFor(model, it)) },
                    onMenu = { navController.navigate(Menu) { launchSingleTop = true } },
                )
            }
        },
        floatingActionButton = {
            NewFab(
                onClick = { newType?.let { navController.navigate(RecordForm(it)) } },
                canCreate = chrome.newButton && newType != null,
            )
        },
    ) { padding ->
        FrameBody(
            chrome = chrome,
            connection = connection,
            onTryNow = onTryNow,
            modifier = Modifier.fillMaxSize().padding(padding),
            onOpenWaiting = onOpenWaiting,
        ) {
            ZanaNavHost(
                navController,
                startDestination,
                pages = pages,
                todayActions = { if (chrome.actions) TopBarActions(navController, hasUnread) },
            )
        }
    }
}

@Composable
private fun TopBarActions(
    navController: NavHostController,
    hasUnread: Boolean,
) {
    ZanaIconButton(
        icon = Icons.Outlined.Search,
        contentDescription = stringResource(R.string.shell_search),
        onClick = { navController.navigate(Search) { launchSingleTop = true } },
    )
    ZanaIconButton(
        icon = Icons.Outlined.Notifications,
        contentDescription =
            stringResource(if (hasUnread) R.string.shell_notifications_unread else R.string.shell_notifications),
        onClick = { navController.navigate(Notifications) { launchSingleTop = true } },
        unread = hasUnread,
    )
}

@Composable
private fun LoadingPage() {
    val label = stringResource(R.string.shell_loading)
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(ZanaTheme.colors.paper)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        repeat(SKELETON_ROWS) {
            ZanaSkeleton(label = label, modifier = Modifier.fillMaxWidth().height(ZanaSize.touch))
        }
    }
}

private const val SKELETON_ROWS = 4
