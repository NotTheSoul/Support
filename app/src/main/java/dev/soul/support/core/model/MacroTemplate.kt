package dev.soul.support.core.model

/**
 * Macro template parser/renderer mirrored from plus-admin-dashboard/src/components/support/tools/template.ts.
 * Supports {{player}}, {{ticket}}, and {{os}} ... {{/os}} blocks with windows/macos/linux and oneclient/vanilla.
 */
enum class TemplateOs(val token: String, val label: String) {
    WINDOWS("windows", "Windows"),
    MACOS("macos", "macOS"),
    LINUX("linux", "Linux"),
}

enum class TemplateLauncher(val token: String, val label: String) {
    ONECLIENT("oneclient", "OneClient"),
    VANILLA("vanilla", "Minecraft Launcher"),
}

object MacroTemplate {
    private sealed interface Piece {
        data class Text(val value: String) : Piece
        data class Tag(val value: String) : Piece
    }

    private sealed interface Node {
        data class Text(val value: String) : Node
        data object Player : Node
        data object Ticket : Node
        data class Unknown(val tag: String) : Node
        data class Block(val sections: List<Section>, val intro: List<Node>) : Node
    }

    private data class Section(
        val os: TemplateOs?,
        val launcher: TemplateLauncher?,
        val nodes: List<Node>,
    )

    private fun tokenize(body: String): List<Piece> {
        val out = mutableListOf<Piece>()
        var rest = body
        while (true) {
            val start = rest.indexOf("{{")
            if (start < 0) break
            val after = rest.substring(start + 2)
            val end = after.indexOf("}}")
            if (end < 0) break
            if (start > 0) out += Piece.Text(rest.substring(0, start))
            out += Piece.Tag(after.substring(0, end).trim())
            rest = after.substring(end + 2)
        }
        if (rest.isNotEmpty()) out += Piece.Text(rest)
        return out
    }

    private fun parseVariant(tag: String): Pair<TemplateOs?, TemplateLauncher?>? {
        var os: TemplateOs? = null
        var launcher: TemplateLauncher? = null
        var words = 0
        for (rawWord in tag.lowercase().split(Regex("""\s+""")).filter { it.isNotEmpty() }) {
            words++
            when (rawWord) {
                "windows" -> { if (os != null) return null; os = TemplateOs.WINDOWS }
                "macos" -> { if (os != null) return null; os = TemplateOs.MACOS }
                "linux" -> { if (os != null) return null; os = TemplateOs.LINUX }
                "oneclient" -> { if (launcher != null) return null; launcher = TemplateLauncher.ONECLIENT }
                "vanilla" -> { if (launcher != null) return null; launcher = TemplateLauncher.VANILLA }
                else -> return null
            }
        }
        if (words == 0) return null
        return os to launcher
    }

    fun validate(body: String): List<String> {
        val errors = mutableListOf<String>()
        var depth = 0
        for (piece in tokenize(body)) {
            if (piece is Piece.Tag) {
                val t = piece.value.lowercase()
                when {
                    t == "player" || t == "ticket" -> Unit
                    t == "os" -> depth++
                    t == "/os" -> {
                        if (depth == 0) errors += "Unexpected {{/os}} closing tag."
                        else depth--
                    }
                    parseVariant(t) != null -> {
                        if (depth == 0) errors += "Variant {{${piece.value}}} must be inside {{os}}...{{/os}}."
                    }
                    else -> errors += "Unknown tag {{${piece.value}}}."
                }
            }
        }
        if (depth > 0) errors += "Unclosed {{os}} block."
        return errors
    }

    fun renderPreview(
        body: String,
        player: String = "Player",
        ticketNumber: String = "#0",
        os: TemplateOs? = TemplateOs.WINDOWS,
        launcher: TemplateLauncher? = TemplateLauncher.ONECLIENT,
    ): String {
        val pieces = tokenize(body)
        val (nodes, _) = parseNodes(pieces, 0, inBlock = false)
        return renderNodes(nodes, player, ticketNumber, os, launcher).trim()
    }

