package dev.soul.support.ui.triage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.soul.support.core.model.MyStatusInfo
import dev.soul.support.core.model.QueueView
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.core.model.SupportChannel
import dev.soul.support.core.model.TicketFilter
import dev.soul.support.core.model.TicketOwnership
import dev.soul.support.core.model.TicketStatus
import dev.soul.support.core.model.TicketSummary
import dev.soul.support.ui.components.AvatarInitials
import dev.soul.support.ui.components.InfoBanner
import dev.soul.support.ui.components.PrimaryPillButton
import dev.soul.support.ui.components.SecondaryPillButton
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.components.formatRelativeAge
import dev.soul.support.ui.theme.SupportTheme
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QueueViewChooserSheet(
    current: QueueView,
    caps: SupportCapabilities,
    onSelect: (QueueView) -> Unit,
    onDismiss: () -> Unit,
) {
    val primaryViews = if (caps.hasFullQueue) {
        listOf(QueueView.LIVE, QueueView.UP_FOR_GRABS, QueueView.REVIEW, QueueView.MINE, QueueView.WATCHING, QueueView.ESCALATED)
    } else {
        listOf(QueueView.ESCALATED, QueueView.WATCHING, QueueView.ALL)
    }
    val statusViews = if (caps.hasFullQueue) {
        listOf(QueueView.OPEN, QueueView.PENDING, QueueView.ON_HOLD, QueueView.RESOLVED, QueueView.ALL)
    } else emptyList()

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Choose a queue", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                primaryViews.forEach { v ->
                    FilterChip(
                        selected = v == current,
                        onClick = { onSelect(v); onDismiss() },
                        label = { Text(v.label) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            if (statusViews.isNotEmpty()) {
                Text("By status", style = MaterialTheme.typography.labelLarge, color = SupportTheme.colors.mutedInk)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    statusViews.forEach { v ->
                        FilterChip(
                            selected = v == current,
                            onClick = { onSelect(v); onDismiss() },
                            label = { Text(v.label) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
                InfoBanner(
                    text = "Use the Ownership filter inside Open to find stale assignments.",
                    tone = Tone.INFO,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QueueFilterSheet(
    initial: TicketFilter,
    onApply: (TicketFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember(initial) { mutableStateOf(initial.query) }
    var category by remember(initial) { mutableStateOf(initial.category.orEmpty()) }
    var tag by remember(initial) { mutableStateOf(initial.tag.orEmpty()) }
    var language by remember(initial) { mutableStateOf(initial.language.orEmpty()) }
    var source by remember(initial) { mutableStateOf(initial.source) }
    var ownership by remember(initial) { mutableStateOf(initial.ownershipOverride) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var closing by remember { mutableStateOf(false) }

    fun dismissSmoothly(after: (() -> Unit)? = null) {
        if (closing) return
        closing = true
        focusManager.clearFocus(force = true)
        keyboard?.hide()
        scope.launch {
            runCatching { sheetState.hide() }
            after?.invoke()
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (!closing) {
                closing = true
                focusManager.clearFocus(force = true)
                keyboard?.hide()
                onDismiss()
            }
        },
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Find tickets", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = { dismissSmoothly() }) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Searches identities, subjects, and ticket numbers. The server does not search message text.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SupportTheme.colors.mutedInk,
                )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Subject, player, or #") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("filter_query_input"),
            )
            OutlinedTextField(
                value = category,
                onValueChange = { category = it },
                label = { Text("Category (exact key, optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Channel", style = MaterialTheme.typography.labelLarge, color = SupportTheme.colors.mutedInk)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = source == null,
                    onClick = { source = null },
                    label = { Text("Any") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                listOf(SupportChannel.LAUNCHER, SupportChannel.INGAME, SupportChannel.DISCORD, SupportChannel.PANEL).forEach { ch ->
                    FilterChip(
                        selected = source == ch,
                        onClick = { source = ch },
                        label = { Text(ch.label) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            Text("Ownership override", style = MaterialTheme.typography.labelLarge, color = SupportTheme.colors.mutedInk)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = ownership == null,
                    onClick = { ownership = null },
                    label = { Text("Default") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                listOf(TicketOwnership.STALE, TicketOwnership.UP_FOR_GRABS, TicketOwnership.ASSIGNED, TicketOwnership.AGENT).forEach { o ->
                    FilterChip(
                        selected = ownership == o,
                        onClick = { ownership = o },
                        label = { Text(o.label) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            OutlinedTextField(
                value = tag,
                onValueChange = { tag = it },
                label = { Text("Tag (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = language,
                onValueChange = { language = it },
                label = { Text("Language code (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SecondaryPillButton(
                    text = "Clear",
                    onClick = {
                        dismissSmoothly { onApply(TicketFilter(view = initial.view)) }
                    },
                    modifier = Modifier.weight(1f),
                )
                PrimaryPillButton(
                    text = "Show tickets",
                    onClick = {
                        val nextFilter = initial.copy(
                            query = query.trim(),
                            category = category.trim().ifBlank { null },
                            source = source,
                            ownershipOverride = ownership,
                            tag = tag.trim().ifBlank { null },
                            language = language.trim().ifBlank { null },
                        )
                        dismissSmoothly { onApply(nextFilter) }
                    },
                    testTag = "apply_filters_button",
                    modifier = Modifier.weight(1.4f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClaimFromQueueSheet(
    ticket: TicketSummary,
    myStatus: MyStatusInfo?,
    claiming: Boolean,
    onReadFirst: () -> Unit,
    onClaimAndOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Up for grabs", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AvatarInitials(ticket.contactName ?: ticket.number.toString())
                Column(modifier = Modifier.weight(1f)) {
                    Text(ticket.subject, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text(
                        "${ticket.number} · ${ticket.contactName ?: "Player"} · ${ticket.source.label}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SupportTheme.colors.mutedInk,
                    )
                    Text(
                        "No owner · Waiting ${formatRelativeAge(Instant.now(), ticket.upForGrabsSince ?: ticket.updatedAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SupportTheme.colors.mutedInk,
                    )
                }
            }
            val limitNote = if (myStatus != null) {
                "You have ${myStatus.claims} of ${myStatus.maxClaims} active claims. Claiming assigns this ticket to you."
            } else {
                "Claiming assigns this ticket to you and removes it from Up for grabs."
            }
            InfoBanner(text = limitNote, tone = Tone.INFO)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryPillButton(
                    text = "Read first",
                    onClick = onReadFirst,
                    modifier = Modifier.weight(1f),
                    testTag = "claim_sheet_read_first_button",
                )
                PrimaryPillButton(
                    text = if (claiming) "Claiming…" else "Claim and open",
                    enabled = !claiming,
                    onClick = onClaimAndOpen,
                    modifier = Modifier.weight(1.3f),
                    testTag = "claim_sheet_claim_button",
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClaimLimitReachedSheet(
    myStatus: MyStatusInfo?,
    onReviewMyClaims: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Claim limit reached", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            InfoBanner(
                text = if (myStatus != null) {
                    "You have ${myStatus.claims} open claims waiting for your reply (limit: ${myStatus.maxClaims}). Release a ticket or answer one first."
                } else {
                    "You’ve reached your open claim limit. Release a ticket or answer one first."
                },
                tone = Tone.NOTE,
            )
            PrimaryPillButton(
                text = "Review my claims",
                onClick = { onReviewMyClaims(); onDismiss() },
                modifier = Modifier.fillMaxWidth(),
            )
            SecondaryPillButton(
                text = "Back to queue",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TicketLabelsSheet(
    ticket: TicketSummary,
    saving: Boolean,
    onSave: (status: TicketStatus, priority: Int, category: String?, tags: List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var status by remember(ticket.id) { mutableStateOf(ticket.status) }
    var priority by remember(ticket.id) { mutableStateOf(ticket.priority) }
    var category by remember(ticket.id) { mutableStateOf(ticket.category.orEmpty()) }
    var tags by remember(ticket.id) { mutableStateOf(ticket.tags) }
    var tagDraft by remember { mutableStateOf("") }

    fun addDraftTag() {
        val cleaned = tagDraft.trim().removePrefix("#").lowercase()
        if (cleaned.isNotEmpty() && cleaned !in tags) {
            tags = tags + cleaned
        }
        tagDraft = ""
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var closing by remember { mutableStateOf(false) }

    fun dismissSmoothly() {
        if (closing || saving) return
        closing = true
        focusManager.clearFocus(force = true)
        keyboard?.hide()
        scope.launch {
            runCatching { sheetState.hide() }
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (!closing && !saving) {
                closing = true
                focusManager.clearFocus(force = true)
                keyboard?.hide()
                onDismiss()
            }
        },
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Labels & status", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text(
                        "${ticket.number} · ${ticket.subject}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SupportTheme.colors.mutedInk,
                        maxLines = 1,
                    )
                }
                IconButton(onClick = { dismissSmoothly() }) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {

            Text("Status", style = MaterialTheme.typography.labelLarge, color = SupportTheme.colors.mutedInk)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(TicketStatus.OPEN, TicketStatus.PENDING, TicketStatus.ON_HOLD, TicketStatus.RESOLVED, TicketStatus.CLOSED).forEach { st ->
                    FilterChip(
                        selected = status == st,
                        onClick = { status = st },
                        label = { Text(st.label) },
                        modifier = Modifier.heightIn(min = 38.dp),
                    )
                }
            }

            Text("Priority", style = MaterialTheme.typography.labelLarge, color = SupportTheme.colors.mutedInk)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(0 to "Normal", 1 to "Low", 2 to "High", 3 to "Urgent").forEach { (p, label) ->
                    FilterChip(
                        selected = priority == p,
                        onClick = { priority = p },
                        label = { Text(label) },
                        modifier = Modifier.heightIn(min = 38.dp),
                    )
                }
            }

            OutlinedTextField(
                value = category,
                onValueChange = { category = it },
                label = { Text("Category") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("labels_category_input"),
            )

            Text("Tags", style = MaterialTheme.typography.labelLarge, color = SupportTheme.colors.mutedInk)
            if (tags.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    tags.forEach { t ->
                        FilterChip(
                            selected = true,
                            onClick = { tags = tags.filterNot { it == t } },
                            label = { Text("#$t") },
                            trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Remove $t", modifier = Modifier.size(14.dp)) },
                            modifier = Modifier.heightIn(min = 36.dp),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = tagDraft,
                    onValueChange = { tagDraft = it },
                    placeholder = { Text("Add a tag (e.g. crash, 1.21)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("labels_new_tag_input"),
                )
                SecondaryPillButton(
                    text = "Add",
                    enabled = tagDraft.trim().removePrefix("#").isNotEmpty(),
                    onClick = { addDraftTag() },
                    testTag = "labels_add_tag_button",
                )
            }

            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryPillButton(
                    text = "Cancel",
                    enabled = !saving,
                    onClick = { dismissSmoothly() },
                    modifier = Modifier.weight(1f),
                )
                PrimaryPillButton(
                    text = if (saving) "Saving…" else "Save labels",
                    enabled = !saving,
                    onClick = {
                        focusManager.clearFocus(force = true)
                        keyboard?.hide()
                        if (tagDraft.trim().removePrefix("#").isNotEmpty()) addDraftTag()
                        onSave(status, priority, category.trim().ifBlank { null }, tags)
                    },
                    testTag = "labels_save_button",
                    modifier = Modifier.weight(1.3f),
                )
            }
        }
    }
}

