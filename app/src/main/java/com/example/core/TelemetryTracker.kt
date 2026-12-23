package com.example.core

import com.example.data.TelemetrySample
import kotlin.math.ceil

data class StageStats(
    val stage: String,
    val count: Int,
    val p50Ms: Long,
    val p95Ms: Long,
    val fallbackCount: Int,
    val errorCount: Int,
)

/**
 * Pure Kotlin latency & budget telemetry calculator.
 * Computes exact median (p50) and p95 latencies from real recorded pipeline samples.
 */
object TelemetryCalculator {
    fun percentile(values: List<Long>, p: Double): Long {
        if (values.isEmpty()) return 0L
        val sorted = values.sorted()
        val index = (ceil((p / 100.0) * sorted.size).toInt() - 1).coerceIn(0, sorted.lastIndex)
        return sorted[index]
    }

    fun summarizeByStage(samples: List<TelemetrySample>): List<StageStats> {
        if (samples.isEmpty()) return emptyList()
        return samples.groupBy { it.stage.ifBlank { "OTHER" } }
            .entries
            .sortedBy { it.key }
            .map { (stage, items) ->
                val latencies = items.filter { it.latencyMs > 0L }.map { it.latencyMs }
                StageStats(
                    stage = stage,
                    count = items.size,
                    p50Ms = percentile(latencies, 50.0),
                    p95Ms = percentile(latencies, 95.0),
                    fallbackCount = items.count { it.outcome == "FALLBACK" },
                    errorCount = items.count { it.outcome == "ERROR" },
                )
            }
    }

    fun isBudgetBlocked(spendingLimitInr: Long, estimatedCostInr: Double): Boolean =
        estimatedCostInr > spendingLimitInr.toDouble()
}
