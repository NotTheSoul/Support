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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.soul.support.core.model.AttachmentInfo
import dev.soul.support.core.model.AuthorKind
import dev.soul.support.core.model.ComposerAudience
import dev.soul.support.core.model.DiagnosticRequestKind
import dev.soul.support.core.model.MacroInfo
import dev.soul.support.core.model.MessageId
import dev.soul.support.core.model.ResolutionOutcome
import dev.soul.support.core.model.SendAndResolvePending
import dev.soul.support.core.model.StaffRef
import dev.soul.support.core.model.StagedDraft
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.core.model.SupportChannel
import dev.soul.support.core.model.TicketDetail
import dev.soul.support.core.model.TicketEventItem
import dev.soul.support.core.model.TicketId
import dev.soul.support.core.model.TicketMessage
import dev.soul.support.core.model.TicketOwnership
import dev.soul.support.core.model.TicketStatus
import dev.soul.support.core.network.ApiErrorKind
import dev.soul.support.core.network.ApiResult
import dev.soul.support.data.support.InvalidationSignal
import dev.soul.support.data.support.SupportRepository
import dev.soul.support.data.support.TicketUpdatePatch
import dev.soul.support.ui.components.ChannelIcon
import dev.soul.support.ui.components.EmptyOrErrorPane
import dev.soul.support.ui.components.ErrorInlineCard
import dev.soul.support.ui.components.InfoBanner
import dev.soul.support.ui.components.PrimaryPillButton
import dev.soul.support.ui.components.SafeDiscordText
import dev.soul.support.ui.components.SkeletonTicketList
import dev.soul.support.ui.components.StatusBadge
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.components.formatBytes
import dev.soul.support.ui.components.priorityLabel
import dev.soul.support.ui.components.statusTone
import dev.soul.support.ui.theme.SupportTheme
import dev.soul.support.ui.triage.TicketLabelsSheet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val MESSAGE_TIME_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())

private sealed interface TicketUiState {
    data object Loading : TicketUiState
    data object Unavailable : TicketUiState
    data class Error(val message: String) : TicketUiState
    data class Ready(val detail: TicketDetail) : TicketUiState
}

private sealed interface TimelineEntry {
    val key: String
    val timestamp: Instant

    data class MessageEntry(val msg: TicketMessage) : TimelineEntry {
        override val key: String get() = "m_${msg.id.value}"
        override val timestamp: Instant get() = msg.createdAt
    }

    data class EventEntry(val event: TicketEventItem) : TimelineEntry {
        override val key: String get() = "e_${event.id}"
        override val timestamp: Instant get() = event.createdAt
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TicketScreen(
    ticketId: TicketId,
    repository: SupportRepository,
    caps: SupportCapabilities,
    isStreamConnected: Boolean = true,
    onBack: () -> Unit,
    onOpenDetails: (TicketId) -> Unit,
    onOpenSplit: (TicketId) -> Unit,
    onOpenPlayerControls: (TicketId) -> Unit,
    onOpenFileIssue: (TicketId) -> Unit,
    onOpenLog: (TicketId, String, String) -> Unit,
    onOpenImage: (TicketId, String, String) -> Unit,
    onOpenDraftReview: (TicketId, String) -> Unit,
    onOpenMacrosManager: () -> Unit,
    onOpenTicket: (TicketId) -> Unit,
    onShowMessage: (String) -> Unit,
    onMarkTicketRead: (TicketId, Long) -> Unit = { _, _ -> },
) {
    val scope = rememberCoroutineScope()
    val cachedDetail = remember(ticketId) { repository.peekTicket(ticketId) }
    var state by remember(ticketId) {
        mutableStateOf<TicketUiState>(
            if (cachedDetail != null) TicketUiState.Ready(cachedDetail) else TicketUiState.Loading,
        )
    }
    var audience by remember(ticketId) { mutableStateOf(ComposerAudience.REPLY) }
    var draft by remember(ticketId, audience) { mutableStateOf(repository.getDraft(ticketId, audience)) }
    var sending by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var roster by remember { mutableStateOf(repository.peekStaffRoster().orEmpty()) }
    var macros by remember { mutableStateOf(repository.peekMacros().orEmpty()) }
    var liveTyping by remember(ticketId) { mutableStateOf<Pair<String, Boolean>?>(null) }
    var hasScrolledInitial by remember(ticketId) { mutableStateOf(false) }
    var lastTimelineCount by remember(ticketId) { mutableStateOf(0) }

    // Sheet toggles
    var showActions by remember { mutableStateOf(false) }
    var showSendOptions by remember { mutableStateOf(false) }
    var showResolveSheet by remember { mutableStateOf(false) }
    var sendAndResolveMode by remember { mutableStateOf(false) }
    var showSnooze by remember { mutableStateOf(false) }
    var showEscalate by remember { mutableStateOf(false) }
    var showRequestFiles by remember { mutableStateOf(false) }
    var showMacros by remember { mutableStateOf(false) }
    var showMerge by remember { mutableStateOf(false) }
    var showOwnership by remember { mutableStateOf(false) }
    var showLabelsSheet by remember { mutableStateOf(false) }
    var savingLabels by remember { mutableStateOf(false) }
    var showCloseConfirm by remember { mutableStateOf(false) }
    var selectedMessage by remember { mutableStateOf<TicketMessage?>(null) }
    var editingMessage by remember { mutableStateOf<TicketMessage?>(null) }
    var editText by remember { mutableStateOf("") }
    var deletingMessage by remember { mutableStateOf<TicketMessage?>(null) }
    var flaggingMessage by remember { mutableStateOf<TicketMessage?>(null) }
    var flagNote by remember { mutableStateOf("") }
    var flagKind by remember { mutableStateOf("wrong") }
    var flagRetract by remember { mutableStateOf(false) }
    var raceOwnerName by remember { mutableStateOf<String?>(null) }
    var partialPending by remember { mutableStateOf<SendAndResolvePending?>(null) }
    var unknownOutcome by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val atBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()
            last == null || last.index >= info.totalItemsCount - 2
        }
    }

