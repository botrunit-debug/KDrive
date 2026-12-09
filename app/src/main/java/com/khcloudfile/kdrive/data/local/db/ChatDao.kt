package com.khcloudfile.kdrive.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM chats ORDER BY isPinned DESC, lastMessageDateSec DESC")
    fun observeAll(): Flow<List<ChatEntity>>

    @Query("SELECT * FROM chats WHERE category = :category ORDER BY isPinned DESC, lastMessageDateSec DESC")
    fun observeByCategory(category: String): Flow<List<ChatEntity>>

    @Query("SELECT SUM(unreadCount) FROM chats")
    fun observeTotalUnread(): Flow<Int?>

    @Query("SELECT * FROM chats WHERE chatId = :chatId LIMIT 1")
    suspend fun getById(chatId: Long): ChatEntity?

    @Query("SELECT * FROM chats WHERE peerUserId = :userId LIMIT 1")
    suspend fun getByPeerUserId(userId: Long): ChatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(chat: ChatEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(chats: List<ChatEntity>)

    @Query("UPDATE chats SET lastMessageId = :msgId, lastMessagePreview = :preview, lastMessageDateSec = :dateSec, lastMessageOutgoing = :outgoing WHERE chatId = :chatId")
    suspend fun updateLastMessage(
        chatId: Long,
        msgId: Long,
        preview: String,
        dateSec: Int,
        outgoing: Boolean
    )

    @Query("UPDATE chats SET unreadCount = :unreadCount WHERE chatId = :chatId")
    suspend fun updateUnreadCount(chatId: Long, unreadCount: Int)

    @Query("UPDATE chats SET isOnline = :isOnline, statusText = :statusText WHERE peerUserId = :userId")
    suspend fun updateUserStatus(userId: Long, isOnline: Boolean, statusText: String)

    @Query("UPDATE chats SET avatarPath = :avatarPath WHERE chatId = :chatId")
    suspend fun updateAvatarPath(chatId: Long, avatarPath: String?)

    @Query("UPDATE chats SET isMuted = :isMuted WHERE chatId = :chatId")
    suspend fun updateMuted(chatId: Long, isMuted: Boolean)

    @Query("UPDATE chats SET unreadMentionCount = :count WHERE chatId = :chatId")
    suspend fun updateUnreadMentionCount(chatId: Long, count: Int)

    @Query("UPDATE chats SET lastReadOutboxMessageId = :msgId WHERE chatId = :chatId")
    suspend fun updateLastReadOutboxMessageId(chatId: Long, msgId: Long)

    @Query("SELECT COUNT(*) FROM chats")
    suspend fun count(): Int

    @Query("UPDATE chats SET title = :title WHERE chatId = :chatId")
    suspend fun updateTitle(chatId: Long, title: String)

    @Query("UPDATE chats SET isPinned = :isPinned WHERE chatId = :chatId")
    suspend fun updatePinned(chatId: Long, isPinned: Boolean)

    @Query("DELETE FROM chats WHERE chatId = :chatId")
    suspend fun deleteById(chatId: Long)

    @Query("DELETE FROM chats")
    suspend fun clearAll()
}
