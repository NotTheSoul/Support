package dev.soul.support.core.model

/**
 * Safe Discord-style markdown & token parser mirrored from plus-admin-dashboard/src/lib/support/discord-text.ts.
 * Renders untrusted player/staff content strictly as structured blocks/tokens (never raw HTML or WebView).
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

sealed interface MarkdownBlock {
    data class Paragraph(val spans: List<MarkdownSpan>) : MarkdownBlock
    data class Heading(val level: Int, val spans: List<MarkdownSpan>) : MarkdownBlock
    data class Quote(val spans: List<MarkdownSpan>) : MarkdownBlock
    data class BulletItem(val spans: List<MarkdownSpan>) : MarkdownBlock
    data class CodeBlock(val language: String?, val code: String) : MarkdownBlock
}

sealed interface MarkdownSpan {
    data class StyledText(
        val text: String,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underline: Boolean = false,
        val strikethrough: Boolean = false,
        val code: Boolean = false,
    ) : MarkdownSpan

    data class Link(val label: String, val url: String) : MarkdownSpan
    data class Mention(val display: String) : MarkdownSpan
    data class Emoji(val name: String) : MarkdownSpan
    data class Timestamp(val epochSeconds: Long, val style: String?) : MarkdownSpan
}

object DiscordText {
    private val TOKEN_REGEX = Regex(
        """<(https?://[^\s<>]+)>|(https?://[^\s<>]+)|<@!?(\d{5,25})>|<@&(\d{5,25})>|<#(\d{5,25})>|<a?:([\w~]{1,32}):\d{5,25}>|<t:(-?\d{1,13})(?::([tTdDfFR]))?>"""
    )

    private val APPROVED_SCHEMES = setOf("http", "https")
    private val TRAILING_PUNCT = setOf('.', ',', ';', ':', '!', '?', '\'', '"')
    private val FENCE_REGEX = Regex("""^```([A-Za-z0-9_+-]*)\s*$""")
    private val HEADING_REGEX = Regex("""^(#{1,3})\s+(.*)$""")
    private val BULLET_REGEX = Regex("""^\s*[-*•]\s+(.*)$""")
    private val QUOTE_REGEX = Regex("""^\s*>\s?(.*)$""")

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

    private val MARKDOWN_CACHE_LOCK = Any()
    private const val MARKDOWN_CACHE_MAX = 256
    private val markdownCache = object : LinkedHashMap<String, List<MarkdownBlock>>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<MarkdownBlock>>?): Boolean =
            size > MARKDOWN_CACHE_MAX
    }

    fun clearMarkdownCache() {
        synchronized(MARKDOWN_CACHE_LOCK) { markdownCache.clear() }
    }

    /**
     * Parses Discord/GitHub-style markdown into safe structured blocks without HTML/WebView.
     * Results are memoized in an LRU cache to keep scrolling smooth.
     */
    fun parseMarkdownBlocks(content: String): List<MarkdownBlock> {
        val shouldCache = content.length <= 16_000
        if (shouldCache) {
            synchronized(MARKDOWN_CACHE_LOCK) {
                markdownCache[content]?.let { return it }
            }
        }
        val normalized = content.replace("\r\n", "\n").replace("\r", "\n")
        val lines = normalized.split("\n")
        val blocks = mutableListOf<MarkdownBlock>()
        val paraBuf = mutableListOf<String>()
        var inCode = false
        var codeLang: String? = null
        val codeBuf = mutableListOf<String>()

        fun flushParagraph() {
            if (paraBuf.isNotEmpty()) {
                val text = paraBuf.joinToString("\n")
                paraBuf.clear()
                if (text.isNotEmpty()) {
                    blocks += MarkdownBlock.Paragraph(parseInline(text))
                }
            }
        }

        for (line in lines) {
            val fence = FENCE_REGEX.matchEntire(line.trim())
            if (fence != null) {
                if (!inCode) {
                    flushParagraph()
                    inCode = true
                    codeLang = fence.groupValues[1].ifBlank { null }
                    codeBuf.clear()
                } else {
                    blocks += MarkdownBlock.CodeBlock(codeLang, codeBuf.joinToString("\n"))
                    inCode = false
                    codeLang = null
                    codeBuf.clear()
                }
                continue
            }

            if (inCode) {
                codeBuf += line
                continue
            }

            if (line.isBlank()) {
                flushParagraph()
                continue
            }

            val heading = HEADING_REGEX.matchEntire(line)
            if (heading != null) {
                flushParagraph()
                blocks += MarkdownBlock.Heading(
                    level = heading.groupValues[1].length,
                    spans = parseInline(heading.groupValues[2]),
                )
                continue
            }

            val quote = QUOTE_REGEX.matchEntire(line)
            if (quote != null) {
                flushParagraph()
                blocks += MarkdownBlock.Quote(parseInline(quote.groupValues[1]))
                continue
            }

            val bullet = BULLET_REGEX.matchEntire(line)
            if (bullet != null) {
                flushParagraph()
                blocks += MarkdownBlock.BulletItem(parseInline(bullet.groupValues[1]))
                continue
            }

            paraBuf += line
        }

        if (inCode && codeBuf.isNotEmpty()) {
            blocks += MarkdownBlock.CodeBlock(codeLang, codeBuf.joinToString("\n"))
        }
        flushParagraph()

        if (shouldCache) {
            synchronized(MARKDOWN_CACHE_LOCK) {
                markdownCache[content] = blocks
            }
        }
        return blocks
    }

    fun parseInline(
        input: String,
        bold: Boolean = false,
        italic: Boolean = false,
        underline: Boolean = false,
        strikethrough: Boolean = false,
        depth: Int = 0,
    ): List<MarkdownSpan> {
        if (input.isEmpty() || depth > 6) {
            return if (input.isEmpty()) emptyList() else listOf(MarkdownSpan.StyledText(input, bold, italic, underline, strikethrough))
        }
        val out = mutableListOf<MarkdownSpan>()
        val textBuf = StringBuilder()

        fun flushBuf() {
            if (textBuf.isNotEmpty()) {
                val chunk = textBuf.toString()
                textBuf.clear()
                for (tok in tokenize(chunk)) {
                    when (tok) {
                        is DiscordToken.Text -> out += MarkdownSpan.StyledText(tok.text, bold, italic, underline, strikethrough)
                        is DiscordToken.Link -> out += MarkdownSpan.Link(tok.url, tok.url)
                        is DiscordToken.UserMention -> out += MarkdownSpan.Mention("@user-${tok.id.takeLast(4)}")
                        is DiscordToken.RoleMention -> out += MarkdownSpan.Mention("@role")
                        is DiscordToken.ChannelMention -> out += MarkdownSpan.Mention("#channel")
                        is DiscordToken.Emoji -> out += MarkdownSpan.Emoji(tok.name)
                        is DiscordToken.Timestamp -> out += MarkdownSpan.Timestamp(tok.epochSeconds, tok.style)
                    }
                }
            }
        }

        var i = 0
        val len = input.length
        while (i < len) {
            val ch = input[i]

            // Escaped character \* \_ \` etc.
            if (ch == '\\' && i + 1 < len && input[i + 1] in "\\*_~`[]()>#") {
                textBuf.append(input[i + 1])
                i += 2
                continue
            }

            // Inline code `...`
            if (ch == '`') {
                val close = input.indexOf('`', i + 1)
                if (close > i + 1) {
                    flushBuf()
                    out += MarkdownSpan.StyledText(
                        text = input.substring(i + 1, close),
                        bold = bold,
                        italic = italic,
                        underline = underline,
                        strikethrough = strikethrough,
                        code = true,
                    )
                    i = close + 1
                    continue
                }
            }

            // Markdown link [label](url)
            if (ch == '[') {
                val closeBracket = input.indexOf(']', i + 1)
                if (closeBracket > i + 1 && closeBracket + 1 < len && input[closeBracket + 1] == '(') {
                    val closeParen = input.indexOf(')', closeBracket + 2)
                    if (closeParen > closeBracket + 2) {
                        val label = input.substring(i + 1, closeBracket)
                        val url = input.substring(closeBracket + 2, closeParen).trim()
                        if (isSafeExternalUrl(url)) {
                            flushBuf()
                            out += MarkdownSpan.Link(label = label, url = url)
                            i = closeParen + 1
                            continue
                        }
                    }
                }
            }

            // Bold + italic ***...***
            if (input.startsWith("***", i)) {
                val close = findClosing(input, "***", i + 3)
                if (close > i + 3) {
                    flushBuf()
                    out += parseInline(input.substring(i + 3, close), bold = true, italic = true, underline = underline, strikethrough = strikethrough, depth = depth + 1)
                    i = close + 3
                    continue
                }
            }

            // Bold **...**
            if (input.startsWith("**", i)) {
                val close = findClosing(input, "**", i + 2)
                if (close > i + 2) {
                    flushBuf()
                    out += parseInline(input.substring(i + 2, close), bold = true, italic = italic, underline = underline, strikethrough = strikethrough, depth = depth + 1)
                    i = close + 2
                    continue
                }
            }

            // Underline __...__
            if (input.startsWith("__", i)) {
                val close = findClosing(input, "__", i + 2)
                if (close > i + 2) {
                    flushBuf()
                    out += parseInline(input.substring(i + 2, close), bold = bold, italic = italic, underline = true, strikethrough = strikethrough, depth = depth + 1)
                    i = close + 2
                    continue
                }
            }

            // Strikethrough ~~...~~
            if (input.startsWith("~~", i)) {
                val close = findClosing(input, "~~", i + 2)
                if (close > i + 2) {
                    flushBuf()
                    out += parseInline(input.substring(i + 2, close), bold = bold, italic = italic, underline = underline, strikethrough = true, depth = depth + 1)
                    i = close + 2
                    continue
                }
            }

            // Italic *...* (must not be followed by space)
            if (ch == '*' && i + 1 < len && !input[i + 1].isWhitespace() && input[i + 1] != '*') {
                val close = findClosingSingleItalic(input, '*', i + 1)
                if (close > i + 1) {
                    flushBuf()
                    out += parseInline(input.substring(i + 1, close), bold = bold, italic = true, underline = underline, strikethrough = strikethrough, depth = depth + 1)
                    i = close + 1
                    continue
                }
            }

            // Italic _..._ (word boundary aware so snake_case like latest_log.txt stays untouched)
            if (ch == '_' && i + 1 < len && !input[i + 1].isWhitespace() && input[i + 1] != '_') {
                val prevOk = i == 0 || !input[i - 1].isLetterOrDigit()
                if (prevOk) {
                    val close = findClosingSingleItalic(input, '_', i + 1, requireBoundaryAfter = true)
                    if (close > i + 1) {
                        flushBuf()
                        out += parseInline(input.substring(i + 1, close), bold = bold, italic = true, underline = underline, strikethrough = strikethrough, depth = depth + 1)
                        i = close + 1
                        continue
                    }
                }
            }

            textBuf.append(ch)
            i++
        }

        flushBuf()
        return out
    }

    private fun findClosing(input: String, delim: String, start: Int): Int {
        var idx = start
        while (idx <= input.length - delim.length) {
            if (input[idx] == '\\') {
                idx += 2
                continue
            }
            if (input.startsWith(delim, idx) && !input[idx - 1].isWhitespace()) {
                return idx
            }
            idx++
        }
        return -1
    }

    private fun findClosingSingleItalic(
        input: String,
        delim: Char,
        start: Int,
        requireBoundaryAfter: Boolean = false,
    ): Int {
        var idx = start
        while (idx < input.length) {
            if (input[idx] == '\\') {
                idx += 2
                continue
            }
            if (input[idx] == '\n') return -1
            if (input[idx] == delim) {
                val prevOk = idx > start && !input[idx - 1].isWhitespace()
                val nextOk = if (requireBoundaryAfter) {
                    idx + 1 >= input.length || !input[idx + 1].isLetterOrDigit()
                } else true
                val notDouble = idx + 1 >= input.length || input[idx + 1] != delim
                if (prevOk && nextOk && notDouble) return idx
            }
            idx++
        }
        return -1
    }
}
