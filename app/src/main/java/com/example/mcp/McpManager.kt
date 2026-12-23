package com.example.mcp

import android.content.Context
import com.example.tools.IraCardData
import com.example.tools.IraToolResult
import com.example.tools.PendingToolConfirmation
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonElement
import org.json.JSONObject

/**
 * Coordinates user-configured no-login MCP servers, exposes discovered tools as Gemini
 * function declarations, and gates every write/mutating MCP action behind owner confirmation.
 */
class McpManager(
    context: Context,
    private val client: McpClient = McpClient(),
) {
    private val store = McpStore(context)

    private val _servers = MutableStateFlow(
        store.loadServers().map { McpServerState(config = it, status = McpServerStatus.IDLE) }
    )
    val servers: StateFlow<List<McpServerState>> = _servers.asStateFlow()

    fun isMcpTool(qualifiedName: String): Boolean = qualifiedName.startsWith("mcp__")

    fun allActiveTools(): List<McpToolInfo> =
        _servers.value
            .filter { it.config.enabled && it.status == McpServerStatus.CONNECTED }
            .flatMap { it.tools }

    fun asFunctionDeclarations(): List<FunctionDeclaration> =
        allActiveTools().map { tool ->
            val (params, optional) = jsonSchemaToGeminiParams(tool.inputSchemaJson)
            val safetySuffix = if (tool.requiresConfirmation) {
                " [WRITE ACTION: Ira will ask owner confirmation before executing.]"
            } else {
                " [READ-ONLY]"
            }
            FunctionDeclaration(
                name = tool.qualifiedName,
                description = "[MCP: ${tool.serverName}] ${tool.description}$safetySuffix".take(500),
                parameters = params,
                optionalParameters = optional,
            )
        }

    suspend fun addAndConnectServer(name: String, rawUrl: String): Result<McpServerState> {
        val normalized = when (val valid = McpUrlValidator.validate(rawUrl)) {
            is UrlValidationResult.Invalid -> return Result.failure(IllegalArgumentException(valid.reason))
            is UrlValidationResult.Valid -> valid.normalizedUrl
        }
        val existing = _servers.value.map { it.config }
        if (existing.any { it.url.equals(normalized, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("That MCP server URL is already added."))
        }
        val config = store.createConfig(name, normalized)
        val updatedConfigs = existing + config
        store.saveServers(updatedConfigs)
        _servers.update { it + McpServerState(config = config, status = McpServerStatus.CONNECTING) }
        return connectServer(config.id)
    }

    fun removeServer(serverId: String) {
        val updated = _servers.value.filterNot { it.config.id == serverId }
        store.saveServers(updated.map { it.config })
        _servers.value = updated
    }

    suspend fun toggleServer(serverId: String, enabled: Boolean) {
        val updated = _servers.value.map { state ->
            if (state.config.id == serverId) {
                state.copy(
                    config = state.config.copy(enabled = enabled),
                    status = if (enabled) McpServerStatus.IDLE else McpServerStatus.IDLE,
                    errorMessage = if (enabled) null else state.errorMessage,
                )
            } else state
        }
        store.saveServers(updated.map { it.config })
        _servers.value = updated
        if (enabled) {
            connectServer(serverId)
        }
    }

    suspend fun connectServer(serverId: String): Result<McpServerState> {
        val current = _servers.value.firstOrNull { it.config.id == serverId }
            ?: return Result.failure(IllegalArgumentException("MCP server not found."))
        if (!current.config.enabled) {
            return Result.failure(IllegalStateException("${current.config.name} is disabled."))
        }
        _servers.update { list ->
            list.map {
                if (it.config.id == serverId) it.copy(status = McpServerStatus.CONNECTING, errorMessage = null)
                else it
            }
        }
        val res = client.connectAndListTools(current.config)
        val now = System.currentTimeMillis()
        return res.fold(
            onSuccess = { handshake ->
                val newState = current.copy(
                    status = McpServerStatus.CONNECTED,
                    tools = handshake.tools,
                    sessionId = handshake.sessionId,
                    lastCheckedMs = now,
                    errorMessage = null,
                )
                _servers.update { list -> list.map { if (it.config.id == serverId) newState else it } }
                Result.success(newState)
            },
            onFailure = { err ->
                val message = err.localizedMessage?.take(240)
                    ?: err::class.simpleName
                    ?: "Connection failed"
                val newState = current.copy(
                    status = McpServerStatus.ERROR,
                    tools = emptyList(),
                    sessionId = null,
                    lastCheckedMs = now,
                    errorMessage = message,
                )
                _servers.update { list -> list.map { if (it.config.id == serverId) newState else it } }
                Result.failure(err)
            },
        )
    }

    suspend fun refreshAll() {
        _servers.value
            .filter { it.config.enabled }
            .forEach { connectServer(it.config.id) }
    }

    suspend fun executeTool(
        qualifiedName: String,
        args: Map<String, JsonElement>,
        callId: String?,
        confirmedByOwner: Boolean,
    ): IraToolResult {
        val serverState = _servers.value.firstOrNull { state ->
            state.config.enabled &&
                state.status == McpServerStatus.CONNECTED &&
                state.tools.any { it.qualifiedName == qualifiedName }
        }
        val tool = serverState?.tools?.firstOrNull { it.qualifiedName == qualifiedName }
        if (serverState == null || tool == null) {
            return IraToolResult(
                toolName = qualifiedName,
                status = "error",
                verified = false,
                message = "MCP tool '$qualifiedName' is not connected or unavailable.",
            )
        }

        if (tool.requiresConfirmation && !confirmedByOwner) {
            val argsSummary = McpSafety.summarizeArgs(args)
            return IraToolResult(
                toolName = qualifiedName,
                status = "needs_confirmation",
                verified = false,
                message = "Owner confirmation required before running MCP write action '${tool.name}' on ${serverState.config.name}.",
                pendingConfirmation = PendingToolConfirmation(
                    callId = callId,
                    toolName = qualifiedName,
                    category = "MCP_WRITE",
                    title = "Confirm MCP Write: ${tool.name}",
                    summary = "Server: ${serverState.config.name}\nAction: ${tool.name}\nArgs: $argsSummary\n\nExternal write actions always require your approval.",
                    args = args,
                ),
            )
        }

        val callRes = client.callTool(
            server = serverState.config,
            sessionId = serverState.sessionId,
            toolName = tool.name,
            args = args,
        )
        return callRes.fold(
            onSuccess = { out ->
                val wrapped = McpSafety.wrapUntrusted(serverState.config.name, out.text)
                val previewLines = out.rawItems
                    .flatMap { it.lineSequence() }
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .take(5)
                IraToolResult(
                    toolName = qualifiedName,
                    status = if (out.succeeded) "verified" else "error",
                    verified = out.succeeded,
                    message = if (out.succeeded) {
                        "MCP '${tool.name}' on ${serverState.config.name} completed:\n$wrapped"
                    } else {
                        "MCP '${tool.name}' returned an error: ${out.text.take(300)}"
                    },
                    card = IraCardData(
                        cardType = if (out.succeeded) "MCP_RESULT" else "RISK_ALERT",
                        cardTitle = "${serverState.config.name} · ${tool.name}",
                        cardSubtitle = if (out.succeeded) "MCP Verified · untrusted external data" else "MCP Error",
                        cardItems = if (previewLines.isNotEmpty()) previewLines else listOf(out.text.take(240)),
                    ),
                    data = mapOf("server" to serverState.config.name, "mcpTool" to tool.name),
                    listItems = previewLines,
                )
            },
            onFailure = { err ->
                IraToolResult(
                    toolName = qualifiedName,
                    status = "error",
                    verified = false,
                    message = "Failed calling MCP '${tool.name}' on ${serverState.config.name}: ${err.localizedMessage ?: "network error"}",
                )
            },
        )
    }

    companion object {
        fun jsonSchemaToGeminiParams(rawSchema: String): Pair<Map<String, Schema>, List<String>> {
            val schemaObj = runCatching { JSONObject(rawSchema) }.getOrNull() ?: return emptyMap<String, Schema>() to emptyList()
            val propsObj = schemaObj.optJSONObject("properties") ?: return emptyMap<String, Schema>() to emptyList()
            val requiredSet = mutableSetOf<String>()
            schemaObj.optJSONArray("required")?.let { req ->
                for (i in 0 until req.length()) {
                    req.optString(i).takeIf { it.isNotBlank() }?.let(requiredSet::add)
                }
            }
            val params = mutableMapOf<String, Schema>()
            val optional = mutableListOf<String>()
            val keys = propsObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val prop = propsObj.optJSONObject(key) ?: continue
                val desc = prop.optString("description").trim()
                val schema = when (prop.optString("type").lowercase()) {
                    "integer" -> Schema.integer(description = desc.ifBlank { null })
                    "number" -> Schema.double(description = desc.ifBlank { null })
                    "boolean" -> Schema.boolean(description = desc.ifBlank { null })
                    "array" -> Schema.array(
                        items = Schema.string(description = "item"),
                        description = desc.ifBlank { null },
                    )
                    else -> Schema.string(description = desc.ifBlank { null })
                }
                params[key] = schema
                if (key !in requiredSet) optional.add(key)
            }
            return params to optional
        }
    }
}
