package dev.soul.support.core.model

import java.util.UUID

@JvmInline
value class TicketId(val value: String) {
    init {
        require(value.isNotBlank()) { "TicketId must not be blank" }
    }
    fun asUuidOrNull(): UUID? = runCatching { UUID.fromString(value) }.getOrNull()
    override fun toString(): String = value
}

@JvmInline
value class DisplayNumber(val value: Long) {
    override fun toString(): String = "#$value"
}

@JvmInline
value class AccountId(val value: String) {
    override fun toString(): String = value
}

@JvmInline
value class StaffId(val value: Int) {
    override fun toString(): String = value.toString()
}

@JvmInline
value class MessageId(val value: Long) {
    override fun toString(): String = value.toString()
}

@JvmInline
value class RequestId(val value: Long) {
    override fun toString(): String = value.toString()
}

@JvmInline
value class ProjectId(val value: String) {
    override fun toString(): String = value
}

@JvmInline
value class IncidentId(val value: String) {
    override fun toString(): String = value
}

@JvmInline
value class ContactId(val value: String) {
    override fun toString(): String = value
}

@JvmInline
value class AttachmentId(val value: String) {
    override fun toString(): String = value
}

@JvmInline
value class TrackerIssueId(val value: String) {
    override fun toString(): String = value
}

@JvmInline
value class MacroId(val value: String) {
    override fun toString(): String = value
}

@JvmInline
value class RuleId(val value: String) {
    override fun toString(): String = value
}

@JvmInline
value class ReviewId(val value: String) {
    override fun toString(): String = value
}

@JvmInline
value class BuildId(val value: String) {
    override fun toString(): String = value
}

@JvmInline
value class DiscordSnowflake(val value: String) {
    override fun toString(): String = value
}

@JvmInline
value class SessionEpoch(val value: Long) {
    fun next(): SessionEpoch = SessionEpoch(value + 1L)
    override fun toString(): String = value.toString()
}
