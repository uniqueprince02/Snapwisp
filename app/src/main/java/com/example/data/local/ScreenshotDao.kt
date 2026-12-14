package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ScreenshotDao {

    @Query("SELECT * FROM screenshots WHERE status != 'DELETED' ORDER BY createdAt DESC")
    fun observeActiveScreenshots(): Flow<List<ScreenshotEntity>>

    @Query(
        "SELECT * FROM screenshots WHERE (status = 'SCHEDULED' AND deleteAt IS NOT NULL) OR status = 'PENDING_SYSTEM_DELETE' ORDER BY deleteAt ASC"
    )
    fun observeScheduledScreenshots(): Flow<List<ScreenshotEntity>>

    @Query("SELECT COUNT(*) FROM screenshots WHERE status = 'SCHEDULED' OR status = 'PENDING_SYSTEM_DELETE'")
    fun observeScheduledCount(): Flow<Int>

    @Query("SELECT * FROM screenshots WHERE status = 'SCHEDULED' AND deleteAt IS NOT NULL")
    suspend fun getScheduledScreenshotsSync(): List<ScreenshotEntity>

    @Query(
        "SELECT * FROM screenshots WHERE (status = 'SCHEDULED' AND deleteAt IS NOT NULL AND deleteAt <= :nowMs) OR status = 'PENDING_SYSTEM_DELETE' ORDER BY deleteAt ASC"
    )
    suspend fun getDueForDeletionSync(nowMs: Long): List<ScreenshotEntity>

    @Query("SELECT * FROM screenshots WHERE status = 'PENDING_SYSTEM_DELETE' ORDER BY deleteAt ASC")
    suspend fun getPendingSystemDeleteSync(): List<ScreenshotEntity>

    @Query("SELECT * FROM screenshots WHERE mediaStoreId = :mediaStoreId LIMIT 1")
    suspend fun getByMediaStoreId(mediaStoreId: Long): ScreenshotEntity?

    @Query("SELECT * FROM screenshots WHERE status != 'DELETED' AND ocrIndexed = 0 ORDER BY createdAt DESC")
    suspend fun getUnindexedScreenshots(): List<ScreenshotEntity>

    @Query("SELECT * FROM screenshots WHERE status != 'DELETED'")
    suspend fun getAllActiveSync(): List<ScreenshotEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(entity: ScreenshotEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ScreenshotEntity)

    @Query("UPDATE screenshots SET status = :status, deleteAt = :deleteAt WHERE mediaStoreId = :mediaStoreId")
    suspend fun updateSchedule(mediaStoreId: Long, status: ScreenshotStatus, deleteAt: Long?)

    @Query("UPDATE screenshots SET ocrText = :ocrText, ocrIndexed = 1 WHERE mediaStoreId = :mediaStoreId")
    suspend fun updateOcrText(mediaStoreId: Long, ocrText: String)

    @Query("UPDATE screenshots SET status = 'DELETED', deleteAt = NULL WHERE mediaStoreId = :mediaStoreId")
    suspend fun markDeleted(mediaStoreId: Long)

    @Query("DELETE FROM screenshots WHERE mediaStoreId = :mediaStoreId")
    suspend fun removeRecord(mediaStoreId: Long)

    @Query("SELECT * FROM deletion_stats WHERE id = 1")
    fun observeStats(): Flow<StatsEntity?>

    @Query("SELECT * FROM deletion_stats WHERE id = 1")
    suspend fun getStatsSync(): StatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveStats(stats: StatsEntity)

    @Transaction
    suspend fun recordDeletionStats(freedBytes: Long) {
        recordDeletionStats(deletedCount = 1, freedBytes = freedBytes)
    }

    @Transaction
    suspend fun recordDeletionStats(deletedCount: Int, freedBytes: Long) {
        if (deletedCount <= 0) return
        val current = getStatsSync() ?: StatsEntity()
        saveStats(
            current.copy(
                totalDeletedCount = current.totalDeletedCount + deletedCount,
                totalFreedBytes = current.totalFreedBytes + freedBytes.coerceAtLeast(0L)
            )
        )
    }
}
