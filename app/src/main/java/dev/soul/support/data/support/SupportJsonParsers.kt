package dev.soul.support.data.support

import dev.soul.support.core.model.AttachmentId
import dev.soul.support.core.model.AttachmentInfo
import dev.soul.support.core.model.AuthorKind
import dev.soul.support.core.model.BuildId
import dev.soul.support.core.model.ContactContextInfo
import dev.soul.support.core.model.ContactId
import dev.soul.support.core.model.CrashGroupInfo
import dev.soul.support.core.model.DiagnosticRequestItem
import dev.soul.support.core.model.DiagnosticRequestKind
import dev.soul.support.core.model.DiscordSnowflake
import dev.soul.support.core.model.DisplayNumber
import dev.soul.support.core.model.ExportJobInfo
import dev.soul.support.core.model.FeedEntry
import dev.soul.support.core.model.FindingItem
import dev.soul.support.core.model.HandoverRequestInfo
import dev.soul.support.core.model.IncidentCandidateInfo
import dev.soul.support.core.model.IncidentId
import dev.soul.support.core.model.IncidentInfo
import dev.soul.support.core.model.KbArticleInfo
import dev.soul.support.core.model.LinkApprovalItem
import dev.soul.support.core.model.LinkedIssueInfo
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
import dev.soul.support.core.model.ReleaseNoteInfo
import dev.soul.support.core.model.ReleaseWatchInfo
import dev.soul.support.core.model.RequestId
import dev.soul.support.core.model.ResolutionOutcome
import dev.soul.support.core.model.ReviewId
import dev.soul.support.core.model.ReviewItemInfo
import dev.soul.support.core.model.RuleId
import dev.soul.support.core.model.RuleInfo
import dev.soul.support.core.model.RuleTestResult
import dev.soul.support.core.model.SavedTrackerView
import dev.soul.support.core.model.ScreeningFlagItem
import dev.soul.support.core.model.SettingsHistoryEntry
import dev.soul.support.core.model.SnoozeReleaseInfo
import dev.soul.support.core.model.StaffId
import dev.soul.support.core.model.StaffRef
import dev.soul.support.core.model.SupportChannel
import dev.soul.support.core.model.SupportStatsInfo
import dev.soul.support.core.model.TestBuildInfo
import dev.soul.support.core.model.TicketAccessFlags
import dev.soul.support.core.model.TicketDetail
import dev.soul.support.core.model.TicketEventItem
import dev.soul.support.core.model.TicketId
import dev.soul.support.core.model.TicketMessage
import dev.soul.support.core.model.TicketOwnership
import dev.soul.support.core.model.TicketStatus
import dev.soul.support.core.model.TicketSummary
import dev.soul.support.core.model.TrackedIssueItem
import dev.soul.support.core.model.TrackerIssueId
import dev.soul.support.core.model.TrackerIssueSummary
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.OffsetDateTime

object SupportJsonParsers {
    private fun JSONObject.optInstant(key: String): Instant? {
        val s = optString(key).takeIf { it.isNotBlank() && it != "null" } ?: return null
        return runCatching { OffsetDateTime.parse(s).toInstant() }
            .recoverCatching { Instant.parse(s) }
            .getOrNull()
    }

    private fun JSONObject.optCleanString(key: String): String? {
        if (isNull(key)) return null
        val s = optString(key)
        return s.takeIf { it.isNotBlank() && it != "null" }
    }

    private fun JSONArray?.strings(): List<String> {
        if (this == null) return emptyList()
        return List(length()) { optString(it) }.filter { it.isNotBlank() }
    }

