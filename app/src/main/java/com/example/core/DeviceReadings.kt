package com.example.core

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import java.io.File
import java.util.Locale

/**
 * Real Android device telemetry snapshot mirroring Readings in techgptoffical/ITACHI/Hud.cs.
 * Never fabricates numbers: unavailable readings are marked as null / -1.
 */
data class DeviceReadingsSnapshot(
    val cpuCores: Int = 0,
    val cpuUsageFraction: Float? = null,
    val memoryUsedFraction: Float = 0f,
    val memoryUsedGb: Double = 0.0,
    val memoryTotalGb: Double = 0.0,
    val storageUsedFraction: Float = 0f,
    val storageFreeGb: Double = 0.0,
    val storageTotalGb: Double = 0.0,
    val batteryPercent: Int = -1,
    val batteryCharging: Boolean = false,
    val batteryTempC: Float? = null,
    val netDownBytesPerSec: Double? = null,
    val netUpBytesPerSec: Double? = null,
    val memoryHistory: List<Float> = emptyList(),
)

object DeviceReadingsReader {
    private var lastRxBytes: Long = -1L
    private var lastTxBytes: Long = -1L
    private var lastNetTimeMs: Long = 0L
    private var lastCpuTotal: Long = -1L
    private var lastCpuIdle: Long = -1L

    fun read(context: Context, previousMemoryHistory: List<Float> = emptyList()): DeviceReadingsSnapshot {
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

        // Memory
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        var memFrac = 0f
        var memUsedGb = 0.0
        var memTotalGb = 0.0
        if (am != null) {
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            if (info.totalMem > 0L) {
                val used = (info.totalMem - info.availMem).coerceAtLeast(0L)
                memFrac = (used.toDouble() / info.totalMem.toDouble()).toFloat().coerceIn(0f, 1f)
                memUsedGb = used / 1_073_741_824.0
                memTotalGb = info.totalMem / 1_073_741_824.0
            }
        }

        // Storage
        var storageFrac = 0f
        var freeGb = 0.0
        var totalGb = 0.0
        try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes.toDouble()
            val free = stat.availableBytes.toDouble()
            if (total > 0) {
                storageFrac = ((total - free) / total).toFloat().coerceIn(0f, 1f)
                freeGb = free / 1_073_741_824.0
                totalGb = total / 1_073_741_824.0
            }
        } catch (_: Exception) {
        }

        // Battery
        var battPct = -1
        var charging = false
        var tempC: Float? = null
        try {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val pctFromBm = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            if (pctFromBm in 0..100) battPct = pctFromBm
            val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (sticky != null) {
                if (battPct < 0) {
                    val lvl = sticky.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scl = sticky.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                    if (lvl >= 0) battPct = (lvl * 100 / scl).coerceIn(0, 100)
                }
                val status = sticky.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
                val tempTenths = sticky.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
                if (tempTenths > 0) tempC = tempTenths / 10f
            }
        } catch (_: Exception) {
        }

        // Network rate (real byte deltas only)
        var downRate: Double? = null
        var upRate: Double? = null
        try {
            val rx = TrafficStats.getTotalRxBytes()
            val tx = TrafficStats.getTotalTxBytes()
            val now = System.currentTimeMillis()
            if (rx != TrafficStats.UNSUPPORTED.toLong() && tx != TrafficStats.UNSUPPORTED.toLong()) {
                if (lastRxBytes >= 0 && lastNetTimeMs > 0 && now > lastNetTimeMs) {
                    val dtSec = (now - lastNetTimeMs) / 1000.0
                    downRate = ((rx - lastRxBytes).coerceAtLeast(0L)) / dtSec
                    upRate = ((tx - lastTxBytes).coerceAtLeast(0L)) / dtSec
                }
                lastRxBytes = rx
                lastTxBytes = tx
                lastNetTimeMs = now
            }
        } catch (_: Exception) {
        }

        // Best-effort real /proc/stat CPU load (often restricted on Android 8+; returns null honestly if denied)
        val cpuLoad = readCpuLoadOrNull()

        val updatedHistory = (previousMemoryHistory + memFrac).takeLast(14)

        return DeviceReadingsSnapshot(
            cpuCores = cores,
            cpuUsageFraction = cpuLoad,
            memoryUsedFraction = memFrac,
            memoryUsedGb = memUsedGb,
            memoryTotalGb = memTotalGb,
            storageUsedFraction = storageFrac,
            storageFreeGb = freeGb,
            storageTotalGb = totalGb,
            batteryPercent = battPct,
            batteryCharging = charging,
            batteryTempC = tempC,
            netDownBytesPerSec = downRate,
            netUpBytesPerSec = upRate,
            memoryHistory = updatedHistory,
        )
    }

    private fun readCpuLoadOrNull(): Float? {
        return try {
            val line = File("/proc/stat").bufferedReader().use { it.readLine() } ?: return null
            if (!line.startsWith("cpu ")) return null
            val parts = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
            if (parts.size < 4) return null
            val idle = parts[3] + (parts.getOrNull(4) ?: 0L)
            val total = parts.sum()
            val load = if (lastCpuTotal >= 0 && total > lastCpuTotal) {
                val dtTotal = (total - lastCpuTotal).toFloat()
                val dtIdle = (idle - lastCpuIdle).toFloat().coerceAtLeast(0f)
                ((dtTotal - dtIdle) / dtTotal).coerceIn(0f, 1f)
            } else null
            lastCpuTotal = total
            lastCpuIdle = idle
            load
        } catch (_: Exception) {
            null
        }
    }

    fun formatRate(bytesPerSec: Double?): String = when {
        bytesPerSec == null -> "—"
        bytesPerSec >= 1_000_000.0 -> String.format(Locale.US, "%.1f MB/s", bytesPerSec / 1_000_000.0)
        bytesPerSec >= 1_000.0 -> String.format(Locale.US, "%.0f KB/s", bytesPerSec / 1_000.0)
        else -> String.format(Locale.US, "%.0f B/s", bytesPerSec)
    }

    fun formatGb(gb: Double): String = if (gb >= 1000.0) {
        String.format(Locale.US, "%.1f TB", gb / 1000.0)
    } else {
        String.format(Locale.US, "%.0f GB", gb)
    }
}
