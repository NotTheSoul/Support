package dev.soul.support.data.support

import android.content.ContentResolver
import android.net.Uri
import dev.soul.support.core.model.AttachmentId
import dev.soul.support.core.model.ComposerAudience
import dev.soul.support.core.model.CrashGroupInfo
import dev.soul.support.core.model.DiagnosticRequestKind
import dev.soul.support.core.model.ExportJobInfo
import dev.soul.support.core.model.FeedEntry
import dev.soul.support.core.model.FieldPatch
import dev.soul.support.core.model.IncidentCandidateInfo
import dev.soul.support.core.model.IncidentId
import dev.soul.support.core.model.IncidentInfo
import dev.soul.support.core.model.KbArticleInfo
import dev.soul.support.core.model.LinkApprovalItem
import dev.soul.support.core.model.MacroId
import dev.soul.support.core.model.MacroInfo
import dev.soul.support.core.model.MessageId
import dev.soul.support.core.model.MyStatusInfo
import dev.soul.support.core.model.NeedsYouItem
import dev.soul.support.core.model.NotificationPreferences
import dev.soul.support.core.model.OAuthGrantInfo
import dev.soul.support.core.model.ProjectConfigInfo
import dev.soul.support.core.model.ProjectId
import dev.soul.support.core.model.PublicNameInfo
import dev.soul.support.core.model.QueueView
import dev.soul.support.core.model.ReleaseNoteInfo
import dev.soul.support.core.model.ResolutionOutcome
import dev.soul.support.core.model.ReviewId
import dev.soul.support.core.model.ReviewItemInfo
import dev.soul.support.core.model.RuleId
import dev.soul.support.core.model.RuleInfo
import dev.soul.support.core.model.RuleTestResult
import dev.soul.support.core.model.SavedTrackerView
import dev.soul.support.core.model.SessionEpoch
import dev.soul.support.core.model.SettingsHistoryEntry
import dev.soul.support.core.model.SnoozeReleaseInfo
import dev.soul.support.core.model.StaffId
import dev.soul.support.core.model.StaffRef
import dev.soul.support.core.model.StagedDraft
import dev.soul.support.core.model.SupportStatsInfo
import dev.soul.support.core.model.TestBuildInfo
import dev.soul.support.core.model.TicketDetail
import dev.soul.support.core.model.TicketFilter
import dev.soul.support.core.model.TicketId
import dev.soul.support.core.model.TicketMessage
import dev.soul.support.core.model.TicketOwnership
import dev.soul.support.core.model.TicketStatus
import dev.soul.support.core.model.TicketSummary
import dev.soul.support.core.model.TrackerIssueId
import dev.soul.support.core.model.TrackerIssueSummary
import dev.soul.support.core.model.applyToMap
import dev.soul.support.core.network.ApiErrorKind
import dev.soul.support.core.network.ApiResult
import dev.soul.support.core.network.BackendEnvironment
import dev.soul.support.core.network.NetworkClients
import dev.soul.support.core.network.PolyfrostApiService
import dev.soul.support.core.network.safeApiCall
import dev.soul.support.core.session.AuthStateMachine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.InputStream
import java.security.MessageDigest
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

data class PostedMessageResult(
    val message: TicketMessage?,
    val claimed: Boolean,
)

data class TicketUpdatePatch(
    val subject: String? = null,
    val status: TicketStatus? = null,
    val resolution: ResolutionOutcome? = null,
    val resolutionDetail: String? = null,
    val suggestedResolution: FieldPatch<ResolutionOutcome> = FieldPatch.Omitted,
    val category: String? = null,
    val projectIds: List<ProjectId>? = null,
    val priority: Int? = null,
    val tags: List<String>? = null,
    val language: FieldPatch<String> = FieldPatch.Omitted,
    val assigneeId: FieldPatch<Int> = FieldPatch.Omitted,
    val snoozedUntil: FieldPatch<Instant> = FieldPatch.Omitted,
    val snoozeRelease: FieldPatch<SnoozeReleaseInfo> = FieldPatch.Omitted,
) {
    fun toJsonMap(): Map<String, Any?> {
        val map = mutableMapOf<String, Any?>()
        if (subject != null) map["subject"] = subject
        if (status != null) map["status"] = status.wire
        if (resolution != null) map["resolution"] = resolution.wire
        if (resolutionDetail != null) map["resolution_detail"] = resolutionDetail
        if (category != null) map["category"] = category
        if (projectIds != null) map["project_ids"] = projectIds.map { it.value }
        if (priority != null) map["priority"] = priority
        if (tags != null) map["tags"] = tags
        when (val s = suggestedResolution) {
            FieldPatch.Omitted -> Unit
            FieldPatch.Clear -> map["suggested_resolution"] = null
            is FieldPatch.Set -> map["suggested_resolution"] = s.value.wire
        }
        language.applyToMap(map, "language")
        assigneeId.applyToMap(map, "assignee_id")
        when (val sn = snoozedUntil) {
            FieldPatch.Omitted -> Unit
            FieldPatch.Clear -> map["snoozed_until"] = null
            is FieldPatch.Set -> map["snoozed_until"] = sn.value.toString()
        }
        when (val sr = snoozeRelease) {
            FieldPatch.Omitted -> Unit
            FieldPatch.Clear -> map["snooze_release"] = null
            is FieldPatch.Set -> map["snooze_release"] = buildMap {
                put("project_id", sr.value.projectId)
                if (sr.value.modId != null) put("mod_id", sr.value.modId)
                put("version", sr.value.version)
            }
        }
        return map
    }
}

sealed interface InvalidationSignal {
    data object QueuesAndFeed : InvalidationSignal
    data class TicketChanged(val ticketId: TicketId, val clearTyping: Boolean = false) : InvalidationSignal
    data class TicketRemoved(val ticketId: TicketId) : InvalidationSignal
    data object LinkApprovals : InvalidationSignal
    data object Builds : InvalidationSignal
    data class AgentProgress(val ticketId: TicketId, val stepText: String) : InvalidationSignal
    data class TypingSignal(
        val ticketId: TicketId,
        val actorName: String,
        val isAgent: Boolean,
        val typing: Boolean,
        val stepText: String? = null,
    ) : InvalidationSignal
    data object Resync : InvalidationSignal
}

data class CacheEntry<T>(
    val data: T,
    val fetchedAtMs: Long,
    @Volatile var dirty: Boolean = false,
) {
    fun isFresh(nowMs: Long, ttlMs: Long): Boolean = !dirty && (nowMs - fetchedAtMs) < ttlMs
}

/**
 * Epoch-gated real backend repository with 5-minute stale-while-revalidate caching.
 * Zero demo fixtures. Every response validates [SessionEpoch] before updating caches or emitting to UI.
 */
