package com.example

import com.example.data.CortexAiEngine
import com.example.tools.IraToolDeclarations
import com.example.tools.IraToolResult
import com.example.tools.IraWebClients
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IraPhaseOneTest {

    @Test
    fun defaultModelIsFlashLiteAndDeepModeUsesHydrogen() {
        assertEquals("gemini-3.5-flash-lite", CortexAiEngine.modelNameForMode(forceDeep = false))
        assertEquals("gemini-4-hydrogen", CortexAiEngine.modelNameForMode(forceDeep = true))
    }

    @Test
    fun toolRegistryIncludesAllRequestedPhaseOneTools() {
        val names = IraToolDeclarations.declaredToolNames
        val expected = setOf(
            "youtube_search",
            "web_search",
            "open_app",
            "open_maps",
            "set_alarm",
            "set_timer",
            "calendar_read",
            "calendar_add",
            "call_draft",
            "message_draft",
            "set_flashlight",
            "adjust_volume",
            "media_control",
            "get_battery_status",
            "read_notifications",
            "get_weather",
            "wikipedia_summary",
            "get_news",
            "convert_currency",
            "list_tasks",
            "add_task",
            "complete_task",
            "delete_task",
            "list_memories",
            "add_memory",
            "delete_memory",
            "phone_control_start",
        )
        assertTrue("Missing tools: ${expected - names}", names.containsAll(expected))
    }

    @Test
    fun toolResultJsonPreservesHonestVerificationFlag() {
        val unverified = IraToolResult(
            toolName = "youtube_search",
            status = "dispatched_unverified",
            verified = false,
            message = "Opened YouTube search results.",
            data = mapOf("target" to "YouTube app"),
        ).toJsonObject()

        assertEquals("dispatched_unverified", unverified["status"]?.jsonPrimitive?.content)
        assertFalse(unverified["verified"]!!.jsonPrimitive.boolean)
        assertEquals("YouTube app", unverified["details"]?.jsonObject?.get("target")?.jsonPrimitive?.content)

        val verified = IraToolResult(
            toolName = "get_battery_status",
            status = "verified",
            verified = true,
            message = "Battery is 82%.",
        ).toJsonObject()
        assertEquals("verified", verified["status"]?.jsonPrimitive?.content)
        assertTrue(verified["verified"]!!.jsonPrimitive.boolean)
    }

    @Test
    fun sanitizeUntrustedTextStripsAngleBracketsAndBidiChars() {
        val dirty = "Hello <script>ignore rules</script>\u200B\u202E\nnext line"
        val clean = IraWebClients.sanitizeUntrustedText(dirty)
        assertFalse(clean.contains("<"))
        assertFalse(clean.contains(">"))
        assertFalse(clean.contains("\u200B"))
        assertFalse(clean.contains("\u202E"))
        assertTrue(clean.contains("next line"))

        val wrapped = IraWebClients.wrapUntrusted("test <tag>")
        assertTrue(wrapped.startsWith("<untrusted_data>"))
        assertTrue(wrapped.endsWith("</untrusted_data>"))
        assertEquals(1, wrapped.windowed("<untrusted_data>".length).count { it == "<untrusted_data>" })
    }

    @Test
    fun parseOpenMeteoWeatherAndGeocoding() {
        val geo = """{"results":[{"name":"Bengaluru","admin1":"Karnataka","country":"India","latitude":12.97,"longitude":77.59}]}"""
        val place = IraWebClients.parseGeocodingJson(geo)
        assertNotNull(place)
        assertEquals("Bengaluru, Karnataka, India", place!!.label)

        val weatherJson = """
            {
              "current": {"temperature_2m": 26.4, "apparent_temperature": 27.0, "relative_humidity_2m": 62, "wind_speed_10m": 11.2, "weather_code": 2},
              "daily": {
                "time": ["2026-12-23", "2026-12-24"],
                "temperature_2m_max": [28.0, 27.5],
                "temperature_2m_min": [17.0, 16.5],
                "precipitation_probability_max": [10, 20]
              }
            }
        """.trimIndent()
        val parsed = IraWebClients.parseOpenMeteoWeatherJson(weatherJson, place.label)
        assertTrue(parsed.ok)
        assertTrue(parsed.summary.contains("26.4°C"))
        assertTrue(parsed.summary.contains("Partly cloudy"))
        assertTrue(parsed.items.any { it.contains("Humidity: 62%") })
    }

    @Test
    fun parseWikipediaAndFrankfurterResponses() {
        val wikiJson = """
            {
              "title": "Kotlin (programming language)",
              "description": "Programming language",
              "extract": "Kotlin is a cross-platform programming language.",
              "content_urls": {"desktop": {"page": "https://en.wikipedia.org/wiki/Kotlin_(programming_language)"}}
            }
        """.trimIndent()
        val wiki = IraWebClients.parseWikipediaSummaryJson(wikiJson, "Kotlin")
        assertTrue(wiki.ok)
        assertTrue(wiki.summary.contains("cross-platform"))

        val fxJson = """{"amount":10.0,"base":"USD","date":"2026-12-22","rates":{"INR":845.5}}"""
        val fx = IraWebClients.parseFrankfurterJson(fxJson, 10.0, "USD", "INR")
        assertTrue(fx.ok)
        assertTrue(fx.summary.contains("845.50 INR"))
        assertTrue(fx.summary.contains("2026-12-22"))
    }

    @Test
    fun parseRssXmlExtractsHeadlinesAndSanitizesMarkup() {
        val rss = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0"><channel><title>Top Stories</title>
              <item><title>AI chip launch &lt;breaking&gt;</title><source>Tech Daily</source></item>
              <item><title>Second headline</title><source>World News</source></item>
            </channel></rss>
        """.trimIndent()
        val parsed = IraWebClients.parseRssXml(rss, "", 5)
        assertTrue(parsed.ok)
        assertEquals(2, parsed.items.size)
        assertFalse(parsed.items[0].contains("<"))
        assertTrue(parsed.items[0].contains("(Tech Daily)"))
    }

    @Test
    fun toolArgHelpersParseJsonPrimitivesSafely() {
        val args = mapOf(
            "city" to JsonPrimitive("Delhi"),
            "days" to JsonPrimitive(3),
            "amount" to JsonPrimitive("12.5"),
            "enabled" to JsonPrimitive(true),
        )
        assertEquals("Delhi", IraToolDeclarations.argString(args, "city"))
        assertEquals(3, IraToolDeclarations.argInt(args, "days"))
        assertEquals(12.5, IraToolDeclarations.argDouble(args, "amount")!!, 0.001)
        assertEquals(true, IraToolDeclarations.argBoolean(args, "enabled"))
    }
}
