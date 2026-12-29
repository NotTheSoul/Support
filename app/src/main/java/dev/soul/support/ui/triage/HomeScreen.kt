package dev.soul.support.ui.triage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AssignmentInd
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.soul.support.core.model.QueueView
import dev.soul.support.core.model.StaffRef
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.core.model.TicketFilter
import dev.soul.support.core.model.TicketId
import dev.soul.support.core.model.isTicketEffectivelyUnread
import dev.soul.support.core.network.ApiResult
import dev.soul.support.data.support.InvalidationSignal
import dev.soul.support.data.support.SupportJsonParsers
import dev.soul.support.data.support.SupportRepository
import dev.soul.support.ui.StreamBannerState
import dev.soul.support.ui.components.AvatarInitials
import dev.soul.support.ui.components.ErrorInlineCard
import dev.soul.support.ui.components.OfflineBanner
import dev.soul.support.ui.components.PrimaryPillButton
import dev.soul.support.ui.components.SectionHeader
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.SkeletonTicketList
import dev.soul.support.ui.components.StatusBadge
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.components.formatRelativeAge
import dev.soul.support.ui.components.toneColors
import dev.soul.support.ui.theme.SupportTheme
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.Instant

private fun formatPageCount(page: SupportJsonParsers.TicketPage?): String? {
    page ?: return null
    return if (page.nextCursor != null) "${page.items.size}+" else "${page.items.size}"
}

