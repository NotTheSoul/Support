package dev.soul.support.ui.triage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.soul.support.core.model.FeedEntry
import dev.soul.support.core.model.MyStatusInfo
import dev.soul.support.core.model.QueueView
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.core.model.TicketFilter
import dev.soul.support.core.model.TicketId
import dev.soul.support.core.model.TicketSummary
import dev.soul.support.core.network.ApiResult
import dev.soul.support.data.support.InvalidationSignal
import dev.soul.support.data.support.SupportRepository
import dev.soul.support.ui.StreamBannerState
import dev.soul.support.ui.components.EmptyOrErrorPane
import dev.soul.support.ui.components.ErrorInlineCard
import dev.soul.support.ui.components.OfflineBanner
import dev.soul.support.ui.components.PrimaryPillButton
import dev.soul.support.ui.components.SectionHeader
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.SkeletonTicketList
import dev.soul.support.ui.components.StatusBadge
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.components.formatRelativeAge
import dev.soul.support.ui.theme.SupportTheme
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.Instant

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
) {
    val scope = rememberCoroutineScope()
    val homeTicketFilter = remember(caps.hasFullQueue, caps.isSupportDev) {
        when {
            caps.hasFullQueue -> TicketFilter(view = QueueView.MINE)
            caps.isSupportDev -> TicketFilter(view = QueueView.ESCALATED)
            else -> null
        }
    }
    var myStatus by remember { mutableStateOf(repository.peekMyStatus()) }
    var nextTicket by remember { mutableStateOf(homeTicketFilter?.let { repository.peekTicketList(it)?.items?.firstOrNull() }) }
    var feedItems by remember { mutableStateOf(repository.peekFeed().orEmpty()) }
    var activeIncidentCount by remember { mutableStateOf(repository.peekIncidents("active")?.size ?: 0) }
    var loading by remember { mutableStateOf(myStatus == null && nextTicket == null && feedItems.isEmpty()) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun loadHome(isRefresh: Boolean = false, showIndicator: Boolean = true, forceRefresh: Boolean = false) {
        val hasCached = myStatus != null || nextTicket != null || feedItems.isNotEmpty()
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
        caps.username.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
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
            val now = remember(nextTicket, feedItems) { Instant.now() }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (streamState is StreamBannerState.Reconnecting) {
                    item {
                        OfflineBanner(
                            message = "Reconnecting in ${streamState.retryInSeconds}s. ${streamState.reason}.",
                            onRetry = onReconnectSse,
                        )
                    }
                }
                if (error != null && nextTicket == null && feedItems.isEmpty() && myStatus == null) {
                    item {
                        ErrorInlineCard(message = error!!, onRetry = { scope.launch { loadHome() } })
                    }
                }
                if (loading && nextTicket == null && feedItems.isEmpty()) {
                    item { SkeletonTicketList(count = 4) }
                } else {
                    // Hero "My next ticket" card composed from real /tickets + /me/status
                    item {
                        val ticket = nextTicket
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
                                    StatusBadge(
                                        text = if (caps.hasFullQueue) "My next ticket" else "Next escalated",
                                        tone = Tone.NEUTRAL,
                                    )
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

                    // Up to 2 feed exceptions (never overwhelms Home)
                    if (caps.canAccessMeStatusAndFeed) {
                        val exceptions = feedItems.sortedByDescending { it.overdue }.take(2)
                        item {
                            SectionHeader(
                                title = "Needs attention",
                                actionLabel = "Open feed",
                                onAction = onOpenFeed,
                            )
                        }
                        if (exceptions.isEmpty()) {
                            item {
                                Text(
                                    "No urgent alerts or pending handovers.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SupportTheme.colors.mutedInk,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                        } else {
                            items(exceptions.size) { i ->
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

                    // Quick access tailored to role
                    item {
                        SectionHeader(
                            title = "Quick access",
                            actionLabel = if (caps.canShowTicketsTab) "All queues" else null,
                            onAction = if (caps.canShowTicketsTab) ({ onOpenQueue(QueueView.UP_FOR_GRABS) }) else null,
                        )
                    }
                    if (caps.hasFullQueue) {
                        item {
                            SettingsListRow(
                                title = "Up for grabs",
                                subtitle = "Longest wait first",
                                icon = Icons.Default.Inbox,
                                tone = Tone.INFO,
                                onClick = { onOpenQueue(QueueView.UP_FOR_GRABS) },
                                testTag = "home_quick_up_for_grabs",
                            )
                        }
                        item {
                            SettingsListRow(
                                title = "Watching",
                                subtitle = "Updates on tickets you follow",
                                icon = Icons.Default.Visibility,
                                tone = Tone.SUCCESS,
                                onClick = { onOpenQueue(QueueView.WATCHING) },
                                testTag = "home_quick_watching",
                            )
                        }
                        item {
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
                        item {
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
