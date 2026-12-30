package dev.soul.support.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.soul.support.AppContainer
import dev.soul.support.core.model.AttachmentId
import dev.soul.support.core.model.IncidentId
import dev.soul.support.core.model.MessageId
import dev.soul.support.core.model.QueueView
import dev.soul.support.core.model.ReviewId
import dev.soul.support.core.model.RootTab
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.core.model.TicketFilter
import dev.soul.support.core.model.TicketId
import dev.soul.support.core.model.TrackerIssueId
import dev.soul.support.core.session.AuthState
import dev.soul.support.ui.AppViewModel
import dev.soul.support.ui.StreamBannerState
import dev.soul.support.ui.access.AccessGateHost
import dev.soul.support.ui.components.EmptyOrErrorPane
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.frost.DraftReviewScreen
import dev.soul.support.ui.frost.LiveAutomationScreen
import dev.soul.support.ui.frost.RegressionCaseScreen
import dev.soul.support.ui.frost.ReviewScreen
import dev.soul.support.ui.operations.CrashesScreen
import dev.soul.support.ui.operations.IncidentDetailScreen
import dev.soul.support.ui.operations.IncidentEditScreen
import dev.soul.support.ui.operations.IncidentsScreen
import dev.soul.support.ui.operations.IssueDetailScreen
import dev.soul.support.ui.operations.IssueDraftScreen
import dev.soul.support.ui.operations.IssuesTrackerScreen
import dev.soul.support.ui.operations.ReleaseWatchesScreen
import dev.soul.support.ui.operations.SendToTicketsScreen
import dev.soul.support.ui.operations.TestBuildsScreen
import dev.soul.support.ui.operations.UploadBuildScreen
import dev.soul.support.ui.settings.AccountScreen
import dev.soul.support.ui.settings.MacrosScreen
import dev.soul.support.ui.settings.MoreScreen
import dev.soul.support.ui.settings.MyStatusScreen
import dev.soul.support.ui.settings.NotificationsScreen
import dev.soul.support.ui.settings.RulesScreen
import dev.soul.support.ui.settings.SettingsDetailScreen
import dev.soul.support.ui.settings.SettingsIndexScreen
import dev.soul.support.ui.settings.StatsScreen
import dev.soul.support.ui.settings.ThemeEditorScreen
import dev.soul.support.ui.debug.DebugScreen
import dev.soul.support.ui.debug.MinecraftDebugOverlay
import dev.soul.support.ui.theme.AppearanceMode
import dev.soul.support.ui.theme.CustomThemeConfig
import dev.soul.support.ui.theme.SupportTheme
import dev.soul.support.ui.ticket.DataExportsScreen
import dev.soul.support.ui.ticket.EditTicketFieldsScreen
import dev.soul.support.ui.ticket.ImageViewerScreen
import dev.soul.support.ui.ticket.LogViewerScreen
import dev.soul.support.ui.ticket.PlayerContextScreen
import dev.soul.support.ui.ticket.PlayerControlsScreen
import dev.soul.support.ui.ticket.SplitMessagesScreen
import dev.soul.support.ui.ticket.TicketDetailsScreen
import dev.soul.support.ui.ticket.TicketScreen
import dev.soul.support.ui.ticket.TrackedProblemsScreen
import dev.soul.support.ui.triage.FeedScreen
import dev.soul.support.ui.triage.HomeScreen
import dev.soul.support.ui.triage.QueueScreen