    suspend fun loadTicket(
        markRead: Boolean = true,
        forceRefresh: Boolean = true,
        showRefreshSpinner: Boolean = false,
    ) {
        if (showRefreshSpinner) refreshing = true
        when (val r = repository.getTicket(ticketId, markRead, forceRefresh = forceRefresh)) {
            is ApiResult.Ok -> {
                state = TicketUiState.Ready(r.value)
                onMarkTicketRead(ticketId, dev.soul.support.core.model.ticketReadThroughEpochMs(r.value))
            }
            is ApiResult.Err -> {
                state = if (r.kind == ApiErrorKind.NOT_FOUND || r.kind == ApiErrorKind.FORBIDDEN) {
                    TicketUiState.Unavailable
                } else if (state is TicketUiState.Ready) {
                    if (showRefreshSpinner) onShowMessage(r.message)
                    state
                } else {
                    TicketUiState.Error(r.message)
                }
            }
        }
        refreshing = false
    }

    // SWR: cached detail renders instantly above; always revalidate from server so newer responses show up!
    LaunchedEffect(ticketId) {
        cachedDetail?.let {
            onMarkTicketRead(ticketId, dev.soul.support.core.model.ticketReadThroughEpochMs(it))
        }
        loadTicket(markRead = true, forceRefresh = true)
        if (caps.canAssignSupport || caps.canManageSupport) {
            val r = repository.getStaffRoster(forceRefresh = false)
            if (r is ApiResult.Ok) roster = r.value
        }
        if (caps.canReadLibrary || caps.canManageSupport) {
            val m = repository.listMacros(forceRefresh = false)
            if (m is ApiResult.Ok) macros = m.value
        }
    }

    // Lightweight fallback poll ONLY when live SSE stream is disconnected
    LaunchedEffect(ticketId, isStreamConnected) {
        if (!isStreamConnected) {
            while (true) {
                delay(12_000L)
                loadTicket(markRead = false, forceRefresh = true)
            }
        }
    }

    // Auto-clear live typing/progress indicators if no follow-up event arrives
    LaunchedEffect(liveTyping) {
        if (liveTyping != null) {
            delay(10_000L)
            liveTyping = null
        }
    }

    LaunchedEffect(ticketId) {
        repository.invalidations.collect { sig ->
            when (sig) {
                is InvalidationSignal.TicketRemoved -> if (sig.ticketId == ticketId) {
                    state = TicketUiState.Unavailable
                }
                is InvalidationSignal.TicketChanged -> if (sig.ticketId == ticketId) {
                    if (sig.clearTyping) liveTyping = null
                    loadTicket(markRead = false, forceRefresh = true)
                }
                is InvalidationSignal.AgentProgress -> if (sig.ticketId == ticketId) {
                    val persona = (state as? TicketUiState.Ready)?.detail?.personaName ?: "Frost"
                    liveTyping = "$persona: ${sig.stepText}" to true
                }
                is InvalidationSignal.TypingSignal -> if (sig.ticketId == ticketId) {
                    if (!sig.typing) {
                        liveTyping = null
                    } else {
                        val text = if (sig.isAgent && !sig.stepText.isNullOrBlank()) {
                            "${sig.actorName}: ${sig.stepText}"
                        } else {
                            "${sig.actorName} is typing…"
                        }
                        liveTyping = text to sig.isAgent
                    }
                }
                InvalidationSignal.QueuesAndFeed -> {
                    loadTicket(markRead = false, forceRefresh = true)
                }
                InvalidationSignal.Resync -> loadTicket(markRead = false, forceRefresh = true)
                else -> Unit
            }
        }
    }

    fun updateDraft(next: StagedDraft) {
        val bumped = next.copy(revision = next.revision + 1)
        draft = bumped
        repository.saveDraft(ticketId, audience, bumped)
    }

    fun switchAudience(target: ComposerAudience) {
        repository.saveDraft(ticketId, audience, draft)
        audience = target
        draft = repository.getDraft(ticketId, target)
    }

    suspend fun performSend(
        asHelper: Boolean = false,
        triage: Boolean = false,
        offersFix: Boolean = false,
        resolveAfter: Pair<ResolutionOutcome, String?>? = null,
    ) {
        val detail = (state as? TicketUiState.Ready)?.detail ?: return
        val sendingDraft = draft
        val sendingAud = audience
        if (sendingDraft.text.isBlank() && sendingDraft.stagedImages.none { it.uploadedId != null }) return
        sending = true
        val res = repository.postMessage(
            ticketId = ticketId,
            content = sendingDraft.text.trim(),
            audience = sendingAud,
            asHelper = asHelper,
            triage = triage,
            offersFix = offersFix,
            macroId = sendingDraft.macroId,
            imageIds = sendingDraft.stagedImages.mapNotNull { it.uploadedId },
        )
        when (res) {
            is ApiResult.Ok -> {
                repository.clearDraft(ticketId, sendingAud, sendingDraft.revision)
                if (audience == sendingAud) draft = StagedDraft()
                if (resolveAfter != null) {
                    val (outcome, outcomeDetail) = resolveAfter
                    val up = repository.updateTicket(
                        ticketId,
                        TicketUpdatePatch(status = TicketStatus.RESOLVED, resolution = outcome, resolutionDetail = outcomeDetail),
                    )
                    if (up is ApiResult.Err) {
                        partialPending = SendAndResolvePending(
                            ticketId = ticketId,
                            messageId = res.value.message?.id,
                            resolution = outcome,
                            resolutionDetail = outcomeDetail,
                            errorMessage = up.message,
                        )
                    } else {
                        onShowMessage("Reply sent and ticket resolved as ${outcome.label}.")
                    }
                } else {
                    onShowMessage(
                        when (sendingAud) {
                            ComposerAudience.REPLY -> if (res.value.claimed) "Reply sent and ticket claimed." else "Reply sent."
                            ComposerAudience.NOTE -> "Internal note saved."
                            ComposerAudience.WHISPER -> "Whisper recorded for ${detail.personaName}."
                        },
                    )
                }
                loadTicket(markRead = true)
            }
            is ApiResult.Err -> {
                if (res.kind == ApiErrorKind.CONFLICT) {
                    loadTicket(markRead = false)
                    val refreshed = (state as? TicketUiState.Ready)?.detail
                    raceOwnerName = refreshed?.summary?.assigneeName ?: "Another staff member"
                } else if (res.kind == ApiErrorKind.NETWORK || res.kind == ApiErrorKind.SERVER_ERROR) {
                    unknownOutcome = true
                } else {
                    onShowMessage(res.message)
                }
            }
        }
        sending = false
    }

