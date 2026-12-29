package dev.soul.support

import dev.soul.support.core.model.AccountId
import dev.soul.support.core.model.DiscordText
import dev.soul.support.core.model.DiscordToken
import dev.soul.support.core.model.ErrorCopy
import dev.soul.support.core.model.FieldPatch
import dev.soul.support.core.model.MacroTemplate
import dev.soul.support.core.model.Perm
import dev.soul.support.core.model.PublicNameValidator
import dev.soul.support.core.model.ResolutionOutcome
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.core.model.TemplateLauncher
import dev.soul.support.core.model.TemplateOs
import dev.soul.support.core.network.BackendEnvironment
import dev.soul.support.core.network.SseParser
import dev.soul.support.core.session.MicrosoftAuthClient
import dev.soul.support.core.session.PkceHelpers
import dev.soul.support.data.support.TicketUpdatePatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PolyfrostContractTests {

    @Test
    fun permissionMask_parsesStrictDecimal64Bit() {
        assertEquals(0UL, Perm.parseDecimalMask("0"))
        assertEquals(Perm.VIEW_SUPPORT, Perm.parseDecimalMask((1UL shl 17).toString()))
        assertEquals(ULong.MAX_VALUE, Perm.parseDecimalMask(ULong.MAX_VALUE.toString()))
        assertNull(Perm.parseDecimalMask(null))
        assertNull(Perm.parseDecimalMask(""))
        assertNull(Perm.parseDecimalMask("-1"))
        assertNull(Perm.parseDecimalMask("0x20000"))
        assertNull(Perm.parseDecimalMask("12.0"))
        assertNull(Perm.parseDecimalMask("999999999999999999999999"))
    }

    @Test
    fun permissionCapabilities_enforcesAdminAndSupportAgentExclusion() {
        val agentOnly = SupportCapabilities(Perm.SUPPORT_AGENT, AccountId("a"), "bot")
        assertFalse(agentOnly.canEnterSupportApp)
        assertFalse(agentOnly.canAccessMeStatusAndFeed)

        val rulesOnly = SupportCapabilities(Perm.MANAGE_SUPPORT_RULES, AccountId("r"), "rules")
        assertTrue(rulesOnly.canEnterSupportApp)
        assertFalse(rulesOnly.canAccessMeStatusAndFeed)
        assertFalse(rulesOnly.canOpenEventStream)
        assertTrue(rulesOnly.canReadLibrary)

        val viewIssuesOnly = SupportCapabilities(Perm.VIEW_ISSUES, AccountId("v"), "viewer")
        assertFalse(viewIssuesOnly.canEnterSupportApp)
        assertTrue(viewIssuesOnly.canReadTracker)
        assertTrue(viewIssuesOnly.canSaveTrackerViews)

        val admin = SupportCapabilities(Perm.ADMINISTRATOR, AccountId("adm"), "admin")
        assertTrue(admin.canEnterSupportApp)
        assertTrue(admin.canManageSupport)
        assertTrue(admin.canReadTracker)
        assertTrue(admin.canUploadBuilds)
        assertTrue(admin.seesAppeals)
    }

    @Test
    fun fieldPatch_separatesOmittedClearAndSet() {
        val patch = TicketUpdatePatch(
            suggestedResolution = FieldPatch.Clear,
            language = FieldPatch.Omitted,
            assigneeId = FieldPatch.Set(42),
        )
        val map = patch.toJsonMap()
        assertTrue(map.containsKey("suggested_resolution"))
        assertNull(map["suggested_resolution"])
        assertFalse(map.containsKey("language"))
        assertEquals(42, map["assignee_id"])
    }

    @Test
    fun resolutionOutcomes_hideSystemOnlyOutcomes() {
        val manual = ResolutionOutcome.manualChoices()
        assertFalse(manual.contains(ResolutionOutcome.DUPLICATE))
        assertFalse(manual.contains(ResolutionOutcome.KNOWN_ISSUE))
        assertTrue(manual.contains(ResolutionOutcome.FIXED))
        assertTrue(manual.contains(ResolutionOutcome.THIRD_PARTY_MOD))
    }

    @Test
    fun errorCopy_mapsMachineCodesAndHttpFallback() {
        assertTrue(ErrorCopy.describe(429, "claim_limit").contains("claim", ignoreCase = true))
        assertTrue(ErrorCopy.describe(401, null).isNotBlank())
        assertTrue(ErrorCopy.describe(503, null).isNotBlank())
    }

    @Test
    fun discordText_tokenizesAndRejectsUnsafeSchemes() {
        val tokens = DiscordText.tokenize("See https://plus.polyfrost.org/docs and <@1234567890> <t:1700000000:R>")
        assertTrue(tokens.any { it is DiscordToken.Link && it.url == "https://plus.polyfrost.org/docs" })
        assertTrue(tokens.any { it is DiscordToken.UserMention && it.id == "1234567890" })
        assertTrue(tokens.any { it is DiscordToken.Timestamp && it.epochSeconds == 1700000000L })

        assertTrue(DiscordText.isSafeExternalUrl("https://plus.polyfrost.org"))
        assertTrue(DiscordText.isSafeExternalUrl("http://plus.polyfrost.org"))
        assertFalse(DiscordText.isSafeExternalUrl("javascript:alert(1)"))
        assertFalse(DiscordText.isSafeExternalUrl("intent://foo#Intent;end"))
        assertFalse(DiscordText.isSafeExternalUrl("file:///etc/passwd"))
        assertFalse(DiscordText.isSafeExternalUrl("data:text/html,hi"))
        assertEquals("plus.polyfrost.org", DiscordText.hostOf("https://plus.polyfrost.org/support"))
    }

    @Test
    fun discordText_parsesMarkdownBlocksSafelyAndPreservesSnakeCase() {
        val sample = """
            # Help Guide
            **Thanks for contacting Polyfrost support!**
            Attach your `latest.log` and check latest_log.txt.
            > Quote line with *italic*, __underline__, ~~strike~~, and [docs](https://plus.polyfrost.org/docs)
            - Bullet with [bad](javascript:alert(1))
            ```kotlin
            println("hello")
            ```
        """.trimIndent()

        val blocks = DiscordText.parseMarkdownBlocks(sample)
        val heading = blocks.filterIsInstance<dev.soul.support.core.model.MarkdownBlock.Heading>().firstOrNull()
        assertNotNull(heading)
        assertEquals(1, heading?.level)

        val paragraphs = blocks.filterIsInstance<dev.soul.support.core.model.MarkdownBlock.Paragraph>()
        val allParaSpans = paragraphs.flatMap { it.spans }
        assertTrue(allParaSpans.any { it is dev.soul.support.core.model.MarkdownSpan.StyledText && it.bold && it.text.contains("Thanks for contacting") })
        assertTrue(allParaSpans.any { it is dev.soul.support.core.model.MarkdownSpan.StyledText && it.code && it.text == "latest.log" })
        // Underscores inside identifiers must stay plain (not italicized)
        assertTrue(allParaSpans.any { it is dev.soul.support.core.model.MarkdownSpan.StyledText && !it.italic && it.text.contains("latest_log.txt") })

        val quote = blocks.filterIsInstance<dev.soul.support.core.model.MarkdownBlock.Quote>().firstOrNull()
        assertNotNull(quote)
        assertTrue(quote!!.spans.any { it is dev.soul.support.core.model.MarkdownSpan.StyledText && it.italic && it.text == "italic" })
        assertTrue(quote.spans.any { it is dev.soul.support.core.model.MarkdownSpan.StyledText && it.underline && it.text == "underline" })
        assertTrue(quote.spans.any { it is dev.soul.support.core.model.MarkdownSpan.StyledText && it.strikethrough && it.text == "strike" })
        assertTrue(quote.spans.any { it is dev.soul.support.core.model.MarkdownSpan.Link && it.label == "docs" && it.url == "https://plus.polyfrost.org/docs" })

        val bullet = blocks.filterIsInstance<dev.soul.support.core.model.MarkdownBlock.BulletItem>().firstOrNull()
        assertNotNull(bullet)
        assertFalse(bullet!!.spans.any { it is dev.soul.support.core.model.MarkdownSpan.Link })

        val codeBlock = blocks.filterIsInstance<dev.soul.support.core.model.MarkdownBlock.CodeBlock>().firstOrNull()
        assertNotNull(codeBlock)
        assertEquals("kotlin", codeBlock?.language)
        assertEquals("println(\"hello\")", codeBlock?.code)
    }

    @Test
    fun macroTemplate_validatesAndRendersOsBlocks() {
        val body = "Hi {{player}}, {{os}}{{windows}}press Win+R{{macos}}open Terminal{{/os}}"
        assertTrue(MacroTemplate.validate(body).isEmpty())
        val win = MacroTemplate.renderPreview(
            body = body,
            player = "Niko",
            os = TemplateOs.WINDOWS,
            launcher = TemplateLauncher.ONECLIENT,
        )
        assertTrue(win.contains("Hi Niko"))
        assertTrue(win.contains("press Win+R"))
        assertFalse(win.contains("open Terminal"))

        assertTrue(MacroTemplate.validate("Unclosed {{os}}{{windows}}block").isNotEmpty())
    }

    @Test
    fun publicNameValidator_enforcesLimitsAndBlockedChars() {
        assertTrue(PublicNameValidator.validate("Sky") is PublicNameValidator.ValidationResult.Valid)
        assertTrue(PublicNameValidator.validate("a".repeat(33)) is PublicNameValidator.ValidationResult.Invalid)
        assertTrue(PublicNameValidator.validate("Bad\u200BName") is PublicNameValidator.ValidationResult.Invalid)
        assertTrue(PublicNameValidator.validate("Name<script>") is PublicNameValidator.ValidationResult.Invalid)
    }

    @Test
    fun sseParser_handlesMultilineEventsAndHeartbeats() {
        val lines = sequenceOf(
            ": keepalive",
            "",
            "event: ticket_updated",
            "id: 42",
            "data: {\"ticket_id\":",
            "data: \"abc-123\"}",
            "",
            "malformed_no_colon",
            "data: plain",
            "",
        )
        val events = SseParser.parseLines(lines).toList()
        assertEquals(2, events.size)
        assertEquals("ticket_updated", events[0].event)
        assertEquals("42", events[0].id)
        assertEquals("{\"ticket_id\":\n\"abc-123\"}", events[0].data)
        assertEquals("message", events[1].event)
        assertEquals("plain", events[1].data)
    }

    @Test
    fun microsoftAuth_buildsAuthorizeUrlParsesLoopbackAndExtractsSessionCookie() {
        val verifier = PkceHelpers.generateRandomBase64Url(32)
        val challenge = PkceHelpers.s256Challenge(verifier)
        assertTrue(challenge.isNotBlank())

        val authUrl = MicrosoftAuthClient.buildAuthorizeUrl(
            redirectUri = "http://localhost:43123/",
            state = "csrf-123",
            codeChallenge = challenge,
        )
        assertTrue(authUrl.contains("client_id=${MicrosoftAuthClient.CLIENT_ID}"))
        assertTrue(authUrl.contains("scope=XboxLive.signin"))
        assertTrue(authUrl.contains("code_challenge_method=S256"))
        assertTrue(authUrl.contains("prompt=select_account"))

        val q = MicrosoftAuthClient.parseLoopbackQuery("/?code=abc%2Bdef&state=csrf-123&code=dup")
        assertEquals(listOf("abc+def", "dup"), q["code"])
        assertEquals(listOf("csrf-123"), q["state"])

        val cookie = MicrosoftAuthClient.parseSessionCookie(
            listOf(
                "other=ignore; Path=/",
                "__Host-plus_session=v4.public.token-sample; Max-Age=43200; Path=/; HttpOnly; Secure; SameSite=Strict",
            ),
        )
        assertNotNull(cookie)
        assertEquals("v4.public.token-sample", cookie?.pasetoToken)
        assertEquals(43200L, cookie?.maxAgeSeconds)

        assertNull(MicrosoftAuthClient.parseSessionCookie(listOf("__Host-plus_session=; Max-Age=0")))
        assertTrue(MicrosoftAuthClient.mapXboxError(2148916233L).contains("minecraft.net"))
        assertTrue(MicrosoftAuthClient.mapXboxError(2148916227L).contains("banned"))
    }

    @Test
    fun discordText_memoizesParsedMarkdownAndClearsCache() {
        DiscordText.clearMarkdownCache()
        val input = "**Hello** `world` from Polyfrost"
        val first = DiscordText.parseMarkdownBlocks(input)
        val second = DiscordText.parseMarkdownBlocks(input)
        assertTrue("Expected cached list instance to be reused", first === second)

        DiscordText.clearMarkdownCache()
        val third = DiscordText.parseMarkdownBlocks(input)
        assertEquals(first, third)
        assertFalse("Expected fresh parse after clearMarkdownCache", first === third)
    }

    @Test
    fun cacheEntry_honorsFiveMinuteTtlAndDirtyFlag() {
        val ttl = dev.soul.support.data.support.SupportRepository.CACHE_TTL_MS
        assertEquals(5L * 60L * 1000L, ttl)

        val entry = dev.soul.support.data.support.CacheEntry(data = "ok", fetchedAtMs = 1_000L)
        assertTrue(entry.isFresh(nowMs = 1_000L, ttlMs = ttl))
        assertTrue(entry.isFresh(nowMs = 1_000L + ttl - 1L, ttlMs = ttl))
        assertFalse(entry.isFresh(nowMs = 1_000L + ttl, ttlMs = ttl))

        entry.dirty = true
        assertFalse(entry.isFresh(nowMs = 1_000L, ttlMs = ttl))
    }

    @Test
    fun authorKind_fromWireMapsAutoRulePlayerAndFrostAliases() {
        assertEquals(dev.soul.support.core.model.AuthorKind.AUTO, dev.soul.support.core.model.AuthorKind.fromWire("auto"))
        assertEquals(dev.soul.support.core.model.AuthorKind.AUTO, dev.soul.support.core.model.AuthorKind.fromWire("auto_reply"))
        assertEquals(dev.soul.support.core.model.AuthorKind.AUTO, dev.soul.support.core.model.AuthorKind.fromWire("rule"))
        assertEquals(dev.soul.support.core.model.AuthorKind.AUTO, dev.soul.support.core.model.AuthorKind.fromWire("BOT"))
        assertEquals(dev.soul.support.core.model.AuthorKind.CONTACT, dev.soul.support.core.model.AuthorKind.fromWire("player"))
        assertEquals(dev.soul.support.core.model.AuthorKind.CONTACT, dev.soul.support.core.model.AuthorKind.fromWire("user"))
        assertEquals(dev.soul.support.core.model.AuthorKind.AGENT, dev.soul.support.core.model.AuthorKind.fromWire("frost"))
        assertEquals(dev.soul.support.core.model.AuthorKind.STAFF, dev.soul.support.core.model.AuthorKind.fromWire("moderator"))
    }

    @Test
    fun slashMacroTrigger_matchesStartOrAfterWhitespaceAndIgnoresUrls() {
        val start = dev.soul.support.ui.ticket.findSlashMacroTrigger("/")
        assertNotNull(start)
        assertEquals(0..0, start!!.first)
        assertEquals("", start.second)

        val mid = dev.soul.support.ui.ticket.findSlashMacroTrigger("Hey there /crash")
        assertNotNull(mid)
        assertEquals(10..15, mid!!.first)
        assertEquals("crash", mid.second)

        val newline = dev.soul.support.ui.ticket.findSlashMacroTrigger("line 1\n/log")
        assertNotNull(newline)
        assertEquals(7..10, newline!!.first)
        assertEquals("log", newline.second)

        assertNull(dev.soul.support.ui.ticket.findSlashMacroTrigger("https://plus.polyfrost.org/docs"))
        assertNull(dev.soul.support.ui.ticket.findSlashMacroTrigger("/log done"))
        assertNull(dev.soul.support.ui.ticket.findSlashMacroTrigger("a/b"))
    }

    @Test
    fun slashMacroFilter_ranksPrefixMatchesFirstAndCapsResults() {
        val macros = listOf(
            dev.soul.support.core.model.MacroInfo(
                id = dev.soul.support.core.model.MacroId("1"),
                name = "ask-logs",
                body = "Send latest.log",
                triage = false,
                requestKinds = emptyList(),
                tags = listOf("logs"),
                resolution = null,
            ),
            dev.soul.support.core.model.MacroInfo(
                id = dev.soul.support.core.model.MacroId("2"),
                name = "logs-guide",
                body = "How to grab logs",
                triage = false,
                requestKinds = emptyList(),
                tags = emptyList(),
                resolution = null,
            ),
            dev.soul.support.core.model.MacroInfo(
                id = dev.soul.support.core.model.MacroId("3"),
                name = "unrelated",
                body = "See logs folder",
                triage = false,
                requestKinds = emptyList(),
                tags = emptyList(),
                resolution = null,
            ),
        )
        val filtered = dev.soul.support.ui.ticket.filterMacrosForSlash(macros, "log")
        assertEquals(listOf("logs-guide", "ask-logs", "unrelated"), filtered.map { it.name })

        val many = (1..20).map { i ->
            dev.soul.support.core.model.MacroInfo(
                id = dev.soul.support.core.model.MacroId("$i"),
                name = "macro-$i",
                body = "Body $i",
                triage = false,
                requestKinds = emptyList(),
                tags = emptyList(),
                resolution = null,
            )
        }
        assertEquals(12, dev.soul.support.ui.ticket.filterMacrosForSlash(many, "").size)
    }

    @Test
    fun minecraftHeadUrl_normalizesValidUuidsAndRejectsInvalidInput() {
        val dashed = "069a79f4-44e9-4726-a5be-fca90e38aaf5"
        assertEquals(
            "https://crafatar.com/avatars/069a79f444e94726a5befca90e38aaf5?size=64&overlay",
            dev.soul.support.core.model.minecraftHeadUrl(dashed, 64),
        )
        assertEquals(
            "https://crafatar.com/avatars/069a79f444e94726a5befca90e38aaf5?size=128&overlay",
            dev.soul.support.core.model.minecraftHeadUrl("069A79F444E94726A5BEFCA90E38AAF5", 128),
        )
        assertNull(dev.soul.support.core.model.minecraftHeadUrl(null))
        assertNull(dev.soul.support.core.model.minecraftHeadUrl(""))
        assertNull(dev.soul.support.core.model.minecraftHeadUrl("not-a-uuid"))
        assertNull(dev.soul.support.core.model.minecraftHeadUrl("../../etc/passwd"))
    }

    @Test
    fun formatBytes_usesFastIntegerFormatting() {
        assertEquals("512 B", dev.soul.support.ui.components.formatBytes(512))
        assertEquals("4 KB", dev.soul.support.ui.components.formatBytes(4096))
        assertEquals("1.5 MiB", dev.soul.support.ui.components.formatBytes(1_572_864))
    }

    @Test
    fun isTicketEffectivelyUnread_handlesBackendFlagLocalReadAndNewMessages() {
        // Never read locally -> respects backend flag
        assertTrue(dev.soul.support.core.model.isTicketEffectivelyUnread(backendUnread = true, ticketUpdatedAtMs = 1_000L, lastReadAtMs = null))
        assertFalse(dev.soul.support.core.model.isTicketEffectivelyUnread(backendUnread = false, ticketUpdatedAtMs = 1_000L, lastReadAtMs = null))

        // Already read through T1 -> stays read even if backend still reports unread=true
        assertFalse(dev.soul.support.core.model.isTicketEffectivelyUnread(backendUnread = true, ticketUpdatedAtMs = 1_000L, lastReadAtMs = 1_000L))
        assertFalse(dev.soul.support.core.model.isTicketEffectivelyUnread(backendUnread = true, ticketUpdatedAtMs = 900L, lastReadAtMs = 1_000L))

        // Newer server update after last local read -> becomes unread again
        assertTrue(dev.soul.support.core.model.isTicketEffectivelyUnread(backendUnread = false, ticketUpdatedAtMs = 1_001L, lastReadAtMs = 1_000L))
        assertTrue(dev.soul.support.core.model.isTicketEffectivelyUnread(backendUnread = true, ticketUpdatedAtMs = 2_000L, lastReadAtMs = 1_000L))
    }
}
