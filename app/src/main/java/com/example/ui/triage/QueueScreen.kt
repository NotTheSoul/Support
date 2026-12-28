package com.example.ui.triage

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.core.model.MyStatusInfo
import com.example.core.model.QueueView
import com.example.core.model.SupportCapabilities
import com.example.core.model.TicketFilter
import com.example.core.model.TicketId
import com.example.core.model.TicketSummary
import com.example.core.network.ApiErrorKind
import com.example.core.network.ApiResult
import com.example.data.support.InvalidationSignal
import com.example.data.support.SupportRepository
import com.example.ui.StreamBannerState
import com.example.ui.components.EmptyOrErrorPane
import com.example.ui.components.ErrorInlineCard
import com.example.ui.components.OfflineBanner
import com.example.ui.components.SecondaryPillButton
import com.example.ui.components.SkeletonTicketList
import com.example.ui.components.TicketListRow
import com.example.ui.components.Tone
import com.example.ui.theme.SupportTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueScreen(
    repository: SupportRepository,
    caps: SupportCapabilities,
    initialView: QueueView,
    selectedTicketId: TicketId? = null,
    streamState: StreamBannerState,
    onReconnectSse: () -> Unit,
    onOpenTicket: (TicketId) -> Unit,
    onOpenLive: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenIncidents: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var filter by remember(initialView) {
        mutableStateOf(
            TicketFilter(
                view = if (!caps.hasFullQueue && initialView != QueueView.ESCALATED && initialView != QueueView.WATCHING && initialView != QueueView.ALL) {
                    QueueView.ESCALATED
                } else initialView,
            ),
        )
    }
    var searchDraft by remember { mutableStateOf(filter.query) }
    var tickets by remember { mutableStateOf<List<TicketSummary>>(emptyList()) }
    var nextCursor by remember { mutableStateOf<String?>(null) }
    var incidentHidden by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var myStatus by remember { mutableStateOf<MyStatusInfo?>(null) }

    var showViewSheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var pendingClaimTicket by remember { mutableStateOf<TicketSummary?>(null) }
    var claiming by remember { mutableStateOf(false) }
    var showClaimLimit by remember { mutableStateOf(false) }

    suspend fun loadPage(targetFilter: TicketFilter, reset: Boolean, isRefresh: Boolean = false) {
        if (reset) {
            if (isRefresh) refreshing = true else loading = true
            error = null
        } else {
            if (loadingMore || nextCursor == null) return
            loadingMore = true
        }
        val cursorArg = if (reset) null else nextCursor
        when (val res = repository.listTickets(targetFilter, cursorArg)) {
            is ApiResult.Ok -> {
                if (reset) {
                    tickets = res.value.items
                } else {
                    val existing = tickets.mapTo(mutableSetOf()) { it.id.value }
                    val merged = tickets + res.value.items.filter { it.id.value !in existing }
                    tickets = merged
                }
                nextCursor = res.value.nextCursor
                incidentHidden = res.value.incidentHidden
            }
            is ApiResult.Err -> {
                if (reset) error = res.message else onShowMessage(res.message)
            }
        }
        loading = false
        loadingMore = false
        refreshing = false
    }

    LaunchedEffect(filter) {
        loadPage(filter, reset = true)
    }

    // 250ms search debounce
    LaunchedEffect(searchDraft) {
        if (searchDraft != filter.query) {
            delay(250L)
            filter = filter.copy(query = searchDraft.trim())
        }
    }

    LaunchedEffect(Unit) {
        if (caps.canAccessMeStatusAndFeed) {
            val st = repository.getMyStatus()
            if (st is ApiResult.Ok) myStatus = st.value
        }
    }

    LaunchedEffect(Unit) {
        repository.invalidations.collect { sig ->
            when (sig) {
                is InvalidationSignal.TicketRemoved -> {
                    tickets = tickets.filterNot { it.id == sig.ticketId }
                    if (pendingClaimTicket?.id == sig.ticketId) pendingClaimTicket = null
                }
                is InvalidationSignal.QueuesAndFeed, InvalidationSignal.Resync -> {
                    loadPage(filter, reset = true, isRefresh = true)
                }
                else -> Unit
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = {
                    Text(
                        "Tickets",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                actions = {
                    IconButton(
                        onClick = { showFilterSheet = true },
                        modifier = Modifier.testTag("queue_filter_button"),
                    ) {
                        Icon(Icons.Default.FilterList, contentDescription = "Filter tickets")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // Pill search bar matching wireframe 05
            TextField(
                value = searchDraft,
                onValueChange = { searchDraft = it },
                placeholder = { Text("Search by subject, player or #") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SupportTheme.colors.mutedInk) },
                trailingIcon = {
                    if (searchDraft.isNotEmpty()) {
                        IconButton(onClick = { searchDraft = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    } else {
                        IconButton(onClick = { showFilterSheet = true }) {
                            Icon(Icons.Default.Tune, contentDescription = "More filters")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = SupportTheme.colors.surfaceAlt,
                    unfocusedContainerColor = SupportTheme.colors.surfaceAlt,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("queue_search_input"),
            )

            // Quick view chip strip matching wireframe 05
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = true,
                    onClick = { showViewSheet = true },
                    label = { Text(filter.view.label) },
                    trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("queue_view_switcher_chip"),
                )
                if (caps.hasFullQueue) {
                    FilterChip(
                        selected = filter.view == QueueView.MINE,
                        onClick = { filter = filter.copy(view = QueueView.MINE, ownershipOverride = null) },
                        label = { Text("Mine") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                    FilterChip(
                        selected = false,
                        onClick = onOpenLive,
                        label = { Text("Live") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                    FilterChip(
                        selected = false,
                        onClick = onOpenReview,
                        label = { Text("Review") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                } else {
                    FilterChip(
                        selected = filter.view == QueueView.WATCHING,
                        onClick = { filter = filter.copy(view = QueueView.WATCHING) },
                        label = { Text("Watching") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                    FilterChip(
                        selected = filter.view == QueueView.ALL,
                        onClick = { filter = filter.copy(view = QueueView.ALL) },
                        label = { Text("All") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }

            if (streamState is StreamBannerState.Reconnecting) {
                OfflineBanner(
                    message = "Reconnecting in ${streamState.retryInSeconds}s.",
                    onRetry = onReconnectSse,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            // Sort + incident_hidden indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when (filter.view) {
                        QueueView.UP_FOR_GRABS -> "Longest wait first"
                        QueueView.ESCALATED -> "Escalated first"
                        else -> "Updated recently"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = SupportTheme.colors.mutedInk,
                )
                if (incidentHidden > 0) {
                    TextButton(onClick = onOpenIncidents, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("$incidentHidden in incidents", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { scope.launch { loadPage(filter, reset = true, isRefresh = true) } },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                val now = Instant.now()
                when {
                    loading && tickets.isEmpty() -> SkeletonTicketList(count = 7)
                    error != null && tickets.isEmpty() -> ErrorInlineCard(
                        message = error!!,
                        onRetry = { scope.launch { loadPage(filter, reset = true) } },
                        modifier = Modifier.padding(16.dp),
                    )
                    tickets.isEmpty() -> EmptyOrErrorPane(
                        title = "No matching tickets",
                        subtitle = if (filter.activeCount > 0) {
                            "No tickets match the current search and filters."
                        } else {
                            "There are no tickets in ${filter.view.label} right now."
                        },
                        primaryLabel = if (filter.activeCount > 0) "Clear filters" else "Refresh",
                        onPrimary = {
                            if (filter.activeCount > 0) {
                                searchDraft = ""
                                filter = TicketFilter(view = filter.view)
                            } else {
                                scope.launch { loadPage(filter, reset = true) }
                            }
                        },
                        secondaryLabel = if (filter.activeCount > 0) "Edit search" else null,
                        onSecondary = { showFilterSheet = true },
                    )
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(tickets, key = { it.id.value }) { ticket ->
                            TicketListRow(
                                ticket = ticket,
                                now = now,
                                selected = ticket.id == selectedTicketId,
                                onClick = {
                                    if (filter.view == QueueView.UP_FOR_GRABS && caps.canManageSupport) {
                                        pendingClaimTicket = ticket
                                    } else {
                                        onOpenTicket(ticket.id)
                                    }
                                },
                            )
                        }
                        if (nextCursor != null) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    SecondaryPillButton(
                                        text = if (loadingMore) "Loading…" else "Load more",
                                        enabled = !loadingMore,
                                        onClick = { scope.launch { loadPage(filter, reset = false) } },
                                        testTag = "queue_load_more_button",
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showViewSheet) {
        QueueViewChooserSheet(
            current = filter.view,
            caps = caps,
            onSelect = { newView ->
                filter = TicketFilter(view = newView, query = filter.query)
            },
            onDismiss = { showViewSheet = false },
        )
    }

    if (showFilterSheet) {
        QueueFilterSheet(
            initial = filter,
            onApply = { updated ->
                searchDraft = updated.query
                filter = updated
            },
            onDismiss = { showFilterSheet = false },
        )
    }

    val claimTarget = pendingClaimTicket
    if (claimTarget != null) {
        ClaimFromQueueSheet(
            ticket = claimTarget,
            myStatus = myStatus,
            claiming = claiming,
            onReadFirst = {
                pendingClaimTicket = null
                onOpenTicket(claimTarget.id)
            },
            onClaimAndOpen = {
                scope.launch {
                    claiming = true
                    when (val r = repository.claimTicket(claimTarget.id)) {
                        is ApiResult.Ok -> {
                            pendingClaimTicket = null
                            onOpenTicket(claimTarget.id)
                        }
                        is ApiResult.Err -> {
                            if (r.kind == ApiErrorKind.RATE_LIMITED || r.code == "claim_limit_reached") {
                                pendingClaimTicket = null
                                showClaimLimit = true
                            } else {
                                onShowMessage(r.message)
                                pendingClaimTicket = null
                                loadPage(filter, reset = true, isRefresh = true)
                            }
                        }
                    }
                    claiming = false
                }
            },
            onDismiss = { pendingClaimTicket = null },
        )
    }

    if (showClaimLimit) {
        ClaimLimitReachedSheet(
            myStatus = myStatus,
            onReviewMyClaims = { filter = TicketFilter(view = QueueView.MINE) },
            onDismiss = { showClaimLimit = false },
        )
    }
}
