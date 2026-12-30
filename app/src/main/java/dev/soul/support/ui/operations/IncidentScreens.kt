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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import dev.soul.support.core.model.IncidentCandidateInfo
import dev.soul.support.core.model.IncidentId
import dev.soul.support.core.model.IncidentInfo
import dev.soul.support.core.model.SupportCapabilities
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
import dev.soul.support.ui.theme.SupportTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncidentsScreen(
    repository: SupportRepository,
    caps: SupportCapabilities,
    onBack: () -> Unit,
    onOpenIncident: (IncidentId) -> Unit,
    onCreateIncident: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf("active") }
    var incidents by remember { mutableStateOf<List<IncidentInfo>>(emptyList()) }
    var candidates by remember { mutableStateOf<List<IncidentCandidateInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        loading = true
        error = null
        val iRes = repository.listIncidents(if (filter == "all") null else filter)
        val cRes = repository.listIncidentCandidates()
        when (iRes) {
            is ApiResult.Ok -> incidents = iRes.value
            is ApiResult.Err -> error = iRes.message
        }
        if (cRes is ApiResult.Ok) candidates = cRes.value
        loading = false
    }

    LaunchedEffect(filter) { load() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Incidents", style = MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)) },
                actions = {
                    if (caps.canManageSupport) {
                        IconButton(onClick = onCreateIncident) { Icon(Icons.Default.Add, contentDescription = "Create incident") }
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            dev.soul.support.ui.theme.ExpressiveConnectedToggle(
                items = listOf("active", "fixed", "closed", "all"),
                selectedItem = filter,
                label = {
                    when (it) {
                        "active" -> "Active"
                        "fixed" -> "Fixed"
                        "closed" -> "Closed"
                        else -> "All"
                    }
                },
                onSelect = { filter = it },
                modifier = Modifier.padding(horizontal = dev.soul.support.ui.theme.ExpressiveDimens.ScreenHorizontalPadding, vertical = 8.dp),
            )
            when {
                loading -> SkeletonTicketList(count = 5)
                error != null -> ErrorInlineCard(error!!, onRetry = { scope.launch { load() } }, modifier = Modifier.padding(16.dp))
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = dev.soul.support.ui.theme.ExpressiveDimens.ScreenHorizontalPadding,
                        end = dev.soul.support.ui.theme.ExpressiveDimens.ScreenHorizontalPadding,
                        top = 6.dp,
                        bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(dev.soul.support.ui.theme.ExpressiveDimens.GroupGap),
                ) {
                    if (incidents.isEmpty()) {
                        item { EmptyOrErrorPane("No $filter incidents", "New incidents will appear here when they're reported.", icon = Icons.Default.WarningAmber, tone = Tone.INFO) }
                    } else {
                        items(incidents.size, key = { incidents[it].id.value }) { idx ->
                            val inc = incidents[idx]
                            SettingsListRow(
                                title = inc.title,
                                subtitle = buildString {
                                    append("${inc.ticketCount} tickets")
                                    if (inc.outage) append(" · Outage")
                                    if (inc.banner) append(" · Banner on")
                                },
                                icon = Icons.Default.WarningAmber,
                                tone = if (inc.outage) Tone.DANGER else Tone.NOTE,
                                groupIndex = idx,
                                groupCount = incidents.size,
                                onClick = { onOpenIncident(inc.id) },
                            )
                        }
                    }
                    if (candidates.isNotEmpty()) {
                        item { SectionHeader("Candidates", modifier = Modifier.padding(top = 12.dp, bottom = 6.dp)) }
                        items(candidates, key = { it.id }) { cand ->
                            androidx.compose.material3.Surface(
                                color = SupportTheme.colors.surfaceAlt,
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
                                    Text(cand.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
                                    Text("${cand.similarCount} similar tickets · ${cand.projectName.orEmpty()}", style = MaterialTheme.typography.bodySmall, color = SupportTheme.colors.mutedInk)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SecondaryPillButton(
                                            text = "Dismiss",
                                            onClick = {
                                                scope.launch {
                                                    repository.dismissIncidentCandidate(cand.id)
                                                    onShowMessage("Candidate dismissed.")
                                                    load()
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        PrimaryPillButton(text = "Review", onClick = onCreateIncident, modifier = Modifier.weight(1f))
                                    }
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
fun IncidentDetailScreen(
    incidentId: IncidentId,
    repository: SupportRepository,
    caps: SupportCapabilities,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var incident by remember(incidentId) { mutableStateOf<IncidentInfo?>(null) }
    var showFix by remember { mutableStateOf(false) }
    var fixVersion by remember { mutableStateOf("") }
    var fixMessage by remember { mutableStateOf("") }
    var showClose by remember { mutableStateOf(false) }

    suspend fun load() {
        val r = repository.listIncidents(null)
        if (r is ApiResult.Ok) incident = r.value.firstOrNull { it.id == incidentId }
    }
    LaunchedEffect(incidentId) { load() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Incident") },
            )
        },
    ) { padding ->
        val inc = incident
        if (inc == null) {
            SkeletonTicketList(count = 4, modifier = Modifier.padding(padding))
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatusBadge(if (inc.outage) "Outage · ${inc.status}" else inc.status, if (inc.outage) Tone.DANGER else Tone.NOTE)
                Text(inc.title, style = MaterialTheme.typography.headlineSmall)
                Text("${inc.ticketCount} linked tickets${if (inc.banner) " · Status banner enabled" else ""}", style = MaterialTheme.typography.bodyMedium, color = SupportTheme.colors.mutedInk)
                if (caps.canManageSupport) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryPillButton(text = "Edit", onClick = onEdit, modifier = Modifier.weight(1f))
                        if (inc.status == "active") {
                            PrimaryPillButton(text = "Mark fixed", onClick = { showFix = true }, modifier = Modifier.weight(1.2f))
                        }
                    }
                }
                if (inc.keywords.isNotEmpty()) FieldDisplayBox("Match keywords", inc.keywords.joinToString(", "))
                if (inc.logSignatures.isNotEmpty()) FieldDisplayBox("Log signatures", inc.logSignatures.joinToString("\n"))
                if (!inc.publicMessage.isNullOrBlank()) FieldDisplayBox("Player message", inc.publicMessage)
                if (inc.overflowPending && caps.canManageSupport) {
                    InfoBanner(
                        title = "Overflow pending",
                        text = "Review before notifying additional matching tickets.",
                        tone = Tone.NOTE,
                        actionLabel = "Confirm overflow",
                        onAction = {
                            scope.launch {
                                repository.confirmIncidentOverflow(incidentId, null)
                                onShowMessage("Overflow confirmed.")
                                load()
                            }
                        },
                    )
                }
                if (caps.canManageSupport && inc.status != "closed") {
                    SettingsListRow(
                        title = "Close incident",
                        subtitle = "Separate from marking fixed",
                        icon = Icons.Default.Lock,
                        tone = Tone.NEUTRAL,
                        showDivider = false,
                        onClick = { showClose = true },
                    )
                }
            }
        }
    }

    if (showFix && incident != null) {
        AlertDialog(
            onDismissRequest = { showFix = false },
            title = { Text("Mark incident fixed?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Affects ${incident!!.ticketCount} tickets in ${incident!!.title}.")
                    OutlinedTextField(value = fixVersion, onValueChange = { fixVersion = it }, label = { Text("Fixed in version (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = fixMessage, onValueChange = { fixMessage = it }, label = { Text("Player update message") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        when (val r = repository.fixIncident(incidentId, fixVersion.trim().ifBlank { null }, null, fixMessage.trim().ifBlank { null })) {
                            is ApiResult.Ok -> { onShowMessage("Incident marked fixed."); load() }
                            is ApiResult.Err -> onShowMessage(r.message)
                        }
                        showFix = false
                    }
                }) { Text("Confirm fix") }
            },
            dismissButton = { TextButton(onClick = { showFix = false }) { Text("Cancel") } },
        )
    }

    if (showClose) {
        AlertDialog(
            onDismissRequest = { showClose = false },
            title = { Text("Close incident?") },
            text = { Text("Resolve or detach open work first. Closing is separate from sending a fix update.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        when (val r = repository.closeIncident(incidentId)) {
                            is ApiResult.Ok -> { onShowMessage("Incident closed."); load() }
                            is ApiResult.Err -> onShowMessage(r.message)
                        }
                        showClose = false
                    }
                }) { Text("Close") }
            },
            dismissButton = { TextButton(onClick = { showClose = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncidentEditScreen(
    existingId: IncidentId?,
    repository: SupportRepository,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var keywords by remember { mutableStateOf("") }
    var signatures by remember { mutableStateOf("") }
    var publicMessage by remember { mutableStateOf("") }
    var statusUrl by remember { mutableStateOf("") }
    var outage by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(existingId) {
        if (existingId != null) {
            val r = repository.listIncidents(null)
            val inc = (r as? ApiResult.Ok)?.value?.firstOrNull { it.id == existingId }
            if (inc != null) {
                title = inc.title
                keywords = inc.keywords.joinToString(", ")
                signatures = inc.logSignatures.joinToString("\n")
                publicMessage = inc.publicMessage.orEmpty()
                statusUrl = inc.statusUrl.orEmpty()
                outage = inc.outage
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text(if (existingId == null) "Create incident" else "Edit incident") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = keywords, onValueChange = { keywords = it }, label = { Text("Match keywords (comma-separated)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = signatures, onValueChange = { signatures = it }, label = { Text("Log signatures (one per line)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = publicMessage, onValueChange = { publicMessage = it }, label = { Text("Player message") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = statusUrl, onValueChange = { statusUrl = it }, label = { Text("Status page URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = outage, onCheckedChange = { outage = it })
                Text("Outage (also shows status banner)")
            }
            PrimaryPillButton(
                text = if (saving) "Saving…" else "Save incident",
                enabled = title.isNotBlank() && !saving,
                onClick = {
                    scope.launch {
                        saving = true
                        val body = mapOf(
                            "title" to title.trim(),
                            "keywords" to keywords.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                            "log_signatures" to signatures.lines().map { it.trim() }.filter { it.isNotEmpty() },
                            "public_message" to publicMessage.trim().ifBlank { null },
                            "status_url" to statusUrl.trim().ifBlank { null },
                            "outage" to outage,
                            "banner" to outage,
                        )
                        when (val r = repository.saveIncident(existingId, body)) {
                            is ApiResult.Ok -> { onShowMessage("Incident saved."); onBack() }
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
