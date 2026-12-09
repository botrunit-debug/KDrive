package com.khcloudfile.kdrive.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TransferDao {
    @Query("SELECT * FROM transfers ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<TransferEntity>>

    @Query("SELECT * FROM transfers WHERE status IN ('QUEUED', 'RUNNING', 'PAUSED') ORDER BY createdAt DESC")
    fun observeActive(): Flow<List<TransferEntity>>

    @Query("SELECT * FROM transfers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TransferEntity?

    @Query("SELECT * FROM transfers WHERE telegramFileId = :fileId AND status IN ('QUEUED', 'RUNNING') LIMIT 1")
    suspend fun getActiveByTelegramFileId(fileId: Int): TransferEntity?

    @Query("SELECT * FROM transfers WHERE telegramFileId = :fileId AND status IN ('QUEUED', 'RUNNING')")
    suspend fun getActiveListByTelegramFileId(fileId: Int): List<TransferEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(transfer: TransferEntity)

    @Query("UPDATE transfers SET transferredBytes = :transferred, totalBytes = CASE WHEN :total > 0 THEN :total ELSE totalBytes END, status = :status, speedBytesPerSec = :speedBytesPerSec, etaSeconds = :etaSeconds, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateProgress(
        id: String,
        transferred: Long,
        total: Long,
        status: String,
        speedBytesPerSec: Long = 0L,
        etaSeconds: Long = -1L,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE transfers SET status = :status, errorMessage = :error, speedBytesPerSec = 0, etaSeconds = -1, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStatus(
        id: String,
        status: String,
        error: String? = null,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE transfers SET exportedUri = :exportedUri, localPath = :localPath, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateExportLocation(
        id: String,
        exportedUri: String,
        localPath: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE transfers SET telegramFileId = :fileId, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateTelegramFileId(id: String, fileId: Int, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM transfers WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM transfers WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM transfers WHERE status IN ('QUEUED', 'RUNNING', 'PAUSED')")
    suspend fun clearActive()

    @Query("DELETE FROM transfers WHERE status IN ('COMPLETED', 'CANCELLED', 'FAILED')")
    suspend fun clearFinished()

    @Query("DELETE FROM transfers")
    suspend fun clearAll()
}