@Composable
fun PolyfrostSupportRoot(
    viewModel: AppViewModel,
    container: AppContainer,
) {
    val context = LocalContext.current
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val selectedEnv by viewModel.selectedEnvironment.collectAsStateWithLifecycle()
    val appearanceMode by viewModel.appearanceMode.collectAsStateWithLifecycle()
    val themeConfig by viewModel.themeConfig.collectAsStateWithLifecycle()
    val logWordWrap by viewModel.logWordWrap.collectAsStateWithLifecycle()
    val debugModeEnabled by viewModel.debugModeEnabled.collectAsStateWithLifecycle()
    val debugOverlayEnabled by viewModel.debugOverlayEnabled.collectAsStateWithLifecycle()
    val localReadTimestamps by viewModel.localReadTimestamps.collectAsStateWithLifecycle()
    val streamState by viewModel.streamState.collectAsStateWithLifecycle()
    val queueFilter by viewModel.queueFilter.collectAsStateWithLifecycle()
    val browserUrl by viewModel.launchBrowserUrl.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val pendingDeepLink by viewModel.pendingDeepLinkTicket.collectAsStateWithLifecycle()

    LaunchedEffect(browserUrl) {
        val url = browserUrl ?: return@LaunchedEffect
        viewModel.consumeBrowserUrl()
        AppViewModel.openCustomTab(context, url)
    }

    when (val auth = authState) {
        is AuthState.Authorized -> {
            // Keyed on sessionEpoch so sign-out or env switch discards all protected backstack/state.
            key(auth.sessionEpoch.value) {
                AuthenticatedWorkspace(
                    caps = auth.capabilities,
                    env = auth.env,
                    container = container,
                    appearanceMode = appearanceMode,
                    themeConfig = themeConfig,
                    logWordWrap = logWordWrap,
                    onSetLogWordWrap = viewModel::setLogWordWrap,
                    debugModeEnabled = debugModeEnabled,
                    debugOverlayEnabled = debugOverlayEnabled,
                    onSetDebugMode = viewModel::setDebugModeEnabled,
                    onSetDebugOverlay = viewModel::setDebugOverlayEnabled,
                    onOpenExternalUrl = viewModel::openExternalUrl,
                    localReadTimestamps = localReadTimestamps,
                    onMarkTicketRead = viewModel::markTicketRead,
                    streamState = streamState,
                    queueFilter = queueFilter,
                    pendingDeepLink = pendingDeepLink,
                    snackbarMsg = snackbarMsg,
                    onConsumeSnackbar = viewModel::consumeSnackbar,
                    onShowMessage = viewModel::showMessage,
                    onConsumeDeepLink = viewModel::consumeDeepLinkTicket,
                    onReconnectSse = viewModel::reconnectSseNow,
                    onUpdateQueueFilter = viewModel::updateQueueFilter,
                    onSetQueueView = viewModel::setQueueView,
                    onSetAppearance = viewModel::setAppearanceMode,
                    onUpdateThemeConfig = viewModel::updateThemeConfig,
                    onResetThemeConfig = viewModel::resetThemeConfig,
                    onSignOut = viewModel::signOut,
                )
            }
        }
        else -> {
            AccessGateHost(
                authState = auth,
                selectedEnvironment = selectedEnv,
                onSelectEnvironment = viewModel::selectEnvironment,
                onSignInClick = viewModel::startSignIn,
                onDeviceCodeSignInClick = viewModel::startDeviceCodeSignIn,
                onOpenExternalUrl = viewModel::openExternalUrl,
                onCancelAuth = viewModel::cancelAuth,
                onRecheckAccess = viewModel::recheckAccess,
                onSwitchAccount = viewModel::switchAccount,
            )
        }
    }
}

