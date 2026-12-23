package com.example.tools

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

data class IraCardData(
    val cardType: String,
    val cardTitle: String,
    val cardSubtitle: String,
    val cardItems: List<String>,
)

data class PendingToolConfirmation(
    val callId: String?,
    val toolName: String,
    val category: String, // "DELETE" or "SEND"
    val title: String,
    val summary: String,
    val args: Map<String, JsonElement>,
)

/**
 * Structured result returned by every Ira tool execution.
 * status values:
 * - "verified": outcome was directly checked (read-back, API response, Firestore write success).
 * - "dispatched_unverified": Android Intent or media key was launched, but Ira cannot verify inside target app.
 * - "needs_permission": required Android permission or special access is off.
 * - "needs_confirmation": paused because action deletes or sends; awaiting owner confirmation.
 * - "blocked": halted by Guardian emergency stop or sensitive-content safety guard.
 * - "unsupported": unavailable on this build flavor (e.g., Play build excludes screen/notification control).
 * - "error": execution failed honestly.
 */
data class IraToolResult(
    val toolName: String,
    val status: String,
    val verified: Boolean,
    val message: String,
    val card: IraCardData? = null,
    val data: Map<String, String> = emptyMap(),
    val listItems: List<String> = emptyList(),
    val pendingConfirmation: PendingToolConfirmation? = null,
) {
    fun toJsonObject(): JsonObject = buildJsonObject {
        put("tool", toolName)
        put("status", status)
        put("verified", verified)
        put("message", message)
        if (data.isNotEmpty()) {
            put("details", buildJsonObject {
                data.forEach { (k, v) -> put(k, v) }
            })
        }
        if (listItems.isNotEmpty()) {
            put("items", buildJsonArray {
                listItems.take(12).forEach { add(JsonPrimitive(it)) }
            })
        }
    }
}

object IraToolDeclarations {
    private val _declaredNames = mutableSetOf<String>()
    val declaredToolNames: Set<String> get() = _declaredNames.toSet()

    private fun declare(
        name: String,
        description: String,
        parameters: Map<String, Schema>,
        optionalParameters: List<String> = emptyList(),
    ): FunctionDeclaration {
        _declaredNames.add(name)
        return FunctionDeclaration(
            name = name,
            description = description,
            parameters = parameters,
            optionalParameters = optionalParameters,
        )
    }

