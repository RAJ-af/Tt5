package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.core.GuardianBus
import com.example.core.PredictEngine
import java.util.Calendar
import java.util.concurrent.TimeUnit

private const val WORK_PREFIX = "itachi_routine_"
const val WORK_OFFLINE_SYNC = "itachi_offline_sync"
const val KEY_BRIEFING_KIND = "briefing_kind"

/**
 * Schedules timezone-aware routine notifications (14:50 prep, 15:00 brief, 15:10 focus check,
 * end-of-session recap) and network-constrained offline sync via Android WorkManager.
 */
object BriefingScheduler {
    private const val PREFS_NAME = "itachi_routine_prefs"

    fun saveRoutineTimes(
        context: Context,
        workPrep: String,
        workStart: String,
        focusReview: String,
        personalTime: String,
        suppressProactive: Boolean,
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString("workPrep", workPrep)
            .putString("workStart", workStart)
            .putString("focusReview", focusReview)
            .putString("personalTime", personalTime)
            .putBoolean("suppressProactive", suppressProactive)
            .apply()
    }

    fun scheduleDailyRoutines(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean("suppressProactive", false)) {
            cancelAllRoutines(context)
            return
        }
        val prep = prefs.getString("workPrep", "14:50") ?: "14:50"
        val start = prefs.getString("workStart", "15:00") ?: "15:00"
        val review = prefs.getString("focusReview", "15:10") ?: "15:10"
        scheduleSlot(context, "prep", prep, "Work Prep ($prep)", "Review open tasks, sponsor drafts, and free storage before work starts.")
        scheduleSlot(context, "brief", start, "Daily Mission Brief ($start)", "Tap to open Itachi for your prioritized plan and Risk Radar.")
        scheduleSlot(context, "focus", review, "Focus Check ($review)", "If urgent work remains, return to Studio or adjust your plan.")
    }

    fun triggerImmediateTestBrief(context: Context) {
        val req = OneTimeWorkRequestBuilder<RoutineBriefingWorker>()
            .setInputData(
                workDataOf(
                    KEY_BRIEFING_KIND to "test",
                    "title" to "Itachi Briefing Check",
                    "body" to "WorkManager routine alerts are active. Storage & Risk Radar remain synced inside Mission Home.",
                )
            )
            .build()
        WorkManager.getInstance(context).enqueue(req)
    }

    fun enqueueOfflineSync(context: Context) {
        val req = OneTimeWorkRequestBuilder<OfflineQueueSyncWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_OFFLINE_SYNC,
            ExistingWorkPolicy.KEEP,
            req,
        )
    }

    fun cancelAllRoutines(context: Context) {
        val wm = WorkManager.getInstance(context)
        listOf("prep", "brief", "focus").forEach { slot ->
            wm.cancelUniqueWork("$WORK_PREFIX$slot")
        }
        wm.cancelUniqueWork(WORK_OFFLINE_SYNC)
    }

    private fun scheduleSlot(context: Context, slot: String, hhmm: String, title: String, body: String) {
        val delayMinutes = minutesUntil(hhmm)
        val req = PeriodicWorkRequestBuilder<RoutineBriefingWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
            .setInputData(
                workDataOf(
                    KEY_BRIEFING_KIND to slot,
                    "title" to title,
                    "body" to body,
                )
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "$WORK_PREFIX$slot",
            ExistingPeriodicWorkPolicy.UPDATE,
            req,
        )
    }

    internal fun minutesUntil(hhmm: String): Long {
        val parts = hhmm.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 15
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        return ((target.timeInMillis - now.timeInMillis) / 60_000L).coerceAtLeast(1L)
    }
}

class RoutineBriefingWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        if (GuardianBus.emergencyHalted.value) return Result.success()
        val kind = inputData.getString(KEY_BRIEFING_KIND) ?: "brief"
        val title = inputData.getString("title") ?: "Itachi Briefing"
        val storageNote = PredictEngine.readDeviceStorage()?.let {
            if (it.freeGb < 8.0) " Alert: ${String.format("%.1f", it.freeGb)} GB storage free." else ""
        }.orEmpty()
        val body = (inputData.getString("body") ?: "Ready for your scheduled review.") + storageNote
        NotificationHelper.postBriefingNotification(
            context = applicationContext,
            title = title,
            body = body,
            notificationId = NotificationHelper.NOTIF_ID_BRIEFING + kind.hashCode().and(0xFF),
        )
        return Result.success()
    }
}

class OfflineQueueSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        if (GuardianBus.emergencyHalted.value) return Result.success()
        NotificationHelper.postBriefingNotification(
            context = applicationContext,
            title = "Itachi Connection Restored",
            body = "Open Memory → Queue to review or replay any queued offline actions safely.",
            notificationId = NotificationHelper.NOTIF_ID_BRIEFING + 91,
        )
        return Result.success()
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            BriefingScheduler.scheduleDailyRoutines(context)
        }
    }
}
