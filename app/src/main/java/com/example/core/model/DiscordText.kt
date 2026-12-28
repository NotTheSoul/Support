package com.example.core.model

/**
 * Safe Discord-style tokenizer mirrored from plus-admin-dashboard/src/lib/support/discord-text.ts.
 * Renders untrusted player/staff content strictly as tokens (never raw HTML or WebView).
 */
sealed interface DiscordToken {
    data class Text(val text: String) : DiscordToken
    data class Link(val url: String) : DiscordToken
    data class UserMention(val id: String) : DiscordToken
    data class RoleMention(val id: String) : DiscordToken
    data class ChannelMention(val id: String) : DiscordToken
    data class Emoji(val name: String) : DiscordToken
    data class Timestamp(val epochSeconds: Long, val style: String?) : DiscordToken
}

object DiscordText {
    private val TOKEN_REGEX = Regex(
        """<(https?://[^\s<>]+)>|(https?://[^\s<>]+)|<@!?(\d{5,25})>|<@&(\d{5,25})>|<#(\d{5,25})>|<a?:([\w~]{1,32}):\d{5,25}>|<t:(-?\d{1,13})(?::([tTdDfFR]))?>"""
    )

    private val APPROVED_SCHEMES = setOf("http", "https")
    private val TRAILING_PUNCT = setOf('.', ',', ';', ':', '!', '?', '\'', '"')

    private fun trimUrl(raw: String): Pair<String, String> {
        var url = raw
        var rest = ""
        while (url.isNotEmpty()) {
            val last = url.last()
            if (last in TRAILING_PUNCT || (last == ')' && !url.contains('('))) {
                rest = last + rest
                url = url.dropLast(1)
            } else {
                break
            }
        }
        return url to rest
    }

    fun isSafeExternalUrl(raw: String): Boolean {
        val scheme = raw.substringBefore(":", missingDelimiterValue = "").lowercase()
        return scheme in APPROVED_SCHEMES && raw.contains("://")
    }

    fun hostOf(raw: String): String? {
        if (!isSafeExternalUrl(raw)) return null
        return runCatching {
            val withoutScheme = raw.substringAfter("://")
            val authority = withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#')
            authority.substringAfterLast('@').substringBefore(':').lowercase().takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun tokenize(content: String): List<DiscordToken> {
        val out = mutableListOf<DiscordToken>()
        fun pushText(text: String) {
            if (text.isEmpty()) return
            val last = out.lastOrNull()
            if (last is DiscordToken.Text) {
                out[out.lastIndex] = DiscordToken.Text(last.text + text)
            } else {
                out += DiscordToken.Text(text)
            }
        }

        var cursor = 0
        for (match in TOKEN_REGEX.findAll(content)) {
            if (match.range.first > cursor) {
                pushText(content.substring(cursor, match.range.first))
            }
            cursor = match.range.last + 1
            val wrapped = match.groupValues[1]
            val bare = match.groupValues[2]
            val user = match.groupValues[3]
            val role = match.groupValues[4]
            val channel = match.groupValues[5]
            val emoji = match.groupValues[6]
            val time = match.groupValues[7]
            val style = match.groupValues[8].ifEmpty { null }

            when {
                wrapped.isNotEmpty() -> if (isSafeExternalUrl(wrapped)) out += DiscordToken.Link(wrapped) else pushText(match.value)
                bare.isNotEmpty() -> {
                    val (url, rest) = trimUrl(bare)
                    if (url.isNotEmpty() && isSafeExternalUrl(url)) out += DiscordToken.Link(url)
                    else pushText(url)
                    pushText(rest)
                }
                user.isNotEmpty() -> out += DiscordToken.UserMention(user)
                role.isNotEmpty() -> out += DiscordToken.RoleMention(role)
                channel.isNotEmpty() -> out += DiscordToken.ChannelMention(channel)
                emoji.isNotEmpty() -> out += DiscordToken.Emoji(emoji)
                time.isNotEmpty() -> time.toLongOrNull()?.let { out += DiscordToken.Timestamp(it, style) } ?: pushText(match.value)
                else -> pushText(match.value)
            }
        }
        if (cursor < content.length) {
            pushText(content.substring(cursor))
        }
        return out
    }
}