    fun parseTicketSummary(o: JSONObject): TicketSummary {
        val escalatedToObj = o.optJSONObject("escalated_to")
        val snoozeRelObj = o.optJSONObject("snooze_release")
        val handoversArr = o.optJSONArray("handover_requests")
        val handovers = if (handoversArr == null) emptyList() else List(handoversArr.length()) { i ->
            val h = handoversArr.getJSONObject(i)
            HandoverRequestInfo(
                id = h.optLong("id"),
                requesterId = StaffId(h.optInt("requester_id", h.optInt("from_user_id"))),
                requesterName = h.optCleanString("requester_name") ?: h.optCleanString("from_name") ?: "Staff",
                createdAt = h.optInstant("created_at") ?: Instant.EPOCH,
            )
        }
        val contactObj = o.optJSONObject("contact")
        val userObj = o.optJSONObject("user")
        val mcObj = o.optJSONObject("minecraft")
        val agentObj = o.optJSONObject("agent")
        val mcUuid = o.optCleanString("contact_minecraft_uuid")
            ?: o.optCleanString("minecraft_uuid")
            ?: o.optCleanString("mc_uuid")
            ?: o.optCleanString("contact_uuid")
            ?: o.optCleanString("player_uuid")
            ?: contactObj?.optCleanString("minecraft_uuid")
            ?: contactObj?.optCleanString("mc_uuid")
            ?: userObj?.optCleanString("minecraft_uuid")
            ?: mcObj?.optCleanString("uuid")
        val isLinked = mcUuid != null ||
            o.optBoolean("contact_linked", false) ||
            o.optBoolean("linked", false) ||
            contactObj?.optBoolean("linked", false) == true
        val resolvedAgentStep = o.optCleanString("agent_step")
            ?: o.optCleanString("frost_step")
            ?: o.optCleanString("agent_status")
            ?: agentObj?.optCleanString("step")
            ?: agentObj?.optCleanString("status")
        val resolvedAgentTyping = o.optBoolean("agent_typing", false) ||
            o.optBoolean("is_agent_typing", false) ||
            o.optBoolean("agent_running", false) ||
            o.optBoolean("typing", false) ||
            agentObj?.optBoolean("typing", false) == true ||
            agentObj?.optBoolean("running", false) == true
        val typingActors = (o.optJSONArray("typing_users")
            ?: o.optJSONArray("typing_staff")
            ?: o.optJSONArray("typing_actors")).strings()

        return TicketSummary(
            id = TicketId(o.getString("id")),
            number = DisplayNumber(o.optLong("number")),
            subject = o.optCleanString("subject") ?: "Untitled ticket",
            status = TicketStatus.fromWire(o.optCleanString("status")),
            category = o.optCleanString("category"),
            source = SupportChannel.fromWire(o.optCleanString("source")),
            ownership = TicketOwnership.fromWire(o.optCleanString("ownership")),
            assigneeId = if (o.isNull("assignee_id")) null else o.optInt("assignee_id").takeIf { o.has("assignee_id") }?.let { StaffId(it) },
            assigneeName = o.optCleanString("assignee_name")
                ?: o.optCleanString("owner_name")
                ?: o.optCleanString("claimed_by_name")
                ?: o.optCleanString("handled_by_name"),
            assignedByName = o.optCleanString("assigned_by_name"),
            contactId = ContactId(o.optCleanString("contact_id") ?: contactObj?.optCleanString("id") ?: ""),
            contactName = o.optCleanString("contact_name") ?: contactObj?.optCleanString("display_name") ?: userObj?.optCleanString("name"),
            priority = o.optInt("priority", 0),
            tags = o.optJSONArray("tags").strings(),
            language = o.optCleanString("language"),
            projectIds = o.optJSONArray("project_ids").strings().map { ProjectId(it) },
            incidentId = o.optCleanString("incident_id")?.let { IncidentId(it) },
            resolution = ResolutionOutcome.fromWire(o.optCleanString("resolution")),
            resolutionDetail = o.optCleanString("resolution_detail"),
            suggestedResolution = ResolutionOutcome.fromWire(o.optCleanString("suggested_resolution")),
            escalatedAt = o.optInstant("escalated_at"),
            escalatedTo = escalatedToObj?.let {
                StaffRef(id = StaffId(it.optInt("id")), name = it.optCleanString("name") ?: "Maintainer")
            },
            handoverRequests = handovers,
            snoozedUntil = o.optInstant("snoozed_until"),
            snoozeRelease = snoozeRelObj?.let {
                SnoozeReleaseInfo(
                    projectId = it.optString("project_id"),
                    modId = it.optCleanString("mod_id"),
                    version = it.optString("version"),
                )
            },
            agentPausedUntil = o.optInstant("agent_paused_until"),
            agentPausedByName = o.optCleanString("agent_paused_by_name"),
            upForGrabsSince = o.optInstant("up_for_grabs_since"),
            releasesAt = o.optInstant("releases_at"),
            unread = o.optBoolean("unread", false),
            unreachable = o.optBoolean("unreachable", false),
            solving = o.optBoolean("solving", false),
            playerSaysSolved = o.optBoolean("player_says_solved", false),
            createdAt = o.optInstant("created_at") ?: Instant.EPOCH,
            updatedAt = o.optInstant("updated_at") ?: Instant.EPOCH,
            agentStep = resolvedAgentStep,
            hasDraftReady = o.optBoolean("draft_ready", false),
            agentTyping = resolvedAgentTyping,
            contactMinecraftUuid = mcUuid,
            contactLinked = isLinked,
            typingActors = typingActors,
        )
    }

    data class TicketPage(val items: List<TicketSummary>, val nextCursor: String?, val incidentHidden: Int)

    fun parseTicketPage(raw: String): TicketPage {
        val o = JSONObject(raw)
        val arr = o.optJSONArray("items") ?: JSONArray()
        val items = List(arr.length()) { parseTicketSummary(arr.getJSONObject(it)) }
        val next = o.optCleanString("next")
        val hidden = o.optInt("incident_hidden", 0)
        return TicketPage(items, next, hidden)
    }

