package dev.soul.support.ui.ticket

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.PersonAddAlt1
import dev.soul.support.core.model.FieldPatch
import dev.soul.support.core.model.MessageId
import dev.soul.support.core.model.ProjectId
import dev.soul.support.core.model.StaffRef
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.core.model.TicketDetail
import dev.soul.support.core.model.TicketId
import dev.soul.support.core.model.TicketOwnership
import dev.soul.support.core.network.ApiResult
import dev.soul.support.data.support.SupportRepository
import dev.soul.support.data.support.TicketUpdatePatch
import dev.soul.support.ui.components.AvatarInitials
import dev.soul.support.ui.components.MinecraftAvatar
import dev.soul.support.ui.components.ChannelIcon
import dev.soul.support.ui.components.EmptyOrErrorPane
import dev.soul.support.ui.components.ErrorInlineCard
import dev.soul.support.ui.components.InfoBanner
import dev.soul.support.ui.components.PrimaryPillButton
import dev.soul.support.ui.components.SectionHeader
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.SkeletonTicketList
import dev.soul.support.ui.components.StatusBadge
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.components.formatBytes
import dev.soul.support.ui.components.priorityLabel
import dev.soul.support.ui.components.statusTone
import dev.soul.support.ui.components.toneColors
import dev.soul.support.ui.theme.SupportTheme
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DETAIL_TIME_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, HH:mm").withZone(ZoneId.systemDefault())

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TicketDetailsScreen(
    ticketId: TicketId,
    repository: SupportRepository,
    caps: SupportCapabilities,
    onShowMessage: (String) -> Unit,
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
    val scope = rememberCoroutineScope()
    var detail by remember(ticketId) { mutableStateOf(repository.peekTicket(ticketId)) }
    var roster by remember { mutableStateOf(repository.peekStaffRoster().orEmpty()) }
    var showOwnership by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun reloadTicket(force: Boolean = true) {
        when (val r = repository.getTicket(ticketId, markRead = false, forceRefresh = force)) {
            is ApiResult.Ok -> detail = r.value
            is ApiResult.Err -> if (detail == null) error = r.message
        }
    }

    LaunchedEffect(ticketId) {
        reloadTicket(force = true)
        if (caps.canAssignSupport || caps.canManageSupport) {
            val r = repository.getStaffRoster(forceRefresh = false)
            if (r is ApiResult.Ok) roster = r.value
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
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                title = {
                    Text(
                        detail?.summary?.number?.toString() ?: "Ticket info",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                },
            )
        },
    ) { padding ->
        val d = detail
        when {
            error != null && d == null -> ErrorInlineCard(error!!, modifier = Modifier.padding(padding).padding(16.dp))
            d == null -> SkeletonTicketList(count = 5, modifier = Modifier.padding(padding))
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Expressive Hero Card matching wireframe Page 26
                item(contentType = "hero") {
                    val priorityBadge = priorityLabel(d.summary.priority)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(dev.soul.support.ui.theme.ExpressiveDimens.HeroRadius))
                            .background(SupportTheme.colors.surfaceAlt)
                            .padding(horizontal = 16.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MinecraftAvatar(
                            name = d.contact?.displayName ?: d.summary.contactName ?: d.summary.number.toString(),
                            minecraftUuid = d.contact?.minecraftUuid ?: d.summary.contactMinecraftUuid,
                            linked = d.contact?.linked == true || d.summary.contactLinked,
                            tone = if (d.summary.ownership == TicketOwnership.AGENT || d.summary.escalatedAt != null) Tone.FROST else Tone.INFO,
                            sizeDp = 64,
                        )
                        Text(
                            text = d.summary.subject,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = "${d.summary.number} · ${d.contact?.displayName ?: d.summary.contactName ?: "Player"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SupportTheme.colors.mutedInk,
                            )
                            ChannelIcon(channel = d.summary.source, tint = SupportTheme.colors.mutedInk, sizeDp = 13)
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            StatusBadge(d.summary.status.label, statusTone(d.summary.status), compact = true)
                            if (priorityBadge != null) {
                                StatusBadge(priorityBadge.first, priorityBadge.second, compact = true)
                            }
                            if (!d.summary.category.isNullOrBlank()) {
                                StatusBadge(d.summary.category.replace('_', ' '), Tone.NEUTRAL, compact = true)
                            }
                            d.summary.tags.forEach { tag ->
                                StatusBadge("#$tag", Tone.NEUTRAL, compact = true)
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        // 5-up circular quick icon actions matching wireframe Page 26
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            if (d.access.manage || caps.canAssignSupport) {
                                QuickActionTile(Icons.Default.PersonAddAlt1, "Assign") {
                                    if (roster.isEmpty()) {
                                        scope.launch {
                                            val r = repository.getStaffRoster(forceRefresh = false)
                                            if (r is ApiResult.Ok) roster = r.value
                                        }
                                    }
                                    showOwnership = true
                                }
                            }
                            if (d.access.manage) {
                                QuickActionTile(Icons.Default.Tune, "Fields", onOpenEditFields)
                            }
                            if (d.access.fullView && d.contact != null) {
                                QuickActionTile(Icons.Default.Person, "Player", onOpenPlayer)
                            }
                            QuickActionTile(Icons.Default.BugReport, "Issues", onOpenProblems)
                            QuickActionTile(Icons.Default.Build, "Watches", onOpenWatches)
                        }
                    }
                }

                // Ownership Card (grouped expressive stack)
                item(contentType = "ownership") {
                    SectionHeader("Ownership")
                    val ownerText = when {
                        !d.summary.assigneeName.isNullOrBlank() -> d.summary.assigneeName
                        d.summary.ownership == TicketOwnership.AGENT -> "${d.personaName} (AI)"
                        d.summary.ownership == TicketOwnership.UP_FOR_GRABS -> "Unclaimed — Up for grabs"
                        else -> d.summary.ownership.label
                    }
                    val total = 1 +
                        (if (d.summary.assignedByName != null) 1 else 0) +
                        (if (d.summary.escalatedAt != null) 1 else 0) +
                        (if (d.summary.agentPausedByName != null) 1 else 0) +
                        (if (d.summary.handoverRequests.isNotEmpty()) 1 else 0)
                    var idx = 0
                    Column(verticalArrangement = Arrangement.spacedBy(dev.soul.support.ui.theme.ExpressiveDimens.GroupGap)) {
                        SettingsListRow(
                            title = "Current owner",
                            subtitle = if (d.access.manage || caps.canAssignSupport) "$ownerText · Tap to claim or assign" else ownerText,
                            icon = if (d.summary.ownership == TicketOwnership.AGENT) Icons.Default.SmartToy else Icons.Default.Person,
                            tone = if (d.summary.ownership == TicketOwnership.AGENT) Tone.FROST else Tone.INFO,
                            groupIndex = idx++,
                            groupCount = total,
                            onClick = if (d.access.manage || caps.canAssignSupport) ({ showOwnership = true }) else null,
                        )
                        d.summary.assignedByName?.let { by ->
                            SettingsListRow(
                                title = "Assigned by",
                                subtitle = by,
                                icon = Icons.Default.Person,
                                tone = Tone.NEUTRAL,
                                groupIndex = idx++,
                                groupCount = total,
                            )
                        }
                        if (d.summary.escalatedAt != null) {
                            SettingsListRow(
                                title = "Escalated",
                                subtitle = listOfNotNull(
                                    d.summary.escalatedTo?.name?.let { "To $it" },
                                    DETAIL_TIME_FMT.format(d.summary.escalatedAt),
                                ).joinToString(" · "),
                                icon = Icons.Default.NorthEast,
                                tone = Tone.FROST,
                                groupIndex = idx++,
                                groupCount = total,
                            )
                        }
                        d.summary.agentPausedByName?.let { pausedBy ->
                            SettingsListRow(
                                title = "${d.personaName} paused",
                                subtitle = "Paused by $pausedBy",
                                icon = Icons.Default.PauseCircle,
                                tone = Tone.NOTE,
                                groupIndex = idx++,
                                groupCount = total,
                            )
                        }
                        if (d.summary.handoverRequests.isNotEmpty()) {
                            SettingsListRow(
                                title = "Pending handover requests",
                                subtitle = d.summary.handoverRequests.joinToString(", ") { it.requesterName },
                                icon = Icons.Default.WarningAmber,
                                tone = Tone.NOTE,
                                groupIndex = idx,
                                groupCount = total,
                            )
                        }
                    }
                }

                // Triage & Player Info
                item(contentType = "triage") {
                    SectionHeader("Details")
                    val hasPlayer = d.access.fullView && d.contact != null
                    val total = if (hasPlayer) 2 else 1
                    Column(verticalArrangement = Arrangement.spacedBy(dev.soul.support.ui.theme.ExpressiveDimens.GroupGap)) {
                        SettingsListRow(
                            title = "Fields & labels",
                            subtitle = "${d.summary.status.label} · ${d.summary.category ?: "Uncategorized"} · P${d.summary.priority}",
                            icon = Icons.Default.Tune,
                            tone = Tone.INFO,
                            groupIndex = 0,
                            groupCount = total,
                            onClick = if (d.access.manage) onOpenEditFields else null,
                        )
                        if (hasPlayer) {
                            SettingsListRow(
                                title = "Player & device",
                                subtitle = listOfNotNull(d.contact!!.displayName, d.contact.platform, d.contact.launcherVersion).joinToString(" · "),
                                icon = Icons.Default.Person,
                                tone = Tone.INFO,
                                groupIndex = 1,
                                groupCount = total,
                                onClick = onOpenPlayer,
                            )
                        }
                    }
                }

                // Files & Attachments
                if (d.attachments.isNotEmpty() || d.requests.isNotEmpty()) {
                    item(contentType = "files_header") {
                        SectionHeader("Files & requests (${d.attachments.size} / ${d.requests.size})")
                    }
                    item(contentType = "files_group") {
                        Column(verticalArrangement = Arrangement.spacedBy(dev.soul.support.ui.theme.ExpressiveDimens.GroupGap)) {
                            d.attachments.forEachIndexed { idx, att ->
                                SettingsListRow(
                                    title = att.fileName,
                                    subtitle = "${formatBytes(att.sizeBytes)}${if (att.redactionCount > 0) " · ${att.redactionCount} redacted" else ""}",
                                    icon = Icons.Default.AttachFile,
                                    tone = Tone.NEUTRAL,
                                    groupIndex = idx,
                                    groupCount = d.attachments.size,
                                    onClick = {
                                        if (att.contentType.startsWith("image/")) onOpenImage(att.id.value, att.fileName)
                                        else onOpenLog(att.id.value, att.fileName)
                                    },
                                )
                            }
                        }
                    }
                }

                // Activity & Lifecycle Events (grouped expressive stack matching Page 26-27)
                if (d.events.isNotEmpty()) {
                    val reversed = d.events.asReversed()
                    item(contentType = "events_header") {
                        SectionHeader("Activity & handoffs · ${reversed.size}")
                    }
                    item(contentType = "events_group") {
                        Column(verticalArrangement = Arrangement.spacedBy(dev.soul.support.ui.theme.ExpressiveDimens.GroupGap)) {
                            reversed.forEachIndexed { idx, evt ->
                                val (bg, fg) = toneColors(
                                    when {
                                        evt.kind.contains("escalat", ignoreCase = true) || evt.kind.contains("hand", ignoreCase = true) -> Tone.FROST
                                        evt.kind.contains("resolv", ignoreCase = true) || evt.kind.contains("close", ignoreCase = true) -> Tone.SUCCESS
                                        else -> Tone.INFO
                                    },
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(dev.soul.support.ui.theme.expressiveGroupShape(idx, reversed.size))
                                        .background(SupportTheme.colors.surfaceAlt)
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    dev.soul.support.ui.theme.ExpressiveIconCircle(
                                        icon = Icons.Default.History,
                                        backgroundColor = bg,
                                        iconTint = fg,
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            evt.summary,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                        Text(
                                            listOfNotNull(
                                                evt.actorName?.takeIf { it.isNotBlank() },
                                                DETAIL_TIME_FMT.format(evt.createdAt),
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SupportTheme.colors.mutedInk,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Connected Work
                item(contentType = "connected") {
                    SectionHeader("Connected work")
                    Column(verticalArrangement = Arrangement.spacedBy(dev.soul.support.ui.theme.ExpressiveDimens.GroupGap)) {
                        SettingsListRow(
                            title = "Issues and findings",
                            subtitle = "${d.linkedIssues.size} linked issues · ${d.trackedIssues.size} tracked problems",
                            icon = Icons.Default.BugReport,
                            tone = Tone.INFO,
                            groupIndex = 0,
                            groupCount = 3,
                            onClick = onOpenProblems,
                        )
                        SettingsListRow(
                            title = "Builds and release watches",
                            subtitle = "${d.releaseWatches.size} active watches",
                            icon = Icons.Default.Build,
                            tone = Tone.INFO,
                            groupIndex = 1,
                            groupCount = 3,
                            onClick = onOpenWatches,
                        )
                        SettingsListRow(
                            title = "Incident",
                            subtitle = if (d.summary.incidentId != null) "Linked to incident" else "Not linked",
                            icon = Icons.Default.WarningAmber,
                            tone = Tone.NOTE,
                            groupIndex = 2,
                            groupCount = 3,
                            onClick = onOpenIncidents,
                        )
                    }
                }
                if (d.linkedIssues.isNotEmpty()) {
                    item(contentType = "linked_issues_group") {
                        Column(verticalArrangement = Arrangement.spacedBy(dev.soul.support.ui.theme.ExpressiveDimens.GroupGap)) {
                            d.linkedIssues.forEachIndexed { idx, issue ->
                                SettingsListRow(
                                    title = "${issue.repo}#${issue.number} · ${issue.title}",
                                    subtitle = issue.state,
                                    icon = Icons.Default.BugReport,
                                    tone = Tone.INFO,
                                    groupIndex = idx,
                                    groupCount = d.linkedIssues.size,
                                    onClick = { onOpenIssue(issue.id.value) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val currentDetail = detail
    if (currentDetail != null && showOwnership) {
        OwnershipSheet(
            detail = currentDetail,
            roster = roster,
            canAssignOthers = caps.canAssignSupport,
            onClaim = {
                scope.launch {
                    when (val r = repository.claimTicket(ticketId)) {
                        is ApiResult.Ok -> { onShowMessage("Ticket claimed."); reloadTicket(force = true) }
                        is ApiResult.Err -> onShowMessage(r.message)
                    }
                }
            },
            onAssign = { uid ->
                scope.launch {
                    when (val r = repository.updateTicket(ticketId, TicketUpdatePatch(assigneeId = FieldPatch.Set(uid)))) {
                        is ApiResult.Ok -> { onShowMessage("Ticket assigned."); reloadTicket(force = true) }
                        is ApiResult.Err -> onShowMessage(r.message)
                    }
                }
            },
            onHandBack = { w ->
                scope.launch {
                    when (val r = repository.handBackTicket(ticketId, w)) {
                        is ApiResult.Ok -> { onShowMessage("Handed back to ${currentDetail.personaName}."); reloadTicket(force = true) }
                        is ApiResult.Err -> onShowMessage(r.message)
                    }
                }
            },
            onRelease = {
                scope.launch {
                    when (val r = repository.releaseTicket(ticketId)) {
                        is ApiResult.Ok -> { onShowMessage("Ticket released."); reloadTicket(force = true) }
                        is ApiResult.Err -> onShowMessage(r.message)
                    }
                }
            },
            onTakeOver = {
                scope.launch {
                    when (val r = repository.takeOverTicket(ticketId)) {
                        is ApiResult.Ok -> { onShowMessage("Took over ticket."); reloadTicket(force = true) }
                        is ApiResult.Err -> onShowMessage(r.message)
                    }
                }
            },
            onDismiss = { showOwnership = false },
        )
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(SupportTheme.colors.selectedSurface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onBackground, maxLines = 1)
    }
}

@Composable
private fun GroupedCard(content: @Composable () -> Unit) {
    Surface(
        color = SupportTheme.colors.surfaceAlt,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp)) {
            content()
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