class SupportRepository(
    private val clients: NetworkClients,
    private val auth: AuthStateMachine,
    private val apiProvider: (BackendEnvironment) -> PolyfrostApiService,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    companion object {
        const val CACHE_TTL_MS: Long = 5L * 60L * 1000L // 5 minutes
    }

    private val _invalidations = MutableSharedFlow<InvalidationSignal>(extraBufferCapacity = 64)
    val invalidations: SharedFlow<InvalidationSignal> = _invalidations.asSharedFlow()

    // Drafts strictly separated by (environment, account, ticketId, audience)
    private val drafts = ConcurrentHashMap<String, StagedDraft>()

    // 5-minute SWR caches strictly scoped by (environment, sessionEpoch)
    private val ticketListCache = ConcurrentHashMap<String, CacheEntry<SupportJsonParsers.TicketPage>>()
    private val ticketDetailCache = ConcurrentHashMap<String, CacheEntry<TicketDetail>>()
    private val feedCache = ConcurrentHashMap<String, CacheEntry<List<FeedEntry>>>()
    private val myStatusCache = ConcurrentHashMap<String, CacheEntry<MyStatusInfo>>()
    private val staffRosterCache = ConcurrentHashMap<String, CacheEntry<List<StaffRef>>>()
    private val macrosCache = ConcurrentHashMap<String, CacheEntry<List<MacroInfo>>>()
    private val incidentsCache = ConcurrentHashMap<String, CacheEntry<List<IncidentInfo>>>()
    private val statsCache = ConcurrentHashMap<String, CacheEntry<SupportStatsInfo>>()
    private data class ContactAvatarInfo(val minecraftUuid: String?, val linked: Boolean, val displayName: String?)
    private val contactAvatarCache = ConcurrentHashMap<String, ContactAvatarInfo>()

    private fun enrichSummary(s: TicketSummary): TicketSummary {
        val key = "${sessionScopeKey()}|${s.contactId.value}"
        val cached = contactAvatarCache[key] ?: return s
        val uuid = s.contactMinecraftUuid ?: cached.minecraftUuid
        val linked = s.contactLinked || cached.linked || uuid != null
        val name = s.contactName ?: cached.displayName
        return if (uuid == s.contactMinecraftUuid && linked == s.contactLinked && name == s.contactName) s
        else s.copy(contactMinecraftUuid = uuid, contactLinked = linked, contactName = name)
    }

    private fun enrichPage(page: SupportJsonParsers.TicketPage): SupportJsonParsers.TicketPage {
        if (contactAvatarCache.isEmpty()) return page
        return page.copy(items = page.items.map(::enrichSummary))
    }

    private fun cacheContactFromDetail(detail: TicketDetail) {
        val c = detail.contact ?: return
        val key = "${sessionScopeKey()}|${c.id.value}"
        if (c.minecraftUuid != null || c.linked) {
            contactAvatarCache[key] = ContactAvatarInfo(
                minecraftUuid = c.minecraftUuid,
                linked = c.linked || c.minecraftUuid != null,
                displayName = c.displayName.takeIf { it.isNotBlank() && !it.equals("player", ignoreCase = true) },
            )
        }
    }

    private fun cacheContactsFromPage(page: SupportJsonParsers.TicketPage) {
        val prefix = "${sessionScopeKey()}|"
        for (s in page.items) {
            if (s.contactId.value.isNotBlank() && (s.contactMinecraftUuid != null || s.contactLinked)) {
                contactAvatarCache["$prefix${s.contactId.value}"] = ContactAvatarInfo(
                    minecraftUuid = s.contactMinecraftUuid,
                    linked = s.contactLinked || s.contactMinecraftUuid != null,
                    displayName = s.contactName,
                )
            }
        }
    }

    private fun sessionScopeKey(): String =
        "${auth.currentEnvironment().id}|${auth.currentEpoch().value}"

    private fun ticketListCacheKey(filter: TicketFilter): String {
        val canonical = buildQueueQuery(filter, null)
            .toSortedMap()
            .entries
            .joinToString("&") { "${it.key}=${it.value}" }
        return "${sessionScopeKey()}|$canonical"
    }

    private fun ticketDetailCacheKey(id: TicketId): String =
        "${sessionScopeKey()}|${id.value}"

    private fun incidentsCacheKey(status: String?): String =
        "${sessionScopeKey()}|${status.orEmpty().ifBlank { "all" }}"

    private fun markAllTicketListsDirty() {
        val prefix = "${sessionScopeKey()}|"
        ticketListCache.forEach { (k, v) -> if (k.startsWith(prefix)) v.dirty = true }
    }

    private fun markTicketDirty(ticketId: TicketId) {
        ticketDetailCache[ticketDetailCacheKey(ticketId)]?.dirty = true
        markAllTicketListsDirty()
        feedCache[sessionScopeKey()]?.dirty = true
    }

    private fun markFeedAndListsDirty() {
        markAllTicketListsDirty()
        feedCache[sessionScopeKey()]?.dirty = true
    }

    fun peekTicketList(filter: TicketFilter): SupportJsonParsers.TicketPage? =
        ticketListCache[ticketListCacheKey(filter)]?.data?.let(::enrichPage)

    fun isTicketListFresh(filter: TicketFilter): Boolean =
        ticketListCache[ticketListCacheKey(filter)]?.isFresh(clockMs(), CACHE_TTL_MS) == true

    fun peekTicket(id: TicketId): TicketDetail? =
        ticketDetailCache[ticketDetailCacheKey(id)]?.data

    fun isTicketFresh(id: TicketId): Boolean =
        ticketDetailCache[ticketDetailCacheKey(id)]?.isFresh(clockMs(), CACHE_TTL_MS) == true

    fun peekFeed(): List<FeedEntry>? =
        feedCache[sessionScopeKey()]?.data

    fun isFeedFresh(): Boolean =
        feedCache[sessionScopeKey()]?.isFresh(clockMs(), CACHE_TTL_MS) == true

    fun peekMyStatus(): MyStatusInfo? =
        myStatusCache[sessionScopeKey()]?.data

    fun isMyStatusFresh(): Boolean =
        myStatusCache[sessionScopeKey()]?.isFresh(clockMs(), CACHE_TTL_MS) == true

    fun peekStaffRoster(): List<StaffRef>? =
        staffRosterCache[sessionScopeKey()]?.data

    fun isStaffRosterFresh(): Boolean =
        staffRosterCache[sessionScopeKey()]?.isFresh(clockMs(), CACHE_TTL_MS) == true

    fun peekMacros(): List<MacroInfo>? =
        macrosCache[sessionScopeKey()]?.data

    fun isMacrosFresh(): Boolean =
        macrosCache[sessionScopeKey()]?.isFresh(clockMs(), CACHE_TTL_MS) == true

    fun peekIncidents(status: String? = null): List<IncidentInfo>? =
        incidentsCache[incidentsCacheKey(status)]?.data

    fun isIncidentsFresh(status: String? = null): Boolean =
        incidentsCache[incidentsCacheKey(status)]?.isFresh(clockMs(), CACHE_TTL_MS) == true

    fun peekStats(days: Int, projectId: ProjectId? = null, category: String? = null): SupportStatsInfo? =
        statsCache[statsCacheKey(days, projectId, category)]?.data

    private fun statsCacheKey(days: Int, projectId: ProjectId?, category: String?): String =
        "${sessionScopeKey()}|$days|${projectId?.value.orEmpty()}|${category.orEmpty()}"

    fun clearSessionCaches() {
        drafts.clear()
        ticketListCache.clear()
        ticketDetailCache.clear()
        feedCache.clear()
        myStatusCache.clear()
        staffRosterCache.clear()
        macrosCache.clear()
        incidentsCache.clear()
        statsCache.clear()
        contactAvatarCache.clear()
    }

    fun draftKey(ticketId: TicketId, audience: ComposerAudience): String {
        val env = auth.currentEnvironment().id
        val epoch = auth.currentEpoch().value
        return "$env|$epoch|${ticketId.value}|${audience.name}"
    }

    fun getDraft(ticketId: TicketId, audience: ComposerAudience): StagedDraft =
        drafts[draftKey(ticketId, audience)] ?: StagedDraft()

    fun saveDraft(ticketId: TicketId, audience: ComposerAudience, draft: StagedDraft) {
        drafts[draftKey(ticketId, audience)] = draft
    }

    fun clearDraft(ticketId: TicketId, audience: ComposerAudience, expectedRevision: Long? = null) {
        val key = draftKey(ticketId, audience)
        val existing = drafts[key] ?: return
        if (expectedRevision == null || existing.revision == expectedRevision) {
            drafts.remove(key)
        }
    }

    fun emitInvalidation(signal: InvalidationSignal) {
        when (signal) {
            is InvalidationSignal.TicketRemoved -> {
                val suffix = "|${signal.ticketId.value}|"
                drafts.keys.filter { it.contains(suffix) }.forEach { drafts.remove(it) }
                ticketDetailCache.keys.filter { it.endsWith("|${signal.ticketId.value}") }.forEach { ticketDetailCache.remove(it) }
                markFeedAndListsDirty()
            }
            is InvalidationSignal.TicketChanged -> markTicketDirty(signal.ticketId)
            InvalidationSignal.QueuesAndFeed -> markFeedAndListsDirty()
            InvalidationSignal.LinkApprovals -> feedCache[sessionScopeKey()]?.dirty = true
            InvalidationSignal.Resync -> {
                ticketListCache.values.forEach { it.dirty = true }
                ticketDetailCache.values.forEach { it.dirty = true }
                feedCache.values.forEach { it.dirty = true }
                myStatusCache.values.forEach { it.dirty = true }
                incidentsCache.values.forEach { it.dirty = true }
            }
            else -> Unit
        }
        _invalidations.tryEmit(signal)
    }

    private suspend fun <T> execute(
        block: suspend (PolyfrostApiService) -> ApiResult<T>,
    ): ApiResult<T> {
        val env = auth.currentEnvironment()
        val epoch = auth.currentEpoch()
        val res = block(apiProvider(env))
        if (!auth.isEpochCurrent(epoch)) {
            return ApiResult.Err(0, ApiErrorKind.STALE_EPOCH, null, "Session changed.")
        }
        if (res is ApiResult.Err && res.kind == ApiErrorKind.UNAUTHORIZED) {
            auth.handleUnauthorized()
        }
        return res
    }

    fun buildQueueQuery(filter: TicketFilter, cursor: String? = null): Map<String, String> = buildMap {
        val work = "open,pending,on_hold"
        when (filter.view) {
            QueueView.UP_FOR_GRABS -> { put("status", work); put("ownership", "up_for_grabs") }
            QueueView.MINE -> { put("status", work); put("ownership", "mine") }
            QueueView.LIVE -> { put("status", work); put("ownership", "agent") }
            QueueView.WATCHING -> put("watching", "true")
            QueueView.ESCALATED -> { put("status", work); put("ownership", "escalated"); put("sort", "escalated") }
            QueueView.OPEN -> put("status", "open")
            QueueView.PENDING -> put("status", "pending")
            QueueView.ON_HOLD -> put("status", "on_hold")
            QueueView.RESOLVED -> put("status", "resolved")
            QueueView.ALL, QueueView.REVIEW -> Unit
        }
        if (filter.ownershipOverride != null) put("ownership", filter.ownershipOverride.wire)
        filter.category?.takeIf { it.isNotBlank() }?.let { put("category", it) }
        filter.projectId?.let { put("project", it.value) }
        filter.incidentId?.let { put("incident", it.value); put("sort", "unread") }
        filter.assigneeId?.let { put("assignee", it.value.toString()) }
        filter.source?.let { put("source", it.wire) }
        filter.tag?.takeIf { it.isNotBlank() }?.let { put("tag", it) }
        filter.language?.takeIf { it.isNotBlank() }?.let { put("language", it) }
        filter.query.trim().takeIf { it.isNotEmpty() }?.let { put("q", it) }
        cursor?.takeIf { it.isNotBlank() }?.let { put("cursor", it) }
    }

    suspend fun listTickets(
        filter: TicketFilter,
        cursor: String? = null,
        forceRefresh: Boolean = false,
    ): ApiResult<SupportJsonParsers.TicketPage> {
        val isFirstPage = cursor.isNullOrBlank()
        val cacheKey = ticketListCacheKey(filter)
        if (isFirstPage && !forceRefresh) {
            ticketListCache[cacheKey]?.takeIf { it.isFresh(clockMs(), CACHE_TTL_MS) }?.let {
                return ApiResult.Ok(it.data)
            }
        }
        return execute { api ->
            when (val r = safeApiCall { api.listTickets(buildQueueQuery(filter, cursor)) }) {
                is ApiResult.Ok -> runCatching {
                    val raw = r.value?.string().orEmpty()
                    val page = withContext(Dispatchers.Default) {
                        SupportJsonParsers.parseTicketPage(raw)
                    }
                    cacheContactsFromPage(page)
                    val enriched = enrichPage(page)
                    if (isFirstPage) {
                        ticketListCache[cacheKey] = CacheEntry(enriched, clockMs())
                    }
                    ApiResult.Ok(enriched)
                }.getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed ticket page.") }
                is ApiResult.Err -> r
            }
        }
    }

    suspend fun getTicket(
        id: TicketId,
        markRead: Boolean = true,
        forceRefresh: Boolean = false,
    ): ApiResult<TicketDetail> {
        val cacheKey = ticketDetailCacheKey(id)
        if (!forceRefresh) {
            ticketDetailCache[cacheKey]?.takeIf { it.isFresh(clockMs(), CACHE_TTL_MS) }?.let { cached ->
                if (!markRead || !cached.data.summary.unread) {
                    return ApiResult.Ok(cached.data)
                }
            }
        }
        return execute { api ->
            when (val r = safeApiCall { api.getTicket(id.value, if (!markRead) false else null) }) {
                is ApiResult.Ok -> runCatching {
                    val raw = r.value?.string().orEmpty()
                    val detail = withContext(Dispatchers.Default) {
                        SupportJsonParsers.parseTicketDetail(raw)
                    }
                    cacheContactFromDetail(detail)
                    ticketDetailCache[cacheKey] = CacheEntry(detail, clockMs())
                    ApiResult.Ok(detail)
                }.getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed ticket detail.") }
                is ApiResult.Err -> {
                    if (r.kind == ApiErrorKind.NOT_FOUND || r.kind == ApiErrorKind.FORBIDDEN) {
                        ticketDetailCache.remove(cacheKey)
                    }
                    r
                }
            }
        }
    }

    suspend fun updateTicket(id: TicketId, patch: TicketUpdatePatch): ApiResult<Unit> =
        execute { api ->
            when (val r = safeApiCall { api.updateTicket(id.value, patch.toJsonMap()) }) {
                is ApiResult.Ok -> {
                    markTicketDirty(id)
                    ApiResult.Ok(Unit)
                }
                is ApiResult.Err -> r
            }
        }

    suspend fun postMessage(
        ticketId: TicketId,
        content: String,
        audience: ComposerAudience,
        asHelper: Boolean = false,
        triage: Boolean = false,
        offersFix: Boolean = false,
        macroId: MacroId? = null,
        imageIds: List<AttachmentId> = emptyList(),
    ): ApiResult<PostedMessageResult> = execute { api ->
        val body = buildMap<String, Any?> {
            put("content", content)
            put("internal", audience != ComposerAudience.REPLY)
            if (audience == ComposerAudience.WHISPER) put("to_agent", true)
            if (audience == ComposerAudience.REPLY) {
                if (asHelper) put("as_helper", true)
                if (triage) put("triage", true)
                if (offersFix) put("offers_fix", true)
            }
            if (macroId != null) put("macro_id", macroId.value)
            if (imageIds.isNotEmpty()) put("image_ids", imageIds.map { it.value })
        }
        when (val r = safeApiCall { api.postMessage(ticketId.value, body) }) {
            is ApiResult.Ok -> {
                val raw = r.value?.string().orEmpty()
                val parsed = runCatching { JSONObject(raw) }.getOrNull()
                val msg = parsed?.optJSONObject("message")?.let { SupportJsonParsers.parseMessage(it) }
                val claimed = parsed?.optBoolean("claimed", false) ?: false
                markTicketDirty(ticketId)
                ApiResult.Ok(PostedMessageResult(msg, claimed))
            }
            is ApiResult.Err -> r
        }
    }

    suspend fun editMessage(ticketId: TicketId, messageId: MessageId, content: String): ApiResult<Unit> =
        execute { api ->
            when (val r = safeApiCall { api.editMessage(ticketId.value, messageId.value, mapOf("content" to content)) }) {
                is ApiResult.Ok -> { markTicketDirty(ticketId); ApiResult.Ok(Unit) }
                is ApiResult.Err -> r
            }
        }

    suspend fun deleteMessage(ticketId: TicketId, messageId: MessageId): ApiResult<Unit> =
        execute { api ->
            when (val r = safeApiCall { api.deleteMessage(ticketId.value, messageId.value) }) {
                is ApiResult.Ok -> { markTicketDirty(ticketId); ApiResult.Ok(Unit) }
                is ApiResult.Err -> r
            }
        }

    suspend fun claimTicket(ticketId: TicketId): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.claimTicket(ticketId.value) }) {
            is ApiResult.Ok -> { markTicketDirty(ticketId); ApiResult.Ok(Unit) }
            is ApiResult.Err -> r
        }
    }

    suspend fun releaseTicket(ticketId: TicketId): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.releaseTicket(ticketId.value) }) {
            is ApiResult.Ok -> { markTicketDirty(ticketId); ApiResult.Ok(Unit) }
            is ApiResult.Err -> r
        }
    }

    suspend fun takeOverTicket(ticketId: TicketId): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.takeOverTicket(ticketId.value) }) {
            is ApiResult.Ok -> { markTicketDirty(ticketId); ApiResult.Ok(Unit) }
            is ApiResult.Err -> r
        }
    }

    suspend fun handBackTicket(ticketId: TicketId, whisper: String?): ApiResult<Unit> = execute { api ->
        val body = if (whisper.isNullOrBlank()) emptyMap() else mapOf("whisper" to whisper)
        when (val r = safeApiCall { api.handBackTicket(ticketId.value, body) }) {
            is ApiResult.Ok -> { markTicketDirty(ticketId); ApiResult.Ok(Unit) }
            is ApiResult.Err -> r
        }
    }

    suspend fun requestHandover(ticketId: TicketId): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.requestHandover(ticketId.value) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun acceptHandover(ticketId: TicketId, requestId: Long): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.acceptHandover(ticketId.value, requestId) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun keepHandover(ticketId: TicketId, requestId: Long): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.keepHandover(ticketId.value, requestId) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun setAgentPaused(ticketId: TicketId, paused: Boolean): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { if (paused) api.pauseAgent(ticketId.value) else api.resumeAgent(ticketId.value) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun escalateTicket(ticketId: TicketId, note: String?): ApiResult<Unit> = execute { api ->
        val body = if (note.isNullOrBlank()) emptyMap() else mapOf("note" to note)
        when (val r = safeApiCall { api.escalateTicket(ticketId.value, body) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun passEscalation(
        ticketId: TicketId,
        userId: StaffId? = null,
        projectId: ProjectId? = null,
        note: String? = null,
    ): ApiResult<Unit> = execute { api ->
        val body = buildMap<String, Any?> {
            if (userId != null) put("user_id", userId.value)
            else if (projectId != null) put("project_id", projectId.value)
            if (!note.isNullOrBlank()) put("note", note)
        }
        when (val r = safeApiCall { api.passEscalation(ticketId.value, body) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun clearEscalation(ticketId: TicketId): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.clearEscalation(ticketId.value) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun setWatching(ticketId: TicketId, watching: Boolean): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { if (watching) api.watchTicket(ticketId.value) else api.unwatchTicket(ticketId.value) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun addDiagnosticRequests(ticketId: TicketId, kinds: List<DiagnosticRequestKind>): ApiResult<Unit> =
        execute { api ->
            when (val r = safeApiCall { api.addRequests(ticketId.value, mapOf("kinds" to kinds.map { it.wire })) }) {
                is ApiResult.Ok -> ApiResult.Ok(Unit)
                is ApiResult.Err -> r
            }
        }

    suspend fun cancelDiagnosticRequest(ticketId: TicketId, requestId: Long): ApiResult<Unit> =
        execute { api ->
            when (val r = safeApiCall { api.cancelRequest(ticketId.value, requestId) }) {
                is ApiResult.Ok -> ApiResult.Ok(Unit)
                is ApiResult.Err -> r
            }
        }

    suspend fun uploadImage(
        ticketId: TicketId,
        fileName: String,
        contentType: String,
        bytes: ByteArray,
    ): ApiResult<AttachmentId> = execute { api ->
        val media = contentType.toMediaTypeOrNull() ?: "image/png".toMediaType()
        val body = bytes.toRequestBody(media)
        val part = MultipartBody.Part.createFormData("file", fileName, body)
        when (val r = safeApiCall { api.uploadTicketImage(ticketId.value, part) }) {
            is ApiResult.Ok -> {
                val id = runCatching { JSONObject(r.value?.string().orEmpty()).optString("id") }.getOrNull()
                if (id.isNullOrBlank()) ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Upload response missing ID.")
                else ApiResult.Ok(AttachmentId(id))
            }
            is ApiResult.Err -> r
        }
    }

    suspend fun fetchAttachmentText(id: AttachmentId, maxLines: Int = 50_000): ApiResult<Pair<List<String>, Boolean>> =
        execute { api ->
            when (val r = safeApiCall { api.getAttachmentContent(id.value) }) {
                is ApiResult.Ok -> withContext(Dispatchers.IO) {
                    val body = r.value ?: return@withContext ApiResult.Ok(emptyList<String>() to false)
                    val lines = mutableListOf<String>()
                    var truncated = false
                    body.byteStream().bufferedReader(Charsets.UTF_8).use { reader ->
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (lines.size >= maxLines) {
                                truncated = true
                                break
                            }
                            lines += if (line.length > 8_000) line.take(8_000) + " …(line truncated)" else line
                        }
                    }
                    ApiResult.Ok(lines to truncated)
                }
                is ApiResult.Err -> r
            }
        }

    suspend fun splitTicket(ticketId: TicketId, messageIds: List<MessageId>, subject: String?): ApiResult<TicketId> =
        execute { api ->
            val body = buildMap<String, Any?> {
                put("message_ids", messageIds.map { it.value })
                if (!subject.isNullOrBlank()) put("subject", subject.trim())
            }
            when (val r = safeApiCall { api.splitTicket(ticketId.value, body) }) {
                is ApiResult.Ok -> {
                    val o = runCatching { JSONObject(r.value?.string().orEmpty()) }.getOrNull()
                    val newId = o?.optString("id")?.takeIf { it.isNotBlank() }
                        ?: o?.optJSONObject("ticket")?.optString("id")?.takeIf { it.isNotBlank() }
                    if (newId == null) ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Split succeeded but target ID missing.")
                    else ApiResult.Ok(TicketId(newId))
                }
                is ApiResult.Err -> r
            }
        }

    suspend fun mergeTicket(sourceId: TicketId, intoId: TicketId): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.mergeTicket(sourceId.value, mapOf("into" to intoId.value)) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun sendAgentDraft(ticketId: TicketId, messageId: MessageId): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.sendAgentDraft(ticketId.value, messageId.value) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun addReleaseWatch(
        ticketId: TicketId,
        projectId: ProjectId,
        modId: String?,
        version: String,
        message: String?,
    ): ApiResult<Unit> = execute { api ->
        val body = buildMap<String, Any?> {
            put("project_id", projectId.value)
            if (!modId.isNullOrBlank()) put("mod_id", modId)
            put("version", version)
            if (!message.isNullOrBlank()) put("message", message)
        }
        when (val r = safeApiCall { api.addReleaseWatch(ticketId.value, body) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun removeReleaseWatch(ticketId: TicketId, watchId: String): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.removeReleaseWatch(ticketId.value, watchId) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun clearScreenFlag(ticketId: TicketId, eventId: String): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.clearScreenFlag(ticketId.value, eventId) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun fileGithubIssue(ticketId: TicketId, repo: String, fields: Map<String, Any?>): ApiResult<JSONObject> =
        execute { api ->
            when (val r = safeApiCall { api.fileGithubIssue(ticketId.value, mapOf("repo" to repo, "fields" to fields)) }) {
                is ApiResult.Ok -> runCatching { ApiResult.Ok(JSONObject(r.value?.string().orEmpty())) }
                    .getOrElse { ApiResult.Ok(JSONObject()) }
                is ApiResult.Err -> r
            }
        }

    suspend fun blockContact(
        contactId: String,
        reason: String,
        durationSeconds: Long?,
        resolution: ResolutionOutcome?,
    ): ApiResult<Unit> = execute { api ->
        val body = buildMap<String, Any?> {
            put("reason", reason)
            if (durationSeconds != null) put("duration_seconds", durationSeconds)
            if (resolution != null) put("resolution", resolution.wire)
        }
        when (val r = safeApiCall { api.blockContact(contactId, body) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun unblockContact(contactId: String): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.unblockContact(contactId) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun listContactExports(contactId: String): ApiResult<List<ExportJobInfo>> = execute { api ->
        when (val r = safeApiCall { api.listContactExports(contactId) }) {
            is ApiResult.Ok -> runCatching { ApiResult.Ok(SupportJsonParsers.parseExports(r.value?.string().orEmpty())) }
                .getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed exports list.") }
            is ApiResult.Err -> r
        }
    }

    suspend fun startContactExport(contactId: String, reason: String): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.startContactExport(contactId, mapOf("reason" to reason)) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun deletePrivacySubject(userId: String?, discordUserId: String?): ApiResult<JSONObject> = execute { api ->
        val body = buildMap<String, Any?> {
            if (!userId.isNullOrBlank()) put("user_id", userId)
            if (!discordUserId.isNullOrBlank()) put("discord_user_id", discordUserId)
        }
        when (val r = safeApiCall { api.deletePrivacySubject(body) }) {
            is ApiResult.Ok -> ApiResult.Ok(runCatching { JSONObject(r.value?.string().orEmpty()) }.getOrDefault(JSONObject()))
            is ApiResult.Err -> r
        }
    }

    // --- Feed, Status, Public Name, Roster ---
    suspend fun getFeed(forceRefresh: Boolean = false): ApiResult<List<FeedEntry>> {
        val key = sessionScopeKey()
        if (!forceRefresh) {
            feedCache[key]?.takeIf { it.isFresh(clockMs(), CACHE_TTL_MS) }?.let {
                return ApiResult.Ok(it.data)
            }
        }
        return execute { api ->
            when (val r = safeApiCall { api.getFeed() }) {
                is ApiResult.Ok -> runCatching {
                    val parsed = SupportJsonParsers.parseFeed(r.value?.string().orEmpty())
                    feedCache[key] = CacheEntry(parsed, clockMs())
                    ApiResult.Ok(parsed)
                }.getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed feed response.") }
                is ApiResult.Err -> r
            }
        }
    }

    suspend fun getMyStatus(forceRefresh: Boolean = false): ApiResult<MyStatusInfo> {
        val key = sessionScopeKey()
        if (!forceRefresh) {
            myStatusCache[key]?.takeIf { it.isFresh(clockMs(), CACHE_TTL_MS) }?.let {
                return ApiResult.Ok(it.data)
            }
        }
        return execute { api ->
            when (val r = safeApiCall { api.getMyStatus() }) {
                is ApiResult.Ok -> runCatching {
                    val parsed = SupportJsonParsers.parseMyStatus(r.value?.string().orEmpty())
                    myStatusCache[key] = CacheEntry(parsed, clockMs())
                    ApiResult.Ok(parsed)
                }.getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed status response.") }
                is ApiResult.Err -> r
            }
        }
    }

    suspend fun putMyStatus(
        awayUntil: FieldPatch<Instant> = FieldPatch.Omitted,
        awayNote: FieldPatch<String> = FieldPatch.Omitted,
        notify: NotificationPreferences? = null,
    ): ApiResult<Unit> = execute { api ->
        val body = mutableMapOf<String, Any?>()
        when (awayUntil) {
            FieldPatch.Omitted -> Unit
            FieldPatch.Clear -> body["away_until"] = null
            is FieldPatch.Set -> body["away_until"] = awayUntil.value.toString()
        }
        awayNote.applyToMap(body, "away_note")
        if (notify != null) {
            body["notify"] = mapOf(
                "new_ticket" to mapOf(
                    "enabled" to notify.newTicketEnabled,
                    "project_ids" to notify.newTicketProjectIds,
                ),
                "owner_reply" to notify.ownerReply,
                "assigned" to notify.assigned,
                "mention" to notify.mention,
                "escalation" to notify.escalation,
                "release_warning" to notify.releaseWarning,
                "overdue" to notify.overdue,
                "delivery_failed" to notify.deliveryFailed,
                "alert" to notify.alert,
                "test_build_result" to notify.testBuildResult,
                "issue_alert" to notify.issueAlert,
                "admin_alert" to notify.adminAlert,
            )
        }
        when (val r = safeApiCall { api.putMyStatus(body) }) {
            is ApiResult.Ok -> {
                myStatusCache[sessionScopeKey()]?.dirty = true
                ApiResult.Ok(Unit)
            }
            is ApiResult.Err -> r
        }
    }

    suspend fun getMyPublicName(): ApiResult<PublicNameInfo> = execute { api ->
        when (val r = safeApiCall { api.getMyPublicName() }) {
            is ApiResult.Ok -> runCatching { ApiResult.Ok(SupportJsonParsers.parsePublicName(r.value?.string().orEmpty())) }
                .getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed public name response.") }
            is ApiResult.Err -> r
        }
    }

    suspend fun putMyPublicName(publicName: String?): ApiResult<PublicNameInfo> = execute { api ->
        when (val r = safeApiCall { api.putMyPublicName(mapOf("public_name" to publicName)) }) {
            is ApiResult.Ok -> runCatching { ApiResult.Ok(SupportJsonParsers.parsePublicName(r.value?.string().orEmpty())) }
                .getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed public name response.") }
            is ApiResult.Err -> r
        }
    }

    suspend fun getStaffRoster(forceRefresh: Boolean = false): ApiResult<List<StaffRef>> {
        val key = sessionScopeKey()
        if (!forceRefresh) {
            staffRosterCache[key]?.takeIf { it.isFresh(clockMs(), CACHE_TTL_MS) }?.let {
                return ApiResult.Ok(it.data)
            }
        }
        return execute { api ->
            when (val r = safeApiCall { api.getStaffRoster() }) {
                is ApiResult.Ok -> runCatching {
                    val parsed = SupportJsonParsers.parseStaffRoster(r.value?.string().orEmpty())
                    staffRosterCache[key] = CacheEntry(parsed, clockMs())
                    ApiResult.Ok(parsed)
                }.getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed staff roster.") }
                is ApiResult.Err -> r
            }
        }
    }

    // --- Link Approvals & Reviews ---
    suspend fun listLinkApprovals(status: String = "pending"): ApiResult<List<LinkApprovalItem>> = execute { api ->
        when (val r = safeApiCall { api.listLinkApprovals(mapOf("status" to status)) }) {
            is ApiResult.Ok -> runCatching {
                val arr = JSONObject(r.value?.string().orEmpty()).optJSONArray("items")
                val list = if (arr == null) emptyList() else List(arr.length()) {
                    SupportJsonParsers.parseLinkApproval(arr.getJSONObject(it))
                }
                ApiResult.Ok(list)
            }.getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed approvals.") }
            is ApiResult.Err -> r
        }
    }

    suspend fun decideLinkApproval(id: String, decision: String, reason: String?): ApiResult<Boolean> = execute { api ->
        when (val r = safeApiCall { api.decideLinkApproval(id, reason?.takeIf { it.isNotBlank() }, mapOf("decision" to decision)) }) {
            is ApiResult.Ok -> {
                val replySent = runCatching { JSONObject(r.value?.string().orEmpty()).optBoolean("reply_sent", false) }.getOrDefault(false)
                ApiResult.Ok(replySent)
            }
            is ApiResult.Err -> r
        }
    }

    suspend fun flagMessage(messageId: MessageId, kind: String, note: String?, retract: Boolean): ApiResult<Unit> =
        execute { api ->
            val body = buildMap<String, Any?> {
                put("kind", kind)
                if (!note.isNullOrBlank()) put("note", note)
                put("retract", retract)
            }
            when (val r = safeApiCall { api.flagMessage(messageId.value, body) }) {
                is ApiResult.Ok -> ApiResult.Ok(Unit)
                is ApiResult.Err -> r
            }
        }

    suspend fun listReviews(status: String = "open", source: String? = null): ApiResult<List<ReviewItemInfo>> = execute { api ->
        val q = buildMap {
            put("status", status)
            if (!source.isNullOrBlank()) put("source", source)
        }
        when (val r = safeApiCall { api.listReviews(q) }) {
            is ApiResult.Ok -> runCatching { ApiResult.Ok(SupportJsonParsers.parseReviews(r.value?.string().orEmpty())) }
                .getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed reviews.") }
            is ApiResult.Err -> r
        }
    }

    suspend fun submitReviewVerdict(id: ReviewId, verdict: String, fixNote: String?): ApiResult<Unit> = execute { api ->
        val body = buildMap<String, Any?> {
            put("verdict", verdict)
            if (!fixNote.isNullOrBlank()) put("fix_note", fixNote)
        }
        when (val r = safeApiCall { api.submitReviewVerdict(id.value, body) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    // --- Incidents, Crashes, Issues, Builds ---
    suspend fun listIncidents(status: String? = null, forceRefresh: Boolean = false): ApiResult<List<IncidentInfo>> {
        val key = incidentsCacheKey(status)
        if (!forceRefresh) {
            incidentsCache[key]?.takeIf { it.isFresh(clockMs(), CACHE_TTL_MS) }?.let {
                return ApiResult.Ok(it.data)
            }
        }
        return execute { api ->
            when (val r = safeApiCall { api.listIncidents(status) }) {
                is ApiResult.Ok -> runCatching {
                    val parsed = SupportJsonParsers.parseIncidents(r.value?.string().orEmpty())
                    incidentsCache[key] = CacheEntry(parsed, clockMs())
                    ApiResult.Ok(parsed)
                }.getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed incidents.") }
                is ApiResult.Err -> r
            }
        }
    }

    suspend fun listIncidentCandidates(): ApiResult<List<IncidentCandidateInfo>> = execute { api ->
        when (val r = safeApiCall { api.listIncidentCandidates(emptyMap()) }) {
            is ApiResult.Ok -> runCatching { ApiResult.Ok(SupportJsonParsers.parseIncidentCandidates(r.value?.string().orEmpty())) }
                .getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed candidates.") }
            is ApiResult.Err -> r
        }
    }

    suspend fun dismissIncidentCandidate(id: String): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.dismissIncidentCandidate(id) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun fixIncident(id: IncidentId, version: String?, modId: String?, fixMessage: String?): ApiResult<Unit> =
        execute { api ->
            val body = buildMap<String, Any?> {
                if (!version.isNullOrBlank()) put("version", version)
                if (!modId.isNullOrBlank()) put("mod_id", modId)
                if (!fixMessage.isNullOrBlank()) put("fix_message", fixMessage)
            }
            when (val r = safeApiCall { api.fixIncident(id.value, body) }) {
                is ApiResult.Ok -> ApiResult.Ok(Unit)
                is ApiResult.Err -> r
            }
        }

    suspend fun closeIncident(id: IncidentId): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.updateIncident(id.value, mapOf("status" to "closed")) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun confirmIncidentOverflow(id: IncidentId, reason: String?): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.confirmIncidentOverflow(id.value, reason?.takeIf { it.isNotBlank() }) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun saveIncident(existingId: IncidentId?, body: Map<String, Any?>): ApiResult<Unit> = execute { api ->
        val r = safeApiCall {
            if (existingId == null) api.createIncident(body) else api.updateIncident(existingId.value, body)
        }
        when (r) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun listCrashes(filter: String?, projectId: ProjectId?): ApiResult<List<CrashGroupInfo>> = execute { api ->
        val q = buildMap {
            if (!filter.isNullOrBlank()) put("state", filter)
            if (projectId != null) put("project", projectId.value)
        }
        when (val r = safeApiCall { api.listCrashes(q) }) {
            is ApiResult.Ok -> runCatching { ApiResult.Ok(SupportJsonParsers.parseCrashes(r.value?.string().orEmpty())) }
                .getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed crashes.") }
            is ApiResult.Err -> r
        }
    }

    suspend fun setCrashIgnored(fingerprint: String, ignored: Boolean): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { if (ignored) api.ignoreCrash(fingerprint) else api.unignoreCrash(fingerprint) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun listTrackerIssues(view: String?, query: String?): ApiResult<List<TrackerIssueSummary>> = execute { api ->
        val q = buildMap {
            if (!view.isNullOrBlank()) put("view", view)
            if (!query.isNullOrBlank()) put("q", query.trim())
        }
        when (val r = safeApiCall { api.listTrackerIssues(q) }) {
            is ApiResult.Ok -> runCatching { ApiResult.Ok(SupportJsonParsers.parseTrackerIssues(r.value?.string().orEmpty())) }
                .getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed issues.") }
            is ApiResult.Err -> r
        }
    }

    suspend fun listTrackerViews(): ApiResult<List<SavedTrackerView>> = execute { api ->
        when (val r = safeApiCall { api.listTrackerViews() }) {
            is ApiResult.Ok -> runCatching { ApiResult.Ok(SupportJsonParsers.parseSavedTrackerViews(r.value?.string().orEmpty())) }
                .getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed views.") }
            is ApiResult.Err -> r
        }
    }

    suspend fun listNeedsYou(): ApiResult<List<NeedsYouItem>> = execute { api ->
        when (val r = safeApiCall { api.listNeedsYou() }) {
            is ApiResult.Ok -> runCatching { ApiResult.Ok(SupportJsonParsers.parseNeedsYou(r.value?.string().orEmpty())) }
                .getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed needs-you list.") }
            is ApiResult.Err -> r
        }
    }

    suspend fun markNeedsYouDone(id: String): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.markNeedsYouDone(id) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun previewSendToTickets(issueId: TrackerIssueId, message: String): ApiResult<String> = execute { api ->
        when (val r = safeApiCall { api.previewSendToTickets(issueId.value, mapOf("message" to message)) }) {
            is ApiResult.Ok -> ApiResult.Ok(r.value?.string().orEmpty())
            is ApiResult.Err -> r
        }
    }

    suspend fun sendToTickets(issueId: TrackerIssueId, message: String): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.sendToTickets(issueId.value, mapOf("message" to message)) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun listTestBuilds(state: String?): ApiResult<List<TestBuildInfo>> = execute { api ->
        val q = if (state.isNullOrBlank() || state == "all") emptyMap() else mapOf("state" to state)
        when (val r = safeApiCall { api.listTestBuilds(q) }) {
            is ApiResult.Ok -> runCatching { ApiResult.Ok(SupportJsonParsers.parseTestBuilds(r.value?.string().orEmpty())) }
                .getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed test builds.") }
            is ApiResult.Err -> r
        }
    }

    suspend fun markBuildBad(buildId: String, reason: String): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.updateTestBuild(buildId, mapOf("bad" to true, "reason" to reason)) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    /**
     * Streams SHA-256 without buffering the file in RAM, obtains presigned target from backend,
     * and PUTs exact bytes via the isolated [NetworkClients.signedStorageClient] (zero auth headers).
     */
    suspend fun uploadTestBuild(
        resolver: ContentResolver,
        uri: Uri,
        ticketId: TicketId,
        projectId: ProjectId,
        label: String,
        fileName: String,
        targetVersion: String?,
        onProgress: (Float) -> Unit,
    ): ApiResult<Unit> = withContext(Dispatchers.IO) {
        val (sizeBytes, sha256) = runCatching {
            val md = MessageDigest.getInstance("SHA-256")
            var total = 0L
            resolver.openInputStream(uri)?.use { stream ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    md.update(buf, 0, read)
                    total += read
                }
            } ?: error("Unable to open selected file.")
            total to md.digest().joinToString("") { "%02x".format(it) }
        }.getOrElse {
            return@withContext ApiResult.Err(0, ApiErrorKind.OTHER, null, it.message ?: "Failed to read file.")
        }

        if (sizeBytes > 150L * 1024L * 1024L) {
            return@withContext ApiResult.Err(413, ApiErrorKind.PAYLOAD_TOO_LARGE, "too_big", "Test builds must be 150 MiB or smaller.")
        }

        val createRes = execute { api ->
            val body = buildMap<String, Any?> {
                put("ticket_id", ticketId.value)
                put("project_id", projectId.value)
                put("label", label)
                put("file_name", fileName)
                put("size_bytes", sizeBytes)
                put("sha256", sha256)
                if (!targetVersion.isNullOrBlank()) put("target_version", targetVersion)
            }
            safeApiCall { api.createTestBuild(body) }
        }
        val meta = when (createRes) {
            is ApiResult.Ok -> runCatching { JSONObject(createRes.value?.string().orEmpty()) }.getOrNull()
            is ApiResult.Err -> return@withContext createRes
        } ?: return@withContext ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed upload target response.")

        val uploadUrl = meta.optString("upload_url")
        if (!uploadUrl.startsWith("https://")) {
            return@withContext ApiResult.Err(0, ApiErrorKind.OTHER, null, "Rejected non-HTTPS upload target.")
        }

        val streamBody = object : RequestBody() {
            override fun contentType() = "application/octet-stream".toMediaType()
            override fun contentLength() = sizeBytes
            override fun writeTo(sink: BufferedSink) {
                var written = 0L
                val input: InputStream = resolver.openInputStream(uri) ?: error("File stream unavailable.")
                input.use { stream ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val read = stream.read(buf)
                        if (read <= 0) break
                        sink.write(buf, 0, read)
                        written += read
                        if (sizeBytes > 0) onProgress((written.toFloat() / sizeBytes.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
        }
        val reqBuilder = Request.Builder().url(uploadUrl).put(streamBody)
        meta.optJSONObject("upload_headers")?.let { hdrs ->
            hdrs.keys().forEach { k -> reqBuilder.header(k, hdrs.optString(k)) }
        }

        try {
            clients.signedStorageClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Err(resp.code, ApiErrorKind.SERVER_ERROR, null, "Storage upload failed (${resp.code}).")
                }
            }
            ApiResult.Ok(Unit)
        } catch (t: Throwable) {
            ApiResult.Err(0, ApiErrorKind.NETWORK, null, "Storage upload interrupted: ${t.message ?: "network error"}")
        }
    }

    // --- Macros, Rules, Stats ---
    suspend fun listMacros(forceRefresh: Boolean = false): ApiResult<List<MacroInfo>> {
        val key = sessionScopeKey()
        if (!forceRefresh) {
            macrosCache[key]?.takeIf { it.isFresh(clockMs(), CACHE_TTL_MS) }?.let {
                return ApiResult.Ok(it.data)
            }
        }
        return execute { api ->
            when (val r = safeApiCall { api.listMacros(emptyMap()) }) {
                is ApiResult.Ok -> runCatching {
                    val parsed = SupportJsonParsers.parseMacros(r.value?.string().orEmpty())
                    macrosCache[key] = CacheEntry(parsed, clockMs())
                    ApiResult.Ok(parsed)
                }.getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed macros.") }
                is ApiResult.Err -> r
            }
        }
    }

    suspend fun renderMacro(macroId: MacroId, ticketId: TicketId): ApiResult<String> = execute { api ->
        when (val r = safeApiCall { api.renderMacro(macroId.value, ticketId.value) }) {
            is ApiResult.Ok -> {
                val raw = r.value?.string().orEmpty()
                val text = runCatching { JSONObject(raw).optString("content", JSONObject(raw).optString("body")) }.getOrNull() ?: raw
                ApiResult.Ok(text)
            }
            is ApiResult.Err -> r
        }
    }

    suspend fun saveMacro(existingId: MacroId?, body: Map<String, Any?>): ApiResult<Unit> = execute { api ->
        val r = safeApiCall {
            if (existingId == null) api.createMacro(body) else api.updateMacro(existingId.value, body)
        }
        when (r) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun deleteMacro(id: MacroId): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.deleteMacro(id.value) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun listRules(): ApiResult<List<RuleInfo>> = execute { api ->
        when (val r = safeApiCall { api.listRules() }) {
            is ApiResult.Ok -> runCatching { ApiResult.Ok(SupportJsonParsers.parseRules(r.value?.string().orEmpty())) }
                .getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed rules.") }
            is ApiResult.Err -> r
        }
    }

    suspend fun saveRule(existingId: RuleId?, body: Map<String, Any?>): ApiResult<Unit> = execute { api ->
        val r = safeApiCall {
            if (existingId == null) api.createRule(body) else api.updateRule(existingId.value, body)
        }
        when (r) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun testRule(body: Map<String, Any?>, days: Int): ApiResult<RuleTestResult> = execute { api ->
        when (val r = safeApiCall { api.testRule(body) }) {
            is ApiResult.Ok -> runCatching { ApiResult.Ok(SupportJsonParsers.parseRuleTestResult(r.value?.string().orEmpty(), days)) }
                .getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed rule test result.") }
            is ApiResult.Err -> r
        }
    }

    suspend fun getStats(
        days: Int,
        projectId: ProjectId? = null,
        category: String? = null,
        forceRefresh: Boolean = false,
    ): ApiResult<SupportStatsInfo> {
        val cacheKey = statsCacheKey(days, projectId, category)
        if (!forceRefresh) {
            statsCache[cacheKey]?.takeIf { it.isFresh(clockMs(), CACHE_TTL_MS) }?.let {
                return ApiResult.Ok(it.data)
            }
        }
        return execute { api ->
            val now = Instant.now()
            val from = now.minusSeconds(days.toLong() * 86_400L)
            val q = buildMap {
                put("from", from.toString())
                put("to", now.toString())
                if (projectId != null) put("project_id", projectId.value)
                if (!category.isNullOrBlank()) put("category", category)
            }
            when (val r = safeApiCall { api.getStats(q) }) {
                is ApiResult.Ok -> runCatching {
                    val parsed = SupportJsonParsers.parseStats(r.value?.string().orEmpty(), "Last $days days (UTC)")
                    statsCache[cacheKey] = CacheEntry(parsed, clockMs())
                    ApiResult.Ok(parsed)
                }.getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed statistics.") }
                is ApiResult.Err -> r
            }
        }
    }

    // --- 8 Settings Destinations ---
    suspend fun getRawJson(call: suspend (PolyfrostApiService) -> retrofit2.Response<okhttp3.ResponseBody>): ApiResult<String> =
        execute { api ->
            when (val r = safeApiCall { call(api) }) {
                is ApiResult.Ok -> ApiResult.Ok(r.value?.string().orEmpty())
                is ApiResult.Err -> r
            }
        }

    suspend fun putAgentSettings(patch: Map<String, Any?>, reason: String?): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.putAgentSettings(reason?.takeIf { it.isNotBlank() }, patch) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun patchWaits(patch: Map<String, Any?>, reason: String?): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.patchWaits(reason?.takeIf { it.isNotBlank() }, patch) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun listProjects(): ApiResult<List<ProjectConfigInfo>> = execute { api ->
        when (val r = safeApiCall { api.listProjects() }) {
            is ApiResult.Ok -> runCatching { ApiResult.Ok(SupportJsonParsers.parseProjects(r.value?.string().orEmpty())) }
                .getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed projects.") }
            is ApiResult.Err -> r
        }
    }

    suspend fun listKbArticles(): ApiResult<List<KbArticleInfo>> = execute { api ->
        when (val r = safeApiCall { api.listKbArticles(emptyMap()) }) {
            is ApiResult.Ok -> runCatching { ApiResult.Ok(SupportJsonParsers.parseKbArticles(r.value?.string().orEmpty())) }
                .getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed articles.") }
            is ApiResult.Err -> r
        }
    }

    suspend fun syncKb(): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.syncKb() }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun listReleaseNotes(projectId: ProjectId? = null): ApiResult<List<ReleaseNoteInfo>> = execute { api ->
        val q = if (projectId != null) mapOf("project_id" to projectId.value) else emptyMap()
        when (val r = safeApiCall { api.listReleaseNotes(q) }) {
            is ApiResult.Ok -> runCatching { ApiResult.Ok(SupportJsonParsers.parseReleaseNotes(r.value?.string().orEmpty())) }
                .getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed release notes.") }
            is ApiResult.Err -> r
        }
    }

    suspend fun getSettingsHistory(keyFilter: String? = null): ApiResult<List<SettingsHistoryEntry>> = execute { api ->
        val q = if (!keyFilter.isNullOrBlank()) mapOf("key" to keyFilter.trim()) else emptyMap()
        when (val r = safeApiCall { api.getSettingsHistory(q) }) {
            is ApiResult.Ok -> runCatching { ApiResult.Ok(SupportJsonParsers.parseSettingsHistory(r.value?.string().orEmpty())) }
                .getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed settings history.") }
            is ApiResult.Err -> r
        }
    }

    suspend fun listOAuthGrants(): ApiResult<List<OAuthGrantInfo>> = execute { api ->
        when (val r = safeApiCall { api.listOAuthGrants() }) {
            is ApiResult.Ok -> runCatching { ApiResult.Ok(SupportJsonParsers.parseOAuthGrants(r.value?.string().orEmpty())) }
                .getOrElse { ApiResult.Err(0, ApiErrorKind.MALFORMED, null, "Malformed connected clients.") }
            is ApiResult.Err -> r
        }
    }

    suspend fun revokeOAuthGrant(id: String): ApiResult<Unit> = execute { api ->
        when (val r = safeApiCall { api.revokeOAuthGrant(id) }) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> r
        }
    }

    suspend fun updateOAuthGrantAreas(id: String, areas: List<String>, readOnly: Boolean): ApiResult<Unit> =
        execute { api ->
            when (val r = safeApiCall { api.updateOAuthGrant(id, mapOf("areas" to areas, "read_only" to readOnly)) }) {
                is ApiResult.Ok -> ApiResult.Ok(Unit)
                is ApiResult.Err -> r
            }
        }
}
