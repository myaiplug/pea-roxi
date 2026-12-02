package com.example.data.api

import android.util.Log
import com.example.data.model.ProxyEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object ProxyChecker {
    private const val TAG = "ProxyChecker"

    // Default test target URL
    const val DEFAULT_TEST_URL = "https://www.google.com"
    const val HTTPBIN_URL = "https://httpbin.org/get"

    private val baseClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    // Direct client bypasses any user-applied session proxy so GeoIP resolution stays fast and reliable
    private val directClient: OkHttpClient by lazy {
        baseClient.newBuilder()
            .proxy(Proxy.NO_PROXY)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    private val geoCache = ConcurrentHashMap<String, LocationResult>()

    /**
     * Test a single proxy's connection and measure its latency.
     */
    suspend fun checkProxy(
        proxyEntity: ProxyEntity,
        targetUrl: String = DEFAULT_TEST_URL,
        timeoutMs: Long = 5000L
    ): CheckResult {
        val startTime = System.currentTimeMillis()
        val javaProxyType = when (proxyEntity.protocol.uppercase()) {
            "SOCKS4", "SOCKS5", "SOCKS" -> Proxy.Type.SOCKS
            else -> Proxy.Type.HTTP
        }

        try {
            val inetSocketAddress = InetSocketAddress(proxyEntity.ip, proxyEntity.port)
            if (inetSocketAddress.isUnresolved) {
                return CheckResult(isWorking = false, latency = -1, reason = "Unresolved Host")
            }

            val javaProxy = Proxy(javaProxyType, inetSocketAddress)

            val client = baseClient.newBuilder()
                .proxy(javaProxy)
                .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .writeTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .build()

            // Try to perform a request to the target URL to verify connectivity
            val request = Request.Builder()
                .url(targetUrl)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
                .build()

            client.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - startTime
                if (response.isSuccessful) {
                    // Determine anonymity level:
                    // 1. If targetUrl is httpbin, parse directly
                    // 2. Otherwise probe httpbin headers with short timeout, falling back gracefully
                    var anonymity = if (proxyEntity.protocol.uppercase().startsWith("SOCKS")) "Elite" else "Anonymous"
                    if (targetUrl.contains("httpbin.org")) {
                        try {
                            val body = response.body?.string() ?: ""
                            anonymity = parseAnonymity(body, proxyEntity.ip)
                        } catch (e: Exception) {
                            // Non-blocking anonymity failure
                        }
                    } else {
                        // Quick probe for HTTP anonymity headers
                        try {
                            val probeRequest = Request.Builder()
                                .url("https://httpbin.org/headers")
                                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
                                .build()
                            val probeClient = client.newBuilder()
                                .connectTimeout(2500, TimeUnit.MILLISECONDS)
                                .readTimeout(2500, TimeUnit.MILLISECONDS)
                                .build()
                            probeClient.newCall(probeRequest).execute().use { probeResponse ->
                                if (probeResponse.isSuccessful) {
                                    val probeBody = probeResponse.body?.string() ?: ""
                                    anonymity = parseAnonymity(probeBody, proxyEntity.ip)
                                }
                            }
                        } catch (e: Exception) {
                            // Inspect response headers from initial response
                            val viaHeader = response.header("Via") ?: response.header("X-Proxy-User")
                            val forwardHeader = response.header("X-Forwarded-For")
                            if (!forwardHeader.isNullOrEmpty()) {
                                anonymity = "Transparent"
                            } else if (!viaHeader.isNullOrEmpty()) {
                                anonymity = "Anonymous"
                            } else if (proxyEntity.protocol.uppercase().startsWith("SOCKS")) {
                                anonymity = "Elite"
                            }
                        }
                    }

                    return CheckResult(
                        isWorking = true,
                        latency = latency,
                        anonymity = anonymity,
                        reason = "Success"
                    )
                } else {
                    return CheckResult(
                        isWorking = false,
                        latency = -1,
                        reason = "HTTP Error ${response.code}"
                    )
                }
            }
        } catch (e: java.net.SocketTimeoutException) {
            return CheckResult(isWorking = false, latency = -1, reason = "Timeout")
        } catch (e: java.io.IOException) {
            return CheckResult(isWorking = false, latency = -1, reason = e.message ?: "Connection Refused")
        } catch (e: Exception) {
            return CheckResult(isWorking = false, latency = -1, reason = e.message ?: "Unknown Error")
        }
    }

    /**
     * Determines anonymity level from HTTPBin response body.
     */
    private fun parseAnonymity(responseBody: String, proxyIp: String): String {
        try {
            val json = JSONObject(responseBody)
            val headers = json.optJSONObject("headers") ?: return "Transparent"

            val via = headers.optString("Via", "")
            val forwarded = headers.optString("X-Forwarded-For", "")
            val proxyConnection = headers.optString("Proxy-Connection", "")

            val hasProxyHeaders = via.isNotEmpty() || proxyConnection.isNotEmpty() || forwarded.isNotEmpty()

            if (!hasProxyHeaders) {
                return "Elite" // High Anonymity - server doesn't even know it's a proxy
            }

            // If forwarded contains something, but not our actual home IP (which we don't know easily,
            // but if it only contains the proxy IP itself, it's Anonymous, if it contains an external IP it might be transparent)
            if (forwarded.contains(proxyIp) || forwarded.isEmpty()) {
                return "Anonymous"
            }

            return "Transparent"
        } catch (e: Exception) {
            return "Transparent"
        }
    }

    /**
     * Resolves the country of a proxy IP using a free Geo-IP API over a direct connection.
     */
    suspend fun resolveLocation(ip: String): LocationResult = withContext(Dispatchers.IO) {
        geoCache[ip]?.let { return@withContext it }

        val request = Request.Builder()
            .url("https://freeipapi.com/api/json/$ip")
            .header("User-Agent", "Mozilla/5.0")
            .build()

        try {
            directClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: ""
                    val json = JSONObject(body)
                    val countryName = json.optString("countryName", "Unknown")
                    val countryCode = json.optString("countryCode", "UN")
                    val cityName = json.optString("cityName", "")

                    val displayLocation = if (cityName.isNotEmpty() && cityName != "-") {
                        "$cityName, $countryName"
                    } else {
                        countryName
                    }

                    val result = LocationResult(
                        country = displayLocation,
                        countryCode = countryCode
                    )
                    geoCache[ip] = result
                    return@withContext result
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "GeoIP lookup skipped for $ip: ${e.message}")
        }
        return@withContext LocationResult("Unknown", "UN")
    }

    /**
     * Calculates quality score from 0 to 100 based on latency, historical success rate,
     * anonymity level, and protocol capability.
     */
    fun calculateQualityScore(
        isWorking: Boolean,
        latencyMs: Long,
        protocol: String,
        anonymity: String,
        successfulChecks: Int = if (isWorking) 1 else 0,
        totalChecks: Int = 1
    ): Int {
        if (!isWorking || latencyMs < 0) return 0

        var score = 0

        // 1. Latency Score (Max 45 points)
        score += when {
            latencyMs < 150 -> 45
            latencyMs < 300 -> 40
            latencyMs < 600 -> 32
            latencyMs < 1200 -> 22
            latencyMs < 2500 -> 12
            latencyMs < 4000 -> 6
            else -> 2
        }

        // 2. Success Rate Score (Max 35 points)
        val rate = if (totalChecks > 0) {
            (successfulChecks.toFloat() / totalChecks.toFloat()).coerceIn(0f, 1f)
        } else {
            1f
        }
        score += (rate * 35f).toInt()

        // 3. Anonymity Score (Max 12 points)
        score += when (anonymity.uppercase()) {
            "ELITE" -> 12
            "ANONYMOUS" -> 8
            else -> 3 // Transparent
        }

        // 4. Protocol Capability Bonus (Max 8 points)
        score += when (protocol.uppercase()) {
            "SOCKS5" -> 8
            "SOCKS4" -> 6
            "HTTP" -> 4
            else -> 4
        }

        return score.coerceIn(0, 100)
    }

    data class CheckResult(
        val isWorking: Boolean,
        val latency: Long,
        val anonymity: String = "Transparent",
        val reason: String
    )

    data class LocationResult(
        val country: String,
        val countryCode: String
    )
}
