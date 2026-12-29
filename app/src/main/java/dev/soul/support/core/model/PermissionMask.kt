package dev.soul.support.core.model

/**
 * Exact permission bits mirrored from plus-backend/src/api/permissions.rs (commit 99fc2fec).
 * Never use Float, Double, or signed Int for masks.
 */
object Perm {
    const val ADMINISTRATOR: ULong = 0x1UL
    const val VIEW_ORDERS: ULong = 0x800UL
    const val VIEW_SUPPORT: ULong = 0x20000UL
    const val MANAGE_SUPPORT: ULong = 0x40000UL
    const val MANAGE_SUPPORT_RULES: ULong = 0x80000UL
    const val ASSIGN_SUPPORT: ULong = 0x100000UL
    const val SUPPORT_DEV: ULong = 0x200000UL
    const val SUPPORT_AGENT: ULong = 0x400000UL
    const val VIEW_REPORTS: ULong = 0x1000000UL
    const val VIEW_ISSUES: ULong = 0x2000000UL
    const val MANAGE_ISSUES: ULong = 0x4000000UL

    // Tracker aliases from plus-backend/src/api/support/tracker/access.rs
    val TRACKER_READ_ANY: ULong = VIEW_ISSUES or SUPPORT_DEV or VIEW_SUPPORT
    val TRACKER_WRITE_ANY: ULong = MANAGE_ISSUES or SUPPORT_DEV
    val TRACKER_SAVE_ANY: ULong = VIEW_ISSUES or SUPPORT_DEV

    // SSE stream alias from plus-backend/src/api/support/staff/events.rs
    val SUPPORT_READ_ANY: ULong = VIEW_SUPPORT or MANAGE_SUPPORT or SUPPORT_DEV
    val STREAM_ANY: ULong = SUPPORT_READ_ANY or MANAGE_ISSUES

    // Support shell entry from plus-admin-dashboard routes/support/route.tsx
    val SUPPORT_SHELL_ANY: ULong =
        VIEW_SUPPORT or MANAGE_SUPPORT or SUPPORT_DEV or MANAGE_SUPPORT_RULES or MANAGE_ISSUES

    // MeGate from plus-backend/src/api/support/staff/notify.rs
    val ME_GATE_ANY: ULong = VIEW_SUPPORT or MANAGE_SUPPORT or SUPPORT_DEV or MANAGE_ISSUES

    fun parseDecimalMask(raw: String?): ULong? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        if (!trimmed.all { it in '0'..'9' }) return null
        return trimmed.toULongOrNull()
    }

    fun has(granted: ULong, required: ULong): Boolean =
        (granted and ADMINISTRATOR) != 0UL || (granted and required) == required

    fun hasAny(granted: ULong, anyOf: ULong): Boolean =
        (granted and ADMINISTRATOR) != 0UL || (granted and anyOf) != 0UL
}

data class SupportCapabilities(
    val mask: ULong,
    val accountId: AccountId,
    val username: String,
    val staffUserId: StaffId? = null,
    val roles: List<String> = emptyList(),
) {
    val isAdmin: Boolean get() = Perm.has(mask, Perm.ADMINISTRATOR)
    val canViewOrders: Boolean get() = Perm.has(mask, Perm.VIEW_ORDERS)
    val canViewSupport: Boolean get() = Perm.has(mask, Perm.VIEW_SUPPORT)
    val canManageSupport: Boolean get() = Perm.has(mask, Perm.MANAGE_SUPPORT)
    val canManageRules: Boolean get() = Perm.has(mask, Perm.MANAGE_SUPPORT_RULES)
    val canAssignSupport: Boolean get() = Perm.has(mask, Perm.ASSIGN_SUPPORT)
    val isSupportDev: Boolean get() = Perm.has(mask, Perm.SUPPORT_DEV)
    val seesAppeals: Boolean get() = Perm.has(mask, Perm.VIEW_REPORTS)
    val canViewIssues: Boolean get() = Perm.has(mask, Perm.VIEW_ISSUES)
    val canManageIssues: Boolean get() = Perm.has(mask, Perm.MANAGE_ISSUES)

    val canEnterSupportApp: Boolean get() = Perm.hasAny(mask, Perm.SUPPORT_SHELL_ANY)
    val hasFullQueue: Boolean get() = canViewSupport || canManageSupport
    val canAccessMeStatusAndFeed: Boolean get() = Perm.hasAny(mask, Perm.ME_GATE_ANY)
    val canOpenEventStream: Boolean get() = Perm.hasAny(mask, Perm.STREAM_ANY)
    val canReadLibrary: Boolean get() = hasFullQueue || canManageRules
    val canReadSettings: Boolean get() = hasFullQueue || canManageRules
    val canReadTracker: Boolean get() = Perm.hasAny(mask, Perm.TRACKER_READ_ANY)
    val canWriteTracker: Boolean get() = Perm.hasAny(mask, Perm.TRACKER_WRITE_ANY)
    val canSaveTrackerViews: Boolean get() = Perm.hasAny(mask, Perm.TRACKER_SAVE_ANY)
    val canManageTrackerSettings: Boolean get() = canManageIssues
    val canViewStats: Boolean get() = hasFullQueue || isSupportDev
    val canViewBuilds: Boolean get() = hasFullQueue || isSupportDev
    val canUploadBuilds: Boolean get() = isSupportDev

    val canShowHomeTab: Boolean get() = canAccessMeStatusAndFeed
    val canShowTicketsTab: Boolean get() = hasFullQueue || isSupportDev
    val canShowFeedTab: Boolean get() = canAccessMeStatusAndFeed
    val canShowMoreTab: Boolean get() = canEnterSupportApp

    fun availableRootTabs(): List<RootTab> = buildList {
        if (canShowHomeTab) add(RootTab.HOME)
        if (canShowTicketsTab) add(RootTab.TICKETS)
        if (canShowFeedTab) add(RootTab.FEED)
        if (canShowMoreTab) add(RootTab.MORE)
    }

    fun defaultStartTab(): RootTab = when {
        canShowHomeTab -> RootTab.HOME
        canShowTicketsTab -> RootTab.TICKETS
        canShowFeedTab -> RootTab.FEED
        else -> RootTab.MORE
    }

    fun isSelf(userId: Int?, name: String? = null): Boolean {
        if (userId != null && staffUserId != null) return userId == staffUserId.value
        return !name.isNullOrBlank() && name.equals(username, ignoreCase = true)
    }
}

enum class RootTab(val route: String) {
    HOME("home"),
    TICKETS("tickets"),
    FEED("feed"),
    MORE("more"),
}

data class TicketAccessFlags(
    val fullView: Boolean,
    val manage: Boolean,
    val maintainer: Boolean,
) {
    val canNote: Boolean get() = manage || maintainer
}