    val allDeclarations: List<FunctionDeclaration> = listOf(
        declare(
            name = "youtube_search",
            description = "Search YouTube videos for a query (works for English and Hinglish requests like 'YouTube pe X search karo').",
            parameters = mapOf(
                "query" to Schema.string(description = "Search query text for YouTube"),
            ),
        ),
        declare(
            name = "web_search",
            description = "Search Google/web for a query (e.g., 'Google pe X dhoondo').",
            parameters = mapOf(
                "query" to Schema.string(description = "Search query text"),
            ),
        ),
        declare(
            name = "open_app",
            description = "Open any installed Android app by name (e.g., YouTube, WhatsApp, Instagram, Spotify, Chrome, Camera, Settings).",
            parameters = mapOf(
                "appName" to Schema.string(description = "App display name to launch"),
            ),
        ),
        declare(
            name = "open_maps",
            description = "Open Google Maps to search a place, address, or route.",
            parameters = mapOf(
                "query" to Schema.string(description = "Place name, address, or search term for Maps"),
            ),
        ),
        declare(
            name = "set_alarm",
            description = "Open/set an alarm in the device Clock app. Uses 24-hour time (hour 0..23, minute 0..59).",
            parameters = mapOf(
                "hour" to Schema.integer(description = "Hour in 24-hour format (0 to 23)"),
                "minute" to Schema.integer(description = "Minute (0 to 59)"),
                "label" to Schema.string(description = "Optional alarm label or message", nullable = true),
            ),
            optionalParameters = listOf("label"),
        ),
        declare(
            name = "set_timer",
            description = "Open/start a countdown timer in the device Clock app.",
            parameters = mapOf(
                "seconds" to Schema.integer(description = "Total countdown duration in seconds (1 to 86400)"),
                "label" to Schema.string(description = "Optional timer label", nullable = true),
            ),
            optionalParameters = listOf("label"),
        ),
        declare(
            name = "calendar_read",
            description = "Read upcoming events from the user's device Calendar (requires READ_CALENDAR permission).",
            parameters = mapOf(
                "daysAhead" to Schema.integer(description = "Number of days ahead to inspect (1 to 30)", nullable = true),
            ),
            optionalParameters = listOf("daysAhead"),
        ),
        declare(
            name = "calendar_add",
            description = "Open the Calendar app with a pre-filled new event draft (does not silently save without user review).",
            parameters = mapOf(
                "title" to Schema.string(description = "Event title"),
                "startEpochMs" to Schema.integer(description = "Start timestamp in epoch milliseconds, or 0 for next full hour", nullable = true),
                "durationMinutes" to Schema.integer(description = "Duration in minutes (default 60)", nullable = true),
                "description" to Schema.string(description = "Optional event description", nullable = true),
                "location" to Schema.string(description = "Optional event location", nullable = true),
            ),
            optionalParameters = listOf("startEpochMs", "durationMinutes", "description", "location"),
        ),
        declare(
            name = "call_draft",
            description = "Open the Android dialer pre-filled with a phone number (draft only — never places a call automatically).",
            parameters = mapOf(
                "phoneNumber" to Schema.string(description = "Phone number digits (optional + prefix)"),
            ),
        ),
        declare(
            name = "message_draft",
            description = "Prepare an SMS or email draft in the user's messaging/email app. Never silently sends; asks confirmation if user asks to send.",
            parameters = mapOf(
                "channel" to Schema.enumeration(values = listOf("sms", "email"), description = "Draft channel: sms or email"),
                "recipient" to Schema.string(description = "Phone number (for sms) or email address (for email)"),
                "body" to Schema.string(description = "Message body text"),
                "subject" to Schema.string(description = "Email subject line (optional)", nullable = true),
                "userRequestedSend" to Schema.boolean(description = "True if the user explicitly asked to send immediately (triggers confirmation gate)", nullable = true),
            ),
            optionalParameters = listOf("subject", "userRequestedSend"),
        ),
        declare(
            name = "set_flashlight",
            description = "Turn the device camera flashlight/torch ON or OFF.",
            parameters = mapOf(
                "enabled" to Schema.boolean(description = "True to turn torch on, false to turn torch off"),
            ),
        ),
        declare(
            name = "adjust_volume",
            description = "Adjust media, ring, or alarm volume (up, down, mute, or exact percent 0..100).",
            parameters = mapOf(
                "stream" to Schema.enumeration(values = listOf("media", "ring", "alarm"), description = "Audio stream to adjust"),
                "action" to Schema.enumeration(values = listOf("up", "down", "mute", "set_percent"), description = "Volume action"),
                "percent" to Schema.integer(description = "Target percentage 0..100 when action is set_percent", nullable = true),
            ),
            optionalParameters = listOf("percent"),
        ),
        declare(
            name = "media_control",
            description = "Send media playback controls (play_pause, next, previous, stop) to the active media player.",
            parameters = mapOf(
                "action" to Schema.enumeration(values = listOf("play_pause", "next", "previous", "stop"), description = "Media playback action"),
            ),
        ),
        declare(
            name = "get_battery_status",
            description = "Read the phone's real battery percentage, charging state, and temperature.",
            parameters = emptyMap(),
        ),
        declare(
            name = "read_notifications",
            description = "Read recent non-sensitive device notifications (direct build only; banking, UPI, password, and OTP alerts are automatically filtered out).",
            parameters = mapOf(
                "limit" to Schema.integer(description = "Max number of notifications to return (1 to 15)", nullable = true),
                "appFilter" to Schema.string(description = "Optional app name filter (e.g., WhatsApp, Gmail)", nullable = true),
            ),
            optionalParameters = listOf("limit", "appFilter"),
        ),
        declare(
            name = "get_weather",
            description = "Fetch real current weather and 3-day forecast for any city using Open-Meteo.",
            parameters = mapOf(
                "city" to Schema.string(description = "City name (e.g., Delhi, Mumbai, Bengaluru)"),
            ),
        ),
        declare(
            name = "wikipedia_summary",
            description = "Fetch a factual summary for a topic or person from Wikipedia.",
            parameters = mapOf(
                "topic" to Schema.string(description = "Wikipedia topic or title"),
            ),
        ),
        declare(
            name = "get_news",
            description = "Fetch latest news headlines via Google News RSS feed (optionally filtered by topic).",
            parameters = mapOf(
                "query" to Schema.string(description = "Optional news search topic (blank for top India headlines)", nullable = true),
                "limit" to Schema.integer(description = "Max headlines to return (1 to 8)", nullable = true),
            ),
            optionalParameters = listOf("query", "limit"),
        ),
        declare(
            name = "convert_currency",
            description = "Convert an amount between two currencies using live Frankfurter (ECB) exchange rates.",
            parameters = mapOf(
                "amount" to Schema.double(description = "Amount to convert (positive number)"),
                "from" to Schema.string(description = "Source 3-letter ISO currency code (e.g., USD)"),
                "to" to Schema.string(description = "Target 3-letter ISO currency code (e.g., INR)"),
            ),
        ),
        declare(
            name = "list_tasks",
            description = "List the user's saved tasks from Firestore memory.",
            parameters = mapOf(
                "includeCompleted" to Schema.boolean(description = "Include completed/cancelled tasks if true", nullable = true),
            ),
            optionalParameters = listOf("includeCompleted"),
        ),
        declare(
            name = "add_task",
            description = "Save a new task to the user's Firestore Tasks list.",
            parameters = mapOf(
                "title" to Schema.string(description = "Short task title"),
                "objective" to Schema.string(description = "Optional details/objective", nullable = true),
                "priority" to Schema.enumeration(values = listOf("LOW", "MEDIUM", "HIGH", "URGENT"), description = "Task priority", nullable = true),
                "deadlineLabel" to Schema.string(description = "Optional deadline text (e.g., Tomorrow 5pm)", nullable = true),
            ),
            optionalParameters = listOf("objective", "priority", "deadlineLabel"),
        ),
        declare(
            name = "complete_task",
            description = "Mark an existing task as completed (SUCCEEDED) by title match or task ID.",
            parameters = mapOf(
                "query" to Schema.string(description = "Task ID or substring matching the task title"),
            ),
        ),
        declare(
            name = "delete_task",
            description = "Delete a saved task from Firestore. Always requires explicit owner confirmation before deleting.",
            parameters = mapOf(
                "query" to Schema.string(description = "Task ID or substring matching the task title"),
            ),
        ),
        declare(
            name = "list_memories",
            description = "Search or list saved durable memories from Firestore.",
            parameters = mapOf(
                "query" to Schema.string(description = "Optional keyword filter", nullable = true),
            ),
            optionalParameters = listOf("query"),
        ),
        declare(
            name = "add_memory",
            description = "Save a durable fact, decision, or preference to the user's Firestore Memory.",
            parameters = mapOf(
                "title" to Schema.string(description = "Short memory title"),
                "content" to Schema.string(description = "Memory details to remember"),
                "category" to Schema.enumeration(
                    values = listOf("PROJECT", "DECISION", "SPONSOR", "PERSON", "VIDEO", "PAYMENT", "DELIVERABLE", "WORKFLOW"),
                    description = "Memory category",
                    nullable = true,
                ),
            ),
            optionalParameters = listOf("category"),
        ),
        declare(
            name = "delete_memory",
            description = "Delete a saved memory record from Firestore. Always requires explicit owner confirmation before deleting.",
            parameters = mapOf(
                "query" to Schema.string(description = "Memory ID or substring matching the memory title"),
            ),
        ),
        declare(
            name = "phone_control_start",
            description = "Start the direct-build AccessibilityService screen control loop (max 15 steps) for complex multi-step UI goals that don't have a direct tool.",
            parameters = mapOf(
                "goal" to Schema.string(description = "Clear goal to execute step-by-step on screen"),
            ),
        ),
    )

    fun argString(args: Map<String, JsonElement>, key: String): String =
        (args[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

    fun argInt(args: Map<String, JsonElement>, key: String): Int? {
        val prim = args[key] as? JsonPrimitive ?: return null
        return prim.intOrNull ?: prim.doubleOrNull?.toInt() ?: prim.contentOrNull?.toIntOrNull()
    }

    fun argLong(args: Map<String, JsonElement>, key: String): Long? {
        val prim = args[key] as? JsonPrimitive ?: return null
        return prim.contentOrNull?.toLongOrNull() ?: prim.doubleOrNull?.toLong()
    }

    fun argDouble(args: Map<String, JsonElement>, key: String): Double? {
        val prim = args[key] as? JsonPrimitive ?: return null
        return prim.doubleOrNull ?: prim.contentOrNull?.toDoubleOrNull()
    }

    fun argBoolean(args: Map<String, JsonElement>, key: String): Boolean? {
        val prim = args[key] as? JsonPrimitive ?: return null
        return prim.booleanOrNull ?: prim.contentOrNull?.toBooleanStrictOrNull()
    }

    fun jsonArrayToStrings(element: JsonElement?): List<String> =
        (element as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
}
