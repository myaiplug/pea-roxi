package com.example.data.repository

import com.example.data.model.ProxyEntity
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

/**
 * Thread-safe concurrent proxy store used by the multi-threaded scraper, validator,
 * and real-time dashboard analytics pipeline.
 *
 * Uses a ConcurrentHashMap keyed by canonical "ip:port" alongside a ReentrantReadWriteLock
 * to provide lock-free atomic updates and consistent multi-proxy snapshots for filtering,
 * ranking, and CSV/JSON exports.
 */
class ThreadSafeProxyStore {

    private val entries = ConcurrentHashMap<String, ProxyEntity>()
    private val snapshotLock = ReentrantReadWriteLock()

    private fun keyFor(proxy: ProxyEntity): String = "${proxy.ip}:${proxy.port}"

    /**
     * Inserts newly scraped proxies without overwriting already tested metrics or pinned flags.
     * Returns the count of newly discovered unique proxies.
     */
    fun putAllIfAbsent(proxies: List<ProxyEntity>): Int = snapshotLock.write {
        var added = 0
        for (proxy in proxies) {
            val key = keyFor(proxy)
            if (entries.putIfAbsent(key, proxy) == null) {
                added++
            }
        }
        added
    }

    /**
     * Replaces all entries from a fresh authoritative source (e.g., Room DB sync).
     */
    fun replaceAll(proxies: List<ProxyEntity>) = snapshotLock.write {
        entries.clear()
        for (proxy in proxies) {
            entries[keyFor(proxy)] = proxy
        }
    }

    /**
     * Atomically updates or inserts a validated proxy entry.
     */
    fun upsert(proxy: ProxyEntity) = snapshotLock.read {
        entries[keyFor(proxy)] = proxy
    }

    /**
     * Returns a consistent snapshot ordered by quality score descending, then latency ascending.
     */
    fun snapshot(): List<ProxyEntity> = snapshotLock.read {
        entries.values.sortedWith(
            compareByDescending<ProxyEntity> { it.qualityScore }
                .thenBy { if (it.latency > 0) it.latency else Long.MAX_VALUE }
        )
    }

    /**
     * Filters proxies by country/city location substring (case-insensitive).
     */
    fun filterByLocation(locationQuery: String, onlyWorking: Boolean = false): List<ProxyEntity> {
        val query = locationQuery.trim()
        return snapshot().filter { proxy ->
            val matchesWorking = !onlyWorking || proxy.isWorking
            val matchesLocation = query.isEmpty() ||
                query.equals("All", ignoreCase = true) ||
                proxy.country.contains(query, ignoreCase = true) ||
                proxy.countryCode.equals(query, ignoreCase = true)
            matchesWorking && matchesLocation
        }
    }

    /**
     * Computes real-time dashboard aggregate metrics from the current thread-safe pool.
     */
    fun computeDashboardSnapshot(): DashboardMetrics {
        val all = snapshot()
        val working = all.filter { it.isWorking }
        val checked = all.filter { it.isChecked }
        val totalChecksSum = checked.sumOf { it.totalChecks }
        val successChecksSum = checked.sumOf { it.successfulChecks }
        val aggregateSuccessRate = if (totalChecksSum > 0) {
            (successChecksSum.toFloat() / totalChecksSum.toFloat()) * 100f
        } else if (checked.isNotEmpty()) {
            (working.size.toFloat() / checked.size.toFloat()) * 100f
        } else {
            0f
        }
        val avgLatency = working.filter { it.latency > 0 }.let { timed ->
            if (timed.isNotEmpty()) timed.map { it.latency }.average().toLong() else -1L
        }
        val avgQuality = if (working.isNotEmpty()) {
            working.map { it.qualityScore }.average().toInt()
        } else {
            0
        }

        return DashboardMetrics(
            totalProxies = all.size,
            workingProxies = working.size,
            checkedProxies = checked.size,
            pinnedProxies = all.count { it.isPinned },
            overallSuccessRatePercent = aggregateSuccessRate,
            averageLatencyMs = avgLatency,
            averageQualityScore = avgQuality
        )
    }

    data class DashboardMetrics(
        val totalProxies: Int,
        val workingProxies: Int,
        val checkedProxies: Int,
        val pinnedProxies: Int,
        val overallSuccessRatePercent: Float,
        val averageLatencyMs: Long,
        val averageQualityScore: Int
    )
}
