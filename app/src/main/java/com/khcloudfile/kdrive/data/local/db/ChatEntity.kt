package com.khcloudfile.kdrive.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ChatCategory {
    CHANNEL,
    GROUP,
    BOT,
    PRIVATE
}

@Entity(
    tableName = "chats",
    indices = [
        Index(value = ["category"]),
        Index(value = ["lastMessageDateSec"])
    ]
)
data class ChatEntity(
    @PrimaryKey val chatId: Long,
    val title: String,
    val category: String = ChatCategory.PRIVATE.name,
    val peerUserId: Long = 0L,
    val lastMessageId: Long = 0L,
    val lastMessagePreview: String = "",
    val lastMessageDateSec: Int = 0,
    val lastMessageOutgoing: Boolean = false,
    val unreadCount: Int = 0,
    val avatarPath: String? = null,
    val isOnline: Boolean = false,
    val statusText: String = "",
    val isPinned: Boolean = false,
    val memberCount: Int = 0,
    val phoneNumber: String = "",
    val username: String = "",
    val isMuted: Boolean = false,
    val unreadMentionCount: Int = 0,
    val lastReadOutboxMessageId: Long = 0L,
    val linkedChatId: Long = 0L,
    val isBot: Boolean = false
)
