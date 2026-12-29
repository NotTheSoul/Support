package dev.soul.support.core.model

import java.time.Instant

enum class TicketStatus(val wire: String, val label: String) {
    OPEN("open", "Open"),
    PENDING("pending", "Pending"),
    ON_HOLD("on_hold", "On hold"),
    RESOLVED("resolved", "Resolved"),
    CLOSED("closed", "Closed"),
    UNKNOWN("unknown", "Unknown");

    companion object {
        fun fromWire(value: String?): TicketStatus = entries.firstOrNull { it.wire == value } ?: UNKNOWN
    }
}

enum class TicketOwnership(val wire: String, val label: String) {
    UP_FOR_GRABS("up_for_grabs", "Up for grabs"),
    AGENT("agent", "Frost"),
    CLAIMED("claimed", "Claimed"),
    ASSIGNED("assigned", "Assigned"),
    STALE("stale", "Stale"),
    UNKNOWN("unknown", "Unknown");

    companion object {
        fun fromWire(value: String?): TicketOwnership = entries.firstOrNull { it.wire == value } ?: UNKNOWN
    }
}

enum class SupportChannel(val wire: String, val label: String) {
    DISCORD("discord", "Discord"),
    INGAME("ingame", "In game"),
    LAUNCHER("launcher", "Launcher"),
    PANEL("panel", "Panel"),
    UNKNOWN("unknown", "Unknown");

    companion object {
        fun fromWire(value: String?): SupportChannel = entries.firstOrNull { it.wire == value } ?: UNKNOWN
    }
}

enum class AuthorKind(val wire: String) {
    CONTACT("contact"),
    STAFF("staff"),
    AGENT("agent"),
    SYSTEM("system"),
    AUTO("auto"),
    UNKNOWN("unknown");

    companion object {
        fun fromWire(value: String?): AuthorKind = when (value?.trim()?.lowercase()) {
            "contact", "player", "user" -> CONTACT
            "staff", "admin", "moderator", "helper" -> STAFF
            "agent", "frost", "ai" -> AGENT
            "system" -> SYSTEM
            "auto", "auto_reply", "autoreply", "rule", "bot" -> AUTO
            else -> UNKNOWN
        }
    }
}

enum class ResolutionOutcome(
    val wire: String,
    val label: String,
    val description: String,
    val manualAllowed: Boolean = true,
    val requiresDetail: Boolean = false,
    val requiresFiledIssue: Boolean = false,
) {
    FIXED("fixed", "Fixed", "The problem is gone"),
    ANSWERED("answered", "Answered", "A question was answered"),
    USER_ERROR("user_error", "User error", "Resolved by clarifying usage"),
    THIRD_PARTY_MOD("third_party_mod", "Third-party mod", "Specify the mod name", requiresDetail = true),
    PLAYER_SETUP("player_setup", "Player setup", "Device, Java, or network setup"),
    UNSUPPORTED("unsupported", "Unsupported", "Outside supported configurations"),
    SELF_RESOLVED("self_resolved", "Self-resolved", "Player fixed it on their own"),
    BUG_FILED("bug_filed", "Bug filed", "Requires a filed linked issue", requiresFiledIssue = true),
    NO_REPLY("no_reply", "No reply", "No response from the player"),
    WONT_FIX("wont_fix", "Won’t fix", "Intended or declined change"),
    NOT_SUPPORT("not_support", "Not support", "Outside the support queue"),
    SPAM("spam", "Spam", "Abusive or spam ticket"),
    DUPLICATE("duplicate", "Duplicate", "Applied automatically when merging", manualAllowed = false),
    KNOWN_ISSUE("known_issue", "Known issue", "Applied by an incident fix", manualAllowed = false);

    companion object {
        fun fromWire(value: String?): ResolutionOutcome? = entries.firstOrNull { it.wire == value }
        fun manualChoices(): List<ResolutionOutcome> = entries.filter { it.manualAllowed }
        fun suggestedChoices(): List<ResolutionOutcome> =
            entries.filter { it.manualAllowed && it != NO_REPLY && it != SPAM }
    }
}

