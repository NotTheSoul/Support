package dev.soul.support.ui.navigation

import android.net.Uri

object SupportRoutes {
    const val HOME = "home"
    const val TICKETS = "tickets"
    const val FEED = "feed"
    const val MORE = "more"

    const val TICKET_DETAIL = "ticket/{ticketId}"
    const val TICKET_DETAILS = "ticket/{ticketId}/details"
    const val TICKET_EDIT_FIELDS = "ticket/{ticketId}/edit"
    const val TICKET_SPLIT = "ticket/{ticketId}/split"
    const val TICKET_PROBLEMS = "ticket/{ticketId}/problems"
    const val TICKET_RELEASE_WATCHES = "ticket/{ticketId}/watches"
    const val TICKET_PLAYER = "ticket/{ticketId}/player"
    const val TICKET_CONTROLS = "ticket/{ticketId}/controls"
    const val TICKET_EXPORTS = "ticket/{ticketId}/exports"
    const val TICKET_LOG = "ticket/{ticketId}/log/{attachmentId}/{fileName}"
    const val TICKET_IMAGE = "ticket/{ticketId}/image/{attachmentId}/{fileName}"
    const val TICKET_DRAFT_REVIEW = "ticket/{ticketId}/draft/{messageId}"

    const val LIVE = "live"
    const val REVIEW = "review"
    const val REGRESSION_CASE = "review/{reviewId}/regression"

    const val INCIDENTS = "incidents"
    const val INCIDENT_DETAIL = "incident/{incidentId}"
    const val INCIDENT_EDIT = "incident_edit/{incidentId}"

    const val CRASHES = "crashes"
    const val ISSUES = "issues"
    const val ISSUE_DETAIL = "issue/{issueId}"
    const val ISSUE_DRAFT = "issue_draft/{ticketId}"
    const val ISSUE_SEND = "issue/{issueId}/send"

    const val TEST_BUILDS = "builds"
    const val UPLOAD_BUILD = "builds/upload/{ticketId}"

    const val MACROS = "macros"
    const val RULES = "rules"
    const val STATS = "stats"

    const val SETTINGS_INDEX = "settings"
    const val SETTINGS_DETAIL = "settings/{tab}"

    const val MY_STATUS = "me/status"
    const val NOTIFICATIONS = "me/notifications"
    const val ACCOUNT = "me/account"
    const val THEME_EDITOR = "me/theme"
    const val DEBUG = "me/debug"

    fun ticket(id: String) = "ticket/${Uri.encode(id)}"
    fun ticketDetails(id: String) = "ticket/${Uri.encode(id)}/details"
    fun ticketEdit(id: String) = "ticket/${Uri.encode(id)}/edit"
    fun ticketSplit(id: String) = "ticket/${Uri.encode(id)}/split"
    fun ticketProblems(id: String) = "ticket/${Uri.encode(id)}/problems"
    fun ticketWatches(id: String) = "ticket/${Uri.encode(id)}/watches"
    fun ticketPlayer(id: String) = "ticket/${Uri.encode(id)}/player"
    fun ticketControls(id: String) = "ticket/${Uri.encode(id)}/controls"
    fun ticketExports(id: String) = "ticket/${Uri.encode(id)}/exports"
    fun ticketLog(ticketId: String, attachmentId: String, fileName: String) =
        "ticket/${Uri.encode(ticketId)}/log/${Uri.encode(attachmentId)}/${Uri.encode(fileName)}"
    fun ticketImage(ticketId: String, attachmentId: String, fileName: String) =
        "ticket/${Uri.encode(ticketId)}/image/${Uri.encode(attachmentId)}/${Uri.encode(fileName)}"
    fun ticketDraft(ticketId: String, messageId: String) =
        "ticket/${Uri.encode(ticketId)}/draft/${Uri.encode(messageId)}"
    fun regressionCase(reviewId: String) = "review/${Uri.encode(reviewId)}/regression"
    fun incident(id: String) = "incident/${Uri.encode(id)}"
    fun incidentEdit(id: String = "new") = "incident_edit/${Uri.encode(id)}"
    fun issue(id: String) = "issue/${Uri.encode(id)}"
    fun issueDraft(ticketId: String) = "issue_draft/${Uri.encode(ticketId)}"
    fun issueSend(issueId: String) = "issue/${Uri.encode(issueId)}/send"
    fun uploadBuild(ticketId: String = "none") = "builds/upload/${Uri.encode(ticketId)}"
    fun settingsTab(tab: String) = "settings/${Uri.encode(tab)}"
}