    private fun parseNodes(
        pieces: List<Piece>,
        startIndex: Int,
        inBlock: Boolean,
    ): Pair<List<Node>, Int> {
        val nodes = mutableListOf<Node>()
        var i = startIndex
        while (i < pieces.size) {
            when (val piece = pieces[i]) {
                is Piece.Text -> { nodes += Node.Text(piece.value); i++ }
                is Piece.Tag -> {
                    val t = piece.value.lowercase()
                    when {
                        t == "player" -> { nodes += Node.Player; i++ }
                        t == "ticket" -> { nodes += Node.Ticket; i++ }
                        t == "os" -> {
                            val (block, next) = parseOsBlock(pieces, i + 1)
                            nodes += block
                            i = next
                        }
                        t == "/os" && inBlock -> return nodes to i
                        else -> { nodes += Node.Unknown(piece.value); i++ }
                    }
                }
            }
        }
        return nodes to i
    }

    private fun parseOsBlock(pieces: List<Piece>, startIndex: Int): Pair<Node.Block, Int> {
        val intro = mutableListOf<Node>()
        val sections = mutableListOf<Section>()
        var currentOs: TemplateOs? = null
        var currentLauncher: TemplateLauncher? = null
        var currentNodes = intro
        var inVariant = false
        var i = startIndex
        while (i < pieces.size) {
            when (val piece = pieces[i]) {
                is Piece.Text -> { currentNodes += Node.Text(piece.value); i++ }
                is Piece.Tag -> {
                    val t = piece.value.lowercase()
                    if (t == "/os") {
                        if (inVariant) {
                            sections += Section(currentOs, currentLauncher, currentNodes.toList())
                        }
                        return Node.Block(sections, intro) to (i + 1)
                    }
                    val v = parseVariant(t)
                    if (v != null) {
                        if (inVariant) {
                            sections += Section(currentOs, currentLauncher, currentNodes.toList())
                        }
                        currentOs = v.first
                        currentLauncher = v.second
                        currentNodes = mutableListOf()
                        inVariant = true
                        i++
                    } else if (t == "player") {
                        currentNodes += Node.Player; i++
                    } else if (t == "ticket") {
                        currentNodes += Node.Ticket; i++
                    } else {
                        currentNodes += Node.Unknown(piece.value); i++
                    }
                }
            }
        }
        if (inVariant) {
            sections += Section(currentOs, currentLauncher, currentNodes.toList())
        }
        return Node.Block(sections, intro) to i
    }

    private fun renderNodes(
        nodes: List<Node>,
        player: String,
        ticketNumber: String,
        os: TemplateOs?,
        launcher: TemplateLauncher?,
    ): String = buildString {
        for (node in nodes) {
            when (node) {
                is Node.Text -> append(node.value)
                Node.Player -> append(player)
                Node.Ticket -> append(ticketNumber)
                is Node.Unknown -> append("{{${node.tag}}}")
                is Node.Block -> {
                    val matched = node.sections.firstOrNull { section ->
                        (section.os == null || section.os == os) &&
                            (section.launcher == null || section.launcher == launcher)
                    }
                    if (matched != null) {
                        append(renderNodes(matched.nodes, player, ticketNumber, os, launcher))
                    } else if (node.intro.isNotEmpty()) {
                        append(renderNodes(node.intro, player, ticketNumber, os, launcher))
                    } else {
                        for (section in node.sections) {
                            val label = listOfNotNull(section.os?.label, section.launcher?.label).joinToString(" · ")
                            val rendered = renderNodes(section.nodes, player, ticketNumber, os, launcher).trim()
                            if (rendered.isNotEmpty()) {
                                append("\n").append(label).append(": ").append(rendered)
                            }
                        }
                    }
                }
            }
        }
    }
}
