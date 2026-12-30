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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.soul.support.core.model.FeedEntry
import dev.soul.support.core.model.TicketId
import dev.soul.support.core.network.ApiResult
import dev.soul.support.data.support.InvalidationSignal
import dev.soul.support.data.support.SupportRepository
import dev.soul.support.ui.components.EmptyOrErrorPane
import dev.soul.support.ui.components.ErrorInlineCard
import dev.soul.support.ui.components.SectionHeader
import dev.soul.support.ui.components.SkeletonTicketList
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.components.formatRelativeAge
import dev.soul.support.ui.components.toneColors
import dev.soul.support.ui.theme.ExpressiveDimens
import dev.soul.support.ui.theme.ExpressiveIconCircle
import dev.soul.support.ui.theme.SupportTheme
import dev.soul.support.ui.theme.expressiveGroupShape
import kotlinx.coroutines.launch
import java.time.Instant

private enum class FeedFilter(val label: String) {
    ALL("All"),
    OVERDUE("Overdue"),
    MENTIONS("Mentions"),
    ALERTS("Alerts"),
}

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
    var selectedFilter by remember { mutableStateOf(FeedFilter.ALL) }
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

    val filtered = remember(items, selectedFilter) {
        when (selectedFilter) {
            FeedFilter.ALL -> items
            FeedFilter.OVERDUE -> items.filter { it.overdue }
            FeedFilter.MENTIONS -> items.filter {
                it.reason.contains("mention", ignoreCase = true) ||
                    it.title.contains("mention", ignoreCase = true) ||
                    it.reason.contains("assign", ignoreCase = true)
            }
            FeedFilter.ALERTS -> items.filter {
                it.kind == "alert" || it.incidentId != null || it.approvalId != null
            }
        }
    }
    val overdue = remember(filtered) { filtered.filter { it.overdue } }
    val recent = remember(filtered) { filtered.filterNot { it.overdue } }
    val now = remember(items) { Instant.now() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Feed",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                IconButton(onClick = { scope.launch { load(isRefresh = true, forceRefresh = true) } }) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Refresh feed",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // Expressive connected filter pills (matches wireframe Page 11)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FeedFilter.entries.forEach { f ->
                    val isSelected = f == selectedFilter
                    Box(
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(if (isSelected) 50 else 35))
                            .background(if (isSelected) MaterialTheme.colorScheme.primary else SupportTheme.colors.surfaceAlt)
                            .clickable(role = Role.RadioButton) { selectedFilter = f }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isSelected) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(5.dp))
                            }
                            Text(
                                f.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                ),
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }
            }

            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { scope.launch { load(isRefresh = true, forceRefresh = true) } },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                when {
                    loading && items.isEmpty() -> Box(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                        SkeletonTicketList(count = 6)
                    }
                    error != null && items.isEmpty() -> ErrorInlineCard(
                        message = error!!,
                        onRetry = { scope.launch { load(forceRefresh = true) } },
                        modifier = Modifier.padding(14.dp),
                    )
                    filtered.isEmpty() -> EmptyOrErrorPane(
                        title = if (selectedFilter == FeedFilter.ALL) "Feed is quiet" else "No matching updates",
                        subtitle = if (selectedFilter == FeedFilter.ALL) {
                            "No overdue handoffs, mentions, approvals, or alerts right now."
                        } else {
                            "Try another filter to see recent support activity."
                        },
                        icon = Icons.Default.Notifications,
                        primaryLabel = if (selectedFilter == FeedFilter.ALL) "Refresh" else "Show all",
                        onPrimary = {
                            if (selectedFilter == FeedFilter.ALL) {
                                scope.launch { load(forceRefresh = true) }
                            } else {
                                selectedFilter = FeedFilter.ALL
                            }
                        },
                    )
                    else -> LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp)
                            .align(Alignment.TopCenter),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap),
                    ) {
                        if (overdue.isNotEmpty()) {
                            item(key = "hdr_overdue", contentType = "section_header") {
                                SectionHeader("Overdue")
                            }
                            itemsIndexed(overdue, key = { _, it -> it.key }, contentType = { _, _ -> "feed_row" }) { idx, entry ->
                                FeedExpressiveCard(
                                    entry = entry,
                                    now = now,
                                    groupIndex = idx,
                                    groupCount = overdue.size,
                                    onOpenTicket = onOpenTicket,
                                    onOpenApproval = onOpenApproval,
                                    onOpenIncident = onOpenIncident,
                                    onOpenIssue = onOpenIssue,
                                )
                            }
                        }
                        if (recent.isNotEmpty()) {
                            item(key = "hdr_recent", contentType = "section_header") {
                                if (overdue.isNotEmpty()) Spacer(Modifier.height(6.dp))
                                SectionHeader("Recent")
                            }
                            itemsIndexed(recent, key = { _, it -> it.key }, contentType = { _, _ -> "feed_row" }) { idx, entry ->
                                FeedExpressiveCard(
                                    entry = entry,
                                    now = now,
                                    groupIndex = idx,
                                    groupCount = recent.size,
                                    onOpenTicket = onOpenTicket,
                                    onOpenApproval = onOpenApproval,
                                    onOpenIncident = onOpenIncident,
                                    onOpenIssue = onOpenIssue,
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
private fun FeedExpressiveCard(
    entry: FeedEntry,
    now: Instant,
    groupIndex: Int,
    groupCount: Int,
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
        entry.overdue -> Tone.NOTE
        entry.approvalId != null -> Tone.FROST
        entry.incidentId != null -> Tone.DANGER
        entry.reason.contains("build", ignoreCase = true) -> Tone.SUCCESS
        else -> Tone.INFO
    }
    val (iconBg, iconFg) = toneColors(tone)
    val contextLine = listOfNotNull(
        entry.ticketNumber?.toString(),
        entry.reason.takeIf { it.isNotBlank() && it != entry.title },
    ).joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(expressiveGroupShape(groupIndex, groupCount))
            .background(SupportTheme.colors.surfaceAlt)
            .clickable(role = Role.Button) {
                when {
                    entry.approvalId != null -> onOpenApproval(entry.approvalId)
                    entry.incidentId != null -> onOpenIncident(entry.incidentId.value)
                    entry.issueId != null -> onOpenIssue(entry.issueId.value)
                    entry.ticketId != null -> onOpenTicket(entry.ticketId)
                }
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ExpressiveIconCircle(
            icon = icon,
            backgroundColor = iconBg,
            iconTint = iconFg,
            sizeDp = 40.dp,
            iconSizeDp = 20.dp,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (entry.overdue) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formatRelativeAge(now, entry.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = SupportTheme.colors.mutedInk,
                )
            }
            if (contextLine.isNotBlank()) {
                Text(
                    text = contextLine,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = SupportTheme.colors.mutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (entry.subtitle.isNotBlank()) {
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height(16.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(iconFg.copy(alpha = 0.7f)),
                    )
                    Text(
                        text = entry.subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