    val ready = (state as? TicketUiState.Ready)?.detail

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                expandedHeight = 48.dp,
                windowInsets = WindowInsets(0),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("ticket_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .then(
                                if (ready != null) {
                                    Modifier.clickable(role = Role.Button) { onOpenDetails(ticketId) }
                                } else Modifier,
                            )
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("ticket_header_title"),
                    ) {
                        Text(
                            text = ready?.summary?.number?.toString() ?: "Ticket",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                        )
                        if (ready != null) {
                            Text(
                                text = ready.summary.subject,
                                style = MaterialTheme.typography.labelSmall,
                                color = SupportTheme.colors.mutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                actions = {
                    if (ready != null) {
                        IconButton(
                            onClick = { onOpenDetails(ticketId) },
                            modifier = Modifier.testTag("ticket_details_button"),
                        ) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = "Ticket info",
                            )
                        }
                        IconButton(
                            onClick = {
                                scope.launch {
                                    when (val r = repository.setWatching(ticketId, !ready.watching)) {
                                        is ApiResult.Ok -> {
                                            loadTicket(markRead = false, forceRefresh = true)
                                            onShowMessage(if (ready.watching) "Stopped watching." else "Watching ticket.")
                                        }
                                        is ApiResult.Err -> onShowMessage(r.message)
                                    }
                                }
                            },
                        ) {
                            Icon(
                                if (ready.watching) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (ready.watching) "Stop watching" else "Watch ticket",
                            )
                        }
                        IconButton(onClick = { showActions = true }, modifier = Modifier.testTag("ticket_actions_button")) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Ticket actions")
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (ready != null && ready.summary.status != TicketStatus.CLOSED && ready.summary.status != TicketStatus.RESOLVED) {
                val activeTyping = remember(
                    liveTyping,
                    ready.summary.agentTyping,
                    ready.summary.agentStep,
                    ready.summary.typingActors,
                    ready.personaName,
                ) {
                    when {
                        liveTyping != null -> liveTyping
                        !ready.summary.agentStep.isNullOrBlank() -> "${ready.personaName}: ${ready.summary.agentStep}" to true
                        ready.summary.agentTyping -> "${ready.personaName} is thinking…" to true
                        ready.summary.typingActors.isNotEmpty() -> "${ready.summary.typingActors.joinToString(", ")} is typing…" to false
                        else -> null
                    }
                }
                TicketComposer(
                    detail = ready,
                    audience = audience,
                    draft = draft,
                    sending = sending,
                    macros = macros,
                    typingIndicatorText = activeTyping?.first,
                    typingIndicatorIsAgent = activeTyping?.second == true,
                    onSelectAudience = ::switchAudience,
                    onTextChange = { updateDraft(draft.copy(text = it)) },
                    onInsertMacro = { macro, slashRange ->
                        scope.launch {
                            val rendered = repository.renderMacro(macro.id, ticketId)
                            val inserted = if (rendered is ApiResult.Ok) rendered.value else macro.body
                            val cur = draft.text
                            val safeStart = slashRange.first.coerceIn(0, cur.length)
                            val safeEnd = (slashRange.last + 1).coerceIn(safeStart, cur.length)
                            val nextText = buildString {
                                append(cur.substring(0, safeStart))
                                append(inserted)
                                if (safeEnd < cur.length) append(cur.substring(safeEnd))
                            }
                            updateDraft(draft.copy(text = nextText, macroId = macro.id))
                        }
                    },
                    onStageImage = { staged, bytes ->
                        updateDraft(draft.copy(stagedImages = draft.stagedImages + staged))
                        scope.launch {
                            when (val r = repository.uploadImage(ticketId, staged.fileName, staged.contentType, bytes)) {
                                is ApiResult.Ok -> {
                                    val updated = draft.stagedImages.map {
                                        if (it.localId == staged.localId) it.copy(uploading = false, uploadedId = r.value) else it
                                    }
                                    updateDraft(draft.copy(stagedImages = updated))
                                }
                                is ApiResult.Err -> {
                                    val updated = draft.stagedImages.map {
                                        if (it.localId == staged.localId) it.copy(uploading = false, error = r.message) else it
                                    }
                                    updateDraft(draft.copy(stagedImages = updated))
                                }
                            }
                        }
                    },
                    onRemoveImage = { id ->
                        updateDraft(draft.copy(stagedImages = draft.stagedImages.filterNot { it.localId == id }))
                    },
                    onOpenMacros = {
                        scope.launch {
                            val r = repository.listMacros()
                            if (r is ApiResult.Ok) macros = r.value
                            showMacros = true
                        }
                    },
                    onOpenRequestFiles = { showRequestFiles = true },
                    onOpenSendOptions = { showSendOptions = true },
                    onSend = { scope.launch { performSend() } },
                    onError = onShowMessage,
                )
            }
        },
    ) { padding ->
        when (val st = state) {
            TicketUiState.Loading -> SkeletonTicketList(count = 6, modifier = Modifier.padding(padding))
            TicketUiState.Unavailable -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                EmptyOrErrorPane(
                    title = "Ticket unavailable",
                    subtitle = "This ticket no longer exists or you don’t have access to it.",
                    icon = Icons.Default.Lock,
                    tone = Tone.INFO,
                    primaryLabel = "Return to tickets",
                    onPrimary = onBack,
                )
            }
            is TicketUiState.Error -> Box(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                ErrorInlineCard(message = st.message, onRetry = { scope.launch { loadTicket(true) } })
            }
            is TicketUiState.Ready -> {
                val detail = st.detail
                val attachmentMap = remember(detail.attachments) { detail.attachments.associateBy { it.id.value } }
                val messageAttachments = remember(detail.messages, attachmentMap) {
                    if (attachmentMap.isEmpty()) emptyMap()
                    else buildMap<Long, List<AttachmentInfo>>(detail.messages.size) {
                        for (m in detail.messages) {
                            if (m.attachmentIds.isNotEmpty()) {
                                put(m.id.value, m.attachmentIds.mapNotNull { attachmentMap[it.value] })
                            }
                        }
                    }
                }
                val hasDraft = remember(detail.messages) { detail.messages.firstOrNull { it.draftState != null } }
                val timeline = remember(detail.messages, detail.events) {
                    val combined = ArrayList<TimelineEntry>(detail.messages.size + detail.events.size)
                    detail.messages.forEach { combined += TimelineEntry.MessageEntry(it) }
                    detail.events.forEach { combined += TimelineEntry.EventEntry(it) }
                    combined.sortBy { it.timestamp }
                    combined
                }
                val ownerLabel = remember(detail.summary) {
                    when {
                        !detail.summary.assigneeName.isNullOrBlank() -> "Owner: ${detail.summary.assigneeName}"
                        detail.summary.ownership == TicketOwnership.AGENT -> "Owner: ${detail.personaName} (AI)"
                        detail.summary.ownership == TicketOwnership.UP_FOR_GRABS -> "Unclaimed"
                        else -> "Owner: ${detail.summary.ownership.label}"
                    }
                }

                val playerDisplayName = detail.contact?.displayName?.takeIf { it.isNotBlank() }
                    ?: detail.summary.contactName?.takeIf { it.isNotBlank() }

                LaunchedEffect(timeline.size) {
                    if (timeline.isNotEmpty()) {
                        if (!hasScrolledInitial) {
                            listState.scrollToItem(listState.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1)
                            hasScrolledInitial = true
                        } else if (timeline.size > lastTimelineCount && atBottom) {
                            listState.animateScrollToItem(listState.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1)
                        }
                        lastTimelineCount = timeline.size
                    }
                }

                PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = { scope.launch { loadTicket(markRead = true, forceRefresh = true, showRefreshSpinner = true) } },
                    modifier = Modifier.fillMaxSize().padding(padding),
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                            .align(Alignment.TopCenter),
                        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        // Compact Status + Ownership + Assign + Escalation + Tags strip
                        item(contentType = "header_chips") {
                            val priorityBadge = priorityLabel(detail.summary.priority)
                            FlowRow(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                StatusBadge(
                                    text = detail.summary.status.label,
                                    tone = statusTone(detail.summary.status),
                                    compact = true,
                                    modifier = if (detail.access.manage) Modifier.clickable { showLabelsSheet = true } else Modifier,
                                )
                                StatusBadge(
                                    text = ownerLabel,
                                    icon = if (detail.summary.ownership == TicketOwnership.AGENT) Icons.Default.SmartToy else Icons.Default.Person,
                                    tone = if (detail.summary.ownership == TicketOwnership.AGENT) Tone.FROST else if (detail.summary.ownership == TicketOwnership.UP_FOR_GRABS) Tone.NEUTRAL else Tone.INFO,
                                    compact = true,
                                    modifier = Modifier
                                        .clickable {
                                            if (roster.isEmpty() && (caps.canAssignSupport || caps.canManageSupport)) {
                                                scope.launch {
                                                    val r = repository.getStaffRoster(forceRefresh = false)
                                                    if (r is ApiResult.Ok) roster = r.value
                                                }
                                            }
                                            showOwnership = true
                                        }
                                        .testTag("ticket_owner_chip"),
                                )
                                if (detail.access.manage || caps.canAssignSupport) {
                                    StatusBadge(
                                        text = if (detail.summary.ownership == TicketOwnership.UP_FOR_GRABS) "Assign / Claim" else "Assign",
                                        icon = Icons.Default.PersonAddAlt1,
                                        tone = Tone.INFO,
                                        compact = true,
                                        modifier = Modifier
                                            .clickable {
                                                if (roster.isEmpty()) {
                                                    scope.launch {
                                                        val r = repository.getStaffRoster(forceRefresh = false)
                                                        if (r is ApiResult.Ok) roster = r.value
                                                    }
                                                }
                                                showOwnership = true
                                            }
                                            .testTag("ticket_assign_button"),
                                    )
                                }
                                if (detail.summary.escalatedAt != null) {
                                    StatusBadge(
                                        text = detail.summary.escalatedTo?.name?.let { "Escalated · $it" } ?: "Escalated",
                                        icon = Icons.Default.NorthEast,
                                        tone = Tone.FROST,
                                        compact = true,
                                        modifier = Modifier.clickable { showEscalate = true },
                                    )
                                }
                                if (priorityBadge != null) {
                                    StatusBadge(
                                        text = priorityBadge.first,
                                        tone = priorityBadge.second,
                                        compact = true,
                                        modifier = if (detail.access.manage) Modifier.clickable { showLabelsSheet = true } else Modifier,
                                    )
                                }
                                if (!detail.summary.category.isNullOrBlank()) {
                                    StatusBadge(
                                        text = detail.summary.category.replace('_', ' '),
                                        tone = Tone.NEUTRAL,
                                        compact = true,
                                        modifier = if (detail.access.manage) Modifier.clickable { showLabelsSheet = true } else Modifier,
                                    )
                                }
                                detail.summary.tags.forEach { tag ->
                                    StatusBadge(
                                        text = "#$tag",
                                        tone = Tone.NEUTRAL,
                                        compact = true,
                                        modifier = if (detail.access.manage) Modifier.clickable { showLabelsSheet = true } else Modifier,
                                    )
                                }
                                if (detail.access.manage) {
                                    StatusBadge(
                                        text = if (detail.summary.tags.isEmpty()) "+ Tag" else "Edit",
                                        tone = Tone.INFO,
                                        icon = Icons.Default.LocalOffer,
                                        compact = true,
                                        modifier = Modifier
                                            .clickable { showLabelsSheet = true }
                                            .testTag("ticket_edit_labels_button"),
                                    )
                                }
                            }
                        }

                        if (detail.summary.unreachable) {
                            item(contentType = "banner") {
                                InfoBanner("The player may be unreachable on their current channel.", Tone.DANGER)
                            }
                        }
                        if (hasDraft != null) {
                            item(contentType = "banner") {
                                InfoBanner(
                                    title = "${detail.personaName} draft ready",
                                    text = "Review proposed reply and actions before sending.",
                                    tone = Tone.FROST,
                                    actionLabel = "Review draft",
                                    onAction = { onOpenDraftReview(ticketId, hasDraft.id.value.toString()) },
                                )
                            }
                        }
                        if (detail.summary.status == TicketStatus.RESOLVED) {
                            item(contentType = "banner") {
                                InfoBanner(
                                    title = "Resolved as ${detail.summary.resolution?.label ?: "Done"}",
                                    text = "Closing is separate. On a closed ticket, a new player reply starts a new ticket.",
                                    tone = Tone.SUCCESS,
                                    actionLabel = if (detail.access.manage) "Close ticket" else null,
                                    onAction = { showCloseConfirm = true },
                                )
                            }
                            if (detail.access.manage) {
                                item(contentType = "action") {
                                    PrimaryPillButton(
                                        text = "Reopen ticket",
                                        onClick = {
                                            scope.launch {
                                                repository.updateTicket(ticketId, TicketUpdatePatch(status = TicketStatus.OPEN))
                                                loadTicket(markRead = false, forceRefresh = true)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        } else if (detail.summary.status == TicketStatus.CLOSED) {
                            item(contentType = "banner") {
                                InfoBanner(
                                    title = "Closed",
                                    text = "This ticket is closed. A new message from the player starts a new ticket.",
                                    tone = Tone.NEUTRAL,
                                )
                            }
                        }

                        // Unified chronological timeline: messages + lifecycle events
                        items(
                            items = timeline,
                            key = { it.key },
                            contentType = { entry ->
                                when (entry) {
                                    is TimelineEntry.EventEntry -> "event"
                                    is TimelineEntry.MessageEntry -> when (entry.msg.authorKind) {
                                        AuthorKind.SYSTEM -> "system"
                                        AuthorKind.AUTO -> "auto"
                                        else -> "message"
                                    }
                                }
                            },
                        ) { entry ->
                            when (entry) {
                                is TimelineEntry.EventEntry -> LifecycleEventRow(event = entry.event)
                                is TimelineEntry.MessageEntry -> MessageBubble(
                                    msg = entry.msg,
                                    personaName = detail.personaName,
                                    playerDisplayName = playerDisplayName,
                                    attachments = messageAttachments[entry.msg.id.value].orEmpty(),
                                    onOpenAttachment = { att ->
                                        if (att.contentType.startsWith("image/")) {
                                            onOpenImage(ticketId, att.id.value, att.fileName)
                                        } else {
                                            onOpenLog(ticketId, att.id.value, att.fileName)
                                        }
                                    },
                                    onLongOrMenu = { selectedMessage = entry.msg },
                                )
                            }
                        }
                    }

                    if (!atBottom) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 4.dp, bottom = 2.dp)
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) {
                                    scope.launch {
                                        val lastIdx = listState.layoutInfo.totalItemsCount - 1
                                        if (lastIdx >= 0) listState.animateScrollToItem(lastIdx)
                                    }
                                }
                                .testTag("ticket_scroll_bottom_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                                shadowElevation = 2.dp,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.ArrowDownward,
                                        contentDescription = "Jump to latest",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // All contextual sheets & dialogs
    if (ready != null && showActions) {
        TicketActionsSheet(
            detail = ready,
            caps = caps,
            onOpenOwnership = {
                if (roster.isEmpty() && (caps.canAssignSupport || caps.canManageSupport)) {
                    scope.launch {
                        val r = repository.getStaffRoster(forceRefresh = false)
                        if (r is ApiResult.Ok) roster = r.value
                    }
                }
                showOwnership = true
            },
            onResolveOrClose = {
                if (ready.summary.status == TicketStatus.RESOLVED) showCloseConfirm = true
                else { sendAndResolveMode = false; showResolveSheet = true }
            },
            onSnooze = { showSnooze = true },
            onEscalate = { showEscalate = true },
            onToggleWatch = {
                scope.launch {
                    repository.setWatching(ticketId, !ready.watching)
                    loadTicket(markRead = false)
                }
            },
            onFileIssue = { onOpenFileIssue(ticketId) },
            onSplit = { onOpenSplit(ticketId) },
            onMerge = { showMerge = true },
            onPlayerControls = { onOpenPlayerControls(ticketId) },
            onDismiss = { showActions = false },
        )
    }

    if (ready != null && showOwnership) {
        OwnershipSheet(
            detail = ready,
            roster = roster,
            canAssignOthers = caps.canAssignSupport,
            onClaim = { scope.launch { repository.claimTicket(ticketId); loadTicket(false) } },
            onAssign = { uid ->
                scope.launch {
                    repository.updateTicket(ticketId, TicketUpdatePatch(assigneeId = dev.soul.support.core.model.FieldPatch.Set(uid)))
                    loadTicket(false)
                }
            },
            onHandBack = { w -> scope.launch { repository.handBackTicket(ticketId, w); loadTicket(false) } },
            onRelease = { scope.launch { repository.releaseTicket(ticketId); loadTicket(false) } },
            onTakeOver = { scope.launch { repository.takeOverTicket(ticketId); loadTicket(false) } },
            onDismiss = { showOwnership = false },
        )
    }

    if (ready != null && showLabelsSheet) {
        TicketLabelsSheet(
            ticket = ready.summary,
            saving = savingLabels,
            onSave = { status, priority, category, tags ->
                scope.launch {
                    savingLabels = true
                    val r = repository.updateTicket(
                        ticketId,
                        TicketUpdatePatch(
                            status = status.takeIf { it != ready.summary.status && it != TicketStatus.UNKNOWN },
                            priority = priority.takeIf { it != ready.summary.priority },
                            category = category?.takeIf { it != ready.summary.category },
                            tags = tags.takeIf { it != ready.summary.tags },
                        ),
                    )
                    savingLabels = false
                    showLabelsSheet = false
                    when (r) {
                        is ApiResult.Ok -> {
                            loadTicket(markRead = false)
                            onShowMessage("Updated labels and status.")
                        }
                        is ApiResult.Err -> onShowMessage(r.message)
                    }
                }
            },
            onDismiss = { showLabelsSheet = false },
        )
    }

    if (showSendOptions && ready != null) {
        SendOptionsSheet(
            canResolve = ready.access.manage,
            canTriage = ready.access.manage,
            onSendPlain = { scope.launch { performSend() } },
            onSendAndResolve = { sendAndResolveMode = true; showResolveSheet = true },
            onSendAsTriage = { scope.launch { performSend(triage = true) } },
            onAskIfFixed = { scope.launch { performSend(offersFix = true) } },
            onInsertMacro = {
                scope.launch {
                    val r = repository.listMacros()
                    if (r is ApiResult.Ok) macros = r.value
                    showMacros = true
                }
            },
            onDismiss = { showSendOptions = false },
        )
    }

    if (showResolveSheet && ready != null) {
        ResolveTicketSheet(
            title = if (sendAndResolveMode) "Send and resolve" else "Resolve ticket",
            confirmLabel = if (sendAndResolveMode) "Send & resolve" else "Resolve",
            hasLinkedIssue = ready.linkedIssues.any { !it.isDraft && !it.isGone },
            onConfirm = { outcome, outcomeDetail ->
                scope.launch {
                    if (sendAndResolveMode) {
                        performSend(resolveAfter = outcome to outcomeDetail)
                    } else {
                        when (val r = repository.updateTicket(ticketId, TicketUpdatePatch(status = TicketStatus.RESOLVED, resolution = outcome, resolutionDetail = outcomeDetail))) {
                            is ApiResult.Ok -> { onShowMessage("Ticket resolved as ${outcome.label}."); loadTicket(false) }
                            is ApiResult.Err -> onShowMessage(r.message)
                        }
                    }
                }
            },
            onDismiss = { showResolveSheet = false },
        )
    }

    if (showSnooze && ready != null) {
        SnoozeTicketSheet(
            defaultProjectId = ready.summary.projectIds.firstOrNull()?.value,
            onSnoozeTime = { hrs ->
                scope.launch {
                    val until = Instant.now().plusSeconds(hrs * 3600L)
                    repository.updateTicket(ticketId, TicketUpdatePatch(snoozedUntil = dev.soul.support.core.model.FieldPatch.Set(until)))
                    loadTicket(false)
                }
            },
            onSnoozeRelease = { proj, ver ->
                scope.launch {
                    repository.updateTicket(
                        ticketId,
                        TicketUpdatePatch(snoozeRelease = dev.soul.support.core.model.FieldPatch.Set(dev.soul.support.core.model.SnoozeReleaseInfo(proj, null, ver))),
                    )
                    loadTicket(false)
                }
            },
            onDismiss = { showSnooze = false },
        )
    }

    if (showEscalate && ready != null) {
        EscalateTicketSheet(
            roster = roster,
            alreadyEscalated = ready.summary.escalatedAt != null,
            onEscalate = { note -> scope.launch { repository.escalateTicket(ticketId, note); loadTicket(false) } },
            onPass = { uid, pid, note ->
                scope.launch {
                    repository.passEscalation(
                        ticketId,
                        userId = uid?.let { dev.soul.support.core.model.StaffId(it) },
                        projectId = pid?.let { dev.soul.support.core.model.ProjectId(it) },
                        note = note,
                    )
                    loadTicket(false)
                }
            },
            onClear = { scope.launch { repository.clearEscalation(ticketId); loadTicket(false) } },
            onDismiss = { showEscalate = false },
        )
    }

    if (showRequestFiles && ready != null) {
        val openKinds = ready.requests.filter { it.status == "requested" || it.status == "open" }.mapTo(mutableSetOf()) { it.kind }
        RequestDiagnosticsSheet(
            openKinds = openKinds,
            onSubmit = { kinds ->
                scope.launch {
                    when (val r = repository.addDiagnosticRequests(ticketId, kinds)) {
                        is ApiResult.Ok -> { onShowMessage("Requested ${kinds.size} file(s)."); loadTicket(false) }
                        is ApiResult.Err -> onShowMessage(r.message)
                    }
                }
            },
            onDismiss = { showRequestFiles = false },
        )
    }

    if (showMacros) {
        MacroPickerSheet(
            macros = macros,
            onPick = { m ->
                scope.launch {
                    val rendered = repository.renderMacro(m.id, ticketId)
                    val text = if (rendered is ApiResult.Ok) rendered.value else m.body
                    updateDraft(draft.copy(text = if (draft.text.isBlank()) text else "${draft.text}\n$text", macroId = m.id))
                }
            },
            onManageMacros = onOpenMacrosManager,
            onDismiss = { showMacros = false },
        )
    }

    if (showMerge && ready != null) {
        MergeTicketSheet(
            sourceNumber = ready.summary.number.toString(),
            onLookup = { num ->
                val res = repository.listTickets(dev.soul.support.core.model.TicketFilter(view = dev.soul.support.core.model.QueueView.ALL, query = num))
                val match = (res as? ApiResult.Ok)?.value?.items?.firstOrNull { it.number.value.toString() == num && it.id != ticketId }
                match?.let { it.id.value to it.subject }
            },
            onConfirmMerge = { destId ->
                scope.launch {
                    when (val r = repository.mergeTicket(ticketId, TicketId(destId))) {
                        is ApiResult.Ok -> { onShowMessage("Merged ticket."); onOpenTicket(TicketId(destId)) }
                        is ApiResult.Err -> onShowMessage(r.message)
                    }
                }
            },
            onDismiss = { showMerge = false },
        )
    }

    val selMsg = selectedMessage
    if (selMsg != null && ready != null) {
        val isMine = selMsg.authorKind == AuthorKind.STAFF && caps.isSelf(selMsg.authorUserId?.value, selMsg.authorName)
        MessageMenuSheet(
            message = selMsg,
            canEditOrDelete = isMine && selMsg.deletedAt == null,
            canFlag = selMsg.authorKind == AuthorKind.AGENT && selMsg.deletedAt == null,
            onEdit = { editingMessage = selMsg; editText = selMsg.content },
            onDelete = { deletingMessage = selMsg },
            onFlag = { flaggingMessage = selMsg; flagNote = ""; flagKind = "wrong"; flagRetract = false },
            onSplit = { onOpenSplit(ticketId) },
            onCopied = { onShowMessage("Message copied.") },
            onDismiss = { selectedMessage = null },
        )
    }

    val editTarget = editingMessage
    if (editTarget != null) {
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("Edit message") },
            text = {
                OutlinedTextField(value = editText, onValueChange = { editText = it }, maxLines = 6, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        when (val r = repository.editMessage(ticketId, editTarget.id, editText.trim())) {
                            is ApiResult.Ok -> loadTicket(false)
                            is ApiResult.Err -> onShowMessage(r.message)
                        }
                        editingMessage = null
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingMessage = null }) { Text("Cancel") } },
        )
    }

    val delTarget = deletingMessage
    if (delTarget != null) {
        AlertDialog(
            onDismissRequest = { deletingMessage = null },
            title = { Text("Delete message?") },
            text = { Text("This removes the message from the conversation.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        when (val r = repository.deleteMessage(ticketId, delTarget.id)) {
                            is ApiResult.Ok -> loadTicket(false)
                            is ApiResult.Err -> onShowMessage(r.message)
                        }
                        deletingMessage = null
                    }
                }) { Text("Delete", color = SupportTheme.colors.dangerInk) }
            },
            dismissButton = { TextButton(onClick = { deletingMessage = null }) { Text("Cancel") } },
        )
    }

    val flagTarget = flaggingMessage
    if (flagTarget != null) {
        AlertDialog(
            onDismissRequest = { flaggingMessage = null },
            title = { Text("Flag reply") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("wrong" to "Wrong", "tone" to "Tone", "unsafe" to "Unsafe").forEach { (k, label) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { flagKind = k }.fillMaxWidth(),
                        ) {
                            androidx.compose.material3.RadioButton(selected = flagKind == k, onClick = { flagKind = k })
                            Text(label)
                        }
                    }
                    OutlinedTextField(value = flagNote, onValueChange = { flagNote = it }, label = { Text("Internal note") }, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { flagRetract = !flagRetract }) {
                        androidx.compose.material3.Checkbox(checked = flagRetract, onCheckedChange = { flagRetract = it })
                        Text("Also retract this reply")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        when (val r = repository.flagMessage(flagTarget.id, flagKind, flagNote.trim().ifBlank { null }, flagRetract)) {
                            is ApiResult.Ok -> { onShowMessage("Flagged for review."); loadTicket(false) }
                            is ApiResult.Err -> onShowMessage(r.message)
                        }
                        flaggingMessage = null
                    }
                }) { Text("Send to review") }
            },
            dismissButton = { TextButton(onClick = { flaggingMessage = null }) { Text("Cancel") } },
        )
    }

    if (showCloseConfirm && ready != null) {
        AlertDialog(
            onDismissRequest = { showCloseConfirm = false },
            title = { Text("Close ${ready.summary.number}?") },
            text = { Text("Closing ends this conversation. A future reply from the player starts a new ticket.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        repository.updateTicket(ticketId, TicketUpdatePatch(status = TicketStatus.CLOSED))
                        showCloseConfirm = false
                        loadTicket(false)
                    }
                }) { Text("Close ticket", color = SupportTheme.colors.dangerInk) }
            },
            dismissButton = { TextButton(onClick = { showCloseConfirm = false }) { Text("Cancel") } },
        )
    }

    val ownerName = raceOwnerName
    if (ownerName != null) {
        OwnershipRaceSheet(
            ownerName = ownerName,
            canTakeOver = caps.canAssignSupport,
            onReplyAsHelper = { scope.launch { performSend(asHelper = true) } },
            onRequestHandover = { scope.launch { repository.requestHandover(ticketId); onShowMessage("Handover requested.") } },
            onTakeOver = { scope.launch { repository.takeOverTicket(ticketId); loadTicket(false) } },
            onDismiss = { raceOwnerName = null },
        )
    }

    val pending = partialPending
    if (pending != null) {
        PartialSuccessSheet(
            resolutionLabel = pending.resolution.label,
            errorMessage = pending.errorMessage,
            onRetryResolutionOnly = {
                scope.launch {
                    val r = repository.updateTicket(
                        pending.ticketId,
                        TicketUpdatePatch(status = TicketStatus.RESOLVED, resolution = pending.resolution, resolutionDetail = pending.resolutionDetail),
                    )
                    if (r is ApiResult.Ok) {
                        partialPending = null
                        onShowMessage("Ticket resolved as ${pending.resolution.label}.")
                        loadTicket(false)
                    } else if (r is ApiResult.Err) {
                        partialPending = pending.copy(errorMessage = r.message)
                    }
                }
            },
            onDismiss = { partialPending = null },
        )
    }

    if (unknownOutcome) {
        SendOutcomeUnknownSheet(
            draftPreview = draft.text,
            onCheckLatest = {
                unknownOutcome = false
                scope.launch { loadTicket(markRead = false) }
            },
            onKeepDraft = { unknownOutcome = false },
        )
    }
}

