package com.example.data

import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class ConnectorErrorKind {
    NONE,
    UNAUTHENTICATED,
    DENIED,
    QUOTA,
    TRANSIENT,
    UNAVAILABLE,
}

data class NexusSyncResult(
    val connectorId: String,
    val succeeded: Boolean,
    val summary: String,
    val items: List<String>,
    val errorKind: ConnectorErrorKind = ConnectorErrorKind.NONE,
    val recoveryHint: String = "",
)

/**
 * NEXUS real Google Workspace REST client using user-consented OAuth2 tokens
 * obtained via Play Services AuthorizationClient (no hardcoded secrets, zero mock fallbacks).
 */
object NexusWorkspaceClient {
    const val SCOPE_GMAIL_READ = "https://www.googleapis.com/auth/gmail.readonly"
    const val SCOPE_GMAIL_COMPOSE = "https://www.googleapis.com/auth/gmail.compose"
    const val SCOPE_CALENDAR_READ = "https://www.googleapis.com/auth/calendar.readonly"
    const val SCOPE_DRIVE_READ = "https://www.googleapis.com/auth/drive.readonly"
    const val SCOPE_YOUTUBE_READ = "https://www.googleapis.com/auth/youtube.readonly"

    val ALL_WORKSPACE_SCOPES: List<String> = listOf(
        SCOPE_GMAIL_READ,
        SCOPE_GMAIL_COMPOSE,
        SCOPE_CALENDAR_READ,
        SCOPE_DRIVE_READ,
        SCOPE_YOUTUBE_READ,
    )

    fun buildAuthorizationRequest(scopes: List<String> = ALL_WORKSPACE_SCOPES): AuthorizationRequest =
        AuthorizationRequest.builder()
            .setRequestedScopes(scopes.map { Scope(it) })
            .build()

    fun extractToken(result: AuthorizationResult): String? = result.accessToken

    suspend fun fetchGmailSponsorThreads(accessToken: String): NexusSyncResult = withContext(Dispatchers.IO) {
        val url = "https://gmail.googleapis.com/gmail/v1/users/me/messages?maxResults=5&q=sponsor%20OR%20collaboration%20OR%20invoice"
        val res = httpGet(url, accessToken, "gmail")
        if (res.first != null) return@withContext res.first!!
        val json = JSONObject(res.second.orEmpty())
        val messages = json.optJSONArray("messages")
        if (messages == null || messages.length() == 0) {
            return@withContext NexusSyncResult(
                connectorId = "gmail",
                succeeded = true,
                summary = "Connected (read/draft). No matching sponsor threads found in recent inbox.",
                items = emptyList(),
            )
        }
        val snippets = mutableListOf<String>()
        val count = messages.length().coerceAtMost(4)
        for (i in 0 until count) {
            val id = messages.optJSONObject(i)?.optString("id").orEmpty()
            if (id.isBlank()) continue
            val detail = httpGet(
                "https://gmail.googleapis.com/gmail/v1/users/me/messages/$id?format=metadata&metadataHeaders=Subject&metadataHeaders=From",
                accessToken,
                "gmail",
            )
            if (detail.second != null) {
                val msgObj = JSONObject(detail.second!!)
                val headers = msgObj.optJSONObject("payload")?.optJSONArray("headers")
                var subject = "Sponsor thread"
                var from = ""
                if (headers != null) {
                    for (h in 0 until headers.length()) {
                        val hdr = headers.optJSONObject(h) ?: continue
                        when (hdr.optString("name")) {
                            "Subject" -> subject = hdr.optString("value").ifBlank { subject }
                            "From" -> from = hdr.optString("value")
                        }
                    }
                }
                snippets += if (from.isNotBlank()) "$subject — $from" else subject
            }
        }
        NexusSyncResult(
            connectorId = "gmail",
            succeeded = true,
            summary = "Synced ${snippets.size} sponsor/invoice thread(s). Sending always requires owner approval.",
            items = snippets,
        )
    }