enum class DiagnosticRequestKind(val wire: String, val label: String) {
    LATEST_LOG("latest_log", "Latest log"),
    CRASH_REPORT("crash_report", "Crash report"),
    LAUNCHER_LOG("launcher_log", "Launcher log"),
    HS_ERR("hs_err", "JVM error log (hs_err)"),
    SPARK_PROFILE("spark_profile", "Spark profile"),
    SCREENSHOT("screenshot", "Screenshot"),
    MOD_LIST("mod_list", "Mod list");

    companion object {
        fun fromWire(value: String?): DiagnosticRequestKind? = entries.firstOrNull { it.wire == value }
    }
}

enum class ComposerAudience(val label: String, val buttonLabel: String) {
    REPLY("Reply", "Send reply"),
    NOTE("Note", "Save note"),
    WHISPER("Whisper", "Whisper"),
}

enum class QueueView(val label: String) {
    UP_FOR_GRABS("Up for grabs"),
    MINE("Mine"),
    LIVE("Live"),
    REVIEW("Review"),
    WATCHING("Watching"),
    ESCALATED("Escalated"),
    OPEN("Open"),
    PENDING("Pending"),
    ON_HOLD("On hold"),
    RESOLVED("Resolved"),
    ALL("All"),
}

data class TicketFilter(
    val view: QueueView = QueueView.UP_FOR_GRABS,
    val query: String = "",
    val category: String? = null,
    val projectId: ProjectId? = null,
    val incidentId: IncidentId? = null,
    val assigneeId: StaffId? = null,
    val ownershipOverride: TicketOwnership? = null,
    val source: SupportChannel? = null,
    val tag: String? = null,
    val language: String? = null,
    val liveFilter: String? = null, // "working" | "paused" | "draft"
) {
    val activeCount: Int
        get() = listOfNotNull(
            category, projectId, incidentId, assigneeId, ownershipOverride, source, tag, language,
        ).size + if (query.isNotBlank()) 1 else 0
}

data class StaffRef(
    val id: StaffId,
    val name: String,
    val awayUntil: Instant? = null,
    val awayNote: String? = null,
    val claims: Int = 0,
    val maxClaims: Int = 10,
    val online: Boolean? = null,
)

data class HandoverRequestInfo(
    val id: Long,
    val requesterId: StaffId,
    val requesterName: String,
    val createdAt: Instant,
)

data class SnoozeReleaseInfo(
    val projectId: String,
    val modId: String? = null,
    val version: String,
)

data class TicketSummary(
    val id: TicketId,
    val number: DisplayNumber,
    val subject: String,
    val status: TicketStatus,
    val category: String?,
    val source: SupportChannel,
    val ownership: TicketOwnership,
    val assigneeId: StaffId?,
    val assigneeName: String?,
    val assignedByName: String?,
    val contactId: ContactId,
    val contactName: String?,
    val priority: Int,
    val tags: List<String>,
    val language: String?,
    val projectIds: List<ProjectId>,
    val incidentId: IncidentId?,
    val resolution: ResolutionOutcome?,
    val resolutionDetail: String?,
    val suggestedResolution: ResolutionOutcome?,
    val escalatedAt: Instant?,
    val escalatedTo: StaffRef?,
    val handoverRequests: List<HandoverRequestInfo>,
    val snoozedUntil: Instant?,
    val snoozeRelease: SnoozeReleaseInfo?,
    val agentPausedUntil: Instant?,
    val agentPausedByName: String?,
    val upForGrabsSince: Instant?,
    val releasesAt: Instant?,
    val unread: Boolean,
    val unreachable: Boolean,
    val solving: Boolean,
    val playerSaysSolved: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
    val agentStep: String? = null,
    val hasDraftReady: Boolean = false,
    val agentTyping: Boolean = false,
    val contactMinecraftUuid: String? = null,
    val contactLinked: Boolean = false,
    val typingActors: List<String> = emptyList(),
)

private val HEX_32_REGEX = Regex("^[0-9a-fA-F]{32}$")

