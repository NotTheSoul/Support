package com.example.ui.ticket

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.model.FieldPatch
import com.example.core.model.MessageId
import com.example.core.model.ProjectId
import com.example.core.model.TicketDetail
import com.example.core.model.TicketId
import com.example.core.network.ApiResult
import com.example.data.support.SupportRepository
import com.example.data.support.TicketUpdatePatch
import com.example.ui.components.EmptyOrErrorPane
import com.example.ui.components.ErrorInlineCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.PrimaryPillButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingsListRow
import com.example.ui.components.SkeletonTicketList
import com.example.ui.components.Tone
import com.example.ui.components.formatBytes
import com.example.ui.theme.SupportTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicketDetailsScreen(
    ticketId: TicketId,
    repository: SupportRepository,
    onBack: () -> Unit,
    onOpenEditFields: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenProblems: () -> Unit,
    onOpenWatches: () -> Unit,
    onOpenIncidents: () -> Unit,
    onOpenLog: (String, String) -> Unit,
    onOpenImage: (String, String) -> Unit,
    onOpenIssue: (String) -> Unit,
) {
    var detail by remember(ticketId) { mutableStateOf<TicketDetail?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(ticketId) {
        when (val r = repository.getTicket(ticketId, markRead = false)) {
            is ApiResult.Ok -> detail = r.value
            is ApiResult.Err -> error = r.message
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                title = { Text("Ticket details") },
            )
        },
    ) { padding ->
        val d = detail
        when {
            error != null && d == null -> ErrorInlineCard(error!!, modifier = Modifier.padding(padding).padding(16.dp))
            d == null -> SkeletonTicketList(count = 5, modifier = Modifier.padding(padding))
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                item {
                    SectionHeader("Triage")
                    SettingsListRow(
                        title = "Fields",
                        subtitle = "${d.summary.status.label} · ${d.summary.category ?: "Uncategorized"} · P${d.summary.priority}",
                        icon = Icons.Default.Tune,
                        tone = Tone.INFO,
                        onClick = if (d.access.manage) onOpenEditFields else null,
                    )
                    SettingsListRow(
                        title = "Owner",
                        subtitle = d.summary.assigneeName ?: d.summary.ownership.label,
                        icon = Icons.Default.Person,
                        tone = Tone.INFO,
                    )
                    if (d.access.fullView && d.contact != null) {
                        SettingsListRow(
                            title = "Player and device",
                            subtitle = listOfNotNull(d.contact.displayName, d.contact.platform, d.contact.launcherVersion).joinToString(" · "),
                            icon = Icons.Default.Person,
                            tone = Tone.INFO,
                            onClick = onOpenPlayer,
                        )
                    }
                    SettingsListRow(
                        title = "Files and requests",
                        subtitle = "${d.attachments.size} file(s) · ${d.requests.size} request(s)",
                        icon = Icons.Default.AttachFile,
                        tone = Tone.INFO,
                    )
                }
                items(d.attachments, key = { it.id.value }) { att ->
                    SettingsListRow(
                        title = att.fileName,
                        subtitle = "${formatBytes(att.sizeBytes)}${if (att.redactionCount > 0) " · ${att.redactionCount} redacted" else ""}",
                        icon = Icons.Default.AttachFile,
                        tone = Tone.NEUTRAL,
                        onClick = {
                            if (att.contentType.startsWith("image/")) onOpenImage(att.id.value, att.fileName)
                            else onOpenLog(att.id.value, att.fileName)
                        },
                    )
                }
                item {
                    SectionHeader("Connected work")
                    SettingsListRow(
                        title = "Issues and findings",
                        subtitle = "${d.linkedIssues.size} linked issue(s) · ${d.trackedIssues.size} tracked problem(s)",
                        icon = Icons.Default.BugReport,
                        tone = Tone.INFO,
                        onClick = onOpenProblems,
                    )
                    SettingsListRow(
                        title = "Builds and release watches",
                        subtitle = "${d.releaseWatches.size} active watch(es)",
                        icon = Icons.Default.Build,
                        tone = Tone.INFO,
                        onClick = onOpenWatches,
                    )
                    SettingsListRow(
                        title = "Incident",
                        subtitle = if (d.summary.incidentId != null) "Linked to incident" else "Not linked",
                        icon = Icons.Default.WarningAmber,
                        tone = Tone.NOTE,
                        onClick = onOpenIncidents,
                    )
                }
                items(d.linkedIssues, key = { it.id.value }) { issue ->
                    SettingsListRow(
                        title = "${issue.repo}#${issue.number} · ${issue.title}",
                        subtitle = issue.state,
                        icon = Icons.Default.BugReport,
                        tone = Tone.INFO,
                        onClick = { onOpenIssue(issue.id.value) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTicketFieldsScreen(
    ticketId: TicketId,
    repository: SupportRepository,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<TicketDetail?>(null) }
    var subject by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf("2") }
    var tags by remember { mutableStateOf("") }
    var language by remember { mutableStateOf("") }
    var projectsText by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(ticketId) {
        val r = repository.getTicket(ticketId, markRead = false)
        if (r is ApiResult.Ok) {
            detail = r.value
            subject = r.value.summary.subject
            category = r.value.summary.category.orEmpty()
            priority = r.value.summary.priority.toString()
            tags = r.value.summary.tags.joinToString(", ")
            language = r.value.summary.language.orEmpty()
            projectsText = r.value.summary.projectIds.joinToString(", ") { it.value }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Edit fields") },
            )
        },
    ) { padding ->
        val d = detail
        if (d == null) {
            SkeletonTicketList(count = 5, modifier = Modifier.padding(padding))
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                InfoBanner(
                    text = "Renaming the subject is visible to the player and stops Frost from auto-renaming this ticket.",
                    tone = Tone.NOTE,
                )
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject (visible to player)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category key") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = projectsText, onValueChange = { projectsText = it }, label = { Text("Project IDs (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = priority, onValueChange = { priority = it.filter(Char::isDigit) }, label = { Text("Priority (1–4)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("Tags (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = language, onValueChange = { language = it }, label = { Text("Language code (leave blank to clear)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                PrimaryPillButton(
                    text = if (saving) "Saving…" else "Save changes",
                    enabled = !saving,
                    onClick = {
                        scope.launch {
                            saving = true
                            val patch = TicketUpdatePatch(
                                subject = subject.trim().takeIf { it != d.summary.subject && it.isNotEmpty() },
                                category = category.trim().takeIf { it != d.summary.category.orEmpty() && it.isNotEmpty() },
                                projectIds = projectsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }.map(::ProjectId)
                                    .takeIf { it != d.summary.projectIds },
                                priority = priority.toIntOrNull()?.takeIf { it != d.summary.priority },
                                tags = tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                    .takeIf { it != d.summary.tags },
                                language = when {
                                    language.trim() == d.summary.language.orEmpty() -> FieldPatch.Omitted
                                    language.isBlank() -> FieldPatch.Clear
                                    else -> FieldPatch.Set(language.trim())
                                },
                            )
                            when (val r = repository.updateTicket(ticketId, patch)) {
                                is ApiResult.Ok -> { onShowMessage("Fields updated."); onBack() }
                                is ApiResult.Err -> onShowMessage(r.message)
                            }
                            saving = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitMessagesScreen(
    ticketId: TicketId,
    repository: SupportRepository,
    onBack: () -> Unit,
    onOpenNewTicket: (TicketId) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<TicketDetail?>(null) }
    var selectedIds by remember { mutableStateOf(setOf<MessageId>()) }
    var newSubject by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }

    LaunchedEffect(ticketId) {
        val r = repository.getTicket(ticketId, markRead = false)
        if (r is ApiResult.Ok) detail = r.value
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Split messages") },
            )
        },
    ) { padding ->
        val d = detail
        if (d == null) {
            SkeletonTicketList(count = 5, modifier = Modifier.padding(padding))
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                InfoBanner(
                    text = "Future Discord replies still route to the original ticket. Linked issues stay on the original ticket.",
                    tone = Tone.INFO,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                OutlinedTextField(
                    value = newSubject,
                    onValueChange = { newSubject = it },
                    label = { Text("New ticket subject (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
                LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
                    items(d.messages, key = { it.id.value }) { msg ->
                        val checked = msg.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable {
                                    selectedIds = if (checked) selectedIds - msg.id else selectedIds + msg.id
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(msg.authorName ?: msg.authorKind.wire, style = MaterialTheme.typography.labelLarge)
                                Text(msg.content.take(120), style = MaterialTheme.typography.bodyMedium, color = SupportTheme.colors.mutedInk)
                            }
                        }
                    }
                }
                PrimaryPillButton(
                    text = if (working) "Splitting…" else "Move ${selectedIds.size} message(s) to new ticket",
                    enabled = selectedIds.isNotEmpty() && !working,
                    onClick = {
                        scope.launch {
                            working = true
                            when (val r = repository.splitTicket(ticketId, selectedIds.toList(), newSubject.trim().ifBlank { null })) {
                                is ApiResult.Ok -> { onShowMessage("Created split ticket."); onOpenNewTicket(r.value) }
                                is ApiResult.Err -> onShowMessage(r.message)
                            }
                            working = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackedProblemsScreen(
    ticketId: TicketId,
    repository: SupportRepository,
    onBack: () -> Unit,
) {
    var detail by remember { mutableStateOf<TicketDetail?>(null) }
    LaunchedEffect(ticketId) {
        val r = repository.getTicket(ticketId, markRead = false)
        if (r is ApiResult.Ok) detail = r.value
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Tracked problems") },
            )
        },
    ) { padding ->
        val d = detail
        if (d == null) {
            SkeletonTicketList(count = 4, modifier = Modifier.padding(padding))
        } else if (d.trackedIssues.isEmpty() && d.findings.isEmpty()) {
            EmptyOrErrorPane(
                title = "No tracked problems",
                subtitle = "Individual problems and shared findings for this ticket appear here.",
                modifier = Modifier.padding(padding),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    InfoBanner("Resolving the ticket completes its unfinished tracked problems. These are separate from linked GitHub issues.", Tone.INFO)
                }
                if (d.trackedIssues.isNotEmpty()) {
                    item { SectionHeader("Problems") }
                    items(d.trackedIssues, key = { it.key }) { item ->
                        SettingsListRow(
                            title = item.title,
                            subtitle = listOfNotNull(item.state, item.resolution, item.linkedIssueRef).joinToString(" · "),
                            icon = if (item.state == "done" || item.state == "resolved") Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            tone = if (item.state == "done" || item.state == "resolved") Tone.SUCCESS else Tone.INFO,
                        )
                    }
                }
                if (d.findings.isNotEmpty()) {
                    item { SectionHeader("Shared findings") }
                    items(d.findings, key = { it.id }) { f ->
                        InfoBanner(title = f.title, text = f.summary, tone = Tone.NEUTRAL)
                    }
                }
            }
        }
    }
}
