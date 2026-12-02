package com.example.data.repository

import android.util.Log
import com.example.data.api.ProxyChecker
import com.example.data.api.ProxyScraper
import com.example.data.local.ProxyDao
import com.example.data.model.ProxyEntity
import com.example.data.model.RotationStrategy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class ProxyRepository(private val proxyDao: ProxyDao) {

    private val TAG = "ProxyRepository"
    val threadSafeStore = ThreadSafeProxyStore()

    val allProxies: Flow<List<ProxyEntity>> = proxyDao.getAllProxies()
    val workingProxies: Flow<List<ProxyEntity>> = proxyDao.getWorkingProxies()
    val pinnedProxies: Flow<List<ProxyEntity>> = proxyDao.getPinnedProxies()
    val pinnedCount: Flow<Int> = proxyDao.getPinnedCount()

    suspend fun insertProxies(proxies: List<ProxyEntity>): List<Long> {
        return proxyDao.insertProxies(proxies)
    }

    suspend fun insertOrReplace(proxy: ProxyEntity) {
        proxyDao.insertOrReplace(proxy)
    }

    suspend fun updateProxy(proxy: ProxyEntity) {
        proxyDao.updateProxy(proxy)
    }

    suspend fun togglePinProxy(proxy: ProxyEntity) {
        proxyDao.setPinned(proxy.id, !proxy.isPinned)
    }

    suspend fun setPinProxy(id: Int, isPinned: Boolean) {
        proxyDao.setPinned(id, isPinned)
    }

    suspend fun deleteProxy(proxy: ProxyEntity) {
        proxyDao.deleteProxy(proxy)
    }

    suspend fun deleteAll() {
        proxyDao.deleteAllUnpinned()
    }

    suspend fun deleteFailed() {
        proxyDao.deleteFailedUnpinned()
    }

    suspend fun pruneBelowQuality(minQuality: Int, maxLatency: Long): Int {
        return proxyDao.pruneBelowQuality(minQuality, maxLatency)
    }

    /**
     * Scrapes proxies from selected sources and saves them in Room Database.
     * Orders sources and scraped results according to the chosen rotation strategy.
     */
    suspend fun scrapeProxies(
        selectedSources: List<ProxyScraper.ScrapeSource>,
        strategy: RotationStrategy = RotationStrategy.QUALITY_BASED,
        onProgress: (sourceName: String, count: Int) -> Unit
    ): Int {
        val orderedSources = when (strategy) {
            RotationStrategy.RANDOM -> selectedSources.shuffled()
            RotationStrategy.SEQUENTIAL -> selectedSources
            RotationStrategy.QUALITY_BASED -> selectedSources.sortedByDescending {
                when (it.protocol.uppercase()) {
                    "SOCKS5" -> 3
                    "SOCKS4" -> 2
                    else -> 1
                }
            }
        }

        val scraped = ProxyScraper.scrapeAll(orderedSources, onProgress)
        if (scraped.isNotEmpty()) {
            val orderedProxies = when (strategy) {
                RotationStrategy.RANDOM -> scraped.shuffled()
                RotationStrategy.SEQUENTIAL -> scraped
                RotationStrategy.QUALITY_BASED -> scraped.sortedByDescending {
                    when (it.protocol.uppercase()) {
                        "SOCKS5" -> 3
                        "SOCKS4" -> 2
                        else -> 1
                    }
                }
            }
            threadSafeStore.putAllIfAbsent(orderedProxies)
            insertProxies(orderedProxies)
        }
        return scraped.size
    }

    /**
     * Checks all currently stored proxies concurrently using Coroutines.
     * Evaluates proxies in the order specified by the rotation strategy.
     * Uses a Semaphore to respect the user's thread count configuration.
     */
    suspend fun checkAllStoredProxies(
        targetUrl: String,
        timeoutMs: Long,
        threadCount: Int,
        resolveGeoIP: Boolean,
        strategy: RotationStrategy = RotationStrategy.QUALITY_BASED,
        onProgress: (checked: Int, working: Int, failed: Int, currentProxy: ProxyEntity?) -> Unit
    ) = withContext(Dispatchers.IO) {
        val listToCheckRaw = proxyDao.getAllProxies().first()
        if (listToCheckRaw.isEmpty()) return@withContext
        threadSafeStore.replaceAll(listToCheckRaw)

        val listToCheck = when (strategy) {
            RotationStrategy.RANDOM -> listToCheckRaw.shuffled()
            RotationStrategy.SEQUENTIAL -> listToCheckRaw.sortedBy { it.id }
            RotationStrategy.QUALITY_BASED -> listToCheckRaw.sortedWith(
                compareByDescending<ProxyEntity> { it.qualityScore }
                    .thenBy { if (it.latency > 0) it.latency else Long.MAX_VALUE }
                    .thenBy {
                        when (it.anonymity.uppercase()) {
                            "ELITE" -> 0
                            "ANONYMOUS" -> 1
                            else -> 2
                        }
                    }
            )
        }

        val total = listToCheck.size
        val checkedCount = AtomicInteger(0)
        val workingCount = AtomicInteger(0)
        val failedCount = AtomicInteger(0)

        // Semaphore limits concurrency to match the user's configured thread count
        val semaphore = Semaphore(threadCount)

        // Custom dispatcher for parallel networking to avoid blocking standard Dispatchers.IO
        val checkExecutor = Executors.newFixedThreadPool(threadCount.coerceAtLeast(1))
        val checkDispatcher = checkExecutor.asCoroutineDispatcher()

        try {
            val jobs = listToCheck.map { proxy ->
                async(checkDispatcher) {
                    semaphore.withPermit {
                        val result = ProxyChecker.checkProxy(proxy, targetUrl, timeoutMs)

                        var finalCountry = proxy.country
                        var finalCountryCode = proxy.countryCode

                        // If working and resolveGeoIP is enabled, fetch location info
                        if (result.isWorking && resolveGeoIP) {
                            try {
                                val geo = ProxyChecker.resolveLocation(proxy.ip)
                                finalCountry = geo.country
                                finalCountryCode = geo.countryCode
                            } catch (e: Exception) {
                                // Fallback
                            }
                        }

                        val newTotalChecks = proxy.totalChecks + 1
                        val newSuccessfulChecks = proxy.successfulChecks + if (result.isWorking) 1 else 0

                        val quality = ProxyChecker.calculateQualityScore(
                            isWorking = result.isWorking,
                            latencyMs = result.latency,
                            protocol = proxy.protocol,
                            anonymity = result.anonymity,
                            successfulChecks = newSuccessfulChecks,
                            totalChecks = newTotalChecks
                        )

                        val updatedProxy = proxy.copy(
                            isWorking = result.isWorking,
                            latency = result.latency,
                            anonymity = result.anonymity,
                            country = finalCountry,
                            countryCode = finalCountryCode,
                            qualityScore = quality,
                            isChecked = true,
                            lastChecked = System.currentTimeMillis(),
                            totalChecks = newTotalChecks,
                            successfulChecks = newSuccessfulChecks
                        )

                        // Persist atomically in thread-safe store and Room DB
                        threadSafeStore.upsert(updatedProxy)
                        proxyDao.insertOrReplace(updatedProxy)

                        if (result.isWorking) {
                            workingCount.incrementAndGet()
                        } else {
                            failedCount.incrementAndGet()
                        }

                        val currentChecked = checkedCount.incrementAndGet()

                        // Trigger callback
                        onProgress(currentChecked, workingCount.get(), failedCount.get(), updatedProxy)
                    }
                }
            }

            jobs.awaitAll()
        } catch (e: Exception) {
            Log.e(TAG, "Error in checkAllStoredProxies: ${e.message}", e)
        } finally {
            checkExecutor.shutdown()
        }
    }
}