/**
 * Normalizes a Minecraft UUID (dashed or undashed) and returns a Cloudflare-cached
 * Crafatar 2D head avatar URL with overlay layer, or null if invalid/missing.
 */
fun minecraftHeadUrl(uuid: String?, sizePx: Int = 64): String? {
    val clean = uuid?.trim()?.replace("-", "") ?: return null
    if (!HEX_32_REGEX.matches(clean)) return null
    val clamped = sizePx.coerceIn(16, 256)
    return "https://crafatar.com/avatars/${clean.lowercase()}?size=$clamped&overlay"
}

/**
 * Evaluates effective unread state purely from local read history and server metadata.
 * - If the ticket has never been read locally, honor the backend's unread flag.
 * - If the user already read the ticket through [lastReadAtMs], only mark it unread again
 *   when [ticketUpdatedAtMs] advances strictly past [lastReadAtMs].
 */
fun isTicketEffectivelyUnread(
    backendUnread: Boolean,
    ticketUpdatedAtMs: Long,
    lastReadAtMs: Long?,
): Boolean = when {
    lastReadAtMs == null -> backendUnread
    ticketUpdatedAtMs > lastReadAtMs -> true
    else -> false
}

/**
 * Latest server-side timestamp observed while reading a ticket detail, avoiding local
 * device clock skew suppressing future server messages.
 */
fun ticketReadThroughEpochMs(detail: TicketDetail): Long {
    val updated = detail.summary.updatedAt.toEpochMilli()
    val latestMsg = detail.messages.maxOfOrNull { it.createdAt.toEpochMilli() } ?: 0L
    return maxOf(updated, latestMsg)
}

data class AttachmentInfo(
    val id: AttachmentId,
    val fileName: String,
    val contentType: String,
    val sizeBytes: Long,
    val state: String? = null,
    val redactionCount: Int = 0,
)

data class TicketMessage(
    val id: MessageId,
    val ticketId: TicketId,
    val authorKind: AuthorKind,
    val authorUserId: StaffId?,
    val authorName: String?,
    val authorAccountName: String?,
    val channel: SupportChannel,
    val content: String,
    val internal: Boolean,
    val toAgent: Boolean,
    val delivery: String,
    val draftState: String?,
    val draftActionsJson: String?,
    val awaitingChoice: Boolean,
    val offersFix: Boolean,
    val onDiscord: Boolean,
    val attachmentIds: List<AttachmentId>,
    val createdAt: Instant,
    val queuedAt: Instant?,
    val editedAt: Instant?,
    val deletedAt: Instant?,
    val flagged: String?,
    val mergedIntoId: TicketId?,
)

data class TicketEventItem(
    val id: String,
    val kind: String,
    val summary: String,
    val actorName: String?,
    val createdAt: Instant,
    val dataJson: String? = null,
)

data class DiagnosticRequestItem(
    val id: RequestId,
    val kind: DiagnosticRequestKind,
    val status: String,
    val createdAt: Instant,
    val fulfilledAt: Instant?,
)

data class LinkApprovalItem(
    val id: String,
    val ticketId: TicketId?,
    val ticketNumber: DisplayNumber?,
    val host: String,
    val fullUrl: String,
    val label: String?,
    val contextPreview: String?,
    val status: String,
    val expiresAt: Instant?,
    val isSharedHost: Boolean = false,
)

data class TrackedIssueItem(
    val key: String,
    val title: String,
    val state: String,
    val resolution: String?,
    val resolutionDetail: String?,
    val linkedIssueRef: String?,
    val releaseVersion: String?,
)

data class FindingItem(
    val id: String,
    val title: String,
    val summary: String,
)

data class LinkedIssueInfo(
    val id: TrackerIssueId,
    val repo: String,
    val number: Long,
    val title: String,
    val state: String,
    val isDraft: Boolean = false,
    val isGone: Boolean = false,
)

data class ReleaseWatchInfo(
    val id: String,
    val projectId: ProjectId,
    val projectName: String?,
    val modId: String?,
    val version: String,
    val message: String?,
    val firedAt: Instant?,
)