    fun parseTicketDetail(raw: String): TicketDetail {
        val o = JSONObject(raw)
        val summaryObj = o.optJSONObject("ticket") ?: o
        val summary = parseTicketSummary(summaryObj)
        val viewObj = o.optJSONObject("view")
        val access = TicketAccessFlags(
            fullView = viewObj?.optBoolean("full_view", true) ?: true,
            manage = o.optBoolean("can_manage", viewObj?.optBoolean("manage", false) ?: false),
            maintainer = viewObj?.optBoolean("maintainer", false) ?: false,
        )
        val personaName = o.optCleanString("persona") ?: o.optCleanString("persona_name") ?: "Frost"
        val userObj = o.optJSONObject("user")
        val cObjEarly = o.optJSONObject("contact")
        val resolvedPlayerName = cObjEarly?.optCleanString("display_name")
            ?: summary.contactName
            ?: userObj?.optCleanString("name")
            ?: userObj?.optCleanString("username")
        val patchedSummary = if (summary.contactName == null && resolvedPlayerName != null) {
            summary.copy(contactName = resolvedPlayerName)
        } else {
            summary
        }
        val msgsArr = o.optJSONArray("messages") ?: JSONArray()
        val messages = List(msgsArr.length()) { i ->
            val parsed = parseMessage(msgsArr.getJSONObject(i))
            if (
                parsed.authorKind == AuthorKind.CONTACT &&
                (parsed.authorName.isNullOrBlank() || parsed.authorName.equals("player", ignoreCase = true)) &&
                !resolvedPlayerName.isNullOrBlank()
            ) {
                parsed.copy(authorName = resolvedPlayerName)
            } else {
                parsed
            }
        }
        val evArr = o.optJSONArray("events") ?: JSONArray()
        val events = List(evArr.length()) { i ->
            val e = evArr.getJSONObject(i)
            val kind = e.optCleanString("kind") ?: "event"
            val actorName = e.optCleanString("actor_name")
            val dataObj = e.optJSONObject("data")
            val explicitSummary = e.optCleanString("summary")
            val computedSummary = explicitSummary ?: describeTicketEvent(
                kind = kind,
                data = dataObj,
                actorName = actorName,
                personaName = personaName,
            )
            TicketEventItem(
                id = e.optCleanString("id") ?: "$i",
                kind = kind,
                summary = computedSummary,
                actorName = actorName,
                createdAt = e.optInstant("created_at") ?: Instant.EPOCH,
                dataJson = dataObj?.toString(),
            )
        }
        val attArr = o.optJSONArray("attachments") ?: JSONArray()
        val attachments = List(attArr.length()) { i ->
            val a = attArr.getJSONObject(i)
            AttachmentInfo(
                id = AttachmentId(a.getString("id")),
                fileName = a.optCleanString("file_name") ?: "file",
                contentType = a.optCleanString("content_type") ?: "application/octet-stream",
                sizeBytes = a.optLong("size_bytes", 0L),
                state = a.optCleanString("state"),
                redactionCount = a.optInt("redaction_count", 0),
            )
        }
        val reqArr = o.optJSONArray("requests") ?: JSONArray()
        val requests = List(reqArr.length()) { i ->
            val r = reqArr.getJSONObject(i)
            val kind = DiagnosticRequestKind.fromWire(r.optCleanString("kind")) ?: DiagnosticRequestKind.LATEST_LOG
            DiagnosticRequestItem(
                id = RequestId(r.optLong("id")),
                kind = kind,
                status = r.optCleanString("status") ?: "open",
                createdAt = r.optInstant("created_at") ?: Instant.EPOCH,
                fulfilledAt = r.optInstant("fulfilled_at"),
            )
        }
        val appArr = o.optJSONArray("link_approvals") ?: JSONArray()
        val approvals = List(appArr.length()) { parseLinkApproval(appArr.getJSONObject(it)) }
        val trkArr = o.optJSONArray("tracked_issues") ?: JSONArray()
        val tracked = List(trkArr.length()) { i ->
            val t = trkArr.getJSONObject(i)
            TrackedIssueItem(
                key = t.optCleanString("key") ?: "$i",
                title = t.optCleanString("title") ?: "Problem",
                state = t.optCleanString("state") ?: "open",
                resolution = t.optCleanString("resolution"),
                resolutionDetail = t.optCleanString("resolution_detail"),
                linkedIssueRef = t.optCleanString("issue_ref"),
                releaseVersion = t.optCleanString("release_version"),
            )
        }
        val fndArr = o.optJSONArray("findings") ?: JSONArray()
        val findings = List(fndArr.length()) { i ->
            val f = fndArr.getJSONObject(i)
            FindingItem(
                id = f.optCleanString("id") ?: "$i",
                title = f.optCleanString("title") ?: "Finding",
                summary = f.optCleanString("summary") ?: f.optCleanString("text") ?: "",
            )
        }
        val issArr = o.optJSONArray("issues") ?: JSONArray()
        val linkedIssues = List(issArr.length()) { i ->
            val x = issArr.getJSONObject(i)
            LinkedIssueInfo(
                id = TrackerIssueId(x.optCleanString("id") ?: "$i"),
                repo = x.optCleanString("repo") ?: "",
                number = x.optLong("number"),
                title = x.optCleanString("title") ?: "Issue",
                state = x.optCleanString("state") ?: "open",
                isDraft = x.optBoolean("draft", false),
                isGone = x.optBoolean("gone", false),
            )
        }
        val wArr = o.optJSONArray("release_watches") ?: JSONArray()
        val watches = List(wArr.length()) { i ->
            val w = wArr.getJSONObject(i)
            ReleaseWatchInfo(
                id = w.optCleanString("id") ?: "$i",
                projectId = ProjectId(w.optCleanString("project_id") ?: ""),
                projectName = w.optCleanString("project_name"),
                modId = w.optCleanString("mod_id"),
                version = w.optCleanString("version") ?: "",
                message = w.optCleanString("message"),
                firedAt = w.optInstant("fired_at"),
            )
        }
        val cObj = o.optJSONObject("contact")
        val contact = cObj?.let { c ->
            val flagsArr = c.optJSONArray("screening_flags") ?: JSONArray()
            val flags = List(flagsArr.length()) { i ->
                val f = flagsArr.getJSONObject(i)
                ScreeningFlagItem(
                    eventId = f.optCleanString("event_id") ?: "$i",
                    kind = f.optCleanString("kind") ?: "flag",
                    reason = f.optCleanString("reason") ?: "",
                    createdAt = f.optInstant("created_at") ?: Instant.EPOCH,
                )
            }
            ContactContextInfo(
                id = ContactId(c.optCleanString("id") ?: summary.contactId.value),
                displayName = c.optCleanString("display_name") ?: summary.contactName ?: "Player",
                minecraftUuid = c.optCleanString("minecraft_uuid"),
                discordUserId = c.optCleanString("discord_user_id")?.let { DiscordSnowflake(it) },
                discordName = c.optCleanString("discord_name"),
                linked = c.optBoolean("linked", false),
                blockedUntil = c.optInstant("blocked_until"),
                blockedReason = c.optCleanString("blocked_reason"),
                platform = c.optCleanString("platform"),
                launcherVersion = c.optCleanString("launcher_version"),
                clientInfoSummary = c.optCleanString("client_info"),
                screeningFlags = flags,
            )
        }
        return TicketDetail(
            summary = patchedSummary,
            access = access,
            messages = messages,
            events = events,
            attachments = attachments,
            requests = requests,
            approvals = approvals,
            trackedIssues = tracked,
            findings = findings,
            linkedIssues = linkedIssues,
            releaseWatches = watches,
            contact = contact,
            watching = o.optBoolean("watching", false),
            personaName = personaName,
        )
    }