@Composable
private fun LifecycleEventRow(event: TicketEventItem) {
    val kindLower = event.kind.lowercase()
    val summaryLower = event.summary.lowercase()
    val (fallbackLabel, icon, tone) = when {
        kindLower.contains("hand") || summaryLower.contains("handed off") -> Triple("Handed off", Icons.Default.SwapHoriz, Tone.FROST)
        kindLower.contains("intake") || summaryLower.contains("intake") -> Triple("Intake", Icons.Default.SmartToy, Tone.INFO)
        kindLower.contains("human") || summaryLower.contains("human requested") -> Triple("Human requested", Icons.Default.Person, Tone.NOTE)
        kindLower.contains("escalat") -> Triple("Escalated", Icons.Default.NorthEast, Tone.FROST)
        kindLower.contains("claim") || kindLower.contains("assign") || kindLower == "takeover" -> Triple("Ownership", Icons.Default.Person, Tone.INFO)
        kindLower.contains("release") -> Triple("Released", Icons.Default.SwapHoriz, Tone.NEUTRAL)
        kindLower.contains("pause") -> Triple("Paused", Icons.Default.PauseCircle, Tone.NOTE)
        kindLower.contains("rule") -> Triple("Rule", Icons.Default.Bolt, Tone.FROST)
        kindLower.contains("resolv") || kindLower.contains("close") -> Triple("Status", Icons.Default.CheckCircle, Tone.SUCCESS)
        else -> Triple(event.kind.replace('_', ' ').replaceFirstChar { it.uppercase() }, Icons.Outlined.Info, Tone.NEUTRAL)
    }
    val (bg, fg) = dev.soul.support.ui.components.toneColors(tone)
    val cleanSummary = event.summary.trim().takeIf {
        it.isNotEmpty() && !it.equals(event.kind, ignoreCase = true)
    } ?: fallbackLabel
    val actorSuffix = event.actorName
        ?.takeIf { it.isNotBlank() && !cleanSummary.contains(it, ignoreCase = true) }
        ?.let { " · $it" }
        .orEmpty()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = fg.copy(alpha = 0.85f), modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = "$cleanSummary$actorSuffix · ${MESSAGE_TIME_FMT.format(event.createdAt)}",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
            color = SupportTheme.colors.mutedInk,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MessageBubble(
    msg: TicketMessage,
    personaName: String,
    playerDisplayName: String?,
    attachments: List<AttachmentInfo>,
    onOpenAttachment: (AttachmentInfo) -> Unit,
    onLongOrMenu: () -> Unit,
) {
    val isRight = msg.authorKind == AuthorKind.STAFF || msg.authorKind == AuthorKind.AGENT || msg.authorKind == AuthorKind.AUTO
    val bubbleRadius = SupportTheme.config.bubbleRadiusDp.dp
    val tailRadius = 6.dp
    val bubbleShape = if (msg.internal) {
        RoundedCornerShape(bubbleRadius)
    } else if (isRight) {
        RoundedCornerShape(topStart = bubbleRadius, topEnd = bubbleRadius, bottomStart = bubbleRadius, bottomEnd = tailRadius)
    } else {
        RoundedCornerShape(topStart = bubbleRadius, topEnd = bubbleRadius, bottomStart = tailRadius, bottomEnd = bubbleRadius)
    }

    val (bg, fg) = when {
        msg.internal && msg.toAgent -> SupportTheme.colors.frostSurface to SupportTheme.colors.frostInk
        msg.internal -> SupportTheme.colors.noteSurface to SupportTheme.colors.noteInk
        msg.authorKind == AuthorKind.AGENT -> SupportTheme.colors.selectedSurface to MaterialTheme.colorScheme.onBackground
        msg.authorKind == AuthorKind.AUTO -> SupportTheme.colors.selectedSurface.copy(alpha = 0.78f) to MaterialTheme.colorScheme.onBackground
        msg.authorKind == AuthorKind.STAFF -> SupportTheme.colors.selectedSurface to MaterialTheme.colorScheme.onBackground
        msg.authorKind == AuthorKind.UNKNOWN -> SupportTheme.colors.surfaceAlt to MaterialTheme.colorScheme.onBackground
        else -> SupportTheme.colors.surfaceAlt to MaterialTheme.colorScheme.onBackground
    }

    val contactNameResolved = remember(msg.authorName, playerDisplayName) {
        msg.authorName?.takeIf { it.isNotBlank() && !it.equals("player", ignoreCase = true) }
            ?: playerDisplayName?.takeIf { it.isNotBlank() }
            ?: "Player"
    }

    val authorLabel = when {
        msg.internal && msg.toAgent -> "Whisper to $personaName · ${msg.authorName ?: "Staff"}"
        msg.internal -> "Internal note · ${msg.authorName ?: "Staff"}"
        msg.authorKind == AuthorKind.AGENT -> personaName
        msg.authorKind == AuthorKind.AUTO -> msg.authorName?.takeIf { it.isNotBlank() } ?: "Automated reply"
        msg.authorKind == AuthorKind.STAFF -> msg.authorName ?: "Staff"
        msg.authorKind == AuthorKind.SYSTEM -> "System"
        msg.authorKind == AuthorKind.UNKNOWN -> msg.authorName?.takeIf { it.isNotBlank() } ?: "Message"
        else -> contactNameResolved
    }

    val channelToShow = when {
        msg.authorKind == AuthorKind.CONTACT && msg.onDiscord -> SupportChannel.DISCORD
        msg.authorKind == AuthorKind.CONTACT && msg.channel != SupportChannel.UNKNOWN -> msg.channel
        else -> null
    }

    if (msg.authorKind == AuthorKind.SYSTEM) {
        val lower = msg.content.lowercase()
        val sysTag = when {
            lower.startsWith("handed off") || lower.contains("passed to the team") -> "Handed off" to Tone.FROST
            lower.contains("human requested") || lower.contains("asked for a human") -> "Human requested" to Tone.NOTE
            lower.contains("intake") || lower.contains("thanks for contacting") -> "Intake" to Tone.INFO
            lower.contains("claimed") -> "Claimed" to Tone.INFO
            lower.contains("escalated") -> "Escalated" to Tone.FROST
            lower.contains("resolved") || lower.contains("closed") -> "Status" to Tone.SUCCESS
            else -> null
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SupportTheme.colors.surfaceAlt)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (sysTag != null) {
                    Text(
                        text = "${sysTag.first} · ",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                        color = SupportTheme.colors.mutedInk,
                    )
                }
                Text(
                    text = "System · ${MESSAGE_TIME_FMT.format(msg.createdAt)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                    color = SupportTheme.colors.mutedInk.copy(alpha = 0.85f),
                )
            }
            SafeDiscordText(
                content = msg.content,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.92f),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
            )
        }
        return
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isRight && !msg.internal) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Surface(
            color = bg,
            shape = bubbleShape,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(if (msg.internal) 1f else 0.84f)
                .clickable(role = Role.Button, onClick = onLongOrMenu),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (msg.internal) {
                        Icon(
                            if (msg.toAgent) Icons.Default.SmartToy else Icons.Default.Lock,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(13.dp),
                        )
                    } else if (msg.authorKind == AuthorKind.AUTO) {
                        Icon(
                            Icons.Default.Bolt,
                            contentDescription = "Automated reply",
                            tint = SupportTheme.colors.frostInk,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Text(
                        authorLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (msg.authorKind == AuthorKind.AUTO && !msg.internal) {
                        StatusBadge("Auto-reply", Tone.FROST, compact = true)
                    }
                    if (channelToShow != null && !msg.internal) {
                        ChannelIcon(
                            channel = channelToShow,
                            tint = SupportTheme.colors.mutedInk,
                            sizeDp = 13,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        MESSAGE_TIME_FMT.format(msg.createdAt),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = SupportTheme.colors.mutedInk,
                    )
                }

                if (msg.deletedAt != null) {
                    Text("Message deleted", style = MaterialTheme.typography.bodySmall, color = SupportTheme.colors.mutedInk)
                } else {
                    SafeDiscordText(
                        content = msg.content,
                        color = MaterialTheme.colorScheme.onBackground,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 18.sp),
                    )
                }

                if (msg.internal) {
                    Text(
                        if (msg.toAgent) "Staff only · Recorded" else "Only staff can see this.",
                        style = MaterialTheme.typography.labelSmall,
                        color = fg,
                    )
                } else if (msg.delivery == "held" || msg.delivery == "failed") {
                    StatusBadge(
                        text = if (msg.delivery == "held") "Held for review" else "Delivery failed",
                        tone = if (msg.delivery == "held") Tone.NOTE else Tone.DANGER,
                    )
                }

                attachments.forEach { att ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .clickable(role = Role.Button) { onOpenAttachment(att) }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            if (att.contentType.startsWith("image/")) Icons.Default.Image else Icons.Default.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(att.fileName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${formatBytes(att.sizeBytes)} · ${if (att.contentType.startsWith("image/")) "View image" else "View log"}", style = MaterialTheme.typography.bodySmall, color = SupportTheme.colors.mutedInk)
                        }
                    }
                }
            }
        }
    }
}