data class ContactContextInfo(
    val id: ContactId,
    val displayName: String,
    val minecraftUuid: String?,
    val discordUserId: DiscordSnowflake?,
    val discordName: String?,
    val linked: Boolean,
    val blockedUntil: Instant?,
    val blockedReason: String?,
    val platform: String?,
    val launcherVersion: String?,
    val clientInfoSummary: String?,
    val screeningFlags: List<ScreeningFlagItem> = emptyList(),
)

data class ScreeningFlagItem(
    val eventId: String,
    val kind: String,
    val reason: String,
    val createdAt: Instant,
)

data class TicketDetail(
    val summary: TicketSummary,
    val access: TicketAccessFlags,
    val messages: List<TicketMessage>,
    val events: List<TicketEventItem>,
    val attachments: List<AttachmentInfo>,
    val requests: List<DiagnosticRequestItem>,
    val approvals: List<LinkApprovalItem>,
    val trackedIssues: List<TrackedIssueItem>,
    val findings: List<FindingItem>,
    val linkedIssues: List<LinkedIssueInfo>,
    val releaseWatches: List<ReleaseWatchInfo>,
    val contact: ContactContextInfo?,
    val watching: Boolean,
    val personaName: String = "Frost",
)

data class FeedEntry(
    val key: String,
    val kind: String, // "ticket" | "alert"
    val ticketId: TicketId?,
    val ticketNumber: DisplayNumber?,
    val title: String,
    val subtitle: String,
    val reason: String,
    val overdue: Boolean,
    val createdAt: Instant,
    val approvalId: String? = null,
    val issueId: TrackerIssueId? = null,
    val incidentId: IncidentId? = null,
)

data class NotificationPreferences(
    val newTicketEnabled: Boolean = false,
    val newTicketProjectIds: List<String> = emptyList(),
    val ownerReply: Boolean = true,
    val assigned: Boolean = true,
    val mention: Boolean = true,
    val escalation: Boolean = true,
    val releaseWarning: Boolean = true,
    val overdue: Boolean = true,
    val deliveryFailed: Boolean = true,
    val alert: Boolean = true,
    val testBuildResult: Boolean = true,
    val issueAlert: Boolean = true,
    val adminAlert: Boolean = false,
)

data class MyStatusInfo(
    val userId: StaffId,
    val maxClaims: Int,
    val claims: Int,
    val awayUntil: Instant?,
    val awayNote: String?,
    val notify: NotificationPreferences,
    val webPushConfigured: Boolean,
    val webPushSubscriptions: Int,
)

data class PublicNameInfo(
    val accountName: String,
    val publicName: String?,
    val shownName: String,
)

data class StagedDraft(
    val text: String = "",
    val macroId: MacroId? = null,
    val stagedImages: List<StagedImage> = emptyList(),
    val revision: Long = 0L,
)

data class StagedImage(
    val localId: String,
    val fileName: String,
    val sizeBytes: Long,
    val contentType: String,
    val uploadedId: AttachmentId? = null,
    val uploading: Boolean = false,
    val error: String? = null,
)

data class SendAndResolvePending(
    val ticketId: TicketId,
    val messageId: MessageId?,
    val resolution: ResolutionOutcome,
    val resolutionDetail: String?,
    val errorMessage: String,
)

data class IncidentInfo(
    val id: IncidentId,
    val title: String,
    val status: String, // active | fixed | closed
    val projectId: ProjectId?,
    val projectName: String?,
    val categories: List<String>,
    val keywords: List<String>,
    val logSignatures: List<String>,
    val logMods: List<String>,
    val publicMessage: String?,
    val statusUrl: String?,
    val outage: Boolean,
    val banner: Boolean,
    val ticketCount: Int,
    val overflowPending: Boolean = false,
)

data class IncidentCandidateInfo(
    val id: String,
    val title: String,
    val projectName: String?,
    val similarCount: Int,
)

data class CrashGroupInfo(
    val fingerprint: String,
    val exceptionTitle: String,
    val location: String,
    val count: Int,
    val version: String?,
    val projectId: ProjectId?,
    val linkedIssueRef: String?,
    val ignored: Boolean,
    val sampleTicketIds: List<TicketId> = emptyList(),
)

