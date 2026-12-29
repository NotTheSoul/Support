package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.CustomThemeConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `custom theme config round trips json and handles malformed input`() {
    val original = CustomThemeConfig(
      appearanceMode = AppearanceMode.DARK,
      amoledBlack = true,
      presetId = "emerald",
      primaryArgb = 0xFF6CE5B1L,
      avatarRadiusPercent = 18,
      bubbleRadiusDp = 16,
      fontScale = 1.1f,
    )
    val decoded = CustomThemeConfig.fromJson(original.toJson())
    assertEquals(original, decoded)
    assertEquals(CustomThemeConfig(), CustomThemeConfig.fromJson("{not-valid-json"))
    assertEquals(CustomThemeConfig(), CustomThemeConfig.fromJson(null))
  }

  @Test
  fun `parseMessage promotes auto replies and rule messages to AUTO`() {
    val autoMsg = org.json.JSONObject(
      """{"id":1,"ticket_id":"t1","author_kind":"auto","channel":"panel","content":"Thanks!","rule_name":"Suggestions"}"""
    )
    val parsedAuto = com.example.data.support.SupportJsonParsers.parseMessage(autoMsg)
    assertEquals(com.example.core.model.AuthorKind.AUTO, parsedAuto.authorKind)
    assertEquals("Suggestions", parsedAuto.authorName)

    val ruleMsg = org.json.JSONObject(
      """{"id":2,"ticket_id":"t1","author_kind":"contact","rule_id":"r-42","channel":"panel","content":"Auto"}"""
    )
    val parsedRule = com.example.data.support.SupportJsonParsers.parseMessage(ruleMsg)
    assertEquals(com.example.core.model.AuthorKind.AUTO, parsedRule.authorKind)
  }

  @Test
  fun `parseTicketDetail replaces generic Player authorName with contact display_name`() {
    val raw = """
      {
        "ticket": { "id": "t-212", "number": 212, "subject": "hi", "status": "open", "ownership": "up_for_grabs", "source": "discord", "contact_id": "c-1" },
        "contact": { "id": "c-1", "display_name": "K e n" },
        "messages": [
          { "id": 1, "ticket_id": "t-212", "author_kind": "contact", "author_name": "Player", "channel": "discord", "content": "hi" },
          { "id": 2, "ticket_id": "t-212", "author_kind": "contact", "channel": "discord", "content": "lock inventory" }
        ],
        "events": [
          { "id": "e1", "kind": "assign", "data": { "to": "agent" } },
          { "id": "e2", "kind": "rule", "data": { "name": "Suggestions", "outcome": "sent" } }
        ]
      }
    """.trimIndent()
    val detail = com.example.data.support.SupportJsonParsers.parseTicketDetail(raw)
    assertEquals("K e n", detail.messages[0].authorName)
    assertEquals("K e n", detail.messages[1].authorName)
    assertEquals("Intake assigned to Frost", detail.events[0].summary)
    assertEquals("Rule “Suggestions” sent an automatic reply", detail.events[1].summary)
  }

  @Test
  fun `describeTicketEvent produces readable copy for status assign rule and handoff`() {
    val parsers = com.example.data.support.SupportJsonParsers
    val statusText = parsers.describeTicketEvent(
      kind = "status",
      data = org.json.JSONObject("""{"to":"resolved","resolution":"fixed"}"""),
      actorName = "Sky",
    )
    assertEquals("Sky resolved as Fixed", statusText)

    val assignText = parsers.describeTicketEvent(
      kind = "assign",
      data = org.json.JSONObject("""{"to_name":"Alex"}"""),
      actorName = "Sky",
    )
    assertEquals("Sky assigned to Alex", assignText)

    val ruleText = parsers.describeTicketEvent(
      kind = "rule",
      data = org.json.JSONObject("""{"name":"Crash logs","outcome":"sent"}"""),
      actorName = null,
    )
    assertEquals("Rule “Crash logs” sent an automatic reply", ruleText)

    val handoffText = parsers.describeTicketEvent(
      kind = "handoff",
      data = org.json.JSONObject("""{"reason":"human_requested"}"""),
      actorName = null,
    )
    assertEquals("Handed off: human requested", handoffText)
  }
}
