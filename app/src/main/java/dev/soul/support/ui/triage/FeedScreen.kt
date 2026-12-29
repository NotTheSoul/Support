package dev.soul.support.ui.triage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.soul.support.core.model.FeedEntry
import dev.soul.support.core.model.TicketId
import dev.soul.support.core.network.ApiResult
import dev.soul.support.data.support.InvalidationSignal
import dev.soul.support.data.support.SupportRepository
import dev.soul.support.ui.components.EmptyOrErrorPane
import dev.soul.support.ui.components.ErrorInlineCard
import dev.soul.support.ui.components.SectionHeader
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.SkeletonTicketList
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.components.formatRelativeAge
import kotlinx.coroutines.launch
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    repository: SupportRepository,
    onOpenTicket: (TicketId) -> Unit,
    onOpenApproval: (String) -> Unit,
    onOpenIncident: (String) -> Unit,
    onOpenIssue: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val cachedFeed = remember { repository.peekFeed() }
    var items by remember { mutableStateOf(cachedFeed.orEmpty()) }
    var loading by remember { mutableStateOf(cachedFeed == null) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun load(isRefresh: Boolean = false, forceRefresh: Boolean = false) {
        if (isRefresh) {
            refreshing = true
        } else if (items.isEmpty()) {
            loading = true
        }
        error = null
        when (val r = repository.getFeed(forceRefresh = forceRefresh)) {
            is ApiResult.Ok -> items = r.value
            is ApiResult.Err -> if (items.isEmpty()) error = r.message
        }
        loading = false
        refreshing = false
    }

    LaunchedEffect(Unit) { load(forceRefresh = false) }
    LaunchedEffect(Unit) {
        repository.invalidations.collect { sig ->
            if (sig is InvalidationSignal.QueuesAndFeed || sig is InvalidationSignal.Resync || sig is InvalidationSignal.LinkApprovals) {
                load(isRefresh = true, forceRefresh = true)
            }
        }
    }

    val overdue = remember(items) { items.filter { it.overdue } }
    val recent = remember(items) { items.filterNot { it.overdue } }
    val now = remember(items) { Instant.now() }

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
                        "Feed",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                        modifier = Modifier.semantics { heading() },
                    )
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { scope.launch { load(isRefresh = true, forceRefresh = true) } },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                loading && items.isEmpty() -> SkeletonTicketList(count = 6)
                error != null && items.isEmpty() -> ErrorInlineCard(
                    message = error!!,
                    onRetry = { scope.launch { load(forceRefresh = true) } },
                    modifier = Modifier.padding(16.dp),
                )
                items.isEmpty() -> EmptyOrErrorPane(
                    title = "Feed is quiet",
                    subtitle = "No overdue handoffs, mentions, approvals, or alerts right now.",
                    icon = Icons.Default.Notifications,
                    primaryLabel = "Refresh",
                    onPrimary = { scope.launch { load(forceRefresh = true) } },
                )
                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .align(Alignment.TopCenter),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    if (overdue.isNotEmpty()) {
                        item(contentType = "section_header") { SectionHeader("Overdue") }
                        items(overdue, key = { it.key }, contentType = { "feed_row" }) { entry ->
                            FeedRow(entry = entry, now = now, onOpenTicket, onOpenApproval, onOpenIncident, onOpenIssue)
                        }
                    }
                    if (recent.isNotEmpty()) {
                        item(contentType = "section_header") { SectionHeader("Recent") }
                        items(recent, key = { it.key }, contentType = { "feed_row" }) { entry ->
                            FeedRow(entry = entry, now = now, onOpenTicket, onOpenApproval, onOpenIncident, onOpenIssue)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedRow(
    entry: FeedEntry,
    now: Instant,
    onOpenTicket: (TicketId) -> Unit,
    onOpenApproval: (String) -> Unit,
    onOpenIncident: (String) -> Unit,
    onOpenIssue: (String) -> Unit,
) {
    val icon = when {
        entry.overdue -> Icons.Default.Schedule
        entry.approvalId != null -> Icons.Default.Link
        entry.incidentId != null -> Icons.Default.WarningAmber
        entry.reason.contains("flag", ignoreCase = true) -> Icons.Default.Flag
        entry.reason.contains("build", ignoreCase = true) -> Icons.Default.Build
        entry.reason.contains("handover", ignoreCase = true) -> Icons.Default.SwapHoriz
        entry.kind == "alert" -> Icons.Default.ErrorOutline
        else -> Icons.Default.Notifications
    }
    val tone = when {
        entry.overdue -> Tone.DANGER
        entry.approvalId != null -> Tone.FROST
        entry.incidentId != null -> Tone.NOTE
        entry.reason.contains("build", ignoreCase = true) -> Tone.SUCCESS
        else -> Tone.INFO
    }
    val meta = listOfNotNull(
        entry.subtitle.takeIf { it.isNotBlank() },
        entry.ticketNumber?.toString(),
        formatRelativeAge(now, entry.createdAt),
    ).joinToString(" · ")

    SettingsListRow(
        title = entry.title,
        subtitle = meta,
        icon = icon,
        tone = tone,
        onClick = {
            when {
                entry.approvalId != null -> onOpenApproval(entry.approvalId)
                entry.incidentId != null -> onOpenIncident(entry.incidentId.value)
                entry.issueId != null -> onOpenIssue(entry.issueId.value)
                entry.ticketId != null -> onOpenTicket(entry.ticketId)
            }
        },
    )
}