private val HOME_UP_FOR_GRABS_FILTER = TicketFilter(view = QueueView.UP_FOR_GRABS)
private val HOME_OPEN_FILTER = TicketFilter(view = QueueView.OPEN)
private val HOME_LIVE_FILTER = TicketFilter(view = QueueView.LIVE)
private val HOME_ESCALATED_FILTER = TicketFilter(view = QueueView.ESCALATED)
private val HOME_INITIALS_REGEX = Regex("""\s+""")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repository: SupportRepository,
    caps: SupportCapabilities,
    streamState: StreamBannerState,
    onReconnectSse: () -> Unit,
    onOpenTicket: (TicketId) -> Unit,
    onOpenQueue: (QueueView) -> Unit,
    onOpenFeed: () -> Unit,
    onOpenIncidents: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenApproval: (String) -> Unit,
    onOpenStats: () -> Unit = {},
    envId: String = "prod",
    localReadTimestamps: Map<String, Long> = emptyMap(),
) {
    val scope = rememberCoroutineScope()
    val homeTicketFilter = remember(caps.hasFullQueue, caps.isSupportDev) {
        when {
            caps.hasFullQueue -> TicketFilter(view = QueueView.MINE)
            caps.isSupportDev -> HOME_ESCALATED_FILTER
            else -> null
        }
    }
    var myStatus by remember { mutableStateOf(repository.peekMyStatus()) }
    var nextTicket by remember { mutableStateOf(homeTicketFilter?.let { repository.peekTicketList(it)?.items?.firstOrNull() }) }
    var feedItems by remember { mutableStateOf(repository.peekFeed().orEmpty()) }
    var activeIncidentCount by remember { mutableStateOf(repository.peekIncidents("active")?.size ?: 0) }
    var stats by remember { mutableStateOf(if (caps.canViewStats) repository.peekStats(30) else null) }
    var staffRoster by remember { mutableStateOf(repository.peekStaffRoster().orEmpty()) }
    var openCountLabel by remember { mutableStateOf(formatPageCount(repository.peekTicketList(HOME_OPEN_FILTER))) }
    var upForGrabsCountLabel by remember { mutableStateOf(formatPageCount(repository.peekTicketList(HOME_UP_FOR_GRABS_FILTER))) }
    var liveCountLabel by remember { mutableStateOf(formatPageCount(repository.peekTicketList(HOME_LIVE_FILTER))) }
    var escalatedCountLabel by remember { mutableStateOf(formatPageCount(repository.peekTicketList(HOME_ESCALATED_FILTER))) }

    var loading by remember {
        mutableStateOf(myStatus == null && nextTicket == null && feedItems.isEmpty() && stats == null && staffRoster.isEmpty())
    }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun loadHome(isRefresh: Boolean = false, showIndicator: Boolean = true, forceRefresh: Boolean = false) {
        val hasCached = myStatus != null || nextTicket != null || feedItems.isNotEmpty() || stats != null || staffRoster.isNotEmpty()
        if (isRefresh) {
            if (showIndicator) refreshing = true
        } else if (!hasCached) {
            loading = true
        }
        error = null
        coroutineScope {
            val statusDeferred = if (caps.canAccessMeStatusAndFeed) async { repository.getMyStatus(forceRefresh = forceRefresh) } else null
            val feedDeferred = if (caps.canAccessMeStatusAndFeed) async { repository.getFeed(forceRefresh = forceRefresh) } else null
            val mineDeferred = homeTicketFilter?.let { filter ->
                async { repository.listTickets(filter, forceRefresh = forceRefresh) }
            }
            val incidentsDeferred = if (caps.hasFullQueue) async { repository.listIncidents("active", forceRefresh = forceRefresh) } else null
            val statsDeferred = if (caps.canViewStats) async { repository.getStats(30, forceRefresh = forceRefresh) } else null
            val rosterDeferred = if (caps.hasFullQueue || caps.canAssignSupport || caps.canManageSupport) {
                async { repository.getStaffRoster(forceRefresh = forceRefresh) }
            } else null
            val openDeferred = if (caps.hasFullQueue) async { repository.listTickets(HOME_OPEN_FILTER, forceRefresh = forceRefresh) } else null
            val grabsDeferred = if (caps.hasFullQueue) async { repository.listTickets(HOME_UP_FOR_GRABS_FILTER, forceRefresh = forceRefresh) } else null
            val liveDeferred = if (caps.hasFullQueue) async { repository.listTickets(HOME_LIVE_FILTER, forceRefresh = forceRefresh) } else null
            val escalatedDeferred = if (caps.hasFullQueue || caps.isSupportDev) {
                if (homeTicketFilter == HOME_ESCALATED_FILTER) mineDeferred
                else async { repository.listTickets(HOME_ESCALATED_FILTER, forceRefresh = forceRefresh) }
            } else null

            when (val sr = statusDeferred?.await()) {
                is ApiResult.Ok -> myStatus = sr.value
                is ApiResult.Err -> error = sr.message
                null -> Unit
            }
            when (val fr = feedDeferred?.await()) {
                is ApiResult.Ok -> feedItems = fr.value
                is ApiResult.Err -> if (error == null) error = fr.message
                null -> Unit
            }
            when (val mr = mineDeferred?.await()) {
                is ApiResult.Ok -> nextTicket = mr.value.items.firstOrNull()
                is ApiResult.Err -> if (error == null) error = mr.message
                null -> Unit
            }
            when (val ir = incidentsDeferred?.await()) {
                is ApiResult.Ok -> activeIncidentCount = ir.value.size
                else -> Unit
            }
            when (val str = statsDeferred?.await()) {
                is ApiResult.Ok -> stats = str.value
                else -> Unit
            }
            when (val rr = rosterDeferred?.await()) {
                is ApiResult.Ok -> staffRoster = rr.value
                else -> Unit
            }
            when (val or = openDeferred?.await()) {
                is ApiResult.Ok -> openCountLabel = formatPageCount(or.value)
                else -> Unit
            }
            when (val gr = grabsDeferred?.await()) {
                is ApiResult.Ok -> upForGrabsCountLabel = formatPageCount(gr.value)
                else -> Unit
            }
            when (val lr = liveDeferred?.await()) {
                is ApiResult.Ok -> liveCountLabel = formatPageCount(lr.value)
                else -> Unit
            }
            when (val er = escalatedDeferred?.await()) {
                is ApiResult.Ok -> escalatedCountLabel = formatPageCount(er.value)
                else -> Unit
            }
        }
        loading = false
        refreshing = false
    }

    LaunchedEffect(Unit) { loadHome(forceRefresh = false) }
    LaunchedEffect(Unit) {
        repository.invalidations.collect { sig ->
            if (sig is InvalidationSignal.QueuesAndFeed || sig is InvalidationSignal.Resync || sig is InvalidationSignal.TicketChanged) {
                loadHome(isRefresh = true, showIndicator = false, forceRefresh = true)
            }
        }
    }

    val initials = remember(caps.username) {
        caps.username.trim().split(HOME_INITIALS_REGEX).filter { it.isNotEmpty() }
            .let { if (it.size >= 2) "${it[0].first()}${it[1].first()}" else caps.username.take(2) }
            .uppercase()
            .ifBlank { "ST" }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                expandedHeight = 48.dp,
                windowInsets = WindowInsets(0),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = {
                    Text(
                        "Home",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.semantics { heading() },
                    )
                },
                actions = {
                    if (caps.canShowTicketsTab) {
                        IconButton(
                            onClick = onOpenSearch,
                            modifier = Modifier.testTag("home_search_button"),
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Search tickets")
                        }
                    }
                    IconButton(
                        onClick = onOpenAccount,
                        modifier = Modifier.testTag("home_profile_button"),
                    ) {
                        val profileCorner = (34f * SupportTheme.config.avatarRadiusPercent.coerceIn(0, 50) / 100f).dp
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(profileCorner))
                                .background(SupportTheme.colors.selectedSurface),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                initials,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = SupportTheme.colors.selectedInk,
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { scope.launch { loadHome(isRefresh = true, forceRefresh = true) } },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val now = remember(nextTicket, feedItems, staffRoster, stats) { Instant.now() }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (streamState is StreamBannerState.Reconnecting) {
                    item(key = "stream_banner") {
                        OfflineBanner(
                            message = "Reconnecting in ${streamState.retryInSeconds}s. ${streamState.reason}.",
                            onRetry = onReconnectSse,
                        )
                    }
                }
                if (error != null && nextTicket == null && feedItems.isEmpty() && myStatus == null && stats == null) {
                    item(key = "home_error") {
                        ErrorInlineCard(message = error!!, onRetry = { scope.launch { loadHome(forceRefresh = true) } })
                    }
                }
                if (loading && nextTicket == null && feedItems.isEmpty() && stats == null) {
                    item(key = "home_skeleton") { SkeletonTicketList(count = 5) }
                } else {
                    // 1. Glanceable Dashboard Header
                    item(key = "dashboard_header") {
                        SectionHeader(
                            title = "Dashboard",
                            actionLabel = if (caps.canViewStats) "Full stats" else null,
                            onAction = if (caps.canViewStats) onOpenStats else null,
                        )
                    }

                    // 2. 2×2 Primary KPI Grid
                    item(key = "dashboard_kpi_grid") {
                        val totalText = stats?.totalCreated?.toString() ?: "—"
                        val openText = stats?.openCount?.toString() ?: openCountLabel ?: "—"
                        val myClaimedText = myStatus?.claims?.toString() ?: "—"
                        val myClaimedSub = myStatus?.let { "of ${it.maxClaims} max" } ?: "Your queue"
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DashboardMetricCard(
                                    label = "Total tickets",
                                    value = totalText,
                                    subtitle = "Last 30 days",
                                    icon = Icons.Default.ConfirmationNumber,
                                    tone = Tone.INFO,
                                    modifier = Modifier.weight(1f),
                                    testTag = "home_kpi_total",
                                    onClick = {
                                        if (caps.canViewStats) onOpenStats() else onOpenQueue(QueueView.ALL)
                                    },
                                )
                                DashboardMetricCard(
                                    label = "Open tickets",
                                    value = openText,
                                    subtitle = "Active queue",
                                    icon = Icons.Default.Inbox,
                                    tone = Tone.SUCCESS,
                                    modifier = Modifier.weight(1f),
                                    testTag = "home_kpi_open",
                                    onClick = { onOpenQueue(QueueView.OPEN) },
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DashboardMetricCard(
                                    label = "My claimed",
                                    value = myClaimedText,
                                    subtitle = myClaimedSub,
                                    icon = Icons.Default.AssignmentInd,
                                    tone = Tone.FROST,
                                    modifier = Modifier.weight(1f),
                                    testTag = "home_kpi_claimed",
                                    onClick = {
                                        onOpenQueue(if (caps.hasFullQueue) QueueView.MINE else QueueView.ESCALATED)
                                    },
                                )
                                if (caps.hasFullQueue) {
                                    DashboardMetricCard(
                                        label = "Up for grabs",
                                        value = upForGrabsCountLabel ?: "—",
                                        subtitle = "Waiting on staff",
                                        icon = Icons.Default.Schedule,
                                        tone = Tone.NOTE,
                                        modifier = Modifier.weight(1f),
                                        testTag = "home_kpi_grabs",
                                        onClick = { onOpenQueue(QueueView.UP_FOR_GRABS) },
                                    )
                                } else {
                                    DashboardMetricCard(
                                        label = "Escalated",
                                        value = escalatedCountLabel ?: "—",
                                        subtitle = "For your projects",
                                        icon = Icons.Default.PriorityHigh,
                                        tone = Tone.NOTE,
                                        modifier = Modifier.weight(1f),
                                        testTag = "home_kpi_escalated",
                                        onClick = { onOpenQueue(QueueView.ESCALATED) },
                                    )
                                }
                            }
                        }
                    }

                    // 3. Compact Glance Chips Strip
                    if (caps.hasFullQueue || caps.isSupportDev || caps.canViewStats) {
                        item(key = "dashboard_glance_strip") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (caps.hasFullQueue) {
                                    GlancePill(
                                        label = "Frost live",
                                        value = liveCountLabel ?: "—",
                                        icon = Icons.Default.SmartToy,
                                        tone = Tone.FROST,
                                        onClick = { onOpenQueue(QueueView.LIVE) },
                                        testTag = "home_chip_live",
                                    )
                                    GlancePill(
                                        label = "Escalated",
                                        value = escalatedCountLabel ?: "—",
                                        icon = Icons.Default.PriorityHigh,
                                        tone = Tone.NOTE,
                                        onClick = { onOpenQueue(QueueView.ESCALATED) },
                                        testTag = "home_chip_escalated",
                                    )
                                    GlancePill(
                                        label = "Incidents",
                                        value = activeIncidentCount.toString(),
                                        icon = Icons.Default.WarningAmber,
                                        tone = if (activeIncidentCount > 0) Tone.DANGER else Tone.NEUTRAL,
                                        onClick = onOpenIncidents,
                                        testTag = "home_chip_incidents",
                                    )
                                }
                                stats?.medianFirstReplyMinutes?.let { mins ->
                                    GlancePill(
                                        label = "1st reply",
                                        value = "${mins}m",
                                        icon = Icons.Default.BarChart,
                                        tone = Tone.INFO,
                                        onClick = onOpenStats,
                                        testTag = "home_chip_first_reply",
                                    )
                                }
                            }
                        }
                    }

                    // 4. Support Team Card (honestly reflects real backend presence/away data)
                    if (staffRoster.isNotEmpty()) {
                        item(key = "dashboard_team_card") {
                            SupportTeamCard(
                                roster = staffRoster,
                                now = now,
                            )
                        }
                    }

                    // --- Existing Home Sections Moved Downward ---

                    // 5. Hero "My next ticket" card composed from real /tickets + /me/status
                    item(key = "my_next_ticket_card") {
                        Spacer(Modifier.height(2.dp))
                        val ticket = nextTicket
                        val isNextUnread = ticket != null && isTicketEffectivelyUnread(
                            backendUnread = ticket.unread,
                            ticketUpdatedAtMs = ticket.updatedAt.toEpochMilli(),
                            lastReadAtMs = localReadTimestamps["$envId|${ticket.id.value}"],
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = SupportTheme.colors.selectedSurface,
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        StatusBadge(
                                            text = if (caps.hasFullQueue) "My next ticket" else "Next escalated",
                                            tone = Tone.NEUTRAL,
                                        )
                                        if (isNextUnread) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary),
                                            )
                                        }
                                    }
                                    myStatus?.let { st ->
                                        Text(
                                            text = "${st.claims} / ${st.maxClaims} claims",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = SupportTheme.colors.selectedInk,
                                        )
                                    }
                                }
                                if (ticket != null) {
                                    Text(
                                        text = ticket.subject,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${ticket.number} · ${ticket.contactName ?: "Player"} · ${formatRelativeAge(now, ticket.updatedAt)} ago",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SupportTheme.colors.mutedInk,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    PrimaryPillButton(
                                        text = "Open ticket",
                                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                                        onClick = { onOpenTicket(ticket.id) },
                                        testTag = "home_open_next_ticket_button",
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    Text(
                                        text = "You’re caught up",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Text(
                                        text = if (caps.hasFullQueue) {
                                            "No claimed tickets are waiting on you right now."
                                        } else {
                                            "No escalated tickets are waiting for review."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SupportTheme.colors.mutedInk,
                                    )
                                    if (caps.canShowTicketsTab) {
                                        PrimaryPillButton(
                                            text = if (caps.hasFullQueue) "Check Up for grabs" else "Open Tickets",
                                            onClick = {
                                                onOpenQueue(if (caps.hasFullQueue) QueueView.UP_FOR_GRABS else QueueView.ESCALATED)
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 6. Up to 2 feed exceptions (never overwhelms Home)
                    if (caps.canAccessMeStatusAndFeed) {
                        val exceptions = feedItems.sortedByDescending { it.overdue }.take(2)
                        item(key = "needs_attention_header") {
                            SectionHeader(
                                title = "Needs attention",
                                actionLabel = "Open feed",
                                onAction = onOpenFeed,
                            )
                        }
                        if (exceptions.isEmpty()) {
                            item(key = "needs_attention_empty") {
                                Text(
                                    "No urgent alerts or pending handovers.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SupportTheme.colors.mutedInk,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                        } else {
                            items(exceptions.size, key = { "exc_${exceptions[it].key}" }) { i ->
                                val item = exceptions[i]
                                SettingsListRow(
                                    title = item.title,
                                    subtitle = item.subtitle.ifBlank { item.reason },
                                    icon = when {
                                        item.approvalId != null -> Icons.Default.Link
                                        item.overdue -> Icons.Default.ErrorOutline
                                        item.reason.contains("handover", ignoreCase = true) -> Icons.Default.SwapHoriz
                                        else -> Icons.Default.Notifications
                                    },
                                    tone = when {
                                        item.approvalId != null -> Tone.FROST
                                        item.overdue -> Tone.DANGER
                                        else -> Tone.NOTE
                                    },
                                    onClick = {
                                        when {
                                            item.approvalId != null -> onOpenApproval(item.approvalId)
                                            item.ticketId != null -> onOpenTicket(item.ticketId)
                                            else -> onOpenFeed()
                                        }
                                    },
                                )
                            }
                        }
                    }

                    // 7. Quick access tailored to role
                    item(key = "quick_access_header") {
                        SectionHeader(
                            title = "Quick access",
                            actionLabel = if (caps.canShowTicketsTab) "All queues" else null,
                            onAction = if (caps.canShowTicketsTab) ({ onOpenQueue(QueueView.UP_FOR_GRABS) }) else null,
                        )
                    }
                    if (caps.hasFullQueue) {
                        item(key = "quick_up_for_grabs") {
                            SettingsListRow(
                                title = "Up for grabs",
                                subtitle = "Longest wait first",
                                icon = Icons.Default.Inbox,
                                tone = Tone.INFO,
                                onClick = { onOpenQueue(QueueView.UP_FOR_GRABS) },
                                testTag = "home_quick_up_for_grabs",
                            )
                        }
                        item(key = "quick_watching") {
                            SettingsListRow(
                                title = "Watching",
                                subtitle = "Updates on tickets you follow",
                                icon = Icons.Default.Visibility,
                                tone = Tone.SUCCESS,
                                onClick = { onOpenQueue(QueueView.WATCHING) },
                                testTag = "home_quick_watching",
                            )
                        }
                        item(key = "quick_incidents") {
                            SettingsListRow(
                                title = "Active incidents",
                                subtitle = if (activeIncidentCount > 0) "$activeIncidentCount active" else "View incidents and candidates",
                                icon = Icons.Default.WarningAmber,
                                tone = Tone.NOTE,
                                onClick = onOpenIncidents,
                                testTag = "home_quick_incidents",
                            )
                        }
                    } else if (caps.isSupportDev) {
                        item(key = "quick_escalated") {
                            SettingsListRow(
                                title = "Escalated tickets",
                                subtitle = "Requests assigned to your projects",
                                icon = Icons.Default.Inbox,
                                tone = Tone.FROST,
                                onClick = { onOpenQueue(QueueView.ESCALATED) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardMetricCard(
    label: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    tone: Tone,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (chipBg, chipFg) = toneColors(tone)
    Surface(
        modifier = modifier
            .heightIn(min = 92.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = SupportTheme.colors.surfaceAlt,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = SupportTheme.colors.mutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(chipBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = chipFg,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = SupportTheme.colors.mutedInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun GlancePill(
    label: String,
    value: String,
    icon: ImageVector,
    tone: Tone,
    testTag: String,
    onClick: () -> Unit,
) {
    val (bg, fg) = toneColors(tone)
    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = SupportTheme.colors.surfaceAlt,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            }
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        lineHeight = 16.sp,
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, lineHeight = 13.sp),
                    color = SupportTheme.colors.mutedInk,
                )
            }
        }
    }
}

@Composable
private fun SupportTeamCard(
    roster: List<StaffRef>,
    now: Instant,
) {
    val hasExplicitOnline = remember(roster) { roster.any { it.online != null } }
    val onlineCount = remember(roster) { roster.count { it.online == true } }
    val awayCount = remember(roster, now) { roster.count { it.awayUntil != null && it.awayUntil.isAfter(now) } }
    val availableCount = remember(roster, awayCount) { (roster.size - awayCount).coerceAtLeast(0) }
    val sorted = remember(roster, now, hasExplicitOnline) {
        roster.sortedWith(
            compareByDescending<StaffRef> { if (hasExplicitOnline) it.online == true else (it.awayUntil == null || !it.awayUntil.isAfter(now)) }
                .thenByDescending { it.claims }
                .thenBy { it.name.lowercase() },
        )
    }

    val summaryText = remember(hasExplicitOnline, onlineCount, availableCount, awayCount, roster.size) {
        when {
            hasExplicitOnline -> "$onlineCount online · ${roster.size} staff"
            awayCount > 0 -> "$availableCount available · $awayCount away"
            else -> "$availableCount available"
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_team_card"),
        shape = RoundedCornerShape(16.dp),
        color = SupportTheme.colors.surfaceAlt,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Support team",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = SupportTheme.colors.mutedInk,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                sorted.forEach { member ->
                    val isAway = member.awayUntil != null && member.awayUntil.isAfter(now)
                    val dotColor: Color? = when {
                        member.online == true -> Color(0xFF22C55E)
                        isAway -> Color(0xFFF59E0B)
                        member.online == false -> SupportTheme.colors.mutedInk.copy(alpha = 0.5f)
                        else -> null
                    }
                    Column(
                        modifier = Modifier.widthIn(min = 56.dp, max = 72.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Box {
                            AvatarInitials(
                                name = member.name,
                                tone = if (isAway) Tone.NEUTRAL else Tone.INFO,
                                sizeDp = 36,
                            )
                            if (dotColor != null) {
                                Box(
                                    modifier = Modifier
                                        .size(11.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(SupportTheme.colors.surfaceAlt)
                                        .padding(1.5.dp)
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                            }
                        }
                        Text(
                            text = member.name,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isAway) "Away" else "${member.claims}/${member.maxClaims}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = SupportTheme.colors.mutedInk,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