@Composable
private fun AuthenticatedWorkspace(
    caps: SupportCapabilities,
    env: dev.soul.support.core.network.BackendEnvironment,
    container: AppContainer,
    appearanceMode: AppearanceMode,
    themeConfig: CustomThemeConfig,
    logWordWrap: Boolean,
    onSetLogWordWrap: (Boolean) -> Unit,
    debugModeEnabled: Boolean,
    debugOverlayEnabled: Boolean,
    onSetDebugMode: (Boolean) -> Unit,
    onSetDebugOverlay: (Boolean) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    localReadTimestamps: Map<String, Long>,
    onMarkTicketRead: (TicketId, Long) -> Unit,
    streamState: StreamBannerState,
    queueFilter: TicketFilter,
    pendingDeepLink: TicketId?,
    snackbarMsg: String?,
    onConsumeSnackbar: () -> Unit,
    onShowMessage: (String) -> Unit,
    onConsumeDeepLink: () -> TicketId?,
    onReconnectSse: () -> Unit,
    onUpdateQueueFilter: (TicketFilter) -> Unit,
    onSetQueueView: (QueueView) -> Unit,
    onSetAppearance: (AppearanceMode) -> Unit,
    onUpdateThemeConfig: (CustomThemeConfig) -> Unit,
    onResetThemeConfig: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val rootTabs = remember(caps) { caps.availableRootTabs() }
    val startRoute = remember(caps) { caps.defaultStartTab().route }
    var selectedDetailTicket by remember { mutableStateOf<TicketId?>(null) }
    var activeToast by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(snackbarMsg) {
        val m = snackbarMsg ?: return@LaunchedEffect
        activeToast = m
        onConsumeSnackbar()
    }

    LaunchedEffect(activeToast) {
        if (activeToast != null) {
            delay(2800L)
            activeToast = null
        }
    }

    LaunchedEffect(pendingDeepLink) {
        if (pendingDeepLink != null) {
            val tid = onConsumeDeepLink() ?: return@LaunchedEffect
            navController.navigate(SupportRoutes.ticket(tid.value))
        }
    }

    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val isTopLevel = currentRoute in rootTabs.map { it.route }

    fun navigateTab(tab: RootTab) {
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    androidx.compose.runtime.CompositionLocalProvider(
        dev.soul.support.ui.components.LocalPublicImageLoader provides container.publicImageLoader,
    ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val useTwoPane = maxWidth >= 840.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (isTopLevel && !useRail) {
                    NavigationBar(
                        containerColor = SupportTheme.colors.surfaceAlt,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        tonalElevation = 0.dp,
                    ) {
                        val navItemColors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.onBackground,
                            indicatorColor = SupportTheme.colors.selectedSurface,
                            unselectedIconColor = SupportTheme.colors.mutedInk,
                            unselectedTextColor = SupportTheme.colors.mutedInk,
                        )
                        rootTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(tab) },
                                colors = navItemColors,
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tabLabel(tab),
                                    )
                                },
                                label = {
                                    Text(
                                        tabLabel(tab),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                    )
                                },
                                modifier = Modifier.testTag("nav_tab_${tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
            ) {
                if (useRail && isTopLevel) {
                    val railColors = androidx.compose.material3.NavigationRailItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.onBackground,
                        indicatorColor = SupportTheme.colors.selectedSurface,
                        unselectedIconColor = SupportTheme.colors.mutedInk,
                        unselectedTextColor = SupportTheme.colors.mutedInk,
                    )
                    NavigationRail(containerColor = SupportTheme.colors.surfaceAlt) {
                        rootTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(tab) },
                                colors = railColors,
                                icon = { Icon(tabIcon(tab, selected), contentDescription = tabLabel(tab)) },
                                label = { Text(tabLabel(tab)) },
                                modifier = Modifier.testTag("rail_tab_${tab.route}"),
                            )
                        }
                    }
                    VerticalDivider(color = SupportTheme.colors.divider)
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = startRoute,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        composable(SupportRoutes.HOME) {
                            HomeScreen(
                                repository = container.repository,
                                caps = caps,
                                streamState = streamState,
                                onReconnectSse = onReconnectSse,
                                onOpenTicket = { tid -> navController.navigate(SupportRoutes.ticket(tid.value)) },
                                onOpenQueue = { v ->
                                    onSetQueueView(v)
                                    navigateTab(RootTab.TICKETS)
                                },
                                onOpenFeed = { navigateTab(RootTab.FEED) },
                                onOpenIncidents = { navController.navigate(SupportRoutes.INCIDENTS) },
                                onOpenSearch = {
                                    onSetQueueView(QueueView.ALL)
                                    navigateTab(RootTab.TICKETS)
                                },
                                onOpenAccount = { navController.navigate(SupportRoutes.ACCOUNT) },
                                onOpenApproval = { navController.navigate(SupportRoutes.LIVE) },
                                onOpenStats = { navController.navigate(SupportRoutes.STATS) },
                                envId = env.id,
                                localReadTimestamps = localReadTimestamps,
                            )
                        }

                        composable(SupportRoutes.TICKETS) {
                            if (useTwoPane) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    Box(modifier = Modifier.width(380.dp)) {
                                        QueueScreen(
                                            repository = container.repository,
                                            caps = caps,
                                            filter = queueFilter,
                                            onFilterChange = onUpdateQueueFilter,
                                            selectedTicketId = selectedDetailTicket,
                                            streamState = streamState,
                                            onReconnectSse = onReconnectSse,
                                            onOpenTicket = { tid -> selectedDetailTicket = tid },
                                            onOpenLive = { navController.navigate(SupportRoutes.LIVE) },
                                            onOpenReview = { navController.navigate(SupportRoutes.REVIEW) },
                                            onOpenIncidents = { navController.navigate(SupportRoutes.INCIDENTS) },
                                            onShowMessage = onShowMessage,
                                            envId = env.id,
                                            localReadTimestamps = localReadTimestamps,
                                        )
                                    }
                                    VerticalDivider(color = SupportTheme.colors.divider)
                                    Box(modifier = Modifier.weight(1f)) {
                                        val active = selectedDetailTicket
                                        if (active != null) {
                                            TicketScreen(
                                                ticketId = active,
                                                repository = container.repository,
                                                caps = caps,
                                                isStreamConnected = streamState is StreamBannerState.Connected,
                                                onBack = { selectedDetailTicket = null },
                                                onOpenDetails = { navController.navigate(SupportRoutes.ticketDetails(it.value)) },
                                                onOpenSplit = { navController.navigate(SupportRoutes.ticketSplit(it.value)) },
                                                onOpenPlayerControls = { navController.navigate(SupportRoutes.ticketControls(it.value)) },
                                                onOpenFileIssue = { navController.navigate(SupportRoutes.issueDraft(it.value)) },
                                                onOpenLog = { t, a, fn -> navController.navigate(SupportRoutes.ticketLog(t.value, a, fn)) },
                                                onOpenImage = { t, a, fn -> navController.navigate(SupportRoutes.ticketImage(t.value, a, fn)) },
                                                onOpenDraftReview = { t, m -> navController.navigate(SupportRoutes.ticketDraft(t.value, m)) },
                                                onOpenMacrosManager = { navController.navigate(SupportRoutes.MACROS) },
                                                onOpenTicket = { selectedDetailTicket = it },
                                                onShowMessage = onShowMessage,
                                                onMarkTicketRead = onMarkTicketRead,
                                            )
                                        } else {
                                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                EmptyOrErrorPane("Select a ticket", "Pick a conversation from the queue to inspect it.", tone = Tone.INFO)
                                            }
                                        }
                                    }
                                }
                            } else {
                                QueueScreen(
                                    repository = container.repository,
                                    caps = caps,
                                    filter = queueFilter,
                                    onFilterChange = onUpdateQueueFilter,
                                    streamState = streamState,
                                    onReconnectSse = onReconnectSse,
                                    onOpenTicket = { tid -> navController.navigate(SupportRoutes.ticket(tid.value)) },
                                    onOpenLive = { navController.navigate(SupportRoutes.LIVE) },
                                    onOpenReview = { navController.navigate(SupportRoutes.REVIEW) },
                                    onOpenIncidents = { navController.navigate(SupportRoutes.INCIDENTS) },
                                    onShowMessage = onShowMessage,
                                    envId = env.id,
                                    localReadTimestamps = localReadTimestamps,
                                )
                            }
                        }

                        composable(SupportRoutes.FEED) {
                            FeedScreen(
                                repository = container.repository,
                                onOpenTicket = { tid -> navController.navigate(SupportRoutes.ticket(tid.value)) },
                                onOpenApproval = { navController.navigate(SupportRoutes.LIVE) },
                                onOpenIncident = { id -> navController.navigate(SupportRoutes.incident(id)) },
                                onOpenIssue = { id -> navController.navigate(SupportRoutes.issue(id)) },
                            )
                        }

                        composable(SupportRoutes.MORE) {
                            MoreScreen(
                                caps = caps,
                                onOpenIncidents = { navController.navigate(SupportRoutes.INCIDENTS) },
                                onOpenCrashes = { navController.navigate(SupportRoutes.CRASHES) },
                                onOpenIssues = { navController.navigate(SupportRoutes.ISSUES) },
                                onOpenBuilds = { navController.navigate(SupportRoutes.TEST_BUILDS) },
                                onOpenMacros = { navController.navigate(SupportRoutes.MACROS) },
                                onOpenRules = { navController.navigate(SupportRoutes.RULES) },
                                onOpenStats = { navController.navigate(SupportRoutes.STATS) },
                                onOpenSettings = { navController.navigate(SupportRoutes.SETTINGS_INDEX) },
                                onOpenMyStatus = { navController.navigate(SupportRoutes.MY_STATUS) },
                                onOpenThemeEditor = { navController.navigate(SupportRoutes.THEME_EDITOR) },
                                onOpenAccount = { navController.navigate(SupportRoutes.ACCOUNT) },
                                debugModeEnabled = debugModeEnabled,
                                onOpenDebug = { navController.navigate(SupportRoutes.DEBUG) },
                            )
                        }

                        composable(
                            SupportRoutes.TICKET_DETAIL,
                            arguments = listOf(navArgument("ticketId") { type = NavType.StringType }),
                        ) { entry ->
                            val tid = TicketId(Uri.decode(entry.arguments?.getString("ticketId").orEmpty()))
                            TicketScreen(
                                ticketId = tid,
                                repository = container.repository,
                                caps = caps,
                                isStreamConnected = streamState is StreamBannerState.Connected,
                                onBack = { navController.popBackStack() },
                                onOpenDetails = { navController.navigate(SupportRoutes.ticketDetails(it.value)) },
                                onOpenSplit = { navController.navigate(SupportRoutes.ticketSplit(it.value)) },
                                onOpenPlayerControls = { navController.navigate(SupportRoutes.ticketControls(it.value)) },
                                onOpenFileIssue = { navController.navigate(SupportRoutes.issueDraft(it.value)) },
                                onOpenLog = { t, a, fn -> navController.navigate(SupportRoutes.ticketLog(t.value, a, fn)) },
                                onOpenImage = { t, a, fn -> navController.navigate(SupportRoutes.ticketImage(t.value, a, fn)) },
                                onOpenDraftReview = { t, m -> navController.navigate(SupportRoutes.ticketDraft(t.value, m)) },
                                onOpenMacrosManager = { navController.navigate(SupportRoutes.MACROS) },
                                onOpenTicket = { navController.navigate(SupportRoutes.ticket(it.value)) },
                                onShowMessage = onShowMessage,
                                onMarkTicketRead = onMarkTicketRead,
                            )
                        }

                        composable(
                            SupportRoutes.TICKET_DETAILS,
                            arguments = listOf(navArgument("ticketId") { type = NavType.StringType }),
                        ) { entry ->
                            val tid = TicketId(Uri.decode(entry.arguments?.getString("ticketId").orEmpty()))
                            TicketDetailsScreen(
                                ticketId = tid,
                                repository = container.repository,
                                caps = caps,
                                onShowMessage = onShowMessage,
                                onBack = { navController.popBackStack() },
                                onOpenEditFields = { navController.navigate(SupportRoutes.ticketEdit(tid.value)) },
                                onOpenPlayer = { navController.navigate(SupportRoutes.ticketPlayer(tid.value)) },
                                onOpenProblems = { navController.navigate(SupportRoutes.ticketProblems(tid.value)) },
                                onOpenWatches = { navController.navigate(SupportRoutes.ticketWatches(tid.value)) },
                                onOpenIncidents = { navController.navigate(SupportRoutes.INCIDENTS) },
                                onOpenLog = { a, fn -> navController.navigate(SupportRoutes.ticketLog(tid.value, a, fn)) },
                                onOpenImage = { a, fn -> navController.navigate(SupportRoutes.ticketImage(tid.value, a, fn)) },
                                onOpenIssue = { id -> navController.navigate(SupportRoutes.issue(id)) },
                            )
                        }

                        composable(
                            SupportRoutes.TICKET_EDIT_FIELDS,
                            arguments = listOf(navArgument("ticketId") { type = NavType.StringType }),
                        ) { entry ->
                            val tid = TicketId(Uri.decode(entry.arguments?.getString("ticketId").orEmpty()))
                            EditTicketFieldsScreen(tid, container.repository, { navController.popBackStack() }, onShowMessage)
                        }

                        composable(
                            SupportRoutes.TICKET_SPLIT,
                            arguments = listOf(navArgument("ticketId") { type = NavType.StringType }),
                        ) { entry ->
                            val tid = TicketId(Uri.decode(entry.arguments?.getString("ticketId").orEmpty()))
                            SplitMessagesScreen(
                                ticketId = tid,
                                repository = container.repository,
                                onBack = { navController.popBackStack() },
                                onOpenNewTicket = { newId -> navController.navigate(SupportRoutes.ticket(newId.value)) },
                                onShowMessage = onShowMessage,
                            )
                        }

                        composable(
                            SupportRoutes.TICKET_PROBLEMS,
                            arguments = listOf(navArgument("ticketId") { type = NavType.StringType }),
                        ) { entry ->
                            val tid = TicketId(Uri.decode(entry.arguments?.getString("ticketId").orEmpty()))
                            TrackedProblemsScreen(tid, container.repository) { navController.popBackStack() }
                        }

                        composable(
                            SupportRoutes.TICKET_RELEASE_WATCHES,
                            arguments = listOf(navArgument("ticketId") { type = NavType.StringType }),
                        ) { entry ->
                            val tid = TicketId(Uri.decode(entry.arguments?.getString("ticketId").orEmpty()))
                            ReleaseWatchesScreen(tid, container.repository, { navController.popBackStack() }, onShowMessage)
                        }

                        composable(
                            SupportRoutes.TICKET_PLAYER,
                            arguments = listOf(navArgument("ticketId") { type = NavType.StringType }),
                        ) { entry ->
                            val tid = TicketId(Uri.decode(entry.arguments?.getString("ticketId").orEmpty()))
                            PlayerContextScreen(
                                ticketId = tid,
                                repository = container.repository,
                                onBack = { navController.popBackStack() },
                                onOpenControls = { navController.navigate(SupportRoutes.ticketControls(tid.value)) },
                                onShowMessage = onShowMessage,
                            )
                        }

                        composable(
                            SupportRoutes.TICKET_CONTROLS,
                            arguments = listOf(navArgument("ticketId") { type = NavType.StringType }),
                        ) { entry ->
                            val tid = TicketId(Uri.decode(entry.arguments?.getString("ticketId").orEmpty()))
                            PlayerControlsScreen(
                                ticketId = tid,
                                repository = container.repository,
                                caps = caps,
                                onBack = { navController.popBackStack() },
                                onOpenExports = { navController.navigate(SupportRoutes.ticketExports(tid.value)) },
                                onShowMessage = onShowMessage,
                            )
                        }

                        composable(
                            SupportRoutes.TICKET_EXPORTS,
                            arguments = listOf(navArgument("ticketId") { type = NavType.StringType }),
                        ) { entry ->
                            val tid = TicketId(Uri.decode(entry.arguments?.getString("ticketId").orEmpty()))
                            DataExportsScreen(
                                ticketId = tid,
                                repository = container.repository,
                                onBack = { navController.popBackStack() },
                                onOpenUrl = { url -> AppViewModel.openCustomTab(context, url) },
                                onShowMessage = onShowMessage,
                            )
                        }

                        composable(
                            SupportRoutes.TICKET_LOG,
                            arguments = listOf(
                                navArgument("ticketId") { type = NavType.StringType },
                                navArgument("attachmentId") { type = NavType.StringType },
                                navArgument("fileName") { type = NavType.StringType },
                            ),
                        ) { entry ->
                            val aid = AttachmentId(Uri.decode(entry.arguments?.getString("attachmentId").orEmpty()))
                            val fn = Uri.decode(entry.arguments?.getString("fileName").orEmpty())
                            LogViewerScreen(
                                attachmentId = aid,
                                fileName = fn,
                                repository = container.repository,
                                wrapLines = logWordWrap,
                                onToggleWrapLines = onSetLogWordWrap,
                                onBack = { navController.popBackStack() },
                                onShowMessage = onShowMessage,
                            )
                        }

                        composable(
                            SupportRoutes.TICKET_IMAGE,
                            arguments = listOf(
                                navArgument("ticketId") { type = NavType.StringType },
                                navArgument("attachmentId") { type = NavType.StringType },
                                navArgument("fileName") { type = NavType.StringType },
                            ),
                        ) { entry ->
                            val aid = Uri.decode(entry.arguments?.getString("attachmentId").orEmpty())
                            val fn = Uri.decode(entry.arguments?.getString("fileName").orEmpty())
                            val url = "${env.baseUrl}v1/admin/support/attachments/${Uri.encode(aid)}/content"
                            ImageViewerScreen(url, fn, container.imageLoader) { navController.popBackStack() }
                        }

                        composable(
                            SupportRoutes.TICKET_DRAFT_REVIEW,
                            arguments = listOf(
                                navArgument("ticketId") { type = NavType.StringType },
                                navArgument("messageId") { type = NavType.StringType },
                            ),
                        ) { entry ->
                            val tid = TicketId(Uri.decode(entry.arguments?.getString("ticketId").orEmpty()))
                            val mid = MessageId(Uri.decode(entry.arguments?.getString("messageId").orEmpty()).toLongOrNull() ?: 0L)
                            DraftReviewScreen(tid, mid, container.repository, { navController.popBackStack() }, onShowMessage)
                        }

                        composable(SupportRoutes.LIVE) {
                            LiveAutomationScreen(
                                repository = container.repository,
                                caps = caps,
                                onBack = { navController.popBackStack() },
                                onOpenTicket = { navController.navigate(SupportRoutes.ticket(it.value)) },
                                onShowMessage = onShowMessage,
                            )
                        }

                        composable(SupportRoutes.REVIEW) {
                            ReviewScreen(
                                repository = container.repository,
                                onBack = { navController.popBackStack() },
                                onOpenTicket = { navController.navigate(SupportRoutes.ticket(it.value)) },
                                onOpenRegressionCase = { rid -> navController.navigate(SupportRoutes.regressionCase(rid.value)) },
                                onShowMessage = onShowMessage,
                            )
                        }

                        composable(
                            SupportRoutes.REGRESSION_CASE,
                            arguments = listOf(navArgument("reviewId") { type = NavType.StringType }),
                        ) { entry ->
                            val rid = ReviewId(Uri.decode(entry.arguments?.getString("reviewId").orEmpty()))
                            RegressionCaseScreen(rid, { navController.popBackStack() }, onShowMessage)
                        }

                        composable(SupportRoutes.INCIDENTS) {
                            IncidentsScreen(
                                repository = container.repository,
                                caps = caps,
                                onBack = { navController.popBackStack() },
                                onOpenIncident = { id -> navController.navigate(SupportRoutes.incident(id.value)) },
                                onCreateIncident = { navController.navigate(SupportRoutes.incidentEdit("new")) },
                                onShowMessage = onShowMessage,
                            )
                        }

                        composable(
                            SupportRoutes.INCIDENT_DETAIL,
                            arguments = listOf(navArgument("incidentId") { type = NavType.StringType }),
                        ) { entry ->
                            val id = IncidentId(Uri.decode(entry.arguments?.getString("incidentId").orEmpty()))
                            IncidentDetailScreen(
                                incidentId = id,
                                repository = container.repository,
                                caps = caps,
                                onBack = { navController.popBackStack() },
                                onEdit = { navController.navigate(SupportRoutes.incidentEdit(id.value)) },
                                onShowMessage = onShowMessage,
                            )
                        }

                        composable(
                            SupportRoutes.INCIDENT_EDIT,
                            arguments = listOf(navArgument("incidentId") { type = NavType.StringType }),
                        ) { entry ->
                            val raw = Uri.decode(entry.arguments?.getString("incidentId").orEmpty())
                            val existing = if (raw == "new" || raw.isBlank()) null else IncidentId(raw)
                            IncidentEditScreen(existing, container.repository, { navController.popBackStack() }, onShowMessage)
                        }

                        composable(SupportRoutes.CRASHES) {
                            CrashesScreen(
                                repository = container.repository,
                                caps = caps,
                                onBack = { navController.popBackStack() },
                                onOpenTicket = { navController.navigate(SupportRoutes.ticket(it.value)) },
                                onShowMessage = onShowMessage,
                            )
                        }

                        composable(SupportRoutes.ISSUES) {
                            IssuesTrackerScreen(
                                repository = container.repository,
                                caps = caps,
                                onBack = { navController.popBackStack() },
                                onOpenIssue = { navController.navigate(SupportRoutes.issue(it.value)) },
                                onShowMessage = onShowMessage,
                            )
                        }

                        composable(
                            SupportRoutes.ISSUE_DETAIL,
                            arguments = listOf(navArgument("issueId") { type = NavType.StringType }),
                        ) { entry ->
                            val id = TrackerIssueId(Uri.decode(entry.arguments?.getString("issueId").orEmpty()))
                            IssueDetailScreen(
                                issueId = id,
                                repository = container.repository,
                                caps = caps,
                                onBack = { navController.popBackStack() },
                                onOpenSendToTickets = { navController.navigate(SupportRoutes.issueSend(it.value)) },
                            )
                        }

                        composable(
                            SupportRoutes.ISSUE_DRAFT,
                            arguments = listOf(navArgument("ticketId") { type = NavType.StringType }),
                        ) { entry ->
                            val tid = TicketId(Uri.decode(entry.arguments?.getString("ticketId").orEmpty()))
                            IssueDraftScreen(tid, container.repository, { navController.popBackStack() }, onShowMessage)
                        }

                        composable(
                            SupportRoutes.ISSUE_SEND,
                            arguments = listOf(navArgument("issueId") { type = NavType.StringType }),
                        ) { entry ->
                            val id = TrackerIssueId(Uri.decode(entry.arguments?.getString("issueId").orEmpty()))
                            SendToTicketsScreen(id, container.repository, { navController.popBackStack() }, onShowMessage)
                        }

                        composable(SupportRoutes.TEST_BUILDS) {
                            TestBuildsScreen(
                                repository = container.repository,
                                caps = caps,
                                onBack = { navController.popBackStack() },
                                onUploadBuild = { tid -> navController.navigate(SupportRoutes.uploadBuild(tid)) },
                                onOpenWatches = { tid -> navController.navigate(SupportRoutes.ticketWatches(tid.value)) },
                                onShowMessage = onShowMessage,
                            )
                        }

                        composable(
                            SupportRoutes.UPLOAD_BUILD,
                            arguments = listOf(navArgument("ticketId") { type = NavType.StringType }),
                        ) { entry ->
                            val tid = Uri.decode(entry.arguments?.getString("ticketId").orEmpty())
                            UploadBuildScreen(tid, container.repository, { navController.popBackStack() }, onShowMessage)
                        }

                        composable(SupportRoutes.MACROS) {
                            MacrosScreen(container.repository, caps, { navController.popBackStack() }, onShowMessage)
                        }

                        composable(SupportRoutes.RULES) {
                            RulesScreen(container.repository, caps, { navController.popBackStack() }, onShowMessage)
                        }

                        composable(SupportRoutes.STATS) {
                            StatsScreen(container.repository) { navController.popBackStack() }
                        }

                        composable(SupportRoutes.SETTINGS_INDEX) {
                            SettingsIndexScreen(
                                caps = caps,
                                onBack = { navController.popBackStack() },
                                onOpenTab = { t -> navController.navigate(SupportRoutes.settingsTab(t)) },
                            )
                        }

                        composable(
                            SupportRoutes.SETTINGS_DETAIL,
                            arguments = listOf(navArgument("tab") { type = NavType.StringType }),
                        ) { entry ->
                            val tab = Uri.decode(entry.arguments?.getString("tab").orEmpty())
                            SettingsDetailScreen(tab, container.repository, caps, { navController.popBackStack() }, onShowMessage)
                        }

                        composable(SupportRoutes.MY_STATUS) {
                            MyStatusScreen(
                                repository = container.repository,
                                onBack = { navController.popBackStack() },
                                onOpenNotifications = { navController.navigate(SupportRoutes.NOTIFICATIONS) },
                                onOpenAccount = { navController.navigate(SupportRoutes.ACCOUNT) },
                                onShowMessage = onShowMessage,
                            )
                        }

                        composable(SupportRoutes.NOTIFICATIONS) {
                            NotificationsScreen(container.repository, { navController.popBackStack() }, onShowMessage)
                        }

                        composable(SupportRoutes.ACCOUNT) {
                            AccountScreen(
                                repository = container.repository,
                                caps = caps,
                                environment = env,
                                appearanceMode = appearanceMode,
                                onSetAppearance = onSetAppearance,
                                onOpenThemeEditor = { navController.navigate(SupportRoutes.THEME_EDITOR) },
                                debugModeEnabled = debugModeEnabled,
                                debugOverlayEnabled = debugOverlayEnabled,
                                onSetDebugMode = onSetDebugMode,
                                onSetDebugOverlay = onSetDebugOverlay,
                                onOpenDebug = { navController.navigate(SupportRoutes.DEBUG) },
                                onSignOut = onSignOut,
                                onBack = { navController.popBackStack() },
                                onShowMessage = onShowMessage,
                            )
                        }

                        composable(SupportRoutes.THEME_EDITOR) {
                            ThemeEditorScreen(
                                config = themeConfig,
                                onUpdate = onUpdateThemeConfig,
                                onReset = onResetThemeConfig,
                                onBack = { navController.popBackStack() },
                                onShowMessage = onShowMessage,
                            )
                        }

                        composable(SupportRoutes.DEBUG) {
                            DebugScreen(
                                telemetry = container.debugTelemetry,
                                logcatManager = container.logcatManager,
                                envLabel = env.label,
                                streamState = streamState,
                                debugOverlayEnabled = debugOverlayEnabled,
                                logWordWrap = logWordWrap,
                                onToggleOverlay = onSetDebugOverlay,
                                onToggleWordWrap = onSetLogWordWrap,
                                onOpenUrl = onOpenExternalUrl,
                                onBack = { navController.popBackStack() },
                                onShowMessage = onShowMessage,
                            )
                        }
                    }
                }
            }
        }

        // Global click-through Minecraft F3-style debug overlay across every screen
        if (debugOverlayEnabled) {
            MinecraftDebugOverlay(
                telemetry = container.debugTelemetry,
                currentRoute = currentRoute,
                envLabel = env.label,
                streamState = streamState,
            )
        }

        // Discord-style floating top in-app notification banner (never covers bottom composer/nav)
        DiscordTopNotificationHost(
            message = activeToast,
            onDismiss = { activeToast = null },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
    }
}

