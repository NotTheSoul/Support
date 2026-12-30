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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import dev.soul.support.ui.components.ErrorInlineCard
import dev.soul.support.ui.components.OfflineBanner
import dev.soul.support.ui.components.PrimaryPillButton
import dev.soul.support.ui.components.SectionHeader
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.SkeletonTicketList
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.components.formatRelativeAge
import dev.soul.support.ui.components.toneColors
import dev.soul.support.ui.theme.ExpressiveDimens
import dev.soul.support.ui.theme.ExpressiveIconCircle
import dev.soul.support.ui.theme.HeroCookieShape
import dev.soul.support.ui.theme.ScallopIconBadge
import dev.soul.support.ui.theme.ScallopInitialsBadge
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
private val HOME_MINE_FILTER = TicketFilter(view = QueueView.MINE)
private val HOME_WS_REGEX = Regex("""\s+""")

private val STAFF_AVATAR_PALETTE = listOf(
    Color(0xFF1F3654) to Color(0xFFB3D2FF),
    Color(0xFF2E2244) to Color(0xFFD5BEFF),
    Color(0xFF12362C) to Color(0xFF6CE2B1),
    Color(0xFF3E2D16) to Color(0xFFF3C382),
    Color(0xFF3D2228) to Color(0xFFF5A9B0),
)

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
            caps.hasFullQueue -> HOME_MINE_FILTER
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Home",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (caps.canShowTicketsTab) {
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("home_search_button"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(SupportTheme.colors.surfaceAlt),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = "Search tickets",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onOpenAccount,
                    modifier = Modifier.testTag("home_profile_button"),
                ) {
                    ScallopInitialsBadge(
                        name = caps.username,
                        backgroundColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        sizeDp = 42.dp,
                        showStatusDot = true,
                        statusDotColor = SupportTheme.colors.successInk,
                        dotBorderColor = MaterialTheme.colorScheme.background,
                    )
                }
            }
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
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 20.dp),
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
                    // 1. Expressive Hero "Your next ticket" card (matches wireframe Pages 2 & 3)
                    item(key = "hero_next_ticket") {
                        val ticket = nextTicket
                        val isNextUnread = ticket != null && isTicketEffectivelyUnread(
                            backendUnread = ticket.unread,
                            ticketUpdatedAtMs = ticket.updatedAt.toEpochMilli(),
                            lastReadAtMs = localReadTimestamps["$envId|${ticket.id.value}"],
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(ExpressiveDimens.HeroRadius),
                            color = SupportTheme.colors.selectedSurface,
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Reply,
                                                contentDescription = null,
                                                tint = SupportTheme.colors.selectedInk,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            val claimLabel = myStatus?.let { "${it.claims} of ${it.maxClaims} claims" }
                                            Text(
                                                text = listOfNotNull(
                                                    if (caps.hasFullQueue) "Your next ticket" else "Next escalated",
                                                    claimLabel,
                                                ).joinToString(" · "),
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                color = SupportTheme.colors.selectedInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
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
                                        if (ticket != null) {
                                            Text(
                                                text = ticket.subject,
                                                style = MaterialTheme.typography.headlineMedium.copy(
                                                    fontWeight = FontWeight.ExtraBold,
                                                ),
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${ticket.number} · ${ticket.contactName ?: "Player"} · ${formatRelativeAge(now, ticket.updatedAt)} ago",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = SupportTheme.colors.mutedInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        } else {
                                            Text(
                                                text = "You’re caught up",
                                                style = MaterialTheme.typography.headlineMedium.copy(
                                                    fontWeight = FontWeight.ExtraBold,
                                                ),
                                                color = MaterialTheme.colorScheme.onBackground,
                                            )
                                            Text(
                                                text = if (caps.hasFullQueue) {
                                                    "No claimed tickets waiting right now."
                                                } else {
                                                    "No escalated tickets waiting for review."
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = SupportTheme.colors.mutedInk,
                                            )
                                        }
                                    }
                                    ScallopIconBadge(
                                        icon = Icons.Default.ViewInAr,
                                        backgroundColor = MaterialTheme.colorScheme.primary,
                                        iconTint = MaterialTheme.colorScheme.onPrimary,
                                        sizeDp = 72.dp,
                                        iconSizeDp = 32.dp,
                                        shape = HeroCookieShape,
                                    )
                                }
                                if (ticket != null) {
                                    PrimaryPillButton(
                                        text = "Open ticket",
                                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                                        onClick = { onOpenTicket(ticket.id) },
                                        testTag = "home_open_next_ticket_button",
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else if (caps.canShowTicketsTab) {
                                    PrimaryPillButton(
                                        text = if (caps.hasFullQueue) "Check Up for grabs" else "Open Tickets",
                                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                                        onClick = {
                                            onOpenQueue(if (caps.hasFullQueue) QueueView.UP_FOR_GRABS else QueueView.ESCALATED)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }

                    // 2. Expressive 3×2 Queue overview bento grid (nested rounded corners!)
                    item(key = "queue_overview_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap)) {
                            SectionHeader(
                                title = "Queue overview",
                                actionLabel = if (caps.canViewStats) "Statistics" else null,
                                onAction = if (caps.canViewStats) onOpenStats else null,
                            )
                            Spacer(Modifier.height(2.dp))
                            val mineText = myStatus?.claims?.toString() ?: "—"
                            val grabsText = upForGrabsCountLabel ?: "—"
                            val escText = escalatedCountLabel ?: "—"
                            val totalText = stats?.totalCreated?.toString() ?: "—"
                            val openText = stats?.openCount?.toString() ?: openCountLabel ?: "—"
                            val liveText = liveCountLabel ?: "—"

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap),
                            ) {
                                BentoMetricTile(
                                    value = mineText,
                                    label = "Mine",
                                    valueColor = MaterialTheme.colorScheme.primary,
                                    bgColor = SupportTheme.colors.selectedSurface,
                                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 6.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                                    testTag = "home_kpi_claimed",
                                    onClick = { onOpenQueue(if (caps.hasFullQueue) QueueView.MINE else QueueView.ESCALATED) },
                                    modifier = Modifier.weight(1f),
                                )
                                BentoMetricTile(
                                    value = grabsText,
                                    label = "Unassigned",
                                    valueColor = MaterialTheme.colorScheme.onBackground,
                                    bgColor = SupportTheme.colors.surfaceAlt,
                                    shape = RoundedCornerShape(6.dp),
                                    testTag = "home_kpi_grabs",
                                    onClick = { onOpenQueue(QueueView.UP_FOR_GRABS) },
                                    modifier = Modifier.weight(1f),
                                )
                                BentoMetricTile(
                                    value = escText,
                                    label = "Escalated",
                                    valueColor = SupportTheme.colors.noteInk,
                                    bgColor = SupportTheme.colors.surfaceAlt,
                                    shape = RoundedCornerShape(topStart = 6.dp, topEnd = 22.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                                    testTag = "home_kpi_escalated",
                                    onClick = { onOpenQueue(QueueView.ESCALATED) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap),
                            ) {
                                BentoMetricTile(
                                    value = totalText,
                                    label = "Last 30 days",
                                    valueColor = MaterialTheme.colorScheme.primary,
                                    bgColor = SupportTheme.colors.selectedSurface,
                                    shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 22.dp, bottomEnd = 6.dp),
                                    testTag = "home_kpi_total",
                                    onClick = { if (caps.canViewStats) onOpenStats() else onOpenQueue(QueueView.ALL) },
                                    modifier = Modifier.weight(1f),
                                )
                                BentoMetricTile(
                                    value = openText,
                                    label = "Open",
                                    valueColor = MaterialTheme.colorScheme.onBackground,
                                    bgColor = SupportTheme.colors.surfaceAlt,
                                    shape = RoundedCornerShape(6.dp),
                                    testTag = "home_kpi_open",
                                    onClick = { onOpenQueue(QueueView.OPEN) },
                                    modifier = Modifier.weight(1f),
                                )
                                BentoMetricTile(
                                    value = liveText,
                                    label = "Frost live",
                                    valueColor = SupportTheme.colors.noteInk,
                                    bgColor = SupportTheme.colors.surfaceAlt,
                                    shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 6.dp, bottomEnd = 22.dp),
                                    testTag = "home_chip_live",
                                    onClick = { onOpenQueue(QueueView.LIVE) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    // 3. Support team horizontal card (honestly reports online if provided, otherwise available vs away)
                    if (staffRoster.isNotEmpty()) {
                        item(key = "support_team_section") {
                            SupportTeamExpressiveCard(
                                roster = staffRoster,
                                now = now,
                            )
                        }
                    }

                    // 4. Incidents status pill card (matches wireframe Page 2)
                    if (caps.hasFullQueue) {
                        item(key = "incidents_status_card") {
                            val hasIncidents = activeIncidentCount > 0
                            val tone = if (hasIncidents) Tone.NOTE else Tone.SUCCESS
                            val (iconBg, iconFg) = toneColors(tone)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(SupportTheme.colors.surfaceAlt)
                                    .clickable(role = Role.Button, onClick = onOpenIncidents)
                                    .testTag("home_incidents_banner")
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ExpressiveIconCircle(
                                    icon = if (hasIncidents) Icons.Default.WarningAmber else Icons.Default.CheckCircle,
                                    backgroundColor = iconBg,
                                    iconTint = iconFg,
                                    sizeDp = 42.dp,
                                    iconSizeDp = 21.dp,
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = if (hasIncidents) "$activeIncidentCount active incident${if (activeIncidentCount == 1) "" else "s"}" else "No active incidents",
                                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Text(
                                        text = "View incidents and candidates",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SupportTheme.colors.mutedInk,
                                    )
                                }
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = SupportTheme.colors.mutedInk,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    // 5. Needs attention (grouped expressive cards!)
                    if (caps.canAccessMeStatusAndFeed) {
                        val exceptions = feedItems.sortedByDescending { it.overdue }.take(2)
                        item(key = "needs_attention_section") {
                            Column(verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap)) {
                                SectionHeader(
                                    title = "Needs attention",
                                    actionLabel = "Open feed",
                                    onAction = onOpenFeed,
                                )
                                Spacer(Modifier.height(2.dp))
                                if (exceptions.isEmpty()) {
                                    SettingsListRow(
                                        title = "All clear",
                                        subtitle = "No urgent alerts or pending handovers.",
                                        icon = Icons.Default.CheckCircle,
                                        tone = Tone.SUCCESS,
                                        groupIndex = 0,
                                        groupCount = 1,
                                        onClick = onOpenFeed,
                                    )
                                } else {
                                    exceptions.forEachIndexed { idx, item ->
                                        SettingsListRow(
                                            title = item.title,
                                            subtitle = item.subtitle.ifBlank { item.reason },
                                            icon = when {
                                                item.approvalId != null -> Icons.Default.Link
                                                item.overdue -> Icons.Default.ErrorOutline
                                                item.reason.contains("handover", ignoreCase = true) -> Icons.Default.SwapHoriz
                                                item.kind == "ticket" -> Icons.Default.ConfirmationNumber
                                                else -> Icons.Default.Notifications
                                            },
                                            tone = when {
                                                item.approvalId != null -> Tone.FROST
                                                item.overdue -> Tone.NOTE
                                                else -> Tone.INFO
                                            },
                                            groupIndex = idx,
                                            groupCount = exceptions.size,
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
                        }
                    }

                    // 6. Quick access (grouped expressive cards!)
                    item(key = "quick_access_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap)) {
                            SectionHeader(
                                title = "Quick access",
                                actionLabel = if (caps.canShowTicketsTab) "All queues" else null,
                                onAction = if (caps.canShowTicketsTab) ({ onOpenQueue(QueueView.UP_FOR_GRABS) }) else null,
                            )
                            Spacer(Modifier.height(2.dp))
                            if (caps.hasFullQueue) {
                                val grabsSub = if (upForGrabsCountLabel != null) {
                                    "$upForGrabsCountLabel unassigned · Longest wait first"
                                } else {
                                    "Longest wait first"
                                }
                                SettingsListRow(
                                    title = "Up for grabs",
                                    subtitle = grabsSub,
                                    icon = Icons.Default.Inbox,
                                    tone = Tone.INFO,
                                    groupIndex = 0,
                                    groupCount = 3,
                                    onClick = { onOpenQueue(QueueView.UP_FOR_GRABS) },
                                    testTag = "home_quick_up_for_grabs",
                                )
                                SettingsListRow(
                                    title = "Watching",
                                    subtitle = "Updates on tickets you follow",
                                    icon = Icons.Default.Visibility,
                                    tone = Tone.FROST,
                                    groupIndex = 1,
                                    groupCount = 3,
                                    onClick = { onOpenQueue(QueueView.WATCHING) },
                                    testTag = "home_quick_watching",
                                )
                                SettingsListRow(
                                    title = "Active incidents",
                                    subtitle = if (activeIncidentCount > 0) "$activeIncidentCount active" else "View incidents and candidates",
                                    icon = Icons.Default.WarningAmber,
                                    tone = Tone.NOTE,
                                    groupIndex = 2,
                                    groupCount = 3,
                                    onClick = onOpenIncidents,
                                    testTag = "home_quick_incidents",
                                )
                            } else if (caps.isSupportDev) {
                                SettingsListRow(
                                    title = "Escalated tickets",
                                    subtitle = "Requests assigned to your projects",
                                    icon = Icons.Default.Inbox,
                                    tone = Tone.FROST,
                                    groupIndex = 0,
                                    groupCount = 1,
                                    onClick = { onOpenQueue(QueueView.ESCALATED) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoMetricTile(
    value: String,
    label: String,
    valueColor: Color,
    bgColor: Color,
    shape: RoundedCornerShape,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .heightIn(min = 84.dp)
            .clip(shape)
            .background(bgColor)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 8.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum",
            ),
            color = valueColor,
            maxLines = 1,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = SupportTheme.colors.mutedInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SupportTeamExpressiveCard(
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
            hasExplicitOnline -> "$onlineCount online"
            awayCount > 0 -> "$availableCount available"
            else -> "$availableCount available"
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionHeader(
            title = "Support team",
            actionLabel = summaryText,
            onAction = {},
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(SupportTheme.colors.surfaceAlt)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            sorted.forEachIndexed { idx, member ->
                val isAway = member.awayUntil != null && member.awayUntil.isAfter(now)
                val (bg, fg) = STAFF_AVATAR_PALETTE[idx % STAFF_AVATAR_PALETTE.size]
                val dotColor: Color? = when {
                    member.online == true -> SupportTheme.colors.successInk
                    isAway -> SupportTheme.colors.noteInk
                    member.online == false -> SupportTheme.colors.mutedInk.copy(alpha = 0.55f)
                    else -> null
                }
                val initials = remember(member.name) {
                    val parts = member.name.trim().split(HOME_WS_REGEX).filter { it.isNotEmpty() }
                    when {
                        parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}"
                        parts.size == 1 -> parts[0].take(2)
                        else -> "ST"
                    }.uppercase()
                }
                Column(
                    modifier = Modifier.width(58.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(modifier = Modifier.size(42.dp)) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(bg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                                color = fg,
                                maxLines = 1,
                            )
                        }
                        if (dotColor != null) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .align(Alignment.BottomEnd)
                                    .clip(CircleShape)
                                    .background(SupportTheme.colors.surfaceAlt)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                        }
                    }
                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (isAway) "Away" else "${member.claims}/${member.maxClaims}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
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
