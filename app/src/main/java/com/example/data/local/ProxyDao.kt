package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.ProxyEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProxyDao {
    @Query("SELECT * FROM proxies ORDER BY qualityScore DESC, latency ASC")
    fun getAllProxies(): Flow<List<ProxyEntity>>

    @Query("SELECT * FROM proxies WHERE isWorking = 1 ORDER BY qualityScore DESC")
    fun getWorkingProxies(): Flow<List<ProxyEntity>>

    @Query("SELECT * FROM proxies WHERE ip = :ip AND port = :port LIMIT 1")
    suspend fun getProxyByIpAndPort(ip: String, port: Int): ProxyEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProxies(proxies: List<ProxyEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(proxy: ProxyEntity)

    @Update
    suspend fun updateProxy(proxy: ProxyEntity)

    @Delete
    suspend fun deleteProxy(proxy: ProxyEntity)

    @Query("SELECT * FROM proxies WHERE isPinned = 1 ORDER BY qualityScore DESC, latency ASC")
    fun getPinnedProxies(): Flow<List<ProxyEntity>>

    @Query("SELECT COUNT(*) FROM proxies WHERE isPinned = 1")
    fun getPinnedCount(): Flow<Int>

    @Query("UPDATE proxies SET isPinned = :isPinned WHERE id = :id")
    suspend fun setPinned(id: Int, isPinned: Boolean)

    @Query("DELETE FROM proxies WHERE isPinned = 0")
    suspend fun deleteAllUnpinned()

    @Query("DELETE FROM proxies WHERE isWorking = 0 AND isChecked = 1 AND isPinned = 0")
    suspend fun deleteFailedUnpinned()

    @Query("DELETE FROM proxies WHERE (qualityScore < :minQuality OR (latency > :maxLatency AND latency > 0)) AND isPinned = 0")
    suspend fun pruneBelowQuality(minQuality: Int, maxLatency: Long): Int
}
