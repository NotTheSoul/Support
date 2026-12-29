package dev.soul.support.ui.ticket

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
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
import dev.soul.support.core.model.ExportJobInfo
import dev.soul.support.core.model.ResolutionOutcome
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.core.model.TicketDetail
import dev.soul.support.core.model.TicketId
import dev.soul.support.core.network.ApiResult
import dev.soul.support.data.support.SupportRepository
import dev.soul.support.ui.components.EmptyOrErrorPane
import dev.soul.support.ui.components.FieldDisplayBox
import dev.soul.support.ui.components.InfoBanner
import dev.soul.support.ui.components.PrimaryPillButton
import dev.soul.support.ui.components.SectionHeader
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.SkeletonTicketList
import dev.soul.support.ui.components.StatusBadge
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.theme.SupportTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerContextScreen(
    ticketId: TicketId,
    repository: SupportRepository,
    onBack: () -> Unit,
    onOpenControls: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var detail by remember(ticketId) { mutableStateOf<TicketDetail?>(null) }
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
                title = { Text("Player") },
            )
        },
    ) { padding ->
        val c = detail?.contact
        when {
            detail == null -> SkeletonTicketList(count = 5, modifier = Modifier.padding(padding))
            c == null -> EmptyOrErrorPane(
                title = "Player details hidden",
                subtitle = "Your current access does not expose contact details for this ticket.",
                modifier = Modifier.padding(padding),
            )
            else -> Column(
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(c.displayName, style = MaterialTheme.typography.headlineSmall)
                    StatusBadge(if (c.linked) "Linked" else "Unlinked", if (c.linked) Tone.SUCCESS else Tone.NEUTRAL)
                }
                if (!c.platform.isNullOrBlank()) FieldDisplayBox("Platform", c.platform)
                if (!c.launcherVersion.isNullOrBlank()) FieldDisplayBox("Launcher version", c.launcherVersion)
                if (!c.clientInfoSummary.isNullOrBlank()) FieldDisplayBox("Client details", c.clientInfoSummary)
                if (!c.discordName.isNullOrBlank()) FieldDisplayBox("Discord", c.discordName)
                if (c.screeningFlags.isNotEmpty()) {
                    SectionHeader("Active screening flags")
                    c.screeningFlags.forEach { flag ->
                        SettingsListRow(
                            title = flag.kind,
                            subtitle = "${flag.reason} · Tap to clear",
                            icon = Icons.Default.Shield,
                            tone = Tone.NOTE,
                            onClick = {
                                scope.launch {
                                    when (val r = repository.clearScreenFlag(ticketId, flag.eventId)) {
                                        is ApiResult.Ok -> {
                                            onShowMessage("Cleared screening flag.")
                                            val refreshed = repository.getTicket(ticketId, false)
                                            if (refreshed is ApiResult.Ok) detail = refreshed.value
                                        }
                                        is ApiResult.Err -> onShowMessage(r.message)
                                    }
                                }
                            },
                        )
                    }
                }
                SettingsListRow(
                    title = "Privacy and moderation",
                    subtitle = "Block, exports, or deletion",
                    icon = Icons.Default.Shield,
                    tone = Tone.DANGER,
                    showDivider = false,
                    onClick = onOpenControls,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerControlsScreen(
    ticketId: TicketId,
    repository: SupportRepository,
    caps: SupportCapabilities,
    onBack: () -> Unit,
    onOpenExports: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var detail by remember(ticketId) { mutableStateOf<TicketDetail?>(null) }
    var showBlock by remember { mutableStateOf(false) }
    var blockReason by remember { mutableStateOf("") }
    var blockHours by remember { mutableStateOf("24") }
    var showDelete by remember { mutableStateOf(false) }
    var confirmChecked by remember { mutableStateOf(false) }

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
                title = { Text("Player controls") },
            )
        },
    ) { padding ->
        val c = detail?.contact
        if (c == null) {
            SkeletonTicketList(count = 4, modifier = Modifier.padding(padding))
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SectionHeader("Moderation")
                if (c.blockedUntil != null) {
                    InfoBanner("Currently blocked until ${c.blockedUntil}. ${c.blockedReason.orEmpty()}", Tone.DANGER)
                    PrimaryPillButton(
                        text = "Unblock contact",
                        onClick = {
                            scope.launch {
                                when (val r = repository.unblockContact(c.id.value)) {
                                    is ApiResult.Ok -> { onShowMessage("Unblocked contact."); val ref = repository.getTicket(ticketId, false); if (ref is ApiResult.Ok) detail = ref.value }
                                    is ApiResult.Err -> onShowMessage(r.message)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    SettingsListRow(
                        title = "Block contact",
                        subtitle = "Check duration and spam resolution",
                        icon = Icons.Default.Block,
                        tone = Tone.DANGER,
                        onClick = { showBlock = true },
                    )
                }
                if (caps.isAdmin) {
                    SectionHeader("Administrator only")
                    SettingsListRow(
                        title = "Data exports",
                        subtitle = "Start or review an archive export",
                        icon = Icons.Default.Download,
                        tone = Tone.INFO,
                        onClick = onOpenExports,
                    )
                    InfoBanner(
                        title = "Delete support data",
                        text = "Applies to ${c.displayName}’s support history across tickets. This cannot be undone.",
                        tone = Tone.NOTE,
                    )
                    PrimaryPillButton(
                        text = "Review deletion",
                        destructive = true,
                        icon = Icons.Default.DeleteForever,
                        onClick = { confirmChecked = false; showDelete = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    val c = detail?.contact
    if (showBlock && c != null) {
        AlertDialog(
            onDismissRequest = { showBlock = false },
            title = { Text("Block ${c.displayName}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = blockReason, onValueChange = { blockReason = it }, label = { Text("Reason") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = blockHours, onValueChange = { blockHours = it.filter(Char::isDigit) }, label = { Text("Duration (hours)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Resolves open work as Spam and drops queued messages. Unblocking won’t reopen them.", style = MaterialTheme.typography.bodySmall, color = SupportTheme.colors.mutedInk)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = blockReason.isNotBlank(),
                    onClick = {
                        scope.launch {
                            val secs = blockHours.toLongOrNull()?.times(3600L)
                            when (val r = repository.blockContact(c.id.value, blockReason.trim(), secs, ResolutionOutcome.SPAM)) {
                                is ApiResult.Ok -> { onShowMessage("Contact blocked."); val ref = repository.getTicket(ticketId, false); if (ref is ApiResult.Ok) detail = ref.value }
                                is ApiResult.Err -> onShowMessage(r.message)
                            }
                            showBlock = false
                        }
                    },
                ) { Text("Block contact", color = SupportTheme.colors.dangerInk) }
            },
            dismissButton = { TextButton(onClick = { showBlock = false }) { Text("Cancel") } },
        )
    }

    if (showDelete && c != null) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Delete support data?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${c.displayName} · This permanently removes all matching support tickets and cannot be restored.")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = confirmChecked, onCheckedChange = { confirmChecked = it })
                        Text("I checked the account and scope")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = confirmChecked,
                    onClick = {
                        scope.launch {
                            when (val r = repository.deletePrivacySubject(c.minecraftUuid, c.discordUserId?.value)) {
                                is ApiResult.Ok -> onShowMessage("Privacy deletion completed.")
                                is ApiResult.Err -> onShowMessage(r.message)
                            }
                            showDelete = false
                        }
                    },
                ) { Text("Delete data", color = SupportTheme.colors.dangerInk) }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataExportsScreen(
    ticketId: TicketId,
    repository: SupportRepository,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var contactId by remember { mutableStateOf<String?>(null) }
    var jobs by remember { mutableStateOf<List<ExportJobInfo>>(emptyList()) }
    var reason by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }

    suspend fun load() {
        val d = repository.getTicket(ticketId, markRead = false)
        val cid = (d as? ApiResult.Ok)?.value?.contact?.id?.value
        contactId = cid
        if (cid != null) {
            val res = repository.listContactExports(cid)
            if (res is ApiResult.Ok) jobs = res.value
        }
        loading = false
    }

    LaunchedEffect(ticketId) { load() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Data exports") },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason for export (required)") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                PrimaryPillButton(
                    text = "Request export",
                    enabled = reason.isNotBlank() && contactId != null,
                    onClick = {
                        scope.launch {
                            when (val r = repository.startContactExport(contactId!!, reason.trim())) {
                                is ApiResult.Ok -> { onShowMessage("Export requested."); reason = ""; load() }
                                is ApiResult.Err -> onShowMessage(r.message)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item { InfoBanner("Never store signed download URLs in history, logs, or notifications.", Tone.INFO) }
            if (loading) {
                item { SkeletonTicketList(count = 2) }
            } else {
                items(jobs, key = { it.id }) { job ->
                    SettingsListRow(
                        title = "Export · ${job.status}",
                        subtitle = job.reason,
                        icon = if (job.status == "ready") Icons.Default.CheckCircle else Icons.Default.Download,
                        tone = if (job.status == "ready") Tone.SUCCESS else Tone.INFO,
                        onClick = if (job.downloadUrl != null) ({ onOpenUrl(job.downloadUrl) }) else null,
                    )
                }
            }
        }
    }
}
