package com.example

import com.example.data.api.ProxyChecker
import com.example.data.model.ProxyEntity
import com.example.data.model.RotationStrategy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun testRotationStrategies() {
        assertEquals(3, RotationStrategy.values().size)
        assertTrue(RotationStrategy.RANDOM.shortName == "Random")
        assertTrue(RotationStrategy.SEQUENTIAL.shortName == "Sequential")
        assertTrue(RotationStrategy.QUALITY_BASED.shortName == "Quality-Based")
    }

    @Test
    fun testAnonymityQualityRatingScore() {
        // Working proxy with Elite anonymity and SOCKS5 protocol (<100ms)
        val eliteScore = ProxyChecker.calculateQualityScore(
            isWorking = true,
            latencyMs = 80L,
            protocol = "SOCKS5",
            anonymity = "Elite"
        )
        // 50 (latency) + 35 (elite) + 15 (socks5) = 100
        assertEquals(100, eliteScore)

        // Working proxy with Transparent anonymity and HTTP protocol
        val transparentScore = ProxyChecker.calculateQualityScore(
            isWorking = true,
            latencyMs = 80L,
            protocol = "HTTP",
            anonymity = "Transparent"
        )
        // 50 (latency) + 10 (transparent) + 8 (http) = 68
        assertEquals(68, transparentScore)

        // Elite rating should be strictly higher than Transparent rating
        assertTrue(eliteScore > transparentScore)

        // Offline proxy should have 0 score
        val offlineScore = ProxyChecker.calculateQualityScore(
            isWorking = false,
            latencyMs = -1L,
            protocol = "HTTP",
            anonymity = "Elite"
        )
        assertEquals(0, offlineScore)
    }

    @Test
    fun testRotationStrategyOrdering() {
        val proxy1 = ProxyEntity(id = 1, ip = "1.1.1.1", port = 80, protocol = "HTTP", qualityScore = 40, latency = 500)
        val proxy2 = ProxyEntity(id = 2, ip = "2.2.2.2", port = 80, protocol = "SOCKS5", qualityScore = 95, latency = 80)
        val proxy3 = ProxyEntity(id = 3, ip = "3.3.3.3", port = 80, protocol = "SOCKS4", qualityScore = 75, latency = 200)

        val list = listOf(proxy1, proxy2, proxy3)

        // Quality-based ordering
        val qualityOrdered = list.sortedByDescending { it.qualityScore }
        assertEquals(proxy2.ip, qualityOrdered[0].ip)
        assertEquals(proxy3.ip, qualityOrdered[1].ip)
        assertEquals(proxy1.ip, qualityOrdered[2].ip)

        // Sequential ordering
        val sequentialOrdered = list.sortedBy { it.id }
        assertEquals(1, sequentialOrdered[0].id)
        assertEquals(2, sequentialOrdered[1].id)
        assertEquals(3, sequentialOrdered[2].id)
    }

    @Test
    fun testProxySuccessRate() {
        val workingProxy = ProxyEntity(
            ip = "1.2.3.4",
            port = 8080,
            protocol = "HTTP",
            isChecked = true,
            isWorking = true,
            qualityScore = 90
        )
        assertTrue(workingProxy.successRate in 80..100)

        val failedProxy = ProxyEntity(
            ip = "1.2.3.4",
            port = 8080,
            protocol = "HTTP",
            isChecked = true,
            isWorking = false,
            qualityScore = 0
        )
        assertEquals(0, failedProxy.successRate)

        val untestedProxy = ProxyEntity(
            ip = "1.2.3.4",
            port = 8080,
            protocol = "HTTP",
            isChecked = false,
            isWorking = false
        )
        assertEquals(-1, untestedProxy.successRate)
    }

    @Test
    fun testLocationAndLatencyFiltering() {
        val proxy1 = ProxyEntity(
            ip = "10.0.0.1",
            port = 8080,
            protocol = "HTTP",
            country = "Frankfurt, Germany",
            latency = 120,
            anonymity = "Elite"
        )
        val proxy2 = ProxyEntity(
            ip = "10.0.0.2",
            port = 1080,
            protocol = "SOCKS5",
            country = "Tokyo, Japan",
            latency = 650,
            anonymity = "Anonymous"
        )

        val list = listOf(proxy1, proxy2)

        // Filter by City
        val frankfurtOnly = list.filter { it.country.contains("Frankfurt", ignoreCase = true) }
        assertEquals(1, frankfurtOnly.size)
        assertEquals("10.0.0.1", frankfurtOnly[0].ip)

        // Filter by Latency (< 500ms)
        val lowLatency = list.filter { it.latency < 500 }
        assertEquals(1, lowLatency.size)
        assertEquals("10.0.0.1", lowLatency[0].ip)

        // Filter by Anonymity
        val eliteOnly = list.filter { it.anonymity.equals("Elite", ignoreCase = true) }
        assertEquals(1, eliteOnly.size)
        assertEquals("10.0.0.1", eliteOnly[0].ip)
    }
}
