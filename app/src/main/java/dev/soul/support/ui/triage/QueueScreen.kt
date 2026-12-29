package dev.soul.support.ui.triage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.soul.support.core.model.QueueView
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.core.model.TicketFilter
import dev.soul.support.core.model.TicketId
import dev.soul.support.core.model.TicketStatus
import dev.soul.support.core.model.TicketSummary
import dev.soul.support.core.network.ApiResult
import dev.soul.support.data.support.InvalidationSignal
import dev.soul.support.data.support.SupportRepository
import dev.soul.support.data.support.TicketUpdatePatch
import dev.soul.support.ui.StreamBannerState
import dev.soul.support.ui.components.EmptyOrErrorPane
import dev.soul.support.ui.components.ErrorInlineCard
import dev.soul.support.ui.components.OfflineBanner
import dev.soul.support.ui.components.SecondaryPillButton
import dev.soul.support.ui.components.SkeletonTicketList
import dev.soul.support.ui.components.TicketListRow
import dev.soul.support.ui.theme.SupportTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueScreen(
    repository: SupportRepository,
    caps: SupportCapabilities,
    filter: TicketFilter,
    onFilterChange: (TicketFilter) -> Unit,
    selectedTicketId: TicketId? = null,
    streamState: StreamBannerState,
    onReconnectSse: () -> Unit,
    onOpenTicket: (TicketId) -> Unit,
    onOpenLive: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenIncidents: () -> Unit,
    onShowMessage: (String) -> Unit,
    envId: String = "prod",
    localReadTimestamps: Map<String, Long> = emptyMap(),
) {
    val scope = rememberCoroutineScope()
    val effectiveView = remember(filter.view, caps.hasFullQueue) {
        if (!caps.hasFullQueue && filter.view != QueueView.ESCALATED && filter.view != QueueView.WATCHING && filter.view != QueueView.ALL) {
            QueueView.ESCALATED
        } else filter.view
    }
    val activeFilter = remember(filter, effectiveView) {
        if (filter.view != effectiveView) filter.copy(view = effectiveView) else filter
    }

    var searchDraft by remember(activeFilter.query) { mutableStateOf(activeFilter.query) }
    val initialPage = remember(activeFilter) { repository.peekTicketList(activeFilter) }
    var tickets by remember { mutableStateOf(initialPage?.items.orEmpty()) }
    var nextCursor by remember { mutableStateOf(initialPage?.nextCursor) }
    var incidentHidden by remember { mutableStateOf(initialPage?.incidentHidden ?: 0) }
    var loading by remember { mutableStateOf(initialPage == null) }
    var loadingMore by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var showViewSheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var labelsTarget by remember { mutableStateOf<TicketSummary?>(null) }
    var savingLabels by remember { mutableStateOf(false) }
    var liveTypingByTicket by remember { mutableStateOf<Map<String, Pair<String, Boolean>>>(emptyMap()) }

    suspend fun loadPage(
        targetFilter: TicketFilter,
        reset: Boolean,
        isRefresh: Boolean = false,
        showIndicator: Boolean = true,
        forceRefresh: Boolean = false,
    ) {
        if (reset) {
            val cached = repository.peekTicketList(targetFilter)
            if (cached != null && !isRefresh) {
                tickets = cached.items
                nextCursor = cached.nextCursor
                incidentHidden = cached.incidentHidden
                loading = false
            }
            if (isRefresh) {
                if (showIndicator) refreshing = true
            } else if (cached == null) {
                loading = true
            }
            error = null
        } else {
            if (loadingMore || nextCursor == null) return
            loadingMore = true
        }
        val cursorArg = if (reset) null else nextCursor
        when (val res = repository.listTickets(targetFilter, cursorArg, forceRefresh = forceRefresh)) {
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
                if (reset && tickets.isEmpty()) error = res.message else onShowMessage(res.message)
            }
        }
        loading = false
        loadingMore = false
        refreshing = false
    }

    LaunchedEffect(activeFilter) {
        loadPage(activeFilter, reset = true, forceRefresh = false)
    }

    // 250ms search debounce
    LaunchedEffect(searchDraft) {
        if (searchDraft != activeFilter.query) {
            delay(250L)
            onFilterChange(activeFilter.copy(query = searchDraft.trim()))
        }
    }

    LaunchedEffect(activeFilter) {
        repository.invalidations.collect { sig ->
            when (sig) {
                is InvalidationSignal.TicketRemoved -> {
                    tickets = tickets.filterNot { it.id == sig.ticketId }
                    if (labelsTarget?.id == sig.ticketId) labelsTarget = null
                    if (sig.ticketId.value in liveTypingByTicket) {
                        liveTypingByTicket = liveTypingByTicket - sig.ticketId.value
                    }
                }
                is InvalidationSignal.AgentProgress -> {
                    liveTypingByTicket = liveTypingByTicket + (sig.ticketId.value to ("Frost: ${sig.stepText}" to true))
                }
                is InvalidationSignal.TypingSignal -> {
                    if (!sig.typing) {
                        liveTypingByTicket = liveTypingByTicket - sig.ticketId.value
                    } else {
                        val label = if (sig.isAgent && !sig.stepText.isNullOrBlank()) {
                            "${sig.actorName}: ${sig.stepText}"
                        } else if (sig.isAgent) {
                            "${sig.actorName} thinking…"
                        } else {
                            "${sig.actorName} typing…"
                        }
                        liveTypingByTicket = liveTypingByTicket + (sig.ticketId.value to (label to sig.isAgent))
                    }
                }
                is InvalidationSignal.TicketChanged -> {
                    if (sig.clearTyping && sig.ticketId.value in liveTypingByTicket) {
                        liveTypingByTicket = liveTypingByTicket - sig.ticketId.value
                    }
                }
                is InvalidationSignal.QueuesAndFeed, InvalidationSignal.Resync -> {
                    loadPage(activeFilter, reset = true, isRefresh = true, showIndicator = false, forceRefresh = true)
                }
                else -> Unit
            }
        }
    }

    LaunchedEffect(liveTypingByTicket) {
        if (liveTypingByTicket.isNotEmpty()) {
            delay(10_000L)
            liveTypingByTicket = emptyMap()
        }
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "Tickets",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.semantics { heading() },
                        )
                        if (activeFilter.activeCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SupportTheme.colors.selectedSurface)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    "${activeFilter.activeCount} filter${if (activeFilter.activeCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = SupportTheme.colors.selectedInk,
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (caps.hasFullQueue) {
                        IconButton(
                            onClick = onOpenLive,
                            modifier = Modifier.testTag("queue_live_controls_button"),
                        ) {
                            Icon(Icons.Default.SmartToy, contentDescription = "Frost live controls", modifier = Modifier.size(20.dp))
                        }
                    }
                    IconButton(
                        onClick = { showFilterSheet = true },
                        modifier = Modifier.testTag("queue_filter_button"),
                    ) {
                        Icon(Icons.Default.FilterList, contentDescription = "Filter tickets", modifier = Modifier.size(20.dp))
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
            // Compact pill search bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .height(38.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(SupportTheme.colors.surfaceAlt)
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = SupportTheme.colors.mutedInk, modifier = Modifier.size(18.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchDraft.isEmpty()) {
                        Text(
                            "Search subject, player or #",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                            color = SupportTheme.colors.mutedInk,
                        )
                    }
                    BasicTextField(
                        value = searchDraft,
                        onValueChange = { searchDraft = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.5.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("queue_search_input"),
                    )
                }
                if (searchDraft.isNotEmpty()) {
                    IconButton(onClick = { searchDraft = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                    }
                } else {
                    IconButton(onClick = { showFilterSheet = true }) {
                        Icon(Icons.Default.Tune, contentDescription = "More filters", modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Compact queue switcher & quick category chips (persisted in ViewModel + PreferencesStore)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompactQueueChip(
                    label = activeFilter.view.label,
                    selected = true,
                    hasDropdown = true,
                    onClick = { showViewSheet = true },
                    testTag = "queue_view_switcher_chip",
                )
                if (caps.hasFullQueue) {
                    val quickViews = listOf(
                        QueueView.UP_FOR_GRABS to "Grabs",
                        QueueView.MINE to "Mine",
                        QueueView.LIVE to "Live",
                        QueueView.OPEN to "Open",
                        QueueView.PENDING to "Pending",
                        QueueView.RESOLVED to "Solved",
                    )
                    quickViews.forEach { (view, shortLabel) ->
                        if (activeFilter.view != view) {
                            CompactQueueChip(
                                label = shortLabel,
                                selected = false,
                                onClick = { onFilterChange(activeFilter.copy(view = view, ownershipOverride = null)) },
                                testTag = "queue_chip_${view.name.lowercase()}",
                            )
                        }
                    }
                    CompactQueueChip(
                        label = "Review",
                        selected = false,
                        onClick = onOpenReview,
                        testTag = "queue_chip_review",
                    )
                } else {
                    listOf(QueueView.ESCALATED, QueueView.WATCHING, QueueView.ALL).forEach { view ->
                        if (activeFilter.view != view) {
                            CompactQueueChip(
                                label = view.label,
                                selected = false,
                                onClick = { onFilterChange(activeFilter.copy(view = view)) },
                            )
                        }
                    }
                }
            }

            // Active non-query filter badges with quick clear
            val hasExtraFilters = activeFilter.category != null || activeFilter.source != null ||
                activeFilter.ownershipOverride != null || activeFilter.tag != null || activeFilter.language != null
            if (hasExtraFilters) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    activeFilter.category?.let { cat ->
                        RemovableMiniChip("Cat: $cat") { onFilterChange(activeFilter.copy(category = null)) }
                    }
                    activeFilter.source?.let { src ->
                        RemovableMiniChip(src.label) { onFilterChange(activeFilter.copy(source = null)) }
                    }
                    activeFilter.ownershipOverride?.let { own ->
                        RemovableMiniChip("Owner: ${own.label}") { onFilterChange(activeFilter.copy(ownershipOverride = null)) }
                    }
                    activeFilter.tag?.let { t ->
                        RemovableMiniChip("#$t") { onFilterChange(activeFilter.copy(tag = null)) }
                    }
                    activeFilter.language?.let { lang ->
                        RemovableMiniChip("Lang: $lang") { onFilterChange(activeFilter.copy(language = null)) }
                    }
                }
            }

            if (streamState is StreamBannerState.Reconnecting) {
                OfflineBanner(
                    message = "Reconnecting in ${streamState.retryInSeconds}s.",
                    onRetry = onReconnectSse,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }

            // Compact sort + incident_hidden indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when (activeFilter.view) {
                        QueueView.UP_FOR_GRABS -> "Longest wait first · ${tickets.size} loaded"
                        QueueView.ESCALATED -> "Escalated first · ${tickets.size} loaded"
                        QueueView.LIVE -> "Handled by Frost · ${tickets.size} loaded"
                        else -> "Updated recently · ${tickets.size} loaded"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                    color = SupportTheme.colors.mutedInk,
                )
                if (incidentHidden > 0) {
                    Text(
                        text = "$incidentHidden in incidents",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(role = Role.Button, onClick = onOpenIncidents)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { scope.launch { loadPage(activeFilter, reset = true, isRefresh = true, forceRefresh = true) } },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                val now = remember(tickets) { Instant.now() }
                when {
                    loading && tickets.isEmpty() -> SkeletonTicketList(count = 8)
                    error != null && tickets.isEmpty() -> ErrorInlineCard(
                        message = error!!,
                        onRetry = { scope.launch { loadPage(activeFilter, reset = true, forceRefresh = true) } },
                        modifier = Modifier.padding(12.dp),
                    )
                    tickets.isEmpty() -> EmptyOrErrorPane(
                        title = "No matching tickets",
                        subtitle = if (activeFilter.activeCount > 0) {
                            "No tickets match the current search and filters."
                        } else {
                            "There are no tickets in ${activeFilter.view.label} right now."
                        },
                        primaryLabel = if (activeFilter.activeCount > 0) "Clear filters" else "Refresh",
                        onPrimary = {
                            if (activeFilter.activeCount > 0) {
                                searchDraft = ""
                                onFilterChange(TicketFilter(view = activeFilter.view))
                            } else {
                                scope.launch { loadPage(activeFilter, reset = true, forceRefresh = true) }
                            }
                        },
                        secondaryLabel = if (activeFilter.activeCount > 0) "Edit search" else null,
                        onSecondary = { showFilterSheet = true },
                    )
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 12.dp),
                    ) {
                        items(
                            items = tickets,
                            key = { it.id.value },
                            contentType = { "ticket_row" },
                        ) { ticket ->
                            val liveTyping = liveTypingByTicket[ticket.id.value]
                            val effectiveUnread = dev.soul.support.core.model.isTicketEffectivelyUnread(
                                backendUnread = ticket.unread,
                                ticketUpdatedAtMs = ticket.updatedAt.toEpochMilli(),
                                lastReadAtMs = localReadTimestamps["$envId|${ticket.id.value}"],
                            )
                            TicketListRow(
                                ticket = ticket,
                                now = now,
                                selected = ticket.id == selectedTicketId,
                                unreadOverride = effectiveUnread,
                                liveTypingText = liveTyping?.first,
                                liveTypingIsAgent = liveTyping?.second == true,
                                onEditLabels = if (caps.canManageSupport) ({ labelsTarget = ticket }) else null,
                                // Open ANY ticket directly (solved, Frost-handled, claimed, or unclaimed) without a blocking confirmation modal!
                                onClick = { onOpenTicket(ticket.id) },
                            )
                        }
                        if (nextCursor != null) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    SecondaryPillButton(
                                        text = if (loadingMore) "Loading…" else "Load more",
                                        enabled = !loadingMore,
                                        onClick = { scope.launch { loadPage(activeFilter, reset = false) } },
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
            current = activeFilter.view,
            caps = caps,
            onSelect = { newView ->
                onFilterChange(activeFilter.copy(view = newView, ownershipOverride = null))
            },
            onDismiss = { showViewSheet = false },
        )
    }

    if (showFilterSheet) {
        QueueFilterSheet(
            initial = activeFilter,
            onApply = { updated ->
                searchDraft = updated.query
                onFilterChange(updated)
            },
            onDismiss = { showFilterSheet = false },
        )
    }

    val editingLabels = labelsTarget
    if (editingLabels != null) {
        TicketLabelsSheet(
            ticket = editingLabels,
            saving = savingLabels,
            onSave = { newStatus: TicketStatus, newPriority: Int, newCategory: String?, newTags: List<String> ->
                scope.launch {
                    savingLabels = true
                    val patch = TicketUpdatePatch(
                        status = newStatus.takeIf { it != editingLabels.status && it != TicketStatus.UNKNOWN },
                        priority = newPriority.takeIf { it != editingLabels.priority },
                        category = newCategory?.takeIf { it != editingLabels.category },
                        tags = newTags.takeIf { it != editingLabels.tags },
                    )
                    when (val r = repository.updateTicket(editingLabels.id, patch)) {
                        is ApiResult.Ok -> {
                            tickets = tickets.map {
                                if (it.id == editingLabels.id) {
                                    it.copy(
                                        status = newStatus,
                                        priority = newPriority,
                                        category = newCategory,
                                        tags = newTags,
                                    )
                                } else it
                            }
                            onShowMessage("Updated ${editingLabels.number}.")
                            labelsTarget = null
                        }
                        is ApiResult.Err -> onShowMessage(r.message)
                    }
                    savingLabels = false
                }
            },
            onDismiss = { if (!savingLabels) labelsTarget = null },
        )
    }
}

@Composable
private fun CompactQueueChip(
    label: String,
    selected: Boolean,
    hasDropdown: Boolean = false,
    testTag: String? = null,
    onClick: () -> Unit,
) {
    val bg = if (selected) SupportTheme.colors.selectedSurface else SupportTheme.colors.surfaceAlt
    val fg = if (selected) SupportTheme.colors.selectedInk else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
    val borderColor = if (selected) SupportTheme.colors.selectedInk.copy(alpha = 0.25f) else SupportTheme.colors.divider

    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(0.75.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = fg,
            maxLines = 1,
        )
        if (hasDropdown) {
            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun RemovableMiniChip(
    label: String,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(SupportTheme.colors.selectedSurface)
            .clickable(role = Role.Button, onClick = onRemove)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = SupportTheme.colors.selectedInk)
        Icon(Icons.Default.Close, contentDescription = "Remove filter $label", tint = SupportTheme.colors.selectedInk, modifier = Modifier.size(12.dp))
    }
}
