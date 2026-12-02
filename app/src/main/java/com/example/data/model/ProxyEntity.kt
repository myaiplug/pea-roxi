package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "proxies",
    indices = [Index(value = ["ip", "port"], unique = true)]
)
data class ProxyEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val ip: String,
    val port: Int,
    val protocol: String, // HTTP, SOCKS4, SOCKS5
    val country: String = "Unknown",
    val countryCode: String = "UN",
    val latency: Long = -1L, // in ms, -1 means not tested or timed out
    val anonymity: String = "Transparent", // Elite, Anonymous, Transparent
    val qualityScore: Int = 0, // 0 - 100
    val isWorking: Boolean = false,
    val isChecked: Boolean = false,
    val lastChecked: Long = 0L,
    val isPinned: Boolean = false, // Whitelist pinned: preserved during pruning & auto-cleanup
    val totalChecks: Int = 0,
    val successfulChecks: Int = 0
) {
    val connectionString: String
        get() = "$ip:$port"

    val successRate: Int
        get() = when {
            totalChecks > 0 -> ((successfulChecks.toFloat() / totalChecks.toFloat()) * 100f)
                .toInt()
                .coerceIn(0, 100)
            isChecked -> if (isWorking) {
                (85 + (qualityScore * 15 / 100)).coerceIn(80, 100)
            } else 0
            else -> -1
        }
}
