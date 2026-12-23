package com.example.mcp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicInteger

data class McpHandshakeResult(
    val sessionId: String?,
    val serverName: String,
    val tools: List<McpToolInfo>,
)

data class McpCallResult(
    val succeeded: Boolean,
    val isError: Boolean,
    val text: String,
    val rawItems: List<String>,
)

/**
 * Lightweight zero-dependency MCP Streamable HTTP (JSON-RPC 2.0) client for no-login servers.
 * Supports plain JSON responses, Server-Sent Events (text/event-stream), and Mcp-Session-Id.
 */
class McpClient {
    private val nextRequestId = AtomicInteger(1)

    suspend fun connectAndListTools(server: McpServerConfig): Result<McpHandshakeResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                when (val valid = McpUrlValidator.validate(server.url)) {
                    is UrlValidationResult.Invalid -> throw IllegalArgumentException(valid.reason)
                    is UrlValidationResult.Valid -> Unit
                }

                // 1. initialize
                val initPayload = JSONObject().apply {
                    put("jsonrpc", "2.0")
                    put("id", nextRequestId.getAndIncrement())
                    put("method", "initialize")
                    put(
                        "params",
                        JSONObject().apply {
                            put("protocolVersion", PROTOCOL_VERSION)
                            put("capabilities", JSONObject())
                            put(
                                "clientInfo",
                                JSONObject().apply {
                                    put("name", "Ira")
                                    put("version", "1.0")
                                }
                            )
                        }
                    )
                }

                val initResp = postJsonRpc(server.url, initPayload.toString(), sessionId = null)
                val initJson = parseJsonRpcPayload(initResp.body, initResp.contentType)
                    ?: throw IllegalStateException("Server did not return a valid JSON-RPC initialize response.")
                initJson.optJSONObject("error")?.let { err ->
                    throw IllegalStateException(err.optString("message", "MCP initialize error"))
                }
                val sessionId = initResp.sessionId
                val reportedServerName = initJson.optJSONObject("result")
                    ?.optJSONObject("serverInfo")
                    ?.optString("name")
                    ?.trim()
                    .orEmpty()
                    .ifBlank { server.name }

                // 2. notifications/initialized (best-effort; some stateless servers return 202/204/404)
                runCatching {
                    val notifyPayload = JSONObject().apply {
                        put("jsonrpc", "2.0")
                        put("method", "notifications/initialized")
                    }
                    postJsonRpc(server.url, notifyPayload.toString(), sessionId = sessionId, acceptEmpty = true)
                }

                // 3. tools/list
                val listPayload = JSONObject().apply {
                    put("jsonrpc", "2.0")
                    put("id", nextRequestId.getAndIncrement())
                    put("method", "tools/list")
                    put("params", JSONObject())
                }
                val listResp = postJsonRpc(server.url, listPayload.toString(), sessionId = sessionId)
                val listJson = parseJsonRpcPayload(listResp.body, listResp.contentType)
                    ?: throw IllegalStateException("Server did not return a valid JSON-RPC tools/list response.")
                listJson.optJSONObject("error")?.let { err ->
                    throw IllegalStateException(err.optString("message", "MCP tools/list error"))
                }

                val toolsArr = listJson.optJSONObject("result")?.optJSONArray("tools") ?: JSONArray()
                val slug = McpToolInfo.sanitizeToken(server.name).ifBlank { server.id.takeLast(6) }
                val tools = parseToolsList(server, slug, toolsArr)