@Composable
private fun DiscordTopNotificationHost(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragOffsetY by remember(message) { mutableFloatStateOf(0f) }

    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically(initialOffsetY = { -it - 40 }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it - 40 }) + fadeOut(),
        modifier = modifier,
    ) {
        val text = message.orEmpty()
        val lower = text.lowercase()
        val (icon, accentColor, bgColor) = when {
            lower.contains("fail") || lower.contains("error") || lower.contains("couldn") || lower.contains("invalid") -> {
                Triple(Icons.Default.ErrorOutline, SupportTheme.colors.dangerInk, SupportTheme.colors.dangerSurface)
            }
            lower.contains("warn") || lower.contains("pause") || lower.contains("flag") || lower.contains("revoke") -> {
                Triple(Icons.Default.WarningAmber, SupportTheme.colors.noteInk, SupportTheme.colors.noteSurface)
            }
            lower.contains("sent") || lower.contains("saved") || lower.contains("updated") ||
                lower.contains("resolved") || lower.contains("claimed") || lower.contains("merged") ||
                lower.contains("copied") || lower.contains("reset") -> {
                Triple(Icons.Default.CheckCircle, SupportTheme.colors.successInk, SupportTheme.colors.successSurface)
            }
            else -> Triple(Icons.Default.Info, MaterialTheme.colorScheme.primary, SupportTheme.colors.surfaceAlt)
        }

        Surface(
            color = bgColor,
            shape = RoundedCornerShape(14.dp),
            shadowElevation = 6.dp,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .graphicsLayer { translationY = dragOffsetY.coerceAtMost(0f) }
                .border(1.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                .pointerInput(message) {
                    detectVerticalDragGestures(
                        onVerticalDrag = { _, delta ->
                            dragOffsetY = (dragOffsetY + delta).coerceAtMost(0f)
                        },
                        onDragEnd = {
                            if (dragOffsetY < -36f) onDismiss()
                            dragOffsetY = 0f
                        },
                        onDragCancel = { dragOffsetY = 0f },
                    )
                }
                .clickable(onClick = onDismiss)
                .testTag("discord_top_notification"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = SupportTheme.colors.mutedInk, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

private fun tabLabel(tab: RootTab): String = when (tab) {
    RootTab.HOME -> "Home"
    RootTab.TICKETS -> "Tickets"
    RootTab.FEED -> "Feed"
    RootTab.MORE -> "More"
}

private fun tabIcon(tab: RootTab, selected: Boolean) = when (tab) {
    RootTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
    RootTab.TICKETS -> if (selected) Icons.Filled.Inbox else Icons.Outlined.Inbox
    RootTab.FEED -> if (selected) Icons.Filled.Notifications else Icons.Outlined.Notifications
    RootTab.MORE -> if (selected) Icons.Filled.GridView else Icons.Outlined.GridView
}
