package com.khcloudfile.kdrive.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CloudFileDao {
    @Query("SELECT * FROM cloud_files WHERE isDeleted = 0 AND isSecret = 0 ORDER BY isPinned DESC, createdAt DESC")
    fun observeAll(): Flow<List<CloudFileEntity>>

    @Query("SELECT * FROM cloud_files WHERE isDeleted = 0 AND isSecret = 0 ORDER BY createdAt DESC LIMIT 30")
    suspend fun getAllOnce(): List<CloudFileEntity>

    @Query("SELECT * FROM cloud_files WHERE isDeleted = 0 AND isSecret = 0 AND isStarred = 1 ORDER BY isPinned DESC, updatedAt DESC")
    fun observeStarred(): Flow<List<CloudFileEntity>>

    @Query("SELECT * FROM cloud_files WHERE isDeleted = 0 AND isSecret = 1 ORDER BY isPinned DESC, updatedAt DESC")
    fun observeSecret(): Flow<List<CloudFileEntity>>

    @Query("SELECT * FROM cloud_files WHERE isDeleted = 1 ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<CloudFileEntity>>

    @Query("SELECT * FROM cloud_files WHERE isDeleted = 0 AND isSecret = 0 AND ((:folderId IS NULL AND folderId IS NULL) OR folderId = :folderId) ORDER BY isPinned DESC, createdAt DESC")
    fun observeByFolder(folderId: String?): Flow<List<CloudFileEntity>>

    @Query("SELECT * FROM cloud_files WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CloudFileEntity?

    @Query("SELECT * FROM cloud_files WHERE telegramMessageId = :messageId AND telegramChatId = :chatId LIMIT 1")
    suspend fun getByMessage(chatId: Long, messageId: Long): CloudFileEntity?

    @Query("SELECT * FROM cloud_files WHERE telegramFileId = :fileId LIMIT 1")
    suspend fun getByTelegramFileId(fileId: Int): CloudFileEntity?

    @Query("SELECT * FROM cloud_files WHERE isDeleted = 1 AND deletedAt IS NOT NULL AND deletedAt < :cutoffMillis")
    suspend fun getExpiredTrash(cutoffMillis: Long): List<CloudFileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(file: CloudFileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(files: List<CloudFileEntity>)

    @Update
    suspend fun update(file: CloudFileEntity)

    @Query("UPDATE cloud_files SET name = :newName, updatedAt = :updatedAt WHERE id = :id")
    suspend fun rename(id: String, newName: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE cloud_files SET folderId = :folderId, updatedAt = :updatedAt WHERE id IN (:ids)")
    suspend fun moveToFolder(ids: List<String>, folderId: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE cloud_files SET isStarred = :starred, updatedAt = :updatedAt WHERE id IN (:ids)")
    suspend fun setStarred(ids: List<String>, starred: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE cloud_files SET isPinned = :pinned, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE cloud_files SET isHiddenFromRecent = :hidden, updatedAt = :updatedAt WHERE id IN (:ids)")
    suspend fun setHiddenFromRecent(ids: List<String>, hidden: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE cloud_files SET isSecret = :secret, updatedAt = :updatedAt WHERE id IN (:ids)")
    suspend fun setSecret(ids: List<String>, secret: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE cloud_files SET isDeleted = 1, deletedAt = :deletedAt, updatedAt = :deletedAt WHERE id IN (:ids)")
    suspend fun softDeleteByIds(ids: List<String>, deletedAt: Long = System.currentTimeMillis())

    @Query("UPDATE cloud_files SET isDeleted = 0, deletedAt = NULL, updatedAt = :updatedAt WHERE id IN (:ids)")
    suspend fun restoreByIds(ids: List<String>, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE cloud_files SET localPath = :localPath, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateLocalPath(id: String, localPath: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE cloud_files SET thumbnailPath = :thumbPath WHERE id = :id")
    suspend fun updateThumbnailPath(id: String, thumbPath: String?)

    @Query("UPDATE cloud_files SET folderId = NULL, updatedAt = :updatedAt WHERE folderId = :folderId")
    suspend fun clearFolderForFiles(folderId: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE cloud_files SET folderId = NULL, isDeleted = 1, deletedAt = :deletedAt, updatedAt = :deletedAt WHERE folderId = :folderId AND isDeleted = 0")
    suspend fun softDeleteFilesInFolder(folderId: String, deletedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM cloud_files WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM cloud_files WHERE telegramChatId = :chatId AND telegramMessageId IN (:messageIds)")
    suspend fun deleteByMessages(chatId: Long, messageIds: List<Long>)

    @Query("DELETE FROM cloud_files")
    suspend fun clearAll()
}
