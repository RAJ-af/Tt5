package com.example.mcp

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.net.URI
import java.util.Locale

data class McpServerConfig(
    val id: String,
    val name: String,
    val url: String,
    val enabled: Boolean = true,
)

enum class McpServerStatus(val label: String) {
    IDLE("Idle"),
    CONNECTING("Connecting"),
    CONNECTED("Connected"),
    ERROR("Error"),
}

data class McpToolInfo(
    val serverId: String,
    val serverName: String,
    val serverSlug: String,
    val name: String,
    val description: String,
    val inputSchemaJson: String = "{}",
    val readOnlyHint: Boolean = false,
    val destructiveHint: Boolean = false,
    val requiresConfirmation: Boolean = true,
) {
    /** Gemini function names must be alphanumeric/underscore/dot/dash and <= 64 chars. */
    val qualifiedName: String = buildQualifiedName(serverSlug, name)

    companion object {
        fun buildQualifiedName(serverSlug: String, toolName: String): String {
            val cleanServer = sanitizeToken(serverSlug).take(16).ifBlank { "srv" }
            val cleanTool = sanitizeToken(toolName).take(40).ifBlank { "tool" }
            return "mcp__${cleanServer}__${cleanTool}".take(64)
        }

        fun sanitizeToken(raw: String): String =
            raw.lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9_]+"), "_")
                .trim('_')
    }
}

data class McpServerState(
    val config: McpServerConfig,
    val status: McpServerStatus = McpServerStatus.IDLE,
    val tools: List<McpToolInfo> = emptyList(),
    val sessionId: String? = null,
    val lastCheckedMs: Long = 0L,
    val errorMessage: String? = null,
)

sealed interface UrlValidationResult {
    data class Valid(val normalizedUrl: String) : UrlValidationResult
    data class Invalid(val reason: String) : UrlValidationResult
}

object McpUrlValidator {
    private val blockedHosts = setOf(
        "169.254.169.254",
        "metadata.google.internal",
        "metadata",
    )

    fun validate(rawUrl: String): UrlValidationResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return UrlValidationResult.Invalid("Server URL cannot be empty.")
        val uri = try {
            URI(trimmed)
        } catch (e: Exception) {
            return UrlValidationResult.Invalid("Invalid URL format: ${e.message ?: "parse error"}")
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()
        if (scheme != "https" && scheme != "http") {
            return UrlValidationResult.Invalid("Only https:// or http:// MCP server URLs are allowed.")
        }
        val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
        if (host.isBlank()) {
            return UrlValidationResult.Invalid("URL must include a valid hostname.")
        }
        if (host in blockedHosts || host.startsWith("169.254.")) {
            return UrlValidationResult.Invalid("Metadata/link-local addresses are blocked for safety.")
        }
        if (!uri.userInfo.isNullOrBlank()) {
            return UrlValidationResult.Invalid("Do not put credentials in the URL. Only no-login MCP servers are supported.")
        }
        return UrlValidationResult.Valid(trimmed)
    }
}

object McpSafety {
    private val writeVerbs = listOf(
        "create", "add", "write", "update", "edit", "set", "delete", "remove", "drop",
        "send", "post", "publish", "upload", "execute", "exec", "run", "insert", "patch",
        "put", "modify", "book", "order", "buy", "pay", "transfer", "clear", "archive",
        "append", "move", "rename", "reply", "share", "invite", "submit", "cancel", "destroy",
        "trigger", "deploy", "commit", "push", "merge", "comment", "draft_send", "approve",
    )

    private val readOnlyVerbs = listOf(
        "get", "list", "read", "fetch", "search", "find", "lookup", "query", "describe",
        "inspect", "check", "status", "count", "summary", "summarize", "explain", "view", "show",
    )

    /**
     * Conservative safety classifier: asks the owner before any MCP tool that could mutate
     * external state, unless the server explicitly hints readOnlyHint=true and the name is safe.
     */
    fun requiresWriteConfirmation(
        toolName: String,
        description: String,
        readOnlyHint: Boolean?,
        destructiveHint: Boolean?,
    ): Boolean {
        if (destructiveHint == true) return true
        val lowerName = toolName.lowercase(Locale.ROOT)
        val tokens = lowerName.split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }
        if (tokens.any { it in writeVerbs }) return true
        if (readOnlyHint == true) return false
        // If server explicitly omits hints, still treat clear read-verb-only tools as read if description doesn't imply mutation.
        val lowerDesc = description.lowercase(Locale.ROOT)
        val descTokens = lowerDesc.split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }.toSet()
        val hasWriteInDesc = writeVerbs.any { it in descTokens }
        if (hasWriteInDesc) return true
        if (tokens.isNotEmpty() && tokens.first() in readOnlyVerbs && readOnlyHint == null) {
            return false
        }
        // Unknown safety posture: ask first to honor "ask before any write action".
        return true
    }

    fun wrapUntrusted(sourceLabel: String, content: String): String {
        val safeSource = sourceLabel.replace(Regex("[^a-zA-Z0-9._:/ -]"), "").take(48)
        val safeContent = content
            .replace("</untrusted_data>", "[/untrusted_data]")
            .replace("<untrusted_data", "[untrusted_data")
            .take(4000)
        return "<untrusted_data source=\"mcp:$safeSource\">\n$safeContent\n</untrusted_data>"
    }

    fun summarizeArgs(args: Map<String, JsonElement>): String {
        if (args.isEmpty()) return "(no arguments)"
        return args.entries.joinToString(", ") { (k, v) ->
            val valStr = when (v) {
                is JsonPrimitive -> v.content.take(60)
                is JsonArray -> "[${v.size} items]"
                is JsonObject -> "{${v.size} fields}"
            }
            "$k=$valStr"
        }.take(240)
    }
}
