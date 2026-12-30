package dev.soul.support.ui.triage

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import dev.soul.support.ui.theme.ExpressiveDimens
import dev.soul.support.ui.theme.ExpressiveMotion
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
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(padding),
        ) {
            // Expressive large display header matching wireframe Pages 4, 7, 8
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Tickets",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.8).sp,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                if (activeFilter.activeCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(SupportTheme.colors.selectedSurface)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            "${activeFilter.activeCount}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                if (caps.hasFullQueue) {
                    IconButton(
                        onClick = onOpenLive,
                        modifier = Modifier.testTag("queue_live_controls_button"),
                    ) {
                        Icon(
                            Icons.Default.SmartToy,
                            contentDescription = "Frost live controls",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(SupportTheme.colors.surfaceAlt)
                        .clickable(role = Role.Button) { showFilterSheet = true }
                        .testTag("queue_filter_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.FilterList,
                        contentDescription = "Filter tickets",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Expressive full-pill search bar with trailing tune button inside
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding)
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(SupportTheme.colors.surfaceAlt)
                    .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = SupportTheme.colors.mutedInk,
                    modifier = Modifier.size(20.dp),
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchDraft.isEmpty()) {
                        Text(
                            "Search subject, player or #",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SupportTheme.colors.mutedInk,
                        )
                    }
                    BasicTextField(
                        value = searchDraft,
                        onValueChange = { searchDraft = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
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
                        Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                    }
                } else {
                    IconButton(onClick = { showFilterSheet = true }) {
                        Icon(Icons.Default.Tune, contentDescription = "More filters", tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(20.dp))
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Morphing connected pill queue switcher & category chips (persisted in ViewModel + PreferencesStore)
            val chipItems = remember(caps.hasFullQueue, activeFilter.view) {
                val base = if (caps.hasFullQueue) {
                    listOf(
                        QueueView.LIVE to "Live",
                        QueueView.MINE to "Mine",
                        QueueView.OPEN to "Open",
                        QueueView.PENDING to "Pending",
                        QueueView.RESOLVED to "Solved",
                        QueueView.UP_FOR_GRABS to "Grabs",
                    )
                } else {
                    listOf(
                        QueueView.ESCALATED to "Escalated",
                        QueueView.WATCHING to "Watching",
                        QueueView.ALL to "All",
                    )
                }
                if (base.any { it.first == activeFilter.view }) {
                    // Put active view first just like wireframe Pages 4, 7, 8
                    val activePair = base.first { it.first == activeFilter.view }
                    listOf(activePair) + base.filterNot { it.first == activeFilter.view }
                } else {
                    listOf(activeFilter.view to activeFilter.view.label) + base
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                chipItems.forEachIndexed { idx, (view, shortLabel) ->
                    val isSelected = activeFilter.view == view
                    val isFirst = idx == 0
                    val isLast = idx == chipItems.lastIndex && !caps.hasFullQueue
                    CompactQueueChip(
                        label = shortLabel,
                        selected = isSelected,
                        isFirst = isFirst,
                        isLast = isLast,
                        onClick = {
                            if (isSelected) {
                                showViewSheet = true
                            } else {
                                onFilterChange(activeFilter.copy(view = view, ownershipOverride = null))
                            }
                        },
                        testTag = if (isSelected) "queue_view_switcher_chip" else "queue_chip_${view.name.lowercase()}",
                    )
                }
                if (caps.hasFullQueue) {
                    CompactQueueChip(
                        label = "Review",
                        selected = false,
                        isFirst = false,
                        isLast = true,
                        onClick = onOpenReview,
                        testTag = "queue_chip_review",
                    )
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
                        .padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding, vertical = 4.dp),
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
                    modifier = Modifier.padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding, vertical = 4.dp),
                )
            }

            // Compact meta row + sort icon matching wireframe Pages 4, 7, 8
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when (activeFilter.view) {
                        QueueView.UP_FOR_GRABS -> "Longest wait first · ${tickets.size} loaded"
                        QueueView.ESCALATED -> "Escalated first · ${tickets.size} loaded"
                        QueueView.LIVE -> "Handled by Frost · ${tickets.size} loaded"
                        else -> "Recently updated · ${tickets.size} loaded"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SupportTheme.colors.mutedInk,
                    modifier = Modifier.weight(1f),
                )
                if (incidentHidden > 0) {
                    Text(
                        text = "$incidentHidden in incidents",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable(role = Role.Button, onClick = onOpenIncidents)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Icon(
                    imageVector = Icons.Default.Sort,
                    contentDescription = "Choose queue",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { showViewSheet = true }
                        .padding(4.dp)
                        .size(20.dp),
                )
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
                        modifier = Modifier.padding(ExpressiveDimens.ScreenHorizontalPadding),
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
                        contentPadding = PaddingValues(
                            start = ExpressiveDimens.ScreenHorizontalPadding,
                            end = ExpressiveDimens.ScreenHorizontalPadding,
                            bottom = 16.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap),
                    ) {
                        itemsIndexed(
                            items = tickets,
                            key = { _, it -> it.id.value },
                            contentType = { _, _ -> "ticket_row" },
                        ) { index, ticket ->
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
                                groupIndex = index,
                                groupCount = tickets.size,
                                onEditLabels = if (caps.canManageSupport) ({ labelsTarget = ticket }) else null,
                                onClick = { onOpenTicket(ticket.id) },
                            )
                        }
                        if (nextCursor != null) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp, bottom = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    SecondaryPillButton(
                                        text = if (loadingMore) "Loading…" else "Load more",
                                        enabled = !loadingMore,
                                        onClick = { scope.launch { loadPage(activeFilter, reset = false) } },
                                        modifier = Modifier.fillMaxWidth(),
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
    isFirst: Boolean = false,
    isLast: Boolean = false,
    testTag: String? = null,
    onClick: () -> Unit,
) {
    val outer = 22.dp
    val inner = if (selected) 22.dp else 8.dp
    val topStart by animateDpAsState(if (isFirst || selected) outer else inner, ExpressiveMotion.dpSpatialSpring, label = "q_ts")
    val topEnd by animateDpAsState(if (isLast || selected) outer else inner, ExpressiveMotion.dpSpatialSpring, label = "q_te")
    val bottomStart by animateDpAsState(if (isFirst || selected) outer else inner, ExpressiveMotion.dpSpatialSpring, label = "q_bs")
    val bottomEnd by animateDpAsState(if (isLast || selected) outer else inner, ExpressiveMotion.dpSpatialSpring, label = "q_be")
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else SupportTheme.colors.surfaceAlt,
        ExpressiveMotion.colorSpring,
        label = "q_bg",
    )
    val fg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
        ExpressiveMotion.colorSpring,
        label = "q_fg",
    )
    val shape = RoundedCornerShape(topStart, topEnd, bottomEnd, bottomStart)

    Row(
        modifier = Modifier
            .heightIn(min = 42.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(shape)
            .background(bg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (selected) {
            Icon(Icons.Default.Check, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 13.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            ),
            color = fg,
            maxLines = 1,
        )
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
            .clip(RoundedCornerShape(50))
            .background(SupportTheme.colors.selectedSurface)
            .clickable(role = Role.Button, onClick = onRemove)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.primary)
        Icon(Icons.Default.Close, contentDescription = "Remove filter $label", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(12.dp))
    }
}
