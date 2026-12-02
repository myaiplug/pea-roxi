package com.example.data.api

import android.util.Log
import com.example.data.model.ProxyEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.Proxy
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

object ProxyScraper {
    private const val TAG = "ProxyScraper"
    private val client = OkHttpClient.Builder()
        .proxy(Proxy.NO_PROXY)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    // Reliable public raw text proxy sources
    val defaultSources = listOf(
        ScrapeSource("TheSpeedX (HTTP)", "https://raw.githubusercontent.com/TheSpeedX/SOCKS-List/master/http.txt", "HTTP"),
        ScrapeSource("TheSpeedX (SOCKS4)", "https://raw.githubusercontent.com/TheSpeedX/SOCKS-List/master/socks4.txt", "SOCKS4"),
        ScrapeSource("TheSpeedX (SOCKS5)", "https://raw.githubusercontent.com/TheSpeedX/SOCKS-List/master/socks5.txt", "SOCKS5"),
        ScrapeSource("ProxyScrape (HTTP)", "https://api.proxyscrape.com/v2/?request=getproxies&protocol=http&timeout=10000&country=all&ssl=all&anonymity=all", "HTTP"),
        ScrapeSource("ProxyScrape (SOCKS4)", "https://api.proxyscrape.com/v2/?request=getproxies&protocol=socks4&timeout=10000&country=all", "SOCKS4"),
        ScrapeSource("ProxyScrape (SOCKS5)", "https://api.proxyscrape.com/v2/?request=getproxies&protocol=socks5&timeout=10000&country=all", "SOCKS5")
    )

    data class ScrapeSource(val name: String, val url: String, val protocol: String)

    private val ipPortPattern = Pattern.compile("(\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}):(\\d{1,5})")

    /**
     * Scrapes proxies from a specific source.
     */
    suspend fun scrapeSource(source: ScrapeSource): List<ProxyEntity> = withContext(Dispatchers.IO) {
        val proxies = mutableListOf<ProxyEntity>()
        try {
            val request = Request.Builder()
                .url(source.url)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/91.0.4472.124 Safari/537.36")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e(TAG, "Failed to fetch ${source.name}: ${response.code}")
                    return@withContext emptyList()
                }

                val bodyText = response.body?.string() ?: ""
                val matcher = ipPortPattern.matcher(bodyText)

                while (matcher.find()) {
                    val ip = matcher.group(1) ?: continue
                    val portStr = matcher.group(2) ?: continue
                    val port = portStr.toIntOrNull() ?: continue
                    if (port in 1..65535) {
                        proxies.add(
                            ProxyEntity(
                                ip = ip,
                                port = port,
                                protocol = source.protocol,
                                isWorking = false,
                                isChecked = false
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error scraping ${source.name}: ${e.message}", e)
        }
        return@withContext proxies.distinctBy { it.ip + ":" + it.port }
    }

    /**
     * Concurrently scrapes all selected sources across a bounded thread pool,
     * deduplicating results into a thread-safe ConcurrentHashMap.
     */
    suspend fun scrapeAll(
        selectedSources: List<ScrapeSource> = defaultSources,
        onProgress: (sourceName: String, count: Int) -> Unit
    ): List<ProxyEntity> = coroutineScope {
        if (selectedSources.isEmpty()) return@coroutineScope emptyList()

        val workerPool = Executors.newFixedThreadPool(selectedSources.size.coerceIn(1, 6))
        val scraperDispatcher = workerPool.asCoroutineDispatcher()
        val concurrentPool = ConcurrentHashMap<String, ProxyEntity>()

        try {
            val jobs = selectedSources.map { source ->
                async(scraperDispatcher) {
                    val proxies = scrapeSource(source)
                    for (proxy in proxies) {
                        concurrentPool.putIfAbsent("${proxy.ip}:${proxy.port}", proxy)
                    }
                    onProgress(source.name, proxies.size)
                }
            }
            jobs.awaitAll()
            concurrentPool.values.toList()
        } finally {
            workerPool.shutdown()
        }
    }
}
