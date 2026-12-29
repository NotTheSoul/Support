package dev.soul.support.core.model

/**
 * Machine error codes mirrored directly from plus-admin-dashboard/src/lib/support/copy.ts
 * (commit 1cb391314fde1d82a652841345e5310152e3ebb4).
 */
object ErrorCopy {
    private val CODES: Map<String, String> = mapOf(
        "closed" to "This ticket is closed.",
        "too_long" to "That's over 4,000 characters. Shorten it or split it into two messages.",
        "no_issue" to "Bug filed needs a filed GitHub issue linked to this ticket first. A draft doesn't count.",
        "invalid_language" to "That isn't a language code. Use one like en, de or pt-BR.",
        "not_ready" to "This file is still being copied from Discord. Try again in a moment.",
        "gone" to "This file is no longer on Discord.",
        "bot_offline" to "Discord is unreachable right now. Try again in a minute.",
        "already_linked" to "This player's Discord is already linked to a Minecraft account.",
        "no_discord" to "This contact has no Discord account, so there's nowhere to send the button.",
        "issue_filing" to "An issue for this ticket is being filed right now. Try again once it's done.",
        "unavailable" to "The player's account changed while this was saving. Try again.",
        "different_contact" to "Only tickets from the same player can be merged.",
        "draft_stale" to "This draft can't be sent anymore. Something newer replaced it, or Frost no longer has the ticket.",
        "draft_in_progress" to "Frost is still finishing this draft. Wait a moment and refresh.",
        "draft_discarded" to "This draft was already discarded.",
        "released" to "The fix version can't change, because its release already went out.",
        "open_tickets" to "Every ticket in this incident has to be resolved or detached before it can close.",
        "panel_pending" to "The last post hasn't gone up yet.",
        "exists" to "This reply is already a training example.",
        "repo_not_allowed" to "That repo isn't on the support allowlist. Add it in Support settings, or set it as a project's repo.",
        "github_not_configured" to "The GitHub app isn't set up yet, so issues can't be filed.",
        "github_unavailable" to "GitHub didn't take the issue, so it was saved as a draft.",
        "filed_not_recorded" to "The issue is on GitHub, but the ticket couldn't be updated. Resolve it by hand.",
        "issue_gone" to "This issue was deleted or moved out of Polyfrost, so tickets can't link to it.",
        "shared_host" to "Anyone can post on this site, or it's a link shortener, so it can't be always allowed.",
        "owned" to "Someone already owns this ticket.",
        "not_owner" to "Someone else owns this ticket.",
        "not_owned" to "Nobody owns this ticket anymore.",
        "agent_owner" to "Frost owns this ticket. Take it over or whisper instead.",
        "agent_off" to "Frost is turned off for this ticket.",
        "claim_limit" to "You've reached your open claim limit. Answer or release a ticket in Mine first.",
        "wrong_kind" to "This item is answered from the issue, not with Done.",
        "done" to "Someone already marked this done.",
        "decided" to "Someone already decided this link approval.",
        "agent_paused" to "The agent is paused right now.",
        "turn_stale" to "Frost's turn ended before this went through.",
        "too_big" to "That image is over 8 MB.",
        "wrong_type" to "That file isn't a PNG, JPEG, GIF or WebP image.",
        "too_many_images" to "A message can have up to 4 images.",
        "image_missing" to "An image expired before it was sent. Re-upload it before sending.",
        "banner_locked" to "An outage forces the status banner to stay enabled.",
        "different_incident" to "Only tickets in the same incident can be merged.",
        "resolved_target" to "Choose an unresolved destination ticket to merge into.",
        "partly_sent" to "Only part of this message was updated downstream. Refresh to inspect.",
        "discord_update_failed" to "The edit saved, but updating the Discord message failed.",
    )

    fun describe(status: Int, code: String?, message: String? = null): String {
        if (code == "discord_error" && status == 502) {
            return if (!message.isNullOrBlank()) "Discord refused it: $message" else "Discord refused it."
        }
        if (code == "bad_panel" || code == "bad_channel" || code == "personal_data") {
            return message?.takeIf { it.isNotBlank() } ?: "That can't be saved as it is."
        }
        if (code != null) {
            CODES[code]?.let { return it }
        }
        if ((status == 404 || status == 405) && code.isNullOrBlank()) {
            return "The backend doesn't expose this endpoint yet."
        }
        return when (status) {
            401 -> "Your session ended. Sign in again."
            403 -> message?.takeIf { it.isNotBlank() } ?: "You don't have permission to do that."
            404 -> message?.takeIf { it.isNotBlank() } ?: "This item isn't available."
            409 -> message?.takeIf { it.isNotBlank() } ?: "Someone else updated this first. Refresh and retry."
            410 -> "This item has expired or is no longer available."
            413 -> "That file is too large."
            422 -> message?.takeIf { it.isNotBlank() } ?: "Check the highlighted fields and try again."
            429 -> message?.takeIf { it.isNotBlank() } ?: "Too many requests. Wait a moment and try again."
            in 500..599 -> message?.takeIf { it.isNotBlank() } ?: "The server had a problem. Try again."
            else -> message?.takeIf { it.isNotBlank() } ?: "That didn't work ($status)."
        }
    }
}