    suspend fun fetchCalendarUpcoming(accessToken: String): NexusSyncResult = withContext(Dispatchers.IO) {
        val nowIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())
        val url = "https://www.googleapis.com/calendar/v3/calendars/primary/events?maxResults=5&singleEvents=true&orderBy=startTime&timeMin=$nowIso"
        val res = httpGet(url, accessToken, "calendar")
        if (res.first != null) return@withContext res.first!!
        val arr = JSONObject(res.second.orEmpty()).optJSONArray("items")
        val events = buildList {
            if (arr != null) {
                for (i in 0 until arr.length().coerceAtMost(5)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val summary = obj.optString("summary", "Busy block")
                    val startObj = obj.optJSONObject("start")
                    val time = startObj?.optString("dateTime")?.take(16)?.replace("T", " ")
                        ?: startObj?.optString("date").orEmpty()
                    add(if (time.isNotBlank()) "$time · $summary" else summary)
                }
            }
        }
        NexusSyncResult(
            connectorId = "calendar",
            succeeded = true,
            summary = if (events.isEmpty()) "Connected (read-only). No upcoming calendar events." else "Synced ${events.size} upcoming event(s).",
            items = events,
        )
    }

    suspend fun fetchDriveRecentAssets(accessToken: String): NexusSyncResult = withContext(Dispatchers.IO) {
        val url = "https://www.googleapis.com/drive/v3/files?pageSize=6&fields=files(id,name,mimeType,modifiedTime)&orderBy=modifiedTime%20desc"
        val res = httpGet(url, accessToken, "drive_sheets")
        if (res.first != null) return@withContext res.first!!
        val arr = JSONObject(res.second.orEmpty()).optJSONArray("files")
        val files = buildList {
            if (arr != null) {
                for (i in 0 until arr.length().coerceAtMost(6)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "Untitled")
                    val modified = obj.optString("modifiedTime").take(10)
                    add(if (modified.isNotBlank()) "$name ($modified)" else name)
                }
            }
        }
        NexusSyncResult(
            connectorId = "drive_sheets",
            succeeded = true,
            summary = if (files.isEmpty()) "Connected (read-only). No recent Drive files found." else "Located ${files.size} recent Drive asset(s).",
            items = files,
        )
    }

    suspend fun fetchYouTubeChannelSummary(accessToken: String): NexusSyncResult = withContext(Dispatchers.IO) {
        val url = "https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics&mine=true"
        val res = httpGet(url, accessToken, "youtube")
        if (res.first != null) return@withContext res.first!!
        val arr = JSONObject(res.second.orEmpty()).optJSONArray("items")
        if (arr == null || arr.length() == 0) {
            return@withContext NexusSyncResult(
                connectorId = "youtube",
                succeeded = true,
                summary = "Connected (read-only). No YouTube channel found on this Google account.",
                items = emptyList(),
            )
        }
        val ch = arr.getJSONObject(0)
        val title = ch.optJSONObject("snippet")?.optString("title").orEmpty().ifBlank { "Channel" }
        val stats = ch.optJSONObject("statistics")
        val subs = stats?.optString("subscriberCount").orEmpty().ifBlank { "hidden" }
        val views = stats?.optString("viewCount").orEmpty().ifBlank { "unavailable" }
        val videos = stats?.optString("videoCount").orEmpty().ifBlank { "0" }
        NexusSyncResult(
            connectorId = "youtube",
            succeeded = true,
            summary = "Live YouTube channel synced (read-only; CTR/retention require YouTube Analytics API).",
            items = listOf(
                "Channel: $title",
                "Subscribers: $subs",
                "Total views: $views",
                "Published videos: $videos",
            ),
        )
    }

    internal fun classifyHttpError(code: Int, connectorId: String, message: String): NexusSyncResult {
        val (kind, hint) = when (code) {
            401 -> ConnectorErrorKind.UNAUTHENTICATED to "Re-authorize Google Workspace access in Control Center."
            403 -> ConnectorErrorKind.DENIED to "Verify the scope was granted on Google OAuth consent and API is enabled."
            429 -> ConnectorErrorKind.QUOTA to "Rate limit or quota reached. Retry later to stay within INR 0 limit."
            500, 502, 503, 504 -> ConnectorErrorKind.TRANSIENT to "Temporary Google API issue. Safe to retry."
            else -> ConnectorErrorKind.UNAVAILABLE to "Check connectivity and API status."
        }
        return NexusSyncResult(
            connectorId = connectorId,
            succeeded = false,
            summary = "HTTP $code: ${message.take(140).ifBlank { kind.name }}",
            items = emptyList(),
            errorKind = kind,
            recoveryHint = hint,
        )
    }

    private fun httpGet(
        urlStr: String,
        accessToken: String,
        connectorId: String,
    ): Pair<NexusSyncResult?, String?> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { BufferedReader(InputStreamReader(it)).use { r -> r.readText() } }.orEmpty()
            if (code in 200..299) {
                null to body
            } else {
                classifyHttpError(code, connectorId, body) to null
            }
        } catch (e: Exception) {
            NexusSyncResult(
                connectorId = connectorId,
                succeeded = false,
                summary = e.localizedMessage ?: "Network error",
                items = emptyList(),
                errorKind = ConnectorErrorKind.TRANSIENT,
                recoveryHint = "Check internet connection and tap Retry.",
            ) to null
        } finally {
            conn?.disconnect()
        }
    }
}
