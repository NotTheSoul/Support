package dev.soul.support.ui.operations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.soul.support.core.model.CrashGroupInfo
import dev.soul.support.core.model.NeedsYouItem
import dev.soul.support.core.model.SavedTrackerView
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.core.model.TicketId
import dev.soul.support.core.model.TrackerIssueId
import dev.soul.support.core.model.TrackerIssueSummary
import dev.soul.support.core.network.ApiResult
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
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.theme.EvidenceTextStyle
import dev.soul.support.ui.theme.SupportTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrashesScreen(
    repository: SupportRepository,
    caps: SupportCapabilities,
    onBack: () -> Unit,
    onOpenTicket: (TicketId) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf("unlinked") }
    var crashes by remember { mutableStateOf<List<CrashGroupInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        loading = true
        error = null
        when (val r = repository.listCrashes(if (filter == "all") null else filter, null)) {
            is ApiResult.Ok -> crashes = r.value
            is ApiResult.Err -> error = r.message
        }
        loading = false
    }

    LaunchedEffect(filter) { load() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Crashes") },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("all" to "All", "unlinked" to "No issue", "linked" to "Linked", "ignored" to "Ignored").forEach { (k, label) ->
                    FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(label) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            when {
                loading -> SkeletonTicketList(count = 5)
                error != null -> ErrorInlineCard(error!!, onRetry = { scope.launch { load() } }, modifier = Modifier.padding(16.dp))
                crashes.isEmpty() -> EmptyOrErrorPane("No crashes here", "No crash fingerprints match this filter.", icon = Icons.Default.Timeline)
                else -> LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(crashes, key = { it.fingerprint }) { c ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(c.exceptionTitle, style = MaterialTheme.typography.titleMedium)
                            Text("${c.location} · ${c.count} tickets${if (c.version != null) " · ${c.version}" else ""}", style = MaterialTheme.typography.bodySmall, color = SupportTheme.colors.mutedInk)
                            if (c.linkedIssueRef != null) StatusBadge("Linked ${c.linkedIssueRef}", Tone.SUCCESS)
                            Text(c.fingerprint.take(24), style = EvidenceTextStyle, color = SupportTheme.colors.mutedInk)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (caps.canManageSupport || caps.isSupportDev) {
                                    SecondaryPillButton(
                                        text = if (c.ignored) "Unignore" else "Ignore",
                                        onClick = {
                                            scope.launch {
                                                repository.setCrashIgnored(c.fingerprint, !c.ignored)
                                                onShowMessage(if (c.ignored) "Crash unignored." else "Crash ignored.")
                                                load()
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                c.sampleTicketIds.firstOrNull()?.let { tid ->
                                    PrimaryPillButton(text = "Sample ticket", onClick = { onOpenTicket(tid) }, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssuesTrackerScreen(
    repository: SupportRepository,
    caps: SupportCapabilities,
    onBack: () -> Unit,
    onOpenIssue: (TrackerIssueId) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf("needs_you") }
    var query by remember { mutableStateOf("") }
    var issues by remember { mutableStateOf<List<TrackerIssueSummary>>(emptyList()) }
    var needsYou by remember { mutableStateOf<List<NeedsYouItem>>(emptyList()) }
    var views by remember { mutableStateOf<List<SavedTrackerView>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        loading = true
        error = null
        val nRes = repository.listNeedsYou()
        val vRes = repository.listTrackerViews()
        val iRes = repository.listTrackerIssues(if (tab == "all") null else tab, query)
        if (nRes is ApiResult.Ok) needsYou = nRes.value
        if (vRes is ApiResult.Ok) views = vRes.value
        when (iRes) {
            is ApiResult.Ok -> issues = iRes.value
            is ApiResult.Err -> error = iRes.message
        }
        loading = false
    }

    LaunchedEffect(tab) { load() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Issues") },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Find an issue") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tab == "needs_you", onClick = { tab = "needs_you" }, label = { Text("Needs you") }, modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(selected = tab == "drafts", onClick = { tab = "drafts" }, label = { Text("Drafts") }, modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(selected = tab == "all", onClick = { tab = "all" }, label = { Text("All open") }, modifier = Modifier.heightIn(min = 48.dp))
            }
            when {
                loading -> SkeletonTicketList(count = 5)
                error != null -> ErrorInlineCard(error!!, onRetry = { scope.launch { load() } }, modifier = Modifier.padding(16.dp))
                else -> LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
                    if (tab == "needs_you" && needsYou.isNotEmpty()) {
                        item { SectionHeader("Needs you") }
                        items(needsYou, key = { it.id }) { item ->
                            SettingsListRow(
                                title = item.title,
                                subtitle = item.detail.ifBlank { item.kind },
                                icon = Icons.Default.BugReport,
                                tone = Tone.NOTE,
                                onClick = {
                                    if (item.issueId != null) onOpenIssue(item.issueId)
                                    else scope.launch { repository.markNeedsYouDone(item.id); onShowMessage("Marked done."); load() }
                                },
                            )
                        }
                    }
                    if (views.isNotEmpty()) {
                        item { SectionHeader("Saved views") }
                        items(views, key = { it.slug }) { v ->
                            SettingsListRow(title = v.name, subtitle = v.sort ?: v.slug, icon = Icons.Default.Bookmark, tone = Tone.INFO, onClick = { tab = v.slug })
                        }
                    }
                    item { SectionHeader("Tracked issues") }
                    if (issues.isEmpty()) {
                        item { EmptyOrErrorPane("No issues", "Nothing matches this view.") }
                    } else {
                        items(issues, key = { it.id.value }) { i ->
                            SettingsListRow(
                                title = "${i.repo}#${i.number} · ${i.title}",
                                subtitle = listOfNotNull(i.severity, i.priority, "${i.ticketCount} tickets", if (i.score != null) "score ${i.score}" else null).joinToString(" · "),
                                icon = Icons.Default.BugReport,
                                tone = if (i.pinned) Tone.NOTE else Tone.INFO,
                                onClick = { onOpenIssue(i.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssueDetailScreen(
    issueId: TrackerIssueId,
    repository: SupportRepository,
    caps: SupportCapabilities,
    onBack: () -> Unit,
    onOpenSendToTickets: (TrackerIssueId) -> Unit,
) {
    var issue by remember(issueId) { mutableStateOf<TrackerIssueSummary?>(null) }
    LaunchedEffect(issueId) {
        val r = repository.listTrackerIssues(null, null)
        if (r is ApiResult.Ok) issue = r.value.firstOrNull { it.id == issueId }
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text(issue?.let { "#${it.number}" } ?: "Issue") },
            )
        },
    ) { padding ->
        val i = issue
        if (i == null) {
            SkeletonTicketList(count = 4, modifier = Modifier.padding(padding))
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatusBadge(i.state, if (i.state == "open") Tone.SUCCESS else Tone.NEUTRAL)
                Text(i.title, style = MaterialTheme.typography.headlineSmall)
                Text("${i.repo} · ${i.ticketCount} linked tickets", style = MaterialTheme.typography.bodyMedium, color = SupportTheme.colors.mutedInk)
                FieldDisplayBox("Severity", i.severity ?: "Unset")
                FieldDisplayBox("Priority & score", listOfNotNull(i.priority ?: "Unset", i.score?.let { "Score $it" }).joinToString(" · "))
                if (!i.repro.isNullOrBlank()) FieldDisplayBox("Reproduction", i.repro)
                if (!i.workaround.isNullOrBlank()) FieldDisplayBox(if (i.workaroundApproved) "Approved workaround" else "Draft workaround", i.workaround)
                if (caps.canWriteTracker) {
                    PrimaryPillButton(
                        text = "Send to linked tickets",
                        onClick = { onOpenSendToTickets(issueId) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssueDraftScreen(
    ticketId: TicketId,
    repository: SupportRepository,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var repo by remember { mutableStateOf("Polyfrost/OneClient") }
    var title by remember { mutableStateOf("") }
    var steps by remember { mutableStateOf("") }
    var expected by remember { mutableStateOf("") }
    var actual by remember { mutableStateOf("") }
    var filing by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Issue draft") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfoBanner("Review the public text for account names and local paths before filing on GitHub.", Tone.NOTE)
            OutlinedTextField(value = repo, onValueChange = { repo = it }, label = { Text("Repository (owner/repo)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = steps, onValueChange = { steps = it }, label = { Text("Steps to reproduce") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = expected, onValueChange = { expected = it }, label = { Text("Expected behavior") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = actual, onValueChange = { actual = it }, label = { Text("Actual behavior") }, modifier = Modifier.fillMaxWidth())
            PrimaryPillButton(
                text = if (filing) "Filing…" else "File GitHub issue",
                enabled = repo.contains("/") && title.isNotBlank() && !filing,
                onClick = {
                    scope.launch {
                        filing = true
                        val fields = mapOf("title" to title.trim(), "steps" to steps.trim(), "expected" to expected.trim(), "actual" to actual.trim())
                        when (val r = repository.fileGithubIssue(ticketId, repo.trim(), fields)) {
                            is ApiResult.Ok -> { onShowMessage("Issue filing submitted."); onBack() }
                            is ApiResult.Err -> onShowMessage(r.message)
                        }
                        filing = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SendToTicketsScreen(
    issueId: TrackerIssueId,
    repository: SupportRepository,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var previewJson by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Send to tickets") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(value = message, onValueChange = { message = it; previewJson = null }, label = { Text("Proposed message") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            SecondaryPillButton(
                text = if (working) "Checking…" else "Preview recipients",
                enabled = message.isNotBlank() && !working,
                onClick = {
                    scope.launch {
                        working = true
                        when (val r = repository.previewSendToTickets(issueId, message.trim())) {
                            is ApiResult.Ok -> previewJson = r.value
                            is ApiResult.Err -> onShowMessage(r.message)
                        }
                        working = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            if (previewJson != null) {
                FieldDisplayBox("Server preview", previewJson!!.take(1200))
                PrimaryPillButton(
                    text = "Confirm send to eligible tickets",
                    enabled = !working,
                    onClick = {
                        scope.launch {
                            working = true
                            when (val r = repository.sendToTickets(issueId, message.trim())) {
                                is ApiResult.Ok -> { onShowMessage("Sent to eligible linked tickets."); onBack() }
                                is ApiResult.Err -> onShowMessage(r.message)
                            }
                            working = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