                McpHandshakeResult(
                    sessionId = listResp.sessionId ?: sessionId,
                    serverName = reportedServerName,
                    tools = tools,
                )
            }
        }

    suspend fun callTool(
        server: McpServerConfig,
        sessionId: String?,
        toolName: String,
        args: Map<String, JsonElement>,
    ): Result<McpCallResult> = withContext(Dispatchers.IO) {
        runCatching {
            val argsObj = JSONObject()
            args.forEach { (k, v) ->
                argsObj.put(k, org.json.JSONTokener(v.toString()).nextValue())
            }
            val payload = JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", nextRequestId.getAndIncrement())
                put("method", "tools/call")
                put(
                    "params",
                    JSONObject().apply {
                        put("name", toolName)
                        put("arguments", argsObj)
                    }
                )
            }
            val resp = postJsonRpc(server.url, payload.toString(), sessionId = sessionId)
            val json = parseJsonRpcPayload(resp.body, resp.contentType)
                ?: throw IllegalStateException("Server returned non-JSON response for tools/call.")
            json.optJSONObject("error")?.let { err ->
                val msg = err.optString("message", "MCP tool call failed")
                return@runCatching McpCallResult(
                    succeeded = false,
                    isError = true,
                    text = msg,
                    rawItems = emptyList(),
                )
            }
            val resultObj = json.optJSONObject("result") ?: JSONObject()
            val isError = resultObj.optBoolean("isError", false)
            val contentArr = resultObj.optJSONArray("content") ?: JSONArray()
            val lines = buildList {
                for (i in 0 until contentArr.length()) {
                    val part = contentArr.optJSONObject(i) ?: continue
                    val type = part.optString("type")
                    when (type) {
                        "text" -> part.optString("text").trim().takeIf { it.isNotEmpty() }?.let(::add)
                        "resource" -> {
                            val resText = part.optJSONObject("resource")?.optString("text").orEmpty().trim()
                            if (resText.isNotEmpty()) add(resText)
                        }
                        else -> add("[$type content]")
                    }
                }
            }
            val combined = if (lines.isNotEmpty()) {
                lines.joinToString("\n")
            } else {
                resultObj.toString().take(800)
            }
            McpCallResult(
                succeeded = !isError,
                isError = isError,
                text = combined,
                rawItems = lines,
            )
        }
    }

    private data class HttpRpcResponse(
        val statusCode: Int,
        val contentType: String,
        val sessionId: String?,
        val body: String,
    )

    private fun postJsonRpc(
        urlStr: String,
        bodyJson: String,
        sessionId: String?,
        acceptEmpty: Boolean = false,
    ): HttpRpcResponse {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json, text/event-stream")
            setRequestProperty("User-Agent", "Ira-MCP-Client/1.0")
            if (!sessionId.isNullOrBlank()) {
                setRequestProperty("Mcp-Session-Id", sessionId)
            }
        }
        try {
            conn.outputStream.use { it.write(bodyJson.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val contentType = conn.contentType.orEmpty()
            val returnedSessionId = conn.getHeaderField("Mcp-Session-Id")?.takeIf { it.isNotBlank() }
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText()
            }.orEmpty()

            if (code !in 200..299) {
                val snippet = body.trim().take(180)
                throw IllegalStateException("HTTP $code from MCP server${if (snippet.isNotBlank()) ": $snippet" else ""}")
            }
            if (!acceptEmpty && body.isBlank()) {
                throw IllegalStateException("Empty HTTP $code response from MCP server.")
            }
            return HttpRpcResponse(code, contentType, returnedSessionId, body)
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val PROTOCOL_VERSION = "2024-11-05"
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 12_000

        /** Parses either plain JSON-RPC body or Streamable HTTP SSE `data: {...}` frames. */
        fun parseJsonRpcPayload(rawBody: String, contentType: String = ""): JSONObject? {
            val trimmed = rawBody.trim()
            if (trimmed.isBlank()) return null

            val isSse = contentType.contains("text/event-stream", ignoreCase = true) ||
                trimmed.startsWith("event:") ||
                trimmed.startsWith("data:")

            if (isSse) {
                var lastValid: JSONObject? = null
                trimmed.lineSequence().forEach { line ->
                    val clean = line.trim()
                    if (clean.startsWith("data:")) {
                        val payload = clean.removePrefix("data:").trim()
                        if (payload.isNotBlank() && payload != "[DONE]") {
                            runCatching { JSONObject(payload) }.getOrNull()?.let { obj ->
                                if (obj.has("result") || obj.has("error")) {
                                    lastValid = obj
                                } else if (lastValid == null) {
                                    lastValid = obj
                                }
                            }
                        }
                    }
                }
                if (lastValid != null) return lastValid
            }

            return runCatching { JSONObject(trimmed) }.getOrNull()
        }

        fun parseToolsList(server: McpServerConfig, serverSlug: String, toolsArr: JSONArray): List<McpToolInfo> =
            buildList {
                for (i in 0 until toolsArr.length()) {
                    val obj = toolsArr.optJSONObject(i) ?: continue
                    val toolName = obj.optString("name").trim()
                    if (toolName.isBlank()) continue
                    val description = obj.optString("description").trim()
                    val inputSchema = obj.optJSONObject("inputSchema")?.toString() ?: "{}"
                    val annotations = obj.optJSONObject("annotations")
                    val readOnlyHint = if (annotations != null && annotations.has("readOnlyHint")) {
                        annotations.optBoolean("readOnlyHint")
                    } else null
                    val destructiveHint = if (annotations != null && annotations.has("destructiveHint")) {
                        annotations.optBoolean("destructiveHint")
                    } else null

                    val requiresConfirm = McpSafety.requiresWriteConfirmation(
                        toolName = toolName,
                        description = description,
                        readOnlyHint = readOnlyHint,
                        destructiveHint = destructiveHint,
                    )
                    add(
                        McpToolInfo(
                            serverId = server.id,
                            serverName = server.name,
                            serverSlug = serverSlug,
                            name = toolName,
                            description = description.ifBlank { "MCP tool '$toolName' on ${server.name}" },
                            inputSchemaJson = inputSchema,
                            readOnlyHint = readOnlyHint == true,
                            destructiveHint = destructiveHint == true,
                            requiresConfirmation = requiresConfirm,
                        )
                    )
                }
            }
    }
}
