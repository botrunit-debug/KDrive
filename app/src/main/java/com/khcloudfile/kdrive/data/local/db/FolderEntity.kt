package com.khcloudfile.kdrive.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val telegramTopicId: Int = 0,
    val colorToken: String = "SKY",
    val isPinned: Boolean = false,
    val hideFromRecent: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