    /**
     * Converts raw plus-backend ticket event `(kind, data, actor_name)` payloads into crisp,
     * human-readable timeline copy mirroring plus-admin-dashboard's EventLine.tsx.
     */
    fun describeTicketEvent(
        kind: String,
        data: JSONObject?,
        actorName: String?,
        personaName: String = "Frost",
    ): String {
        val who = actorName ?: "Someone"
        val action = data?.optCleanString("action")
        val byAgent = data?.optCleanString("by") == "agent" || data?.has("run_id") == true && !data.isNull("run_id")
        return when (kind.lowercase()) {
            "status" -> {
                val to = data?.optCleanString("to")?.let { TicketStatus.fromWire(it).takeIf { s -> s != TicketStatus.UNKNOWN }?.label ?: it.replace('_', ' ') }
                val reason = data?.optCleanString("reason")
                val resolution = data?.optCleanString("resolution")?.let { ResolutionOutcome.fromWire(it)?.label ?: it.replace('_', ' ') }
                when (reason) {
                    "created" -> {
                        if (data?.optCleanString("split_from") != null) "Opened by a split"
                        else {
                            val where = when (data?.optCleanString("source")) {
                                "ingame" -> "in-game"
                                "discord" -> "on Discord"
                                "launcher" -> "in the launcher"
                                "panel" -> "in the panel"
                                else -> null
                            }
                            if (where != null) "Opened $where" else "Ticket opened"
                        }
                    }
                    "contact_reply" -> {
                        val from = data?.optCleanString("from")
                        if (from == "resolved" || from == "closed") "Reopened by player reply"
                        else "Player replied · moved to ${to ?: "new status"}"
                    }
                    "same_problem" -> "Reopened by player (same problem)"
                    "reply" -> if (to != null) "Moved to $to after reply" else "Updated after reply"
                    "greeting_only" -> "Waiting on player after greeting"
                    "issue_draft" -> "On hold while issue draft waits"
                    "player_solved", "solve_check_no_turn", "solve_check_takeover" ->
                        if (resolution != null) "Player pressed Solved · $resolution" else "Player pressed Solved"
                    "auto_close" -> "Closed automatically"
                    else -> when {
                        to.equals("Resolved", ignoreCase = true) && resolution != null ->
                            if (actorName != null) "$actorName resolved as $resolution" else "Resolved as $resolution"
                        to.equals("Closed", ignoreCase = true) ->
                            if (actorName != null) "$actorName closed this ticket" else "Ticket closed"
                        to != null && actorName != null -> "$actorName set status to $to"
                        to != null -> "Moved to $to"
                        else -> "Status updated"
                    }
                }
            }
            "claim" -> if (data?.optBoolean("auto", false) == true) "$who claimed by replying" else "$who claimed this ticket"
            "release" -> "$who released this ticket (up for grabs)"
            "auto_release" -> "Auto-released after no reply from owner"
            "away_release" -> "Released because owner is away"
            "handover_request" -> "$who requested a handover"
            "handover_kept" -> "$who kept this ticket"
            "takeover" -> {
                val from = data?.optCleanString("from_name")
                    ?: if (data?.optCleanString("from") == "agent" || data?.isNull("from") != false) personaName else null
                if (from != null) "$who took over from $from" else "$who took over this ticket"
            }
            "assign" -> {
                val toRaw = data?.optCleanString("to")
                val toName = data?.optCleanString("to_name") ?: data?.optCleanString("assignee_name")
                val by = actorName ?: if (byAgent) personaName else "Intake"
                when {
                    toRaw == "agent" -> "$by assigned to $personaName"
                    toName != null -> "$who assigned to $toName"
                    data != null && data.has("to") && data.isNull("to") -> "$who removed the assignee"
                    else -> "$who updated assignment"
                }
            }
            "handoff" -> {
                val reason = data?.optCleanString("reason")?.replace('_', ' ')
                if (!reason.isNullOrBlank()) "Handed off: $reason" else "Handed off to the team"
            }
            "hand_back" -> "$who handed back to $personaName"
            "pause" -> if (actorName != null) "$actorName paused $personaName" else "$personaName paused"
            "resume" -> if (actorName != null) "$actorName resumed $personaName" else "$personaName resumed"
            "category" -> {
                val to = data?.optCleanString("to")?.replace('_', ' ')
                when {
                    data?.optCleanString("by") == "contact" && to != null -> "Player picked $to"
                    data?.optCleanString("reason") == "rule" && to != null -> "Rule set category to $to"
                    actorName != null && to != null -> "$actorName set category to $to"
                    to != null -> "Category set to $to"
                    else -> "Category updated"
                }
            }
            "project" -> {
                val list = data?.optJSONArray("to").strings().joinToString(", ")
                if (data?.optCleanString("reason") == "rule" && list.isNotBlank()) "Rule set project: $list"
                else if (list.isNotBlank()) "$who set project: $list"
                else "Projects updated"
            }
            "subject" -> {
                val to = data?.optCleanString("to")
                val by = actorName ?: personaName
                if (to != null) "$by renamed to “$to”" else "$by renamed the ticket"
            }
            "tag" -> {
                val fromSet = data?.optJSONArray("from").strings().toSet()
                val toList = data?.optJSONArray("to").strings()
                val added = toList.filterNot { it in fromSet }
                val removed = fromSet.filterNot { it in toList }
                val by = actorName ?: if (data?.optCleanString("reason") == "rule") "A rule" else personaName
                val parts = buildList {
                    if (added.isNotEmpty()) add("added ${added.joinToString(", ") { "#$it" }}")
                    if (removed.isNotEmpty()) add("removed ${removed.joinToString(", ") { "#$it" }}")
                }
                if (parts.isNotEmpty()) "$by ${parts.joinToString(" and ")}" else "$by updated tags"
            }
            "priority" -> {
                val p = data?.optInt("to", 0) ?: 0
                val level = if (p > 0) "High" else "Normal"
                val by = actorName ?: if (byAgent) personaName else "System"
                "$by set priority to $level"
            }
            "resolution" -> {
                val to = data?.optCleanString("to")?.let { ResolutionOutcome.fromWire(it)?.label ?: it.replace('_', ' ') }
                if (to != null) "$who set resolution to $to" else "Resolution updated"
            }
            "rule" -> {
                val ruleName = data?.optCleanString("name")?.let { "Rule “$it”" } ?: "A rule"
                val outcome = data?.optCleanString("outcome")
                val resolvedAs = if (data?.optBoolean("resolved", false) == true) {
                    data.optCleanString("resolved_as")?.let { ResolutionOutcome.fromWire(it)?.label ?: it.replace('_', ' ') }
                } else null
                val resSuffix = if (resolvedAs != null) " · resolved as $resolvedAs" else ""
                when (outcome) {
                    "suggested" -> "$ruleName suggested a reply (not sent)"
                    "sent" -> "$ruleName sent an automatic reply$resSuffix"
                    "accepted" -> "${actorName ?: "Staff"} sent ${if (data?.optCleanString("name") != null) "“${data.optCleanString("name")}”" else "a rule"} suggestion$resSuffix"
                    else -> if (resolvedAs != null) "$ruleName resolved as $resolvedAs" else "$ruleName updated this ticket"
                }
            }
            "escalate" -> when (action) {
                "cleared", "removed" -> "$who cleared escalation"
                "pass" -> "$who passed escalation"
                else -> {
                    val note = data?.optCleanString("note")
                    if (!note.isNullOrBlank()) "$who escalated: $note" else "$who escalated to a developer"
                }
            }
            "snooze" -> {
                val version = data?.optCleanString("version") ?: data?.optJSONObject("release")?.optCleanString("version")
                val until = data?.optCleanString("until") ?: data?.optCleanString("snoozed_until")
                when {
                    version != null -> "$who snoozed until $version"
                    until != null -> "$who snoozed this ticket"
                    else -> if (actorName != null) "$actorName ended snooze" else "Snooze ended"
                }
            }
            "merge" -> when (action) {
                "split_from" -> "Split from another ticket"
                "split_to" -> "$who split messages into another ticket"
                "merged_into" -> "$who merged this into another ticket"
                "merged_from" -> "$who merged another ticket here"
                else -> "$who merged tickets"
            }
            "block" -> if (action == "unblock") "$who unblocked this player" else "$who blocked this player"
            "language" -> {
                val to = data?.optCleanString("to")
                if (data?.optCleanString("by") == "discord_locale" && to != null) "Language set to $to from Discord"
                else if (to != null) "Language set to $to"
                else "Language updated"
            }
            "request" -> {
                val kindLabel = data?.optCleanString("kind")?.let { DiagnosticRequestKind.fromWire(it)?.label ?: it.replace('_', ' ') } ?: "files"
                when (action) {
                    "declined" -> "Player declined request for $kindLabel"
                    "fulfilled" -> "$kindLabel received"
                    else -> "Requested $kindLabel"
                }
            }
            "held_reply" -> {
                val reason = data?.optCleanString("reason")
                if (!reason.isNullOrBlank()) "Held $personaName’s reply: $reason" else "Held $personaName’s reply"
            }
            "agent_cutoff" -> if (action == "lifted" || data?.optBoolean("lifted", false) == true) {
                "$personaName cutoff lifted"
            } else {
                "$personaName disabled for this player"
            }
            "choice" -> when (data?.optCleanString("outcome")) {
                "same" -> "Player picked same problem"
                "new" -> "Player picked something new"
                else -> "Player choice recorded"
            }
            "agent_mode" -> {
                val to = data?.optCleanString("to") ?: data?.optCleanString("mode")
                if (to != null) "Agent mode changed to $to" else "Agent mode changed"
            }
            "kb_gap" -> data?.optCleanString("topic")?.let { "No help article covers: $it" } ?: "Knowledge base gap noted"
            else -> kind.replace('_', ' ').replaceFirstChar { it.uppercase() }
        }
    }

    fun parseMessage(m: JSONObject): TicketMessage {
        val rawKind = m.optCleanString("author_kind")
            ?: m.optCleanString("author_type")
            ?: m.optCleanString("sender_type")
            ?: m.optCleanString("role")
        var kind = AuthorKind.fromWire(rawKind)
        val hasRuleId = !m.optCleanString("rule_id").isNullOrBlank()
        val isAutoFlag = m.optBoolean("auto", false) || m.optBoolean("is_auto", false) || m.optBoolean("auto_reply", false)
        if ((kind == AuthorKind.UNKNOWN || kind == AuthorKind.CONTACT) && (isAutoFlag || hasRuleId)) {
            kind = AuthorKind.AUTO
        }
        val authorName = m.optCleanString("author_name")
            ?: m.optCleanString("sender_name")
            ?: if (kind == AuthorKind.AUTO) m.optCleanString("rule_name") else null
        return TicketMessage(
            id = MessageId(m.optLong("id")),
            ticketId = TicketId(m.optCleanString("ticket_id") ?: ""),
            authorKind = kind,
            authorUserId = if (m.isNull("author_user_id") || !m.has("author_user_id")) null else StaffId(m.optInt("author_user_id")),
            authorName = authorName,
            authorAccountName = m.optCleanString("author_account_name"),
            channel = SupportChannel.fromWire(m.optCleanString("channel")),
            content = m.optString("content", ""),
            internal = m.optBoolean("internal", false),
            toAgent = m.optBoolean("to_agent", false),
            delivery = m.optCleanString("delivery") ?: "sent",
            draftState = m.optCleanString("draft_state"),
            draftActionsJson = m.optJSONObject("draft_actions")?.toString(),
            awaitingChoice = m.optBoolean("awaiting_choice", false),
            offersFix = m.optBoolean("offers_fix", false),
            onDiscord = m.optBoolean("on_discord", false),
            attachmentIds = m.optJSONArray("attachment_ids").strings().map { AttachmentId(it) },
            createdAt = m.optInstant("created_at") ?: Instant.EPOCH,
            queuedAt = m.optInstant("queued_at"),
            editedAt = m.optInstant("edited_at"),
            deletedAt = m.optInstant("deleted_at"),
            flagged = m.optCleanString("flagged"),
            mergedIntoId = m.optCleanString("merged_into_id")?.let { TicketId(it) },
        )
    }

    fun parseLinkApproval(a: JSONObject): LinkApprovalItem = LinkApprovalItem(
        id = a.optCleanString("id") ?: "",
        ticketId = a.optCleanString("ticket_id")?.let { TicketId(it) },
        ticketNumber = if (a.has("ticket_number") && !a.isNull("ticket_number")) DisplayNumber(a.optLong("ticket_number")) else null,
        host = a.optCleanString("host") ?: "",
        fullUrl = a.optCleanString("url") ?: "",
        label = a.optCleanString("label"),
        contextPreview = a.optCleanString("context"),
        status = a.optCleanString("status") ?: "pending",
        expiresAt = a.optInstant("expires_at"),
        isSharedHost = a.optBoolean("shared_host", false),
    )

    fun parseFeed(raw: String): List<FeedEntry> {
        val arr = JSONObject(raw).optJSONArray("items") ?: JSONArray()
        return List(arr.length()) { i ->
            val f = arr.getJSONObject(i)
            val kind = f.optCleanString("kind") ?: f.optCleanString("type") ?: "ticket"
            val reason = f.optCleanString("reason") ?: f.optCleanString("why") ?: ""
            val ticketNum = if (f.has("ticket_number") && !f.isNull("ticket_number")) {
                DisplayNumber(f.optLong("ticket_number"))
            } else if (f.has("number") && !f.isNull("number")) {
                DisplayNumber(f.optLong("number"))
            } else null
            val host = f.optCleanString("host")
            val contact = f.optCleanString("contact_name") ?: f.optCleanString("player")
            val rawTitle = f.optCleanString("title")
                ?: f.optCleanString("label")
                ?: f.optCleanString("subject")
                ?: f.optCleanString("headline")
                ?: f.optCleanString("summary")
                ?: f.optCleanString("message")
                ?: f.optCleanString("text")
            val humanReason = reason.replace('_', ' ').replaceFirstChar { it.uppercase() }
            val title = rawTitle ?: when {
                host != null -> "Approve link: $host"
                humanReason.isNotBlank() && ticketNum != null -> "$humanReason · $ticketNum"
                humanReason.isNotBlank() -> humanReason
                kind.equals("alert", ignoreCase = true) -> "Support alert"
                ticketNum != null -> "Ticket $ticketNum"
                else -> kind.replace('_', ' ').replaceFirstChar { it.uppercase() }
            }
            val rawSubtitle = f.optCleanString("subtitle")
                ?: f.optCleanString("detail")
                ?: f.optCleanString("description")
                ?: f.optCleanString("body")
            val subtitle = rawSubtitle ?: listOfNotNull(
                ticketNum?.toString()?.takeIf { !title.contains(it) },
                contact,
                host?.takeIf { !title.contains(it) },
                humanReason.takeIf { it.isNotBlank() && !title.equals(it, ignoreCase = true) },
            ).joinToString(" · ")
            FeedEntry(
                key = f.optCleanString("key") ?: f.optCleanString("id") ?: "$i",
                kind = kind,
                ticketId = f.optCleanString("ticket_id")?.let { TicketId(it) },
                ticketNumber = ticketNum,
                title = title,
                subtitle = subtitle,
                reason = reason,
                overdue = f.optBoolean("overdue", false),
                createdAt = f.optInstant("created_at") ?: f.optInstant("updated_at") ?: Instant.EPOCH,
                approvalId = f.optCleanString("approval_id"),
                issueId = f.optCleanString("issue_id")?.let { TrackerIssueId(it) },
                incidentId = f.optCleanString("incident_id")?.let { IncidentId(it) },
            )
        }
    }

    fun parseMyStatus(raw: String): MyStatusInfo {
        val o = JSONObject(raw)
        val n = o.optJSONObject("notify") ?: JSONObject()
        val nt = n.optJSONObject("new_ticket")
        val push = o.optJSONObject("push") ?: JSONObject()
        return MyStatusInfo(
            userId = StaffId(o.optInt("user_id")),
            maxClaims = o.optInt("max_claims", 10),
            claims = o.optInt("claims", 0),
            awayUntil = o.optInstant("away_until"),
            awayNote = o.optCleanString("away_note"),
            notify = NotificationPreferences(
                newTicketEnabled = nt?.optBoolean("enabled", false) ?: n.optBoolean("new_ticket", false),
                newTicketProjectIds = nt?.optJSONArray("project_ids").strings(),
                ownerReply = n.optBoolean("owner_reply", true),
                assigned = n.optBoolean("assigned", true),
                mention = n.optBoolean("mention", true),
                escalation = n.optBoolean("escalation", true),
                releaseWarning = n.optBoolean("release_warning", true),
                overdue = n.optBoolean("overdue", true),
                deliveryFailed = n.optBoolean("delivery_failed", true),
                alert = n.optBoolean("alert", true),
                testBuildResult = n.optBoolean("test_build_result", true),
                issueAlert = n.optBoolean("issue_alert", true),
                adminAlert = n.optBoolean("admin_alert", false),
            ),
            webPushConfigured = push.optBoolean("configured", false),
            webPushSubscriptions = push.optInt("subscriptions", 0),
        )
    }

    fun parsePublicName(raw: String): PublicNameInfo {
        val o = JSONObject(raw)
        return PublicNameInfo(
            accountName = o.optString("account_name", ""),
            publicName = o.optCleanString("public_name"),
            shownName = o.optString("shown_name", ""),
        )
    }

    fun parseStaffRoster(raw: String): List<StaffRef> {
        val arr = if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw).optJSONArray("items") ?: JSONArray()
        return List(arr.length()) { i ->
            val s = arr.getJSONObject(i)
            val online = when {
                s.has("online") && !s.isNull("online") -> s.optBoolean("online")
                s.has("is_online") && !s.isNull("is_online") -> s.optBoolean("is_online")
                else -> null
            }
            StaffRef(
                id = StaffId(s.optInt("id", s.optInt("user_id"))),
                name = s.optCleanString("name") ?: s.optCleanString("username") ?: "Staff",
                awayUntil = s.optInstant("away_until"),
                awayNote = s.optCleanString("away_note"),
                claims = s.optInt("claims", 0),
                maxClaims = s.optInt("max_claims", 10),
                online = online,
            )
        }
    }

    fun parseIncidents(raw: String): List<IncidentInfo> {
        val arr = if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw).optJSONArray("items") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            IncidentInfo(
                id = IncidentId(o.getString("id")),
                title = o.optCleanString("title") ?: "Incident",
                status = o.optCleanString("status") ?: "active",
                projectId = o.optCleanString("project_id")?.let { ProjectId(it) },
                projectName = o.optCleanString("project_name"),
                categories = o.optJSONArray("categories").strings(),
                keywords = o.optJSONArray("keywords").strings(),
                logSignatures = o.optJSONArray("log_signatures").strings(),
                logMods = o.optJSONArray("log_mods").strings(),
                publicMessage = o.optCleanString("public_message"),
                statusUrl = o.optCleanString("status_url"),
                outage = o.optBoolean("outage", false),
                banner = o.optBoolean("banner", false),
                ticketCount = o.optInt("ticket_count", 0),
                overflowPending = o.optBoolean("overflow_pending", false),
            )
        }
    }

    fun parseIncidentCandidates(raw: String): List<IncidentCandidateInfo> {
        val arr = if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw).optJSONArray("items") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            IncidentCandidateInfo(
                id = o.optCleanString("id") ?: "$i",
                title = o.optCleanString("title") ?: "Candidate cluster",
                projectName = o.optCleanString("project_name"),
                similarCount = o.optInt("count", o.optInt("ticket_count", 0)),
            )
        }
    }

    fun parseCrashes(raw: String): List<CrashGroupInfo> {
        val arr = if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw).optJSONArray("items") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            CrashGroupInfo(
                fingerprint = o.optCleanString("fingerprint") ?: "",
                exceptionTitle = o.optCleanString("exception") ?: o.optCleanString("title") ?: "Crash",
                location = o.optCleanString("location") ?: "",
                count = o.optInt("count", 0),
                version = o.optCleanString("version"),
                projectId = o.optCleanString("project_id")?.let { ProjectId(it) },
                linkedIssueRef = o.optCleanString("issue_ref"),
                ignored = o.optBoolean("ignored", false),
                sampleTicketIds = o.optJSONArray("ticket_ids").strings().map { TicketId(it) },
            )
        }
    }

    fun parseTrackerIssues(raw: String): List<TrackerIssueSummary> {
        val arr = if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw).optJSONArray("items") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            TrackerIssueSummary(
                id = TrackerIssueId(o.getString("id")),
                repo = o.optCleanString("repo") ?: "",
                number = o.optLong("number"),
                title = o.optCleanString("title") ?: "Issue",
                state = o.optCleanString("state") ?: "open",
                severity = o.optCleanString("severity"),
                priority = o.optCleanString("priority"),
                score = if (o.has("score") && !o.isNull("score")) o.optDouble("score") else null,
                ticketCount = o.optInt("ticket_count", 0),
                pinned = o.optBoolean("pinned", false),
                regression = o.optBoolean("regression", false),
                repro = o.optCleanString("repro"),
                workaround = o.optCleanString("workaround"),
                workaroundApproved = o.optBoolean("workaround_approved", false),
            )
        }
    }

    fun parseSavedTrackerViews(raw: String): List<SavedTrackerView> {
        val arr = if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw).optJSONArray("views") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            SavedTrackerView(
                slug = o.optCleanString("slug") ?: "",
                name = o.optCleanString("name") ?: "View",
                sort = o.optCleanString("sort"),
            )
        }
    }

    fun parseTestBuilds(raw: String): List<TestBuildInfo> {
        val arr = if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw).optJSONArray("items") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            TestBuildInfo(
                id = BuildId(o.getString("id")),
                ticketId = o.optCleanString("ticket_id")?.let { TicketId(it) },
                ticketNumber = if (o.has("ticket_number") && !o.isNull("ticket_number")) DisplayNumber(o.optLong("ticket_number")) else null,
                projectId = ProjectId(o.optCleanString("project_id") ?: ""),
                projectName = o.optCleanString("project_name"),
                label = o.optCleanString("label") ?: "Test build",
                fileName = o.optCleanString("file_name") ?: "",
                state = o.optCleanString("state") ?: "pending",
                targetVersion = o.optCleanString("target_version"),
                playerOutcome = o.optCleanString("outcome"),
                badReason = o.optCleanString("bad_reason"),
                expiresAt = o.optInstant("expires_at"),
                sentAt = o.optInstant("sent_at"),
            )
        }
    }

    fun parseReviews(raw: String): List<ReviewItemInfo> {
        val arr = JSONObject(raw).optJSONArray("items") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            ReviewItemInfo(
                id = ReviewId(o.getString("id")),
                ticketId = TicketId(o.optCleanString("ticket_id") ?: ""),
                ticketNumber = if (o.has("ticket_number") && !o.isNull("ticket_number")) DisplayNumber(o.optLong("ticket_number")) else null,
                source = o.optCleanString("source") ?: "sample",
                status = o.optCleanString("status") ?: "open",
                messagePreview = o.optCleanString("content") ?: o.optCleanString("message_preview") ?: "",
                verdict = o.optCleanString("verdict"),
                reviewerNote = o.optCleanString("fix_note"),
                flaggedBy = o.optCleanString("flagged_by_name"),
                category = o.optCleanString("category"),
                persona = o.optCleanString("persona"),
                model = o.optCleanString("model"),
                promptVersion = o.optCleanString("prompt_version"),
            )
        }
    }

    fun parseMacros(raw: String): List<MacroInfo> {
        val arr = if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw).optJSONArray("items") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            MacroInfo(
                id = MacroId(o.getString("id")),
                name = o.optCleanString("name") ?: "Macro",
                body = o.optString("body", ""),
                triage = o.optBoolean("triage", false),
                requestKinds = o.optJSONArray("requests").strings().mapNotNull { DiagnosticRequestKind.fromWire(it) },
                tags = o.optJSONArray("tags").strings(),
                resolution = ResolutionOutcome.fromWire(o.optCleanString("resolution")),
                description = o.optCleanString("description"),
            )
        }
    }

    fun parseRules(raw: String): List<RuleInfo> {
        val arr = if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw).optJSONArray("items") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            RuleInfo(
                id = RuleId(o.getString("id")),
                name = o.optCleanString("name") ?: "Rule",
                enabled = o.optBoolean("enabled", true),
                autoReply = o.optBoolean("auto_reply", false),
                firstMessageOnly = o.optBoolean("first_message_only", false),
                categories = o.optJSONArray("categories").strings(),
                keywords = o.optJSONArray("keywords").strings(),
                logSignatures = o.optJSONArray("log_signatures").strings(),
                logMods = o.optJSONArray("log_mods").strings(),
                macroId = o.optCleanString("macro_id")?.let { MacroId(it) },
                macroName = o.optCleanString("macro_name"),
            )
        }
    }

    fun parseRuleTestResult(raw: String, days: Int): RuleTestResult {
        val o = JSONObject(raw)
        val samples = o.optJSONArray("matches")?.let { arr ->
            List(arr.length().coerceAtMost(20)) { i ->
                val m = arr.getJSONObject(i)
                "#${m.optLong("number")} · ${m.optCleanString("subject") ?: "Ticket"}"
            }
        }.orEmpty()
        return RuleTestResult(
            checked = o.optInt("checked", 0),
            matched = o.optInt("matched", 0),
            days = days,
            staffSent = if (o.has("staff_sent") && !o.isNull("staff_sent")) o.optInt("staff_sent") else null,
            missed = if (o.has("missed") && !o.isNull("missed")) o.optInt("missed") else null,
            sampleSummaries = samples,
        )
    }

    fun parseStats(raw: String, windowLabel: String): SupportStatsInfo {
        val o = JSONObject(raw)
        val dailyArr = o.optJSONArray("created_per_day") ?: o.optJSONArray("daily") ?: JSONArray()
        val daily = List(dailyArr.length()) { i ->
            val d = dailyArr.getJSONObject(i)
            (d.optCleanString("day") ?: d.optCleanString("date") ?: "$i") to d.optInt("count", 0)
        }
        val catArr = o.optJSONArray("by_category") ?: JSONArray()
        val cats = List(catArr.length()) { i ->
            val c = catArr.getJSONObject(i)
            (c.optCleanString("category") ?: "Other") to c.optInt("count", 0)
        }
        val projArr = o.optJSONArray("by_project") ?: JSONArray()
        val projs = List(projArr.length()) { i ->
            val p = projArr.getJSONObject(i)
            (p.optCleanString("name") ?: p.optCleanString("project") ?: "Project") to p.optInt("count", 0)
        }
        return SupportStatsInfo(
            windowLabel = windowLabel,
            totalCreated = if (o.has("created") && !o.isNull("created")) o.optInt("created") else null,
            openCount = if (o.has("open") && !o.isNull("open")) o.optInt("open") else null,
            medianFirstReplyMinutes = if (o.has("first_reply_p50_minutes") && !o.isNull("first_reply_p50_minutes")) o.optInt("first_reply_p50_minutes") else null,
            medianResolutionMinutes = if (o.has("resolution_median_minutes") && !o.isNull("resolution_median_minutes")) o.optInt("resolution_median_minutes") else null,
            dailyCreated = daily,
            categoryBreakdown = cats,
            projectBreakdown = projs,
            agentCostLabel = o.optCleanString("agent_cost"),
        )
    }

    fun parseProjects(raw: String): List<ProjectConfigInfo> {
        val arr = if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw).optJSONArray("items") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val mArr = o.optJSONArray("maintainer_ids") ?: JSONArray()
            ProjectConfigInfo(
                id = ProjectId(o.getString("id")),
                name = o.optCleanString("name") ?: "Project",
                githubRepo = o.optCleanString("github_repo"),
                releaseSource = o.optCleanString("release_source") ?: "none",
                modIds = o.optJSONArray("mod_ids").strings(),
                maintainerIds = List(mArr.length()) { StaffId(mArr.optInt(it)) },
            )
        }
    }

    fun parseKbArticles(raw: String): List<KbArticleInfo> {
        val arr = if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw).optJSONArray("items") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            KbArticleInfo(
                id = o.optCleanString("id") ?: "$i",
                title = o.optCleanString("title") ?: "Article",
                source = o.optCleanString("source") ?: "docs",
                confirmed = o.optBoolean("confirmed", false),
                excluded = o.optBoolean("excluded", false),
                updatedAt = o.optInstant("updated_at"),
            )
        }
    }

    fun parseReleaseNotes(raw: String): List<ReleaseNoteInfo> {
        val arr = if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw).optJSONArray("items") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            ReleaseNoteInfo(
                id = o.optCleanString("id") ?: "$i",
                projectName = o.optCleanString("project_name") ?: "Project",
                tag = o.optCleanString("tag") ?: "",
                body = o.optString("body", ""),
                publishedAt = o.optInstant("published_at"),
            )
        }
    }

    fun parseSettingsHistory(raw: String): List<SettingsHistoryEntry> {
        val arr = if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw).optJSONArray("items") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            SettingsHistoryEntry(
                id = o.optCleanString("id") ?: "$i",
                key = o.optCleanString("key") ?: "",
                actorName = o.optCleanString("actor_name") ?: "Staff",
                beforeValue = o.optCleanString("before"),
                afterValue = o.optCleanString("after"),
                reason = o.optCleanString("reason"),
                createdAt = o.optInstant("created_at") ?: Instant.EPOCH,
            )
        }
    }

    fun parseExports(raw: String): List<ExportJobInfo> {
        val arr = if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw).optJSONArray("items") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            ExportJobInfo(
                id = o.optCleanString("id") ?: "$i",
                status = o.optCleanString("status") ?: "running",
                reason = o.optCleanString("reason") ?: "",
                createdAt = o.optInstant("created_at") ?: Instant.EPOCH,
                expiresAt = o.optInstant("expires_at"),
                downloadUrl = o.optCleanString("download_url"),
            )
        }
    }

    fun parseOAuthGrants(raw: String): List<OAuthGrantInfo> {
        val arr = if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw).optJSONArray("grants") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            OAuthGrantInfo(
                id = o.optCleanString("id") ?: "$i",
                clientName = o.optCleanString("client_name") ?: o.optCleanString("name") ?: "Client",
                scope = o.optCleanString("scope") ?: "",
                readOnly = o.optBoolean("read_only", true),
                areas = o.optJSONArray("areas").strings(),
                createdAt = o.optInstant("created_at") ?: Instant.EPOCH,
                lastUsedAt = o.optInstant("last_used_at"),
            )
        }
    }

    fun parseNeedsYou(raw: String): List<NeedsYouItem> {
        val arr = if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw).optJSONArray("items") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            NeedsYouItem(
                id = o.optCleanString("id") ?: "$i",
                title = o.optCleanString("title") ?: "Item",
                kind = o.optCleanString("kind") ?: "task",
                detail = o.optCleanString("detail") ?: o.optCleanString("summary") ?: "",
                issueId = o.optCleanString("issue_id")?.let { TrackerIssueId(it) },
            )
        }
    }
}
