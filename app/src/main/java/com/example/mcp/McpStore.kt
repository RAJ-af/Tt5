package com.example.mcp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val PREFS_NAME = "ira_mcp_servers"
private const val KEY_SERVERS_JSON = "servers_json"

/**
 * Local-only SharedPreferences store for user-added no-login MCP server URLs.
 * Starts empty — never seeds fake or placeholder servers.
 */
class McpStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadServers(): List<McpServerConfig> {
        val raw = prefs.getString(KEY_SERVERS_JSON, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    val url = obj.optString("url").trim()
                    if (id.isNotBlank() && url.isNotBlank()) {
                        add(
                            McpServerConfig(
                                id = id,
                                name = name.ifBlank { deriveName(url) },
                                url = url,
                                enabled = obj.optBoolean("enabled", true),
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveServers(servers: List<McpServerConfig>) {
        val arr = JSONArray()
        servers.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("url", s.url)
                    put("enabled", s.enabled)
                }
            )
        }
        prefs.edit().putString(KEY_SERVERS_JSON, arr.toString()).apply()
    }

    fun createConfig(name: String, normalizedUrl: String): McpServerConfig =
        McpServerConfig(
            id = "mcp_${UUID.randomUUID().toString().take(8)}",
            name = name.trim().ifBlank { deriveName(normalizedUrl) },
            url = normalizedUrl,
            enabled = true,
        )

    private fun deriveName(url: String): String =
        runCatching { java.net.URI(url).host?.removePrefix("www.") ?: "MCP Server" }
            .getOrDefault("MCP Server")
}
