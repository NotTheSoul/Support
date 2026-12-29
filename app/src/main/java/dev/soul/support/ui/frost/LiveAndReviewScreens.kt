package dev.soul.support.ui.frost

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.soul.support.core.model.LinkApprovalItem
import dev.soul.support.core.model.MessageId
import dev.soul.support.core.model.QueueView
import dev.soul.support.core.model.ReviewId
import dev.soul.support.core.model.ReviewItemInfo
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.core.model.TicketDetail
import dev.soul.support.core.model.TicketFilter
import dev.soul.support.core.model.TicketId
import dev.soul.support.core.model.TicketSummary
import dev.soul.support.core.network.ApiResult
import dev.soul.support.data.support.InvalidationSignal
import dev.soul.support.data.support.SupportRepository
import dev.soul.support.ui.components.EmptyOrErrorPane
import dev.soul.support.ui.components.ErrorInlineCard
import dev.soul.support.ui.components.FieldDisplayBox
import dev.soul.support.ui.components.InfoBanner
import dev.soul.support.ui.components.PrimaryPillButton
import dev.soul.support.ui.components.SecondaryPillButton
import dev.soul.support.ui.components.SectionHeader
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.SkeletonTicketList
import dev.soul.support.ui.components.StatusBadge
import dev.soul.support.ui.components.TicketListRow
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.theme.SupportTheme
import kotlinx.coroutines.launch
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveAutomationScreen(
    repository: SupportRepository,
    caps: SupportCapabilities,
    onBack: () -> Unit,
    onOpenTicket: (TicketId) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf("working") }
    var tickets by remember { mutableStateOf<List<TicketSummary>>(emptyList()) }
    var approvals by remember { mutableStateOf<List<LinkApprovalItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedApproval by remember { mutableStateOf<LinkApprovalItem?>(null) }

    suspend fun load() {
        loading = true
        error = null
        val tRes = repository.listTickets(TicketFilter(view = QueueView.LIVE))
        val aRes = repository.listLinkApprovals("pending")
        when (tRes) {
            is ApiResult.Ok -> tickets = tRes.value.items
            is ApiResult.Err -> error = tRes.message
        }
        if (aRes is ApiResult.Ok) approvals = aRes.value
        loading = false
    }

    LaunchedEffect(Unit) { load() }
    LaunchedEffect(Unit) {
        repository.invalidations.collect { sig ->
            if (sig is InvalidationSignal.QueuesAndFeed || sig is InvalidationSignal.LinkApprovals || sig is InvalidationSignal.Resync) load()
        }
    }

    val filtered = remember(tickets, tab) {
        when (tab) {
            "paused" -> tickets.filter { it.agentPausedUntil != null }
            "draft" -> tickets.filter { it.hasDraftReady }
            else -> tickets.filter { it.agentPausedUntil == null && !it.hasDraftReady }
        }
    }
    val now = Instant.now()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Live automation") },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tab == "working", onClick = { tab = "working" }, label = { Text("Working") }, modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(selected = tab == "paused", onClick = { tab = "paused" }, label = { Text("Paused") }, modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(selected = tab == "draft", onClick = { tab = "draft" }, label = { Text("Draft ready") }, modifier = Modifier.heightIn(min = 48.dp))
            }
            when {
                loading -> SkeletonTicketList(count = 5)
                error != null -> ErrorInlineCard(error!!, onRetry = { scope.launch { load() } }, modifier = Modifier.padding(16.dp))
                else -> LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    if (approvals.isNotEmpty()) {
                        item { SectionHeader("Waiting for approval", modifier = Modifier.padding(horizontal = 16.dp)) }
                        items(approvals, key = { it.id }) { a ->
                            SettingsListRow(
                                title = a.host,
                                subtitle = listOfNotNull("Held reply", a.ticketNumber?.toString()).joinToString(" · "),
                                icon = Icons.Default.Link,
                                tone = Tone.FROST,
                                onClick = { selectedApproval = a },
                            )
                        }
                    }
                    if (filtered.isEmpty()) {
                        item {
                            EmptyOrErrorPane(
                                title = "No tickets here",
                                subtitle = "Nothing is currently in this automation state.",
                                icon = Icons.Default.SmartToy,
                                tone = Tone.FROST,
                            )
                        }
                    } else {
                        items(filtered, key = { it.id.value }) { t ->
                            Column {
                                TicketListRow(ticket = t, now = now, onClick = { onOpenTicket(t.id) })
                                if (caps.canManageSupport) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        SecondaryPillButton(
                                            text = if (t.agentPausedUntil != null) "Resume" else "Pause",
                                            onClick = {
                                                scope.launch {
                                                    repository.setAgentPaused(t.id, t.agentPausedUntil == null)
                                                    load()
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        PrimaryPillButton(
                                            text = "Take over",
                                            onClick = {
                                                scope.launch {
                                                    repository.takeOverTicket(t.id)
                                                    onOpenTicket(t.id)
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val a = selectedApproval
    if (a != null) {
        LinkApprovalSheet(
            item = a,
            isAdmin = caps.isAdmin,
            onDecide = { decision, reason ->
                scope.launch {
                    when (val r = repository.decideLinkApproval(a.id, decision, reason)) {
                        is ApiResult.Ok -> {
                            onShowMessage(if (r.value) "Approved and reply released." else "Decision saved (reply not yet sent).")
                            selectedApproval = null
                            load()
                        }
                        is ApiResult.Err -> onShowMessage(r.message)
                    }
                }
            },
            onDismiss = { selectedApproval = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkApprovalSheet(
    item: LinkApprovalItem,
    isAdmin: Boolean,
    onDecide: (String, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Review link", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            StatusBadge("Held · ${item.status}", Tone.NOTE)
            Text(item.host, style = MaterialTheme.typography.headlineSmall)
            FieldDisplayBox("Full destination", item.fullUrl)
            InfoBanner("Approving the last held link may release the entire reply to the player.", Tone.INFO)
            OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason (optional)") }, modifier = Modifier.fillMaxWidth())
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryPillButton(text = "Deny", onClick = { onDecide("deny", reason.trim().ifBlank { null }) }, modifier = Modifier.weight(1f))
                PrimaryPillButton(text = "Approve once", onClick = { onDecide("approve_once", reason.trim().ifBlank { null }) }, modifier = Modifier.weight(1.3f))
            }
            if (isAdmin && !item.isSharedHost) {
                SecondaryPillButton(
                    text = "Always allow ${item.host}",
                    onClick = { onDecide("always_allow", reason.trim().ifBlank { null }) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DraftReviewScreen(
    ticketId: TicketId,
    messageId: MessageId,
    repository: SupportRepository,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var detail by remember(ticketId) { mutableStateOf<TicketDetail?>(null) }
    var sending by remember { mutableStateOf(false) }

    LaunchedEffect(ticketId) {
        val r = repository.getTicket(ticketId, markRead = false)
        if (r is ApiResult.Ok) detail = r.value
    }

    val msg = detail?.messages?.firstOrNull { it.id == messageId }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Draft ready") },
            )
        },
    ) { padding ->
        when {
            detail == null -> SkeletonTicketList(count = 4, modifier = Modifier.padding(padding))
            msg == null -> EmptyOrErrorPane(
                title = "Draft no longer available",
                subtitle = "New activity may have replaced or sent this draft.",
                primaryLabel = "Back to ticket",
                onPrimary = onBack,
                modifier = Modifier.padding(padding),
            )
            else -> Column(
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatusBadge("Draft · Not sent", Tone.FROST)
                InfoBanner(title = detail!!.personaName, text = msg.content, tone = Tone.FROST)
                if (!msg.draftActionsJson.isNullOrBlank()) {
                    SectionHeader("Proposed actions")
                    FieldDisplayBox("Actions payload", msg.draftActionsJson)
                }
                InfoBanner("Sending publishes this message as ${detail!!.personaName} and executes its proposed actions.", Tone.INFO)
                PrimaryPillButton(
                    text = if (sending) "Sending…" else "Send as ${detail!!.personaName}",
                    enabled = !sending,
                    onClick = {
                        scope.launch {
                            sending = true
                            when (val r = repository.sendAgentDraft(ticketId, messageId)) {
                                is ApiResult.Ok -> { onShowMessage("Draft sent as ${detail!!.personaName}."); onBack() }
                                is ApiResult.Err -> onShowMessage(r.message)
                            }
                            sending = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                SecondaryPillButton(text = "Back to conversation", onClick = onBack, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
    repository: SupportRepository,
    onBack: () -> Unit,
    onOpenTicket: (TicketId) -> Unit,
    onOpenRegressionCase: (ReviewId) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("open") }
    var items by remember { mutableStateOf<List<ReviewItemInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var activeItem by remember { mutableStateOf<ReviewItemInfo?>(null) }
    var verdict by remember { mutableStateOf("good") }
    var fixNote by remember { mutableStateOf("") }

    suspend fun load() {
        loading = true
        error = null
        when (val r = repository.listReviews(status = status)) {
            is ApiResult.Ok -> items = r.value
            is ApiResult.Err -> error = r.message
        }
        loading = false
    }

    LaunchedEffect(status) { load() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Quality review") },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = status == "open", onClick = { status = "open" }, label = { Text("Open") }, modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(selected = status == "reviewed", onClick = { status = "reviewed" }, label = { Text("Reviewed") }, modifier = Modifier.heightIn(min = 48.dp))
            }
            when {
                loading -> SkeletonTicketList(count = 5)
                error != null -> ErrorInlineCard(error!!, onRetry = { scope.launch { load() } }, modifier = Modifier.padding(16.dp))
                items.isEmpty() -> EmptyOrErrorPane("No reviews here", "No $status review items are waiting right now.")
                else -> LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(items, key = { it.id.value }) { r ->
                        SettingsListRow(
                            title = r.messagePreview.ifBlank { "Frost reply" }.take(80),
                            subtitle = listOfNotNull(r.ticketNumber?.toString(), r.source, r.category, r.verdict).joinToString(" · "),
                            tone = if (r.flaggedBy != null) Tone.NOTE else Tone.FROST,
                            onClick = { activeItem = r; verdict = r.verdict ?: "wrong"; fixNote = r.reviewerNote.orEmpty() },
                        )
                    }
                }
            }
        }
    }

    val sel = activeItem
    if (sel != null) {
        ModalBottomSheet(onDismissRequest = { activeItem = null }) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Review ${sel.ticketNumber ?: ""}", style = MaterialTheme.typography.titleLarge)
                InfoBanner(sel.messagePreview, Tone.FROST)
                SecondaryPillButton(text = "Open ticket context", onClick = { activeItem = null; onOpenTicket(sel.ticketId) }, modifier = Modifier.fillMaxWidth())
                listOf("good" to "Good", "wrong" to "Wrong", "harmful" to "Harmful").forEach { (k, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        RadioButton(selected = verdict == k, onClick = { verdict = k })
                        Text(label)
                    }
                }
                OutlinedTextField(value = fixNote, onValueChange = { fixNote = it }, label = { Text("Reviewer note") }, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryPillButton(
                        text = "Regression case",
                        onClick = { activeItem = null; onOpenRegressionCase(sel.id) },
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryPillButton(
                        text = "Save verdict",
                        onClick = {
                            scope.launch {
                                when (val r = repository.submitReviewVerdict(sel.id, verdict, fixNote.trim().ifBlank { null })) {
                                    is ApiResult.Ok -> { onShowMessage("Verdict saved."); activeItem = null; load() }
                                    is ApiResult.Err -> onShowMessage(r.message)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegressionCaseScreen(
    reviewId: ReviewId,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    var expected by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var requests by remember { mutableStateOf("") }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Regression case") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfoBanner("Review ID: ${reviewId.value}. Export only redacted diagnostic context through the authorized staff path.", Tone.INFO)
            OutlinedTextField(value = expected, onValueChange = { expected = it }, label = { Text("Expected behavior") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = requests, onValueChange = { requests = it }, label = { Text("Expected requests (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            PrimaryPillButton(
                text = "Save regression draft",
                enabled = expected.isNotBlank(),
                onClick = { onShowMessage("Regression draft noted. Submit from Rollout settings when live contract is enabled."); onBack() },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
