package dev.soul.support.ui.ticket

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import dev.soul.support.core.model.DiagnosticRequestKind
import dev.soul.support.core.model.MacroInfo
import dev.soul.support.core.model.ResolutionOutcome
import dev.soul.support.core.model.StaffRef
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.core.model.TicketDetail
import dev.soul.support.core.model.TicketMessage
import dev.soul.support.core.model.TicketStatus
import dev.soul.support.ui.components.InfoBanner
import dev.soul.support.ui.components.PrimaryPillButton
import dev.soul.support.ui.components.SecondaryPillButton
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.theme.SupportTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicketActionsSheet(
    detail: TicketDetail,
    caps: SupportCapabilities,
    onOpenOwnership: () -> Unit,
    onResolveOrClose: () -> Unit,
    onSnooze: () -> Unit,
    onEscalate: () -> Unit,
    onToggleWatch: () -> Unit,
    onFileIssue: () -> Unit,
    onSplit: () -> Unit,
    onMerge: () -> Unit,
    onPlayerControls: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = SupportTheme.colors.surfaceAlt,
    ) {
        val total = 2 +
            (if (detail.access.manage && detail.summary.status != TicketStatus.CLOSED) 2 else 0) +
            (if (detail.access.manage || detail.access.maintainer) 1 else 0) +
            (if (caps.canWriteTracker || detail.access.manage) 1 else 0) +
            (if (detail.access.manage) 2 else 0) +
            (if (detail.access.fullView && detail.contact != null) 1 else 0)
        var idx = 0
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(dev.soul.support.ui.theme.ExpressiveDimens.GroupGap),
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Ticket actions", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            SettingsListRow(
                title = "Ownership & assign",
                subtitle = when {
                    !detail.summary.assigneeName.isNullOrBlank() -> "Owned by ${detail.summary.assigneeName}"
                    detail.summary.ownership == dev.soul.support.core.model.TicketOwnership.AGENT -> "Handled by ${detail.personaName} (AI)"
                    detail.summary.ownership == dev.soul.support.core.model.TicketOwnership.UP_FOR_GRABS -> "Unclaimed — claim or assign"
                    else -> detail.summary.ownership.label
                },
                icon = Icons.Default.Person,
                tone = Tone.INFO,
                groupIndex = idx++,
                groupCount = total,
                onClick = { onDismiss(); onOpenOwnership() },
            )
            if (detail.access.manage && detail.summary.status != TicketStatus.CLOSED) {
                SettingsListRow(
                    title = if (detail.summary.status == TicketStatus.RESOLVED) "Close ticket" else "Resolve or close",
                    subtitle = "Choose a resolution outcome",
                    icon = Icons.Default.CheckCircle,
                    tone = Tone.SUCCESS,
                    groupIndex = idx++,
                    groupCount = total,
                    onClick = { onDismiss(); onResolveOrClose() },
                )
                SettingsListRow(
                    title = "Snooze",
                    subtitle = "Until a set time or release",
                    icon = Icons.Default.Alarm,
                    tone = Tone.INFO,
                    groupIndex = idx++,
                    groupCount = total,
                    onClick = { onDismiss(); onSnooze() },
                )
            }
            if (detail.access.manage || detail.access.maintainer) {
                SettingsListRow(
                    title = "Escalate or pass",
                    subtitle = "Ask a maintainer",
                    icon = Icons.Default.NorthEast,
                    tone = Tone.INFO,
                    groupIndex = idx++,
                    groupCount = total,
                    onClick = { onDismiss(); onEscalate() },
                )
            }
            SettingsListRow(
                title = if (detail.watching) "Stop watching" else "Watch ticket",
                subtitle = "Receive relevant updates",
                icon = Icons.Default.Visibility,
                tone = Tone.INFO,
                groupIndex = idx++,
                groupCount = total,
                onClick = { onDismiss(); onToggleWatch() },
            )
            if (caps.canWriteTracker || detail.access.manage) {
                SettingsListRow(
                    title = "File or link issue",
                    subtitle = "Open a GitHub issue draft",
                    icon = Icons.Default.BugReport,
                    tone = Tone.INFO,
                    groupIndex = idx++,
                    groupCount = total,
                    onClick = { onDismiss(); onFileIssue() },
                )
            }
            if (detail.access.manage) {
                SettingsListRow(
                    title = "Split messages",
                    subtitle = "Move selected messages to a new ticket",
                    icon = Icons.Default.CallSplit,
                    tone = Tone.INFO,
                    groupIndex = idx++,
                    groupCount = total,
                    onClick = { onDismiss(); onSplit() },
                )
                SettingsListRow(
                    title = "Merge into another ticket",
                    subtitle = "Close this ticket as a duplicate",
                    icon = Icons.Default.CallMerge,
                    tone = Tone.NOTE,
                    groupIndex = idx++,
                    groupCount = total,
                    onClick = { onDismiss(); onMerge() },
                )
            }
            if (detail.access.fullView && detail.contact != null) {
                SettingsListRow(
                    title = "Player and privacy controls",
                    subtitle = "Block, exports or deletion",
                    icon = Icons.Default.Shield,
                    tone = Tone.DANGER,
                    groupIndex = idx,
                    groupCount = total,
                    onClick = { onDismiss(); onPlayerControls() },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnershipSheet(
    detail: TicketDetail,
    roster: List<StaffRef>,
    canAssignOthers: Boolean,
    onClaim: () -> Unit,
    onAssign: (Int) -> Unit,
    onHandBack: (String?) -> Unit,
    onRelease: () -> Unit,
    onTakeOver: () -> Unit,
    onDismiss: () -> Unit,
) {
    var whisper by remember { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = SupportTheme.colors.surfaceAlt,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Ownership", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            val ownerSummary = when {
                !detail.summary.assigneeName.isNullOrBlank() -> detail.summary.assigneeName
                detail.summary.ownership == dev.soul.support.core.model.TicketOwnership.AGENT -> "${detail.personaName} (AI)"
                detail.summary.ownership == dev.soul.support.core.model.TicketOwnership.UP_FOR_GRABS -> "Unclaimed — Up for grabs"
                else -> detail.summary.ownership.label
            }
            Text(
                "Current owner: $ownerSummary",
                style = MaterialTheme.typography.bodyMedium,
                color = SupportTheme.colors.mutedInk,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(dev.soul.support.ui.theme.ExpressiveDimens.GroupGap)) {
                SettingsListRow(
                    title = "Claim for me",
                    icon = Icons.Default.Person,
                    tone = Tone.SUCCESS,
                    groupIndex = 0,
                    groupCount = if (canAssignOthers) 2 else 1,
                    onClick = { onDismiss(); onClaim() },
                )
                if (canAssignOthers) {
                    SettingsListRow(
                        title = "Take over",
                        subtitle = "End the current owner or ${detail.personaName} flow",
                        icon = Icons.Default.Person,
                        tone = Tone.NOTE,
                        groupIndex = 1,
                        groupCount = 2,
                        onClick = { onDismiss(); onTakeOver() },
                    )
                }
            }
            if (canAssignOthers) {
                Text(
                    "Assign to",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                )
                if (roster.isEmpty()) {
                    Text(
                        "No staff members loaded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SupportTheme.colors.mutedInk,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(dev.soul.support.ui.theme.ExpressiveDimens.GroupGap)) {
                        roster.forEachIndexed { idx, st ->
                            SettingsListRow(
                                title = st.name,
                                subtitle = if (st.awayUntil != null) "Away · ${st.awayNote.orEmpty()}" else "Available · ${st.claims}/${st.maxClaims} claims",
                                icon = Icons.Default.Person,
                                tone = if (st.awayUntil != null) Tone.NOTE else Tone.INFO,
                                groupIndex = idx,
                                groupCount = roster.size,
                                onClick = { onDismiss(); onAssign(st.id.value) },
                            )
                        }
                    }
                }
            }
            OutlinedTextField(
                value = whisper,
                onValueChange = { whisper = it },
                placeholder = { Text("Optional private instructions for ${detail.personaName}") },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Column(verticalArrangement = Arrangement.spacedBy(dev.soul.support.ui.theme.ExpressiveDimens.GroupGap)) {
                SettingsListRow(
                    title = "Hand back to ${detail.personaName}",
                    subtitle = "Passes optional whisper instructions",
                    icon = Icons.Default.SmartToy,
                    tone = Tone.FROST,
                    groupIndex = 0,
                    groupCount = 2,
                    onClick = { onDismiss(); onHandBack(whisper.trim().ifBlank { null }) },
                )
                SettingsListRow(
                    title = "Release ticket",
                    subtitle = "Return to Up for grabs",
                    icon = Icons.Default.Inbox,
                    tone = Tone.NEUTRAL,
                    groupIndex = 1,
                    groupCount = 2,
                    onClick = { onDismiss(); onRelease() },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnershipRaceSheet(
    ownerName: String,
    canTakeOver: Boolean,
    onReplyAsHelper: () -> Unit,
    onRequestHandover: () -> Unit,
    onTakeOver: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("$ownerName owns this ticket", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            Text("Your draft is safe. Nothing was sent.", style = MaterialTheme.typography.bodyMedium, color = SupportTheme.colors.mutedInk)
            SettingsListRow(
                title = "Reply as helper",
                subtitle = "$ownerName stays the owner",
                icon = Icons.Default.Person,
                tone = Tone.INFO,
                onClick = { onDismiss(); onReplyAsHelper() },
            )
            SettingsListRow(
                title = "Request handover",
                subtitle = "Wait for $ownerName to accept",
                icon = Icons.Default.Inbox,
                tone = Tone.INFO,
                onClick = { onDismiss(); onRequestHandover() },
            )
            if (canTakeOver) {
                SettingsListRow(
                    title = "Take over",
                    subtitle = "Change owner before sending",
                    icon = Icons.Default.Person,
                    tone = Tone.NOTE,
                    showDivider = false,
                    onClick = { onDismiss(); onTakeOver() },
                )
            }
            SecondaryPillButton(text = "Keep editing", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResolveTicketSheet(
    title: String,
    confirmLabel: String,
    hasLinkedIssue: Boolean,
    onConfirm: (ResolutionOutcome, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by remember { mutableStateOf(ResolutionOutcome.FIXED) }
    var detail by remember { mutableStateOf("") }
    val choices = remember { ResolutionOutcome.manualChoices() }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            choices.forEach { outcome ->
                val disabled = outcome.requiresFiledIssue && !hasLinkedIssue
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !disabled, role = Role.RadioButton) { selected = outcome }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    RadioButton(selected = selected == outcome, enabled = !disabled, onClick = null)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            outcome.label,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = if (disabled) SupportTheme.colors.mutedInk else MaterialTheme.colorScheme.onBackground,
                        )
                        Text(outcome.description, style = MaterialTheme.typography.bodySmall, color = SupportTheme.colors.mutedInk)
                    }
                }
            }
            if (selected.requiresDetail) {
                OutlinedTextField(
                    value = detail,
                    onValueChange = { detail = it },
                    label = { Text("Mod name (required)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            val valid = (!selected.requiresDetail || detail.isNotBlank()) && (!selected.requiresFiledIssue || hasLinkedIssue)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryPillButton(text = "Cancel", onClick = onDismiss, modifier = Modifier.weight(1f))
                PrimaryPillButton(
                    text = confirmLabel,
                    enabled = valid,
                    onClick = { onConfirm(selected, detail.trim().ifBlank { null }); onDismiss() },
                    modifier = Modifier.weight(1.3f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnoozeTicketSheet(
    defaultProjectId: String?,
    onSnoozeTime: (Long) -> Unit,
    onSnoozeRelease: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var mode by remember { mutableStateOf("time") }
    var hours by remember { mutableStateOf("24") }
    var project by remember { mutableStateOf(defaultProjectId.orEmpty()) }
    var version by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Snooze ticket", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = mode == "time", onClick = { mode = "time" }, label = { Text("Until a time") }, modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(selected = mode == "release", onClick = { mode = "release" }, label = { Text("Until a release") }, modifier = Modifier.heightIn(min = 48.dp))
            }
            if (mode == "time") {
                OutlinedTextField(
                    value = hours,
                    onValueChange = { hours = it.filter(Char::isDigit) },
                    label = { Text("Hours from now") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfoBanner("A time snooze moves the ticket to On hold and ends early if the player replies.", Tone.INFO)
                PrimaryPillButton(
                    text = "Snooze ticket",
                    enabled = (hours.toLongOrNull() ?: 0L) > 0L,
                    onClick = { onSnoozeTime(hours.toLong()); onDismiss() },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                OutlinedTextField(value = project, onValueChange = { project = it }, label = { Text("Project ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = version, onValueChange = { version = it }, label = { Text("Target version") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                InfoBanner("This ticket stays On hold until the release reaches the player.", Tone.INFO)
                PrimaryPillButton(
                    text = "Snooze until release",
                    enabled = project.isNotBlank() && version.isNotBlank(),
                    onClick = { onSnoozeRelease(project.trim(), version.trim()); onDismiss() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EscalateTicketSheet(
    roster: List<StaffRef>,
    alreadyEscalated: Boolean,
    onEscalate: (String?) -> Unit,
    onPass: (Int?, String?, String?) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var note by remember { mutableStateOf("") }
    var project by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Escalate ticket", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Internal question for the maintainer") },
                modifier = Modifier.fillMaxWidth(),
            )
            InfoBanner("Your auto-release timer pauses while an escalation is open.", Tone.INFO)
            PrimaryPillButton(
                text = if (alreadyEscalated) "Update escalation" else "Escalate",
                onClick = { onEscalate(note.trim().ifBlank { null }); onDismiss() },
                modifier = Modifier.fillMaxWidth(),
            )
            if (alreadyEscalated) {
                OutlinedTextField(
                    value = project,
                    onValueChange = { project = it },
                    label = { Text("Pass to project ID (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                roster.take(5).forEach { st ->
                    SettingsListRow(
                        title = "Pass to ${st.name}",
                        icon = Icons.Default.NorthEast,
                        tone = Tone.INFO,
                        onClick = { onPass(st.id.value, null, note.trim().ifBlank { null }); onDismiss() },
                    )
                }
                if (project.isNotBlank()) {
                    SecondaryPillButton(
                        text = "Pass to project",
                        onClick = { onPass(null, project.trim(), note.trim().ifBlank { null }); onDismiss() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SecondaryPillButton(
                    text = "Clear escalation",
                    onClick = { onClear(); onDismiss() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestDiagnosticsSheet(
    openKinds: Set<DiagnosticRequestKind>,
    onSubmit: (List<DiagnosticRequestKind>) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by remember { mutableStateOf(setOf<DiagnosticRequestKind>()) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Request files", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            DiagnosticRequestKind.entries.forEach { kind ->
                val alreadyOpen = kind in openKinds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(enabled = !alreadyOpen) {
                            selected = if (kind in selected) selected - kind else selected + kind
                        }
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Checkbox(
                        checked = alreadyOpen || kind in selected,
                        enabled = !alreadyOpen,
                        onCheckedChange = null,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(kind.label, style = MaterialTheme.typography.bodyLarge)
                        if (alreadyOpen) {
                            Text("Already requested", style = MaterialTheme.typography.bodySmall, color = SupportTheme.colors.mutedInk)
                        }
                    }
                }
            }
            PrimaryPillButton(
                text = if (selected.isEmpty()) "Select files" else "Request ${selected.size} file${if (selected.size == 1) "" else "s"}",
                enabled = selected.isNotEmpty(),
                onClick = { onSubmit(selected.toList()); onDismiss() },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MacroPickerSheet(
    macros: List<MacroInfo>,
    onPick: (MacroInfo) -> Unit,
    onManageMacros: () -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(macros, query) {
        if (query.isBlank()) macros else macros.filter {
            it.name.contains(query, ignoreCase = true) || it.body.contains(query, ignoreCase = true)
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Macros", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search macros") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (filtered.isEmpty()) {
                Text("No macros found.", color = SupportTheme.colors.mutedInk)
            } else {
                filtered.forEach { m ->
                    SettingsListRow(
                        title = m.name,
                        subtitle = buildString {
                            if (m.triage) append("Triage · Doesn’t claim · ")
                            append(m.body.take(70))
                        },
                        tone = if (m.triage) Tone.SUCCESS else Tone.INFO,
                        onClick = { onPick(m); onDismiss() },
                    )
                }
            }
            SecondaryPillButton(text = "Manage macros", onClick = { onDismiss(); onManageMacros() }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageMenuSheet(
    message: TicketMessage,
    canEditOrDelete: Boolean,
    canFlag: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onFlag: () -> Unit,
    onSplit: () -> Unit,
    onCopied: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Message actions", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            if (message.deletedAt == null && message.content.isNotBlank()) {
                SettingsListRow(
                    title = "Copy text",
                    icon = Icons.Default.ContentCopy,
                    tone = Tone.NEUTRAL,
                    onClick = {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(message.content))
                        onDismiss()
                        onCopied?.invoke()
                    },
                )
            }
            if (canEditOrDelete) {
                SettingsListRow(title = "Edit message", icon = Icons.Default.Edit, tone = Tone.INFO, onClick = { onDismiss(); onEdit() })
                SettingsListRow(title = "Delete message", icon = Icons.Default.Delete, tone = Tone.DANGER, onClick = { onDismiss(); onDelete() })
            }
            if (canFlag) {
                SettingsListRow(title = "Flag Frost reply", subtitle = "Send to quality review", icon = Icons.Default.Flag, tone = Tone.FROST, onClick = { onDismiss(); onFlag() })
            }
            SettingsListRow(title = "Select for split", icon = Icons.Default.CallSplit, tone = Tone.INFO, showDivider = false, onClick = { onDismiss(); onSplit() })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartialSuccessSheet(
    resolutionLabel: String,
    errorMessage: String,
    onRetryResolutionOnly: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Reply sent", style = MaterialTheme.typography.titleLarge)
            InfoBanner(
                text = "Your reply was accepted, but saving resolution ($resolutionLabel) failed: $errorMessage. Retry only updates the status without duplicating your reply.",
                tone = Tone.DANGER,
            )
            PrimaryPillButton(text = "Retry resolution only", onClick = onRetryResolutionOnly, modifier = Modifier.fillMaxWidth())
            SecondaryPillButton(text = "Back to ticket", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SendOutcomeUnknownSheet(
    draftPreview: String,
    onCheckLatest: () -> Unit,
    onKeepDraft: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onKeepDraft) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Did the reply arrive?", style = MaterialTheme.typography.titleLarge)
            InfoBanner(
                text = "The connection dropped before confirmation. Check the conversation before sending again to avoid a duplicate.",
                tone = Tone.NOTE,
            )
            Text(draftPreview.take(160), style = MaterialTheme.typography.bodyMedium, color = SupportTheme.colors.mutedInk)
            PrimaryPillButton(text = "Check latest messages", onClick = onCheckLatest, modifier = Modifier.fillMaxWidth())
            SecondaryPillButton(text = "Keep draft", onClick = onKeepDraft, modifier = Modifier.fillMaxWidth())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MergeTicketSheet(
    sourceNumber: String,
    onLookup: suspend (String) -> Pair<String, String>?,
    onConfirmMerge: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var targetNumber by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<Pair<String, String>?>(null) }
    var searching by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Merge $sourceNumber", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            OutlinedTextField(
                value = targetNumber,
                onValueChange = { targetNumber = it.filter(Char::isDigit); preview = null },
                label = { Text("Destination ticket number (exact)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            val dest = preview
            if (dest != null) {
                InfoBanner(title = "Destination: #${targetNumber}", text = dest.second, tone = Tone.INFO)
                InfoBanner("This closes $sourceNumber as Duplicate and moves related work to #$targetNumber.", Tone.NOTE)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryPillButton(text = "Cancel", onClick = onDismiss, modifier = Modifier.weight(1f))
                    PrimaryPillButton(
                        text = "Merge into #$targetNumber",
                        destructive = true,
                        onClick = { onConfirmMerge(dest.first); onDismiss() },
                        modifier = Modifier.weight(1.4f),
                    )
                }
            } else {
                val scope = androidx.compose.runtime.rememberCoroutineScope()
                PrimaryPillButton(
                    text = if (searching) "Checking…" else "Find ticket",
                    enabled = targetNumber.isNotBlank() && !searching,
                    onClick = {
                        scope.launch {
                            searching = true
                            preview = onLookup(targetNumber.trim())
                            searching = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
