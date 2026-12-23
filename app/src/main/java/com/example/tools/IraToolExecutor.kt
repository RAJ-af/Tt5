package com.example.tools

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.SystemClock
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.example.core.ControlActionEngine
import com.example.core.GuardianBus
import com.example.data.ItachiRepository
import com.example.data.ItachiTask
import com.example.data.MemoryRecord
import com.example.phonecontrol.PhoneControlFeature
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonElement
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Real device, web, and Firestore tool executor for Ira Gemini function calling.
 * Every result distinguishes honestly between verified outcomes, dispatched-but-unverified
 * intents, missing permissions, confirmation gates, and failures.
 */
class IraToolExecutor(
    private val context: Context,
    private val repository: ItachiRepository,
    private val tasksProvider: () -> List<ItachiTask>,
    private val memoriesProvider: () -> List<MemoryRecord>,
    private val mcpManager: com.example.mcp.McpManager? = null,
) {
    private val appCtx = context.applicationContext

    suspend fun execute(
        toolName: String,
        args: Map<String, JsonElement>,
        callId: String? = null,
        confirmedByOwner: Boolean = false,
    ): IraToolResult {
        if (toolName in DEVICE_ACTION_TOOLS && GuardianBus.emergencyHalted.value) {
            return IraToolResult(
                toolName = toolName,
                status = "blocked",
                verified = false,
                message = "Blocked: Guardian Emergency Stop is active. Resume Guardian to run device actions.",
            )
        }

        if (mcpManager != null && mcpManager.isMcpTool(toolName)) {
            if (GuardianBus.emergencyHalted.value) {
                return IraToolResult(
                    toolName = toolName,
                    status = "blocked",
                    verified = false,
                    message = "Blocked: Guardian Emergency Stop is active. Resume Guardian to run MCP tools.",
                )
            }
            return mcpManager.executeTool(
                qualifiedName = toolName,
                args = args,
                callId = callId,
                confirmedByOwner = confirmedByOwner,
            )
        }

        return when (toolName) {
            "youtube_search" -> execYouTubeSearch(args)
            "web_search" -> execWebSearch(args)
            "open_app" -> execOpenApp(args)
            "open_maps" -> execOpenMaps(args)
            "set_alarm" -> execSetAlarm(args)
            "set_timer" -> execSetTimer(args)
            "calendar_read" -> execCalendarRead(args)
            "calendar_add" -> execCalendarAdd(args)
            "call_draft" -> execCallDraft(args)
            "message_draft" -> execMessageDraft(args, callId, confirmedByOwner)
            "set_flashlight" -> execSetFlashlight(args)
            "adjust_volume" -> execAdjustVolume(args)
            "media_control" -> execMediaControl(args)
            "get_battery_status" -> execBatteryStatus()
            "read_notifications" -> execReadNotifications(args)
            "get_weather" -> execWeather(args)
            "wikipedia_summary" -> execWikipedia(args)
            "get_news" -> execNews(args)
            "convert_currency" -> execCurrency(args)
            "list_tasks" -> execListTasks(args)
            "add_task" -> execAddTask(args)
            "complete_task" -> execCompleteTask(args)
            "delete_task" -> execDeleteTask(args, callId, confirmedByOwner)
            "list_memories" -> execListMemories(args)
            "add_memory" -> execAddMemory(args)
            "delete_memory" -> execDeleteMemory(args, callId, confirmedByOwner)
            "phone_control_start" -> execPhoneControlStart(args)
            else -> IraToolResult(
                toolName = toolName,
                status = "unsupported",
                verified = false,
                message = "Unknown or unsupported tool: $toolName",
            )
        }
    }

    private fun execYouTubeSearch(args: Map<String, JsonElement>): IraToolResult {
        val query = IraToolDeclarations.argString(args, "query")
        val res = ControlActionEngine.openYouTubeSearch(appCtx, query)
        return IraToolResult(
            toolName = "youtube_search",
            status = if (res.succeeded) "dispatched_unverified" else "error",
            verified = false,
            message = if (res.succeeded) {
                "${res.evidence} (Intent dispatched; Ira cannot verify what is playing inside YouTube.)"
            } else {
                res.evidence
            },
            data = mapOf("target" to res.target, "query" to query),
        )
    }

    private fun execWebSearch(args: Map<String, JsonElement>): IraToolResult {
        val query = IraToolDeclarations.argString(args, "query")
        val res = ControlActionEngine.openGoogleSearch(appCtx, query)
        return IraToolResult(
            toolName = "web_search",
            status = if (res.succeeded) "dispatched_unverified" else "error",
            verified = false,
            message = if (res.succeeded) {
                "${res.evidence} (Intent dispatched; Ira cannot verify loaded web results.)"
            } else {
                res.evidence
            },
            data = mapOf("target" to res.target, "query" to query),
        )
    }

    private fun execOpenApp(args: Map<String, JsonElement>): IraToolResult {
        val appName = IraToolDeclarations.argString(args, "appName")
        val res = ControlActionEngine.openInstalledApp(appCtx, appName)
        return IraToolResult(
            toolName = "open_app",
            status = if (res.succeeded) "dispatched_unverified" else "error",
            verified = false,
            message = if (res.succeeded) {
                "${res.evidence} (Launch intent sent; Android does not confirm screen focus here.)"
            } else {
                res.evidence
            },
            data = mapOf("target" to res.target),
        )
    }

    private fun execOpenMaps(args: Map<String, JsonElement>): IraToolResult {
        val query = IraToolDeclarations.argString(args, "query")
        if (query.isBlank()) {
            return IraToolResult("open_maps", "error", false, "Map query is empty.")
        }
        val uri = Uri.parse("geo:0,0?q=${Uri.encode(query)}")
        val mapsIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            appCtx.startActivity(mapsIntent)
            IraToolResult(
                toolName = "open_maps",
                status = "dispatched_unverified",
                verified = false,
                message = "Dispatched Maps search for \"$query\". (Cannot verify map screen state.)",
                card = IraCardData("MAP_ROUTE", "Maps Search", "Google Maps intent dispatched", listOf(query)),
            )
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_VIEW, uri).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            try {
                appCtx.startActivity(fallback)
                IraToolResult(
                    toolName = "open_maps",
                    status = "dispatched_unverified",
                    verified = false,
                    message = "Dispatched generic map handler for \"$query\".",
                )
            } catch (e: Exception) {
                IraToolResult("open_maps", "error", false, "Could not open Maps: ${e.localizedMessage ?: "no handler"}")
            }
        }
    }

    private fun execSetAlarm(args: Map<String, JsonElement>): IraToolResult {
        val hour = IraToolDeclarations.argInt(args, "hour")
        val minute = IraToolDeclarations.argInt(args, "minute") ?: 0
        val label = IraToolDeclarations.argString(args, "label").ifBlank { "Ira Alarm" }
        if (hour == null || hour !in 0..23 || minute !in 0..59) {
            return IraToolResult("set_alarm", "error", false, "Provide a valid 24-hour time (hour 0..23, minute 0..59).")
        }
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.take(60))
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startIntentUnverified(
            toolName = "set_alarm",
            intent = intent,
            successMsg = String.format(Locale.US, "Opened Clock to set alarm for %02d:%02d (%s). Please confirm it in Clock since Ira cannot verify the saved alarm.", hour, minute, label),
            errorPrefix = "Could not open Clock app for alarm",
            card = IraCardData("TIMELINE", "Alarm Draft", "Clock app opened — verify in Clock", listOf(String.format(Locale.US, "%02d:%02d · %s", hour, minute, label))),
        )
    }

    private fun execSetTimer(args: Map<String, JsonElement>): IraToolResult {
        val seconds = IraToolDeclarations.argInt(args, "seconds")
        val label = IraToolDeclarations.argString(args, "label").ifBlank { "Ira Timer" }
        if (seconds == null || seconds !in 1..86_400) {
            return IraToolResult("set_timer", "error", false, "Provide a timer duration between 1 and 86400 seconds.")
        }
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.take(60))
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val mins = seconds / 60
        val rem = seconds % 60
        val human = if (mins > 0) "${mins}m ${rem}s" else "${rem}s"
        return startIntentUnverified(
            toolName = "set_timer",
            intent = intent,
            successMsg = "Opened Clock timer for $human ($label). Verify in Clock that the timer started.",
            errorPrefix = "Could not open Clock app for timer",
            card = IraCardData("TIMELINE", "Timer Draft", "Clock app opened — verify in Clock", listOf("$human · $label")),
        )
    }

    private fun execCalendarRead(args: Map<String, JsonElement>): IraToolResult {
        val granted = ContextCompat.checkSelfPermission(appCtx, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            return IraToolResult(
                toolName = "calendar_read",
                status = "needs_permission",
                verified = false,
                message = "Calendar permission (READ_CALENDAR) is required to read upcoming events. Please grant it when prompted.",
            )
        }
        val daysAhead = (IraToolDeclarations.argInt(args, "daysAhead") ?: 7).coerceIn(1, 30)
        val now = System.currentTimeMillis()
        val end = now + daysAhead * 86_400_000L
        val fmt = SimpleDateFormat("EEE d MMM, HH:mm", Locale.getDefault())
        val items = mutableListOf<String>()
        return try {
            val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
                .appendPath(now.toString())
                .appendPath(end.toString())
                .build()
            val projection = arrayOf(
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.EVENT_LOCATION,
            )
            appCtx.contentResolver.query(
                uri,
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { cursor ->
                val titleIdx = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val beginIdx = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val locIdx = cursor.getColumnIndex(CalendarContract.Instances.EVENT_LOCATION)
                while (cursor.moveToNext() && items.size < 10) {
                    val title = IraWebClients.sanitizeUntrustedText(cursor.getString(titleIdx).orEmpty(), 80).ifBlank { "(Untitled)" }
                    val begin = cursor.getLong(beginIdx)
                    val loc = IraWebClients.sanitizeUntrustedText(cursor.getString(locIdx).orEmpty(), 40)
                    val suffix = if (loc.isNotBlank()) " @ $loc" else ""
                    items.add("${fmt.format(Date(begin))} · $title$suffix")
                }
            }
            val msg = if (items.isEmpty()) {
                "No calendar events found in the next $daysAhead day(s)."
            } else {
                "Found ${items.size} upcoming calendar event(s) in the next $daysAhead day(s): " + IraWebClients.wrapUntrusted(items.joinToString("; "))
            }
            IraToolResult(
                toolName = "calendar_read",
                status = "verified",
                verified = true,
                message = msg,
                card = if (items.isNotEmpty()) IraCardData("TIMELINE", "Upcoming Calendar", "Next $daysAhead day(s) · Verified", items.take(5)) else null,
                listItems = items,
            )
        } catch (e: Exception) {
            IraToolResult("calendar_read", "error", false, "Failed to read calendar: ${e.localizedMessage ?: e::class.simpleName}")
        }
    }

    private fun execCalendarAdd(args: Map<String, JsonElement>): IraToolResult {
        val title = IraToolDeclarations.argString(args, "title")
        if (title.isBlank()) {
            return IraToolResult("calendar_add", "error", false, "Event title is required.")
        }
        val startArg = IraToolDeclarations.argLong(args, "startEpochMs") ?: 0L
        val startMs = if (startArg > 1_000_000_000_000L) startArg else {
            Calendar.getInstance().apply {
                add(Calendar.HOUR_OF_DAY, 1)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
        val durationMin = (IraToolDeclarations.argInt(args, "durationMinutes") ?: 60).coerceIn(5, 720)
        val endMs = startMs + durationMin * 60_000L
        val desc = IraToolDeclarations.argString(args, "description")
        val loc = IraToolDeclarations.argString(args, "location")

        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title.take(120))
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMs)
            if (desc.isNotBlank()) putExtra(CalendarContract.Events.DESCRIPTION, desc.take(500))
            if (loc.isNotBlank()) putExtra(CalendarContract.Events.EVENT_LOCATION, loc.take(120))
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startIntentUnverified(
            toolName = "calendar_add",
            intent = intent,
            successMsg = "Opened Calendar with a pre-filled draft for \"$title\". Tap Save in Calendar to add it (Ira cannot verify until you save).",
            errorPrefix = "Could not open Calendar editor",
            card = IraCardData("TIMELINE", "Calendar Event Draft", "Save inside Calendar app", listOf("$title ($durationMin min)")),
        )
    }

    private fun execCallDraft(args: Map<String, JsonElement>): IraToolResult {
        val raw = IraToolDeclarations.argString(args, "phoneNumber")
        val cleaned = raw.filter { it.isDigit() || it == '+' || it == '#' || it == '*' }
        if (cleaned.length < 3) {
            return IraToolResult("call_draft", "error", false, "Provide a valid phone number to open in the dialer.")
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startIntentUnverified(
            toolName = "call_draft",
            intent = intent,
            successMsg = "Opened dialer draft for $cleaned. No call was placed automatically.",
            errorPrefix = "Could not open phone dialer",
        )
    }

    private fun execMessageDraft(
        args: Map<String, JsonElement>,
        callId: String?,
        confirmedByOwner: Boolean,
    ): IraToolResult {
        val channel = IraToolDeclarations.argString(args, "channel").lowercase(Locale.ROOT).ifBlank { "sms" }
        val recipient = IraToolDeclarations.argString(args, "recipient")
        val body = IraToolDeclarations.argString(args, "body")
        val subject = IraToolDeclarations.argString(args, "subject")
        val userRequestedSend = IraToolDeclarations.argBoolean(args, "userRequestedSend") == true

        if (recipient.isBlank() && body.isBlank()) {
            return IraToolResult("message_draft", "error", false, "Provide recipient or message text for the draft.")
        }
        if (userRequestedSend && !confirmedByOwner) {
            val preview = if (channel == "email") {
                "Open email draft to $recipient (Subject: ${subject.ifBlank { "(none)" }}): ${body.take(160)}"
            } else {
                "Open SMS draft to $recipient: ${body.take(160)}"
            }
            return IraToolResult(
                toolName = "message_draft",
                status = "needs_confirmation",
                verified = false,
                message = "Paused for owner confirmation before preparing this send request.",
                pendingConfirmation = PendingToolConfirmation(
                    callId = callId,
                    toolName = "message_draft",
                    category = "SEND",
                    title = if (channel == "email") "Confirm Email Draft" else "Confirm Message Draft",
                    summary = "$preview\nNote: Ira only opens a draft and never auto-sends.",
                    args = args,
                ),
            )
        }

        val intent = if (channel == "email") {
            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
                if (recipient.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
                if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject.take(140))
                if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body.take(2000))
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            val uri = if (recipient.isNotBlank()) Uri.parse("smsto:${Uri.encode(recipient)}") else Uri.parse("smsto:")
            Intent(Intent.ACTION_SENDTO, uri).apply {
                if (body.isNotBlank()) putExtra("sms_body", body.take(1000))
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        return startIntentUnverified(
            toolName = "message_draft",
            intent = intent,
            successMsg = "Opened ${channel.uppercase(Locale.ROOT)} draft for ${recipient.ifBlank { "recipient" }}. Message has NOT been sent — review and send manually.",
            errorPrefix = "Could not open ${channel.uppercase(Locale.ROOT)} app",
            card = IraCardData(
                "FACT",
                "${channel.uppercase(Locale.ROOT)} Draft Ready",
                "Not sent — review inside app",
                listOfNotNull(
                    recipient.takeIf { it.isNotBlank() }?.let { "To: $it" },
                    subject.takeIf { it.isNotBlank() && channel == "email" }?.let { "Subject: $it" },
                    body.takeIf { it.isNotBlank() }?.take(140),
                ),
            ),
        )
    }

    private suspend fun execSetFlashlight(args: Map<String, JsonElement>): IraToolResult {
        val enabled = IraToolDeclarations.argBoolean(args, "enabled")
            ?: return IraToolResult("set_flashlight", "error", false, "Specify enabled=true or false.")
        val cm = appCtx.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return IraToolResult("set_flashlight", "error", false, "Camera service unavailable on this device.")
        return try {
            val torchCameraId = cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return IraToolResult("set_flashlight", "unsupported", false, "No camera flashlight hardware found on this device.")

            var observedState: Boolean? = null
            val callback = object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, mode: Boolean) {
                    if (cameraId == torchCameraId) observedState = mode
                }
            }
            cm.registerTorchCallback(callback, null)
            try {
                cm.setTorchMode(torchCameraId, enabled)
                delay(180L)
            } finally {
                cm.unregisterTorchCallback(callback)
            }

            val word = if (enabled) "ON" else "OFF"
            if (observedState == enabled) {
                IraToolResult(
                    toolName = "set_flashlight",
                    status = "verified",
                    verified = true,
                    message = "Flashlight verified $word.",
                    data = mapOf("enabled" to enabled.toString()),
                )
            } else {
                IraToolResult(
                    toolName = "set_flashlight",
                    status = "dispatched_unverified",
                    verified = false,
                    message = "Requested flashlight $word, but hardware did not confirm state change yet.",
                )
            }
        } catch (e: Exception) {
            IraToolResult("set_flashlight", "error", false, "Flashlight failed: ${e.localizedMessage ?: e::class.simpleName}")
        }
    }

    private fun execAdjustVolume(args: Map<String, JsonElement>): IraToolResult {
        val streamName = IraToolDeclarations.argString(args, "stream").lowercase(Locale.ROOT).ifBlank { "media" }
        val action = IraToolDeclarations.argString(args, "action").lowercase(Locale.ROOT)
        val percent = IraToolDeclarations.argInt(args, "percent")
        val audio = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return IraToolResult("adjust_volume", "error", false, "AudioManager unavailable.")
        val stream = when (streamName) {
            "ring" -> AudioManager.STREAM_RING
            "alarm" -> AudioManager.STREAM_ALARM
            else -> AudioManager.STREAM_MUSIC
        }
        return try {
            val max = audio.getStreamMaxVolume(stream).coerceAtLeast(1)
            val before = audio.getStreamVolume(stream)
            val target = when (action) {
                "up" -> (before + (max / 10).coerceAtLeast(1)).coerceAtMost(max)
                "down" -> (before - (max / 10).coerceAtLeast(1)).coerceAtLeast(0)
                "mute" -> 0
                "set_percent" -> {
                    val p = (percent ?: return IraToolResult("adjust_volume", "error", false, "Specify percent (0..100).")).coerceIn(0, 100)
                    ((p / 100.0) * max).roundToInt().coerceIn(0, max)
                }
                else -> return IraToolResult("adjust_volume", "error", false, "Unsupported volume action: $action")
            }
            audio.setStreamVolume(stream, target, AudioManager.FLAG_SHOW_UI)
            val after = audio.getStreamVolume(stream)
            val afterPct = ((after.toDouble() / max) * 100).roundToInt()
            val verified = after == target
            IraToolResult(
                toolName = "adjust_volume",
                status = if (verified) "verified" else "dispatched_unverified",
                verified = verified,
                message = if (verified) {
                    "Verified $streamName volume is now $after/$max ($afterPct%)."
                } else {
                    "Requested $streamName volume $target/$max, device currently reports $after/$max ($afterPct%)."
                },
                data = mapOf("stream" to streamName, "volume" to "$after/$max", "percent" to "$afterPct%"),
            )
        } catch (e: SecurityException) {
            IraToolResult("adjust_volume", "needs_permission", false, "Android blocked changing $streamName volume (check Do Not Disturb access).")
        } catch (e: Exception) {
            IraToolResult("adjust_volume", "error", false, "Volume change failed: ${e.localizedMessage ?: e::class.simpleName}")
        }
    }

    private fun execMediaControl(args: Map<String, JsonElement>): IraToolResult {
        val action = IraToolDeclarations.argString(args, "action").lowercase(Locale.ROOT)
        val keyCode = when (action) {
            "play_pause" -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "previous" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            "stop" -> KeyEvent.KEYCODE_MEDIA_STOP
            else -> return IraToolResult("media_control", "error", false, "Unsupported media action: $action")
        }
        val audio = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return IraToolResult("media_control", "error", false, "AudioManager unavailable.")
        return try {
            val now = SystemClock.uptimeMillis()
            audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
            IraToolResult(
                toolName = "media_control",
                status = "dispatched_unverified",
                verified = false,
                message = "Sent media key \"$action\". Android does not report whether the active player responded.",
            )
        } catch (e: Exception) {
            IraToolResult("media_control", "error", false, "Media control failed: ${e.localizedMessage ?: e::class.simpleName}")
        }
    }

    private fun execBatteryStatus(): IraToolResult {
        val sticky = appCtx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return IraToolResult("get_battery_status", "error", false, "Battery status broadcast unavailable.")
        val level = sticky.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = sticky.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = if (level >= 0) ((level * 100f) / scale).roundToInt() else -1
        val status = sticky.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val statusLabel = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
            else -> "Unknown"
        }
        val tempTenths = sticky.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        val tempC = tempTenths / 10.0
        val plugged = sticky.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val source = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "Battery"
        }
        val items = listOf(
            "Level: ${if (pct >= 0) "$pct%" else "Unknown"}",
            "State: $statusLabel ($source)",
            "Temperature: ${String.format(Locale.US, "%.1f", tempC)}°C",
        )
        return IraToolResult(
            toolName = "get_battery_status",
            status = "verified",
            verified = true,
            message = "Battery is ${if (pct >= 0) "$pct%" else "unknown"}, $statusLabel ($source), ${String.format(Locale.US, "%.1f", tempC)}°C.",
            card = IraCardData("METRICS", "Battery Status", "Verified device telemetry", items),
            data = mapOf("percent" to "$pct%", "state" to statusLabel, "tempC" to "$tempC"),
        )
    }

    private fun execReadNotifications(args: Map<String, JsonElement>): IraToolResult {
        val limit = (IraToolDeclarations.argInt(args, "limit") ?: 8).coerceIn(1, 15)
        val appFilter = IraToolDeclarations.argString(args, "appFilter")
        val res = PhoneControlFeature.readNotifications(appCtx, limit, appFilter)
        val lines = res.items.map { item ->
            IraWebClients.sanitizeUntrustedText("${item.appLabel}: ${item.title} — ${item.text}", 180)
        }
        val message = if (lines.isEmpty()) {
            res.message
        } else {
            "${res.message} ${IraWebClients.wrapUntrusted(lines.joinToString(" | "))}"
        }
        return IraToolResult(
            toolName = "read_notifications",
            status = res.status,
            verified = res.verified,
            message = message,
            card = if (lines.isNotEmpty()) IraCardData("FACT", "Recent Notifications", "Filtered (no OTP/banking)", lines.take(5)) else null,
            listItems = lines,
        )
    }

    private suspend fun execWeather(args: Map<String, JsonElement>): IraToolResult {
        val city = IraToolDeclarations.argString(args, "city")
        val res = IraWebClients.fetchWeather(city)
        return webResultToToolResult("get_weather", "METRICS", res)
    }

    private suspend fun execWikipedia(args: Map<String, JsonElement>): IraToolResult {
        val topic = IraToolDeclarations.argString(args, "topic")
        val res = IraWebClients.fetchWikipediaSummary(topic)
        return webResultToToolResult("wikipedia_summary", "FACT", res)
    }

    private suspend fun execNews(args: Map<String, JsonElement>): IraToolResult {
        val query = IraToolDeclarations.argString(args, "query")
        val limit = (IraToolDeclarations.argInt(args, "limit") ?: 5).coerceIn(1, 8)
        val res = IraWebClients.fetchNewsRss(query, limit)
        return webResultToToolResult("get_news", "FACT", res)
    }

    private suspend fun execCurrency(args: Map<String, JsonElement>): IraToolResult {
        val amount = IraToolDeclarations.argDouble(args, "amount") ?: 1.0
        val from = IraToolDeclarations.argString(args, "from")
        val to = IraToolDeclarations.argString(args, "to")
        val res = IraWebClients.convertCurrency(amount, from, to)
        return webResultToToolResult("convert_currency", "METRICS", res)
    }

    private fun webResultToToolResult(toolName: String, cardType: String, res: WebFetchResult): IraToolResult =
        IraToolResult(
            toolName = toolName,
            status = if (res.ok) "verified" else "error",
            verified = res.ok,
            message = if (res.ok) IraWebClients.wrapUntrusted(res.summary) else res.summary,
            card = if (res.ok && res.items.isNotEmpty()) IraCardData(cardType, res.title, res.source, res.items.take(5)) else null,
            listItems = res.items,
        )

    private fun execListTasks(args: Map<String, JsonElement>): IraToolResult {
        val includeCompleted = IraToolDeclarations.argBoolean(args, "includeCompleted") == true
        val tasks = tasksProvider().filter { includeCompleted || it.status !in listOf("SUCCEEDED", "CANCELLED") }
        val lines = tasks.take(10).map { "[${it.priority}] ${it.title} (${it.status})" }
        return IraToolResult(
            toolName = "list_tasks",
            status = "verified",
            verified = true,
            message = if (lines.isEmpty()) "No matching tasks found." else "Found ${tasks.size} task(s): ${lines.joinToString("; ")}",
            card = if (lines.isNotEmpty()) IraCardData("CHECKLIST", "Tasks", "${tasks.size} record(s) from Firestore", lines.take(5)) else null,
            listItems = lines,
        )
    }

    private suspend fun execAddTask(args: Map<String, JsonElement>): IraToolResult {
        val title = IraToolDeclarations.argString(args, "title")
        if (title.isBlank()) return IraToolResult("add_task", "error", false, "Task title is empty.")
        val objective = IraToolDeclarations.argString(args, "objective")
        val priority = IraToolDeclarations.argString(args, "priority").uppercase(Locale.ROOT)
            .takeIf { it in setOf("LOW", "MEDIUM", "HIGH", "URGENT") } ?: "MEDIUM"
        val deadline = IraToolDeclarations.argString(args, "deadlineLabel")
        val res = repository.addTask(
            title = title,
            objective = objective,
            priority = priority,
            routingPath = "FAST",
            trigger = "IRA_TOOL",
            deadlineLabel = deadline,
        )
        return if (res.isSuccess) {
            IraToolResult(
                toolName = "add_task",
                status = "verified",
                verified = true,
                message = "Saved task \"$title\" ($priority) to Firestore.",
                card = IraCardData("CHECKLIST", "Task Saved", "Verified in Firestore", listOf(title)),
            )
        } else {
            IraToolResult("add_task", "error", false, "Failed to save task: ${res.exceptionOrNull()?.localizedMessage}")
        }
    }

    private suspend fun execCompleteTask(args: Map<String, JsonElement>): IraToolResult {
        val query = IraToolDeclarations.argString(args, "query")
        val match = findTask(query) ?: return IraToolResult("complete_task", "error", false, "No task matched \"$query\".")
        val res = repository.updateTask(match.id, mapOf("status" to "SUCCEEDED", "evidence" to "Completed via Ira"))
        return if (res.isSuccess) {
            IraToolResult("complete_task", "verified", true, "Marked task \"${match.title}\" as completed.")
        } else {
            IraToolResult("complete_task", "error", false, "Failed to update task: ${res.exceptionOrNull()?.localizedMessage}")
        }
    }

    private suspend fun execDeleteTask(
        args: Map<String, JsonElement>,
        callId: String?,
        confirmedByOwner: Boolean,
    ): IraToolResult {
        val query = IraToolDeclarations.argString(args, "query")
        val match = findTask(query) ?: return IraToolResult("delete_task", "error", false, "No task matched \"$query\".")
        if (!confirmedByOwner) {
            return IraToolResult(
                toolName = "delete_task",
                status = "needs_confirmation",
                verified = false,
                message = "Paused: asking owner to confirm deleting task \"${match.title}\".",
                pendingConfirmation = PendingToolConfirmation(
                    callId = callId,
                    toolName = "delete_task",
                    category = "DELETE",
                    title = "Delete Task?",
                    summary = "Permanently delete task \"${match.title}\" (${match.status})?",
                    args = args,
                ),
            )
        }
        val res = repository.deleteTask(match.id)
        return if (res.isSuccess) {
            IraToolResult("delete_task", "verified", true, "Deleted task \"${match.title}\".")
        } else {
            IraToolResult("delete_task", "error", false, "Failed to delete task: ${res.exceptionOrNull()?.localizedMessage}")
        }
    }

    private fun execListMemories(args: Map<String, JsonElement>): IraToolResult {
        val q = IraToolDeclarations.argString(args, "query").lowercase(Locale.ROOT)
        val filtered = memoriesProvider().filter { mem ->
            mem.confirmationStatus != "SUPERSEDED" &&
                (q.isBlank() || mem.title.lowercase(Locale.ROOT).contains(q) || mem.content.lowercase(Locale.ROOT).contains(q))
        }
        val lines = filtered.take(10).map { "${it.title} (${it.category}): ${it.content.take(90)}" }
        return IraToolResult(
            toolName = "list_memories",
            status = "verified",
            verified = true,
            message = if (lines.isEmpty()) "No matching memories found." else "Found ${filtered.size} memory record(s): ${lines.joinToString("; ")}",
            card = if (lines.isNotEmpty()) IraCardData("FACT", "Saved Memories", "${filtered.size} record(s)", lines.take(5)) else null,
            listItems = lines,
        )
    }

    private suspend fun execAddMemory(args: Map<String, JsonElement>): IraToolResult {
        val title = IraToolDeclarations.argString(args, "title")
        val content = IraToolDeclarations.argString(args, "content")
        val category = IraToolDeclarations.argString(args, "category").uppercase(Locale.ROOT)
            .takeIf { it in setOf("PROJECT", "DECISION", "SPONSOR", "PERSON", "VIDEO", "PAYMENT", "DELIVERABLE", "WORKFLOW") }
            ?: "DECISION"
        if (title.isBlank() || content.isBlank()) {
            return IraToolResult("add_memory", "error", false, "Both title and content are required to save a memory.")
        }
        val res = repository.addMemory(
            category = category,
            title = title,
            content = content,
            source = "Ira conversation",
            confidence = 1.0,
            confirmationStatus = "CONFIRMED",
        )
        return if (res.isSuccess) {
            IraToolResult(
                toolName = "add_memory",
                status = "verified",
                verified = true,
                message = "Saved memory \"$title\" ($category) to Firestore.",
                card = IraCardData("FACT", "Memory Saved", "Verified in Firestore", listOf(title, content.take(140))),
            )
        } else {
            IraToolResult("add_memory", "error", false, "Failed to save memory: ${res.exceptionOrNull()?.localizedMessage}")
        }
    }

    private suspend fun execDeleteMemory(
        args: Map<String, JsonElement>,
        callId: String?,
        confirmedByOwner: Boolean,
    ): IraToolResult {
        val query = IraToolDeclarations.argString(args, "query")
        val match = findMemory(query) ?: return IraToolResult("delete_memory", "error", false, "No memory matched \"$query\".")
        if (!confirmedByOwner) {
            return IraToolResult(
                toolName = "delete_memory",
                status = "needs_confirmation",
                verified = false,
                message = "Paused: asking owner to confirm deleting memory \"${match.title}\".",
                pendingConfirmation = PendingToolConfirmation(
                    callId = callId,
                    toolName = "delete_memory",
                    category = "DELETE",
                    title = "Delete Memory?",
                    summary = "Permanently delete memory \"${match.title}\"?",
                    args = args,
                ),
            )
        }
        val res = repository.deleteMemory(match.id)
        return if (res.isSuccess) {
            IraToolResult("delete_memory", "verified", true, "Deleted memory \"${match.title}\".")
        } else {
            IraToolResult("delete_memory", "error", false, "Failed to delete memory: ${res.exceptionOrNull()?.localizedMessage}")
        }
    }

    private fun execPhoneControlStart(args: Map<String, JsonElement>): IraToolResult {
        val goal = IraToolDeclarations.argString(args, "goal")
        val res = PhoneControlFeature.startPhoneControl(appCtx, goal)
        return IraToolResult(
            toolName = "phone_control_start",
            status = res.status,
            verified = res.verified,
            message = res.message,
        )
    }

    private fun findTask(query: String): ItachiTask? {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) return null
        val list = tasksProvider()
        return list.firstOrNull { it.id.equals(query.trim(), ignoreCase = true) }
            ?: list.firstOrNull { it.title.lowercase(Locale.ROOT) == q }
            ?: list.firstOrNull { it.title.lowercase(Locale.ROOT).contains(q) }
    }

    private fun findMemory(query: String): MemoryRecord? {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) return null
        val list = memoriesProvider()
        return list.firstOrNull { it.id.equals(query.trim(), ignoreCase = true) }
            ?: list.firstOrNull { it.title.lowercase(Locale.ROOT) == q }
            ?: list.firstOrNull { it.title.lowercase(Locale.ROOT).contains(q) }
    }

    private fun startIntentUnverified(
        toolName: String,
        intent: Intent,
        successMsg: String,
        errorPrefix: String,
        card: IraCardData? = null,
    ): IraToolResult = try {
        appCtx.startActivity(intent)
        IraToolResult(
            toolName = toolName,
            status = "dispatched_unverified",
            verified = false,
            message = successMsg,
            card = card,
        )
    } catch (e: Exception) {
        IraToolResult(
            toolName = toolName,
            status = "error",
            verified = false,
            message = "$errorPrefix: ${e.localizedMessage ?: "no compatible app found"}",
        )
    }

    companion object {
        val DEVICE_ACTION_TOOLS = setOf(
            "youtube_search",
            "web_search",
            "open_app",
            "open_maps",
            "set_alarm",
            "set_timer",
            "calendar_add",
            "call_draft",
            "message_draft",
            "set_flashlight",
            "adjust_volume",
            "media_control",
            "phone_control_start",
        )
    }
}
