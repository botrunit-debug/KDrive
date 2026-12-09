package com.khcloudfile.kdrive.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cloud_files",
    indices = [
        Index(value = ["folderId"]),
        Index(value = ["telegramMessageId"]),
        Index(value = ["category"]),
        Index(value = ["isStarred"]),
        Index(value = ["isDeleted"]),
        Index(value = ["isSecret"])
    ]
)
data class CloudFileEntity(
    @PrimaryKey val id: String,
    val telegramChatId: Long,
    val telegramMessageId: Long,
    val telegramFileId: Int,
    val remoteFileId: String = "",
    val remoteUniqueId: String = "",
    val folderId: String? = null,
    val telegramTopicId: Int = 0,
    val name: String,
    val mimeType: String,
    val category: String,
    val sizeBytes: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val isStarred: Boolean = false,
    val isPinned: Boolean = false,
    val localPath: String? = null,
    val thumbnailPath: String? = null,
    val durationSec: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
    val partIndex: Int = 0,
    val totalParts: Int = 0,
    val syncStatus: String = SYNC_SYNCED,
    val isHiddenFromRecent: Boolean = false,
    val isSecret: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null
) {
    companion object {
        const val SYNC_SYNCED = "SYNCED"
        const val SYNC_UPLOADING = "UPLOADING"
        const val SYNC_FAILED = "FAILED"
    }
}