data class TrackerIssueSummary(
    val id: TrackerIssueId,
    val repo: String,
    val number: Long,
    val title: String,
    val state: String,
    val severity: String?,
    val priority: String?,
    val score: Double?,
    val ticketCount: Int,
    val pinned: Boolean = false,
    val regression: Boolean = false,
    val repro: String? = null,
    val workaround: String? = null,
    val workaroundApproved: Boolean = false,
)

data class SavedTrackerView(
    val slug: String,
    val name: String,
    val sort: String?,
)

data class TestBuildInfo(
    val id: BuildId,
    val ticketId: TicketId?,
    val ticketNumber: DisplayNumber?,
    val projectId: ProjectId,
    val projectName: String?,
    val label: String,
    val fileName: String,
    val state: String,
    val targetVersion: String?,
    val playerOutcome: String?,
    val badReason: String?,
    val expiresAt: Instant?,
    val sentAt: Instant?,
)

data class ReviewItemInfo(
    val id: ReviewId,
    val ticketId: TicketId,
    val ticketNumber: DisplayNumber?,
    val source: String,
    val status: String,
    val messagePreview: String,
    val verdict: String?,
    val reviewerNote: String?,
    val flaggedBy: String?,
    val category: String?,
    val persona: String?,
    val model: String?,
    val promptVersion: String?,
)

data class MacroInfo(
    val id: MacroId,
    val name: String,
    val body: String,
    val triage: Boolean,
    val requestKinds: List<DiagnosticRequestKind>,
    val tags: List<String>,
    val resolution: ResolutionOutcome?,
    val description: String? = null,
)

data class RuleInfo(
    val id: RuleId,
    val name: String,
    val enabled: Boolean,
    val autoReply: Boolean,
    val firstMessageOnly: Boolean,
    val categories: List<String>,
    val keywords: List<String>,
    val logSignatures: List<String>,
    val logMods: List<String>,
    val macroId: MacroId?,
    val macroName: String?,
)

data class RuleTestResult(
    val checked: Int,
    val matched: Int,
    val days: Int,
    val staffSent: Int?,
    val missed: Int?,
    val sampleSummaries: List<String>,
)

data class SupportStatsInfo(
    val windowLabel: String,
    val totalCreated: Int?,
    val openCount: Int?,
    val medianFirstReplyMinutes: Int?,
    val medianResolutionMinutes: Int?,
    val dailyCreated: List<Pair<String, Int>>,
    val categoryBreakdown: List<Pair<String, Int>>,
    val projectBreakdown: List<Pair<String, Int>>,
    val agentCostLabel: String?,
)

data class ProjectConfigInfo(
    val id: ProjectId,
    val name: String,
    val githubRepo: String?,
    val releaseSource: String,
    val modIds: List<String>,
    val maintainerIds: List<StaffId>,
)

data class KbArticleInfo(
    val id: String,
    val title: String,
    val source: String,
    val confirmed: Boolean,
    val excluded: Boolean,
    val updatedAt: Instant?,
)

data class ReleaseNoteInfo(
    val id: String,
    val projectName: String,
    val tag: String,
    val body: String,
    val publishedAt: Instant?,
)

data class SettingsHistoryEntry(
    val id: String,
    val key: String,
    val actorName: String,
    val beforeValue: String?,
    val afterValue: String?,
    val reason: String?,
    val createdAt: Instant,
)

data class ExportJobInfo(
    val id: String,
    val status: String, // running | ready | failed | expired
    val reason: String,
    val createdAt: Instant,
    val expiresAt: Instant?,
    val downloadUrl: String?,
)

data class OAuthGrantInfo(
    val id: String,
    val clientName: String,
    val scope: String,
    val readOnly: Boolean,
    val areas: List<String>,
    val createdAt: Instant,
    val lastUsedAt: Instant?,
)

data class NeedsYouItem(
    val id: String,
    val title: String,
    val kind: String,
    val detail: String,
    val issueId: TrackerIssueId? = null,
)
