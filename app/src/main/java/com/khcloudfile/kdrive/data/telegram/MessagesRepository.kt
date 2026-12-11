package com.khcloudfile.kdrive.data.telegram

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.khcloudfile.kdrive.core.FileCategory
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.data.device.DeviceStorageHelper
import com.khcloudfile.kdrive.data.device.VoiceRecorderHelper
import com.khcloudfile.kdrive.data.local.db.ChatCategory
import com.khcloudfile.kdrive.data.local.db.ChatDao
import com.khcloudfile.kdrive.data.local.db.ChatEntity
import com.khcloudfile.kdrive.data.local.db.CloudFileDao
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.security.SecureSessionStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.drinkless.tdlib.TdApi
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class MessageMediaType {
    TEXT,
    PHOTO,
    VIDEO,
    VOICE,
    AUDIO,
    DOCUMENT,
    STICKER,
    CALL,
    LOCATION,
    CONTACT,
    POLL,
    SYSTEM,
    OTHER
}

enum class SearchFilterTab(val label: String) {
    CHATS("Chats"),
    MESSAGES("Messages"),
    MEDIA("Media"),
    LINKS("Links")
}

data class MessageReactionUi(
    val emoji: String,
    val count: Int,
    val isChosen: Boolean
)

enum class InlineButtonKind {
    CALLBACK,
    URL,
    WEB_APP
}

data class InlineButtonUi(
    val text: String,
    val kind: InlineButtonKind,
    val url: String = "",
    val callbackData: ByteArray = byteArrayOf()
)

data class ReplyButtonUi(
    val text: String,
    val webAppUrl: String = ""
)

data class BotCommandUi(
    val command: String,
    val description: String
)

data class BotMenuButtonUi(
    val text: String,
    val url: String
)

data class ChannelAdminRightsUi(
    val canPost: Boolean = false,
    val canEdit: Boolean = false,
    val canDelete: Boolean = false,
    val canPin: Boolean = false,
    val canRestrict: Boolean = false
)

data class ChatMemberUi(
    val userId: Long,
    val name: String,
    val username: String,
    val avatarPath: String?,
    val roleLabel: String,
    val isCreator: Boolean = false,
    val isAdmin: Boolean = false,
    val isRestricted: Boolean = false
)

data class CommonGroupUi(
    val chatId: Long,
    val title: String,
    val avatarPath: String?,
    val memberCount: Int
)

data class BotWebAppSession(
    val title: String,
    val url: String
)

data class ThreadCommentsState(
    val parentMessage: ChatMessageUi,
    val threadId: Long = 0L,
    val comments: List<ChatMessageUi> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

data class PollOptionUi(
    val index: Int,
    val text: String,
    val voterCount: Int,
    val votePercentage: Int,
    val isChosen: Boolean
)

data class ChatFolderUi(
    val id: Int,
    val title: String,
    val iconName: String = "Folder",
    val includeContacts: Boolean = false,
    val includeNonContacts: Boolean = false,
    val includeBots: Boolean = false,
    val includeGroups: Boolean = false,
    val includeChannels: Boolean = false,
    val excludeMuted: Boolean = false,
    val excludeRead: Boolean = false,
    val excludeArchived: Boolean = false
)

data class RecentLocalFileUi(
    val name: String,
    val path: String?,
    val uriString: String?,
    val sizeBytes: Long,
    val extension: String,
    val cloudFile: CloudFileEntity? = null
)

data class ChatMessageUi(
    val id: Long,
    val chatId: Long,
    val senderId: Long = 0L,
    val senderName: String,
    val senderInitials: String,
    val senderAvatarPath: String? = null,
    val senderRoleBadge: String? = null,
    val isOutgoing: Boolean,
    val isRead: Boolean = true,
    val dateSec: Int,
    val text: String,
    val mediaType: MessageMediaType,
    val tdFileId: Int = 0,
    val remoteFileId: String = "",
    val thumbFileId: Int = 0,
    val localPath: String? = null,
    val thumbnailPath: String? = null,
    val fileName: String = "",
    val mimeType: String = "",
    val fileSizeBytes: Long = 0L,
    val durationSec: Int = 0,
    val isSending: Boolean = false,
    val isFailed: Boolean = false,
    val isEdited: Boolean = false,
    val replyToMessageId: Long = 0L,
    val replyToSenderName: String? = null,
    val replyToSnippet: String? = null,
    val forwardedFromTitle: String? = null,
    val authorSignature: String? = null,
    val audioTitle: String = "",
    val audioPerformer: String = "",
    val audioCoverPath: String? = null,
    val audioLyrics: String = "",
    val pollQuestion: String = "",
    val pollOptions: List<PollOptionUi> = emptyList(),
    val pollTotalVoters: Int = 0,
    val pollIsAnonymous: Boolean = true,
    val pollAllowsMultiple: Boolean = false,
    val pollIsClosed: Boolean = false,
    val viewCount: Int = 0,
    val replyCount: Int = 0,
    val reactions: List<MessageReactionUi> = emptyList(),
    val inlineButtons: List<List<InlineButtonUi>> = emptyList(),
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val contactPhone: String = "",
    val contactName: String = ""
)

data class ChatLinkItem(
    val messageId: Long,
    val url: String,
    val title: String,
    val snippet: String,
    val dateSec: Int
)

data class ChatProfileInfo(
    val chat: ChatEntity,
    val description: String = "",
    val telegramLink: String = "",
    val isMuted: Boolean = false,
    val isBot: Boolean = false,
    val canViewMembers: Boolean = false,
    val mediaItems: List<ChatMessageUi> = emptyList(),
    val fileItems: List<ChatMessageUi> = emptyList(),
    val linkItems: List<ChatLinkItem> = emptyList(),
    val commonGroups: List<CommonGroupUi> = emptyList(),
    val isLoadingContent: Boolean = false
)

data class SearchMessageHit(
    val messageId: Long,
    val chatId: Long,
    val chatTitle: String,
    val avatarPath: String?,
    val previewText: String,
    val dateSec: Int
)

data class GlobalSearchResults(
    val myChats: List<ChatEntity> = emptyList(),
    val publicChats: List<ChatEntity> = emptyList(),
    val messages: List<SearchMessageHit> = emptyList(),
    val mediaMessages: List<SearchMessageHit> = emptyList(),
    val linkMessages: List<SearchMessageHit> = emptyList()
)

data class StoryInfoUi(
    val storyId: Int,
    val dateSec: Int,
    val isUnread: Boolean
)

data class ChatStoriesUi(
    val posterChatId: Long,
    val title: String,
    val avatarPath: String?,
    val hasUnread: Boolean,
    val maxReadStoryId: Int,
    val order: Long,
    val stories: List<StoryInfoUi>
)

data class ActiveStoryViewerState(
    val chatStories: ChatStoriesUi,
    val currentIndex: Int = 0,
    val mediaPath: String? = null,
    val isVideo: Boolean = false,
    val caption: String = "",
    val isLoadingMedia: Boolean = true
)

enum class CallUiPhase {
    OUTGOING_RINGING,
    INCOMING_RINGING,
    CONNECTING,
    CONNECTED,
    ENDED
}

data class CallSessionState(
    val callId: Int = 0,
    val peerUserId: Long = 0L,
    val peerName: String = "",
    val peerAvatarPath: String? = null,
    val peerPhoneNumber: String = "",
    val isOutgoing: Boolean = true,
    val isVideo: Boolean = false,
    val phase: CallUiPhase = CallUiPhase.OUTGOING_RINGING,
    val statusLabel: String = "Calling...",
    val emojis: List<String> = emptyList(),
    val connectedAtMs: Long = 0L,
    val errorMessage: String? = null
)

class MessagesRepository(
    private val context: Context,
    private val tdLibManager: TdLibManager,
    private val chatDao: ChatDao,
    private val deviceStorageHelper: DeviceStorageHelper,
    private val sessionStore: SecureSessionStore,
    private val cloudFileDao: CloudFileDao? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val voiceRecorder = VoiceRecorderHelper(context)

    val allChats: Flow<List<ChatEntity>> = chatDao.observeAll()
    val channels: Flow<List<ChatEntity>> = chatDao.observeByCategory(ChatCategory.CHANNEL.name)
    val groups: Flow<List<ChatEntity>> = chatDao.observeByCategory(ChatCategory.GROUP.name)
    val bots: Flow<List<ChatEntity>> = chatDao.observeByCategory(ChatCategory.BOT.name)
    val privateChats: Flow<List<ChatEntity>> = chatDao.observeByCategory(ChatCategory.PRIVATE.name)
    val totalUnread: Flow<Int?> = chatDao.observeTotalUnread()

    private val _isLoadingChats = MutableStateFlow(false)
    val isLoadingChats: StateFlow<Boolean> = _isLoadingChats.asStateFlow()

    private val _typingStates = MutableStateFlow<Map<Long, String>>(emptyMap())
    val typingStates: StateFlow<Map<Long, String>> = _typingStates.asStateFlow()

    private val _openChatId = MutableStateFlow<Long?>(null)
    val openChatId: StateFlow<Long?> = _openChatId.asStateFlow()

    private val _activeMessages = MutableStateFlow<List<ChatMessageUi>>(emptyList())
    val activeMessages: StateFlow<List<ChatMessageUi>> = _activeMessages.asStateFlow()

    private val _isLoadingMessages = MutableStateFlow(false)
    val isLoadingMessages: StateFlow<Boolean> = _isLoadingMessages.asStateFlow()

    private val _stories = MutableStateFlow<List<ChatStoriesUi>>(emptyList())
    val stories: StateFlow<List<ChatStoriesUi>> = _stories.asStateFlow()

    private val _activeStoryViewer = MutableStateFlow<ActiveStoryViewerState?>(null)
    val activeStoryViewer: StateFlow<ActiveStoryViewerState?> = _activeStoryViewer.asStateFlow()

    private val _callSession = MutableStateFlow<CallSessionState?>(null)
    val callSession: StateFlow<CallSessionState?> = _callSession.asStateFlow()

    private val _botCommands = MutableStateFlow<List<BotCommandUi>>(emptyList())
    val botCommands: StateFlow<List<BotCommandUi>> = _botCommands.asStateFlow()

    private val _botMenuButton = MutableStateFlow<BotMenuButtonUi?>(null)
    val botMenuButton: StateFlow<BotMenuButtonUi?> = _botMenuButton.asStateFlow()

    private val _activeReplyKeyboard = MutableStateFlow<List<List<ReplyButtonUi>>>(emptyList())
    val activeReplyKeyboard: StateFlow<List<List<ReplyButtonUi>>> = _activeReplyKeyboard.asStateFlow()

    private val _activeChannelRights = MutableStateFlow(ChannelAdminRightsUi())
    val activeChannelRights: StateFlow<ChannelAdminRightsUi> = _activeChannelRights.asStateFlow()

    private val _activeLinkedChatId = MutableStateFlow(0L)
    val activeLinkedChatId: StateFlow<Long> = _activeLinkedChatId.asStateFlow()

    private val _activeWebAppSession = MutableStateFlow<BotWebAppSession?>(null)
    val activeWebAppSession: StateFlow<BotWebAppSession?> = _activeWebAppSession.asStateFlow()

    private val _chatFolders = MutableStateFlow<List<ChatFolderUi>>(emptyList())
    val chatFolders: StateFlow<List<ChatFolderUi>> = _chatFolders.asStateFlow()

    private val _folderChatsMap = MutableStateFlow<Map<Int, List<ChatEntity>>>(emptyMap())
    val folderChatsMap: StateFlow<Map<Int, List<ChatEntity>>> = _folderChatsMap.asStateFlow()

    private val _savedMessagesChatId = MutableStateFlow<Long?>(null)
    val savedMessagesChatId: StateFlow<Long?> = _savedMessagesChatId.asStateFlow()

    private val _pinnedMessage = MutableStateFlow<ChatMessageUi?>(null)
    val pinnedMessage: StateFlow<ChatMessageUi?> = _pinnedMessage.asStateFlow()

    private val userCache = ConcurrentHashMap<Long, TdApi.User>()
    private val supergroupCache = ConcurrentHashMap<Long, TdApi.Supergroup>()
    private val basicGroupCache = ConcurrentHashMap<Long, TdApi.BasicGroup>()
    private val groupRoleMap = ConcurrentHashMap<Long, ConcurrentHashMap<Long, String>>()
    private val chatLastReadOutboxMap = ConcurrentHashMap<Long, Long>()
    private val storiesMap = ConcurrentHashMap<Long, ChatStoriesUi>()
    private val chatAvatarFileIdToChatIds = ConcurrentHashMap<Int, MutableSet<Long>>()
    private val userAvatarFileIdToUserIds = ConcurrentHashMap<Int, MutableSet<Long>>()
    private val avatarPathsBySenderId = ConcurrentHashMap<Long, String>()
    private val recentMessagesCache = ConcurrentHashMap<Long, List<ChatMessageUi>>()
    private val mediaFileIdToMessages = ConcurrentHashMap<Int, Boolean>()
    private val pendingFileDownloads = ConcurrentHashMap<Int, CompletableDeferred<String>>()
    private val typingExpiryJobs = ConcurrentHashMap<Long, Job>()

    private val syncMutex = Mutex()

    @Volatile
    private var lastSyncedAtMs: Long = 0L

    init {
        observeTdUpdates()
        observeAuthReady()
    }

    private fun observeAuthReady() {
        scope.launch {
            tdLibManager.authState.collect { auth ->
                if (auth is TdAuthState.Ready) {
                    launch {
                        runCatching {
                            val me = tdLibManager.send(TdApi.GetMe())
                            val savedChat = tdLibManager.send(TdApi.CreatePrivateChat(me.id, false))
                            _savedMessagesChatId.value = savedChat.id
                        }
                    }
                    syncChats(force = true)
                    loadActiveStories()
                } else if (auth is TdAuthState.WaitPhoneNumber || auth is TdAuthState.LoggingOut) {
                    _savedMessagesChatId.value = null
                    storiesMap.clear()
                    _stories.value = emptyList()
                    _activeStoryViewer.value = null
                }
            }
        }
    }

    private fun observeTdUpdates() {
        scope.launch {
            tdLibManager.fileUpdates.collect { file ->
                if (file.local.isDownloadingCompleted && file.local.path.isNotBlank()) {
                    pendingFileDownloads.remove(file.id)?.complete(file.local.path)
                    chatAvatarFileIdToChatIds[file.id]?.forEach { cid ->
                        onChatAvatarResolved(cid, file.local.path)
                    }
                    userAvatarFileIdToUserIds[file.id]?.forEach { uid ->
                        onUserAvatarResolved(uid, file.local.path)
                    }
                    if (mediaFileIdToMessages.containsKey(file.id)) {
                        updateLocalPathInActiveMessages(file.id, file.local.path)
                    }
                }
            }
        }

        scope.launch {
            tdLibManager.updates.collect { update ->
                when (update) {
                    is TdApi.UpdateNewChat -> {
                        val entity = buildChatEntity(update.chat)
                        chatDao.upsert(entity)
                    }
                    is TdApi.UpdateChatPosition -> {
                        if (update.position.list is TdApi.ChatListMain && update.position.order > 0L) {
                            val existing = chatDao.getById(update.chatId)
                            if (existing == null || existing.lastMessageDateSec == 0 || existing.isPinned != update.position.isPinned) {
                                runCatching { tdLibManager.send(TdApi.GetChat(update.chatId)) }
                                    .onSuccess { chatDao.upsert(buildChatEntity(it)) }
                            }
                        }
                    }
                    is TdApi.UpdateChatPhoto -> {
                        val small = update.photo?.small
                        val completedPath = small?.local?.path?.takeIf {
                            small.local.isDownloadingCompleted && it.isNotBlank() && File(it).exists()
                        }
                        when {
                            completedPath != null -> onChatAvatarResolved(update.chatId, completedPath)
                            small != null && small.id > 0 -> queueChatAvatarDownload(update.chatId, small.id)
                            update.photo == null -> {
                                avatarPathsBySenderId.remove(update.chatId)
                                chatDao.updateAvatarPath(update.chatId, null)
                            }
                        }
                    }
                    is TdApi.UpdateChatTitle -> {
                        chatDao.updateTitle(update.chatId, update.title.ifBlank { "Telegram Chat" })
                    }
                    is TdApi.UpdateUser -> {
                        val user = update.user
                        userCache[user.id] = user
                        val small = user.profilePhoto?.small
                        val completedPath = small?.local?.path?.takeIf {
                            small.local.isDownloadingCompleted && it.isNotBlank() && File(it).exists()
                        }
                        if (completedPath != null) {
                            onUserAvatarResolved(user.id, completedPath)
                        } else if (small != null && small.id > 0) {
                            queueUserAvatarDownload(user.id, small.id)
                        }
                    }
                    is TdApi.UpdateChatLastMessage -> {
                        val msg = update.lastMessage
                        if (msg != null) {
                            val existing = chatDao.getById(update.chatId)
                            if (existing != null) {
                                chatDao.updateLastMessage(
                                    chatId = update.chatId,
                                    msgId = msg.id,
                                    preview = summarizeMessage(msg),
                                    dateSec = msg.date,
                                    outgoing = msg.isOutgoing
                                )
                            } else {
                                runCatching { tdLibManager.send(TdApi.GetChat(update.chatId)) }
                                    .onSuccess { chatDao.upsert(buildChatEntity(it)) }
                            }
                        }
                    }
                    is TdApi.UpdateChatReadInbox -> {
                        chatDao.updateUnreadCount(update.chatId, update.unreadCount)
                    }
                    is TdApi.UpdateChatReadOutbox -> {
                        chatLastReadOutboxMap[update.chatId] = update.lastReadOutboxMessageId
                        chatDao.updateLastReadOutboxMessageId(update.chatId, update.lastReadOutboxMessageId)
                        if (_openChatId.value == update.chatId) {
                            _activeMessages.update { list ->
                                list.map { m ->
                                    if (m.isOutgoing) m.copy(isRead = m.id <= update.lastReadOutboxMessageId) else m
                                }.also { recentMessagesCache[update.chatId] = it }
                            }
                        }
                    }
                    is TdApi.UpdateChatNotificationSettings -> {
                        chatDao.updateMuted(update.chatId, update.notificationSettings.muteFor > 0)
                    }
                    is TdApi.UpdateChatUnreadMentionCount -> {
                        chatDao.updateUnreadMentionCount(update.chatId, update.unreadMentionCount)
                    }
                    is TdApi.UpdateMessageInteractionInfo -> {
                        if (_openChatId.value == update.chatId) {
                            val info = update.interactionInfo
                            _activeMessages.update { list ->
                                list.map { m ->
                                    if (m.id == update.messageId) {
                                        m.copy(
                                            viewCount = info?.viewCount ?: m.viewCount,
                                            replyCount = info?.replyInfo?.replyCount ?: 0,
                                            reactions = mapReactions(info?.reactions)
                                        )
                                    } else {
                                        m
                                    }
                                }.also { recentMessagesCache[update.chatId] = it }
                            }
                        }
                    }
                    is TdApi.UpdateMessageEdited -> {
                        val activeId = _openChatId.value
                        if ((activeId != null && update.chatId == activeId) || recentMessagesCache.containsKey(update.chatId)) {
                            runCatching { tdLibManager.send(TdApi.GetMessage(update.chatId, update.messageId)) }
                                .onSuccess { updatedMsg ->
                                    val mapped = mapMessageToUi(updatedMsg)
                                    if (_openChatId.value == update.chatId) {
                                        upsertActiveMessage(mapped)
                                    } else {
                                        recentMessagesCache[update.chatId]?.let { cached ->
                                            recentMessagesCache[update.chatId] = mergeMessages(cached, listOf(mapped)).takeLast(60)
                                        }
                                    }
                                }
                        }
                    }
                    is TdApi.UpdateUserStatus -> {
                        val (online, statusText) = formatUserStatus(update.status)
                        chatDao.updateUserStatus(update.userId, online, statusText)
                        userCache[update.userId]?.let { it.status = update.status }
                    }
                    is TdApi.UpdateChatAction -> {
                        handleChatActionUpdate(update)
                    }
                    is TdApi.UpdateNewMessage -> {
                        val msg = update.message
                        val existingChat = chatDao.getById(msg.chatId)
                        if (existingChat != null && msg.date >= existingChat.lastMessageDateSec) {
                            chatDao.updateLastMessage(
                                chatId = msg.chatId,
                                msgId = msg.id,
                                preview = summarizeMessage(msg),
                                dateSec = msg.date,
                                outgoing = msg.isOutgoing
                            )
                        } else if (existingChat == null) {
                            runCatching { tdLibManager.send(TdApi.GetChat(msg.chatId)) }
                                .onSuccess { chatDao.upsert(buildChatEntity(it)) }
                        }

                        val activeId = _openChatId.value
                        if (activeId != null && msg.chatId == activeId) {
                            val mapped = mapMessageToUi(msg)
                            upsertActiveMessage(mapped)
                            markMessageAsRead(activeId, msg.id)
                        } else if (recentMessagesCache.containsKey(msg.chatId)) {
                            val mapped = mapMessageToUi(msg)
                            recentMessagesCache[msg.chatId] = mergeMessages(
                                recentMessagesCache[msg.chatId].orEmpty(),
                                listOf(mapped)
                            ).takeLast(60)
                        }
                    }
                    is TdApi.UpdateMessageContent -> {
                        val activeId = _openChatId.value
                        if ((activeId != null && update.chatId == activeId) || recentMessagesCache.containsKey(update.chatId)) {
                            runCatching { tdLibManager.send(TdApi.GetMessage(update.chatId, update.messageId)) }
                                .onSuccess { updatedMsg ->
                                    val mapped = mapMessageToUi(updatedMsg)
                                    if (_openChatId.value == update.chatId) {
                                        upsertActiveMessage(mapped)
                                    } else {
                                        recentMessagesCache[update.chatId]?.let { cached ->
                                            recentMessagesCache[update.chatId] = mergeMessages(cached, listOf(mapped)).takeLast(60)
                                        }
                                    }
                                }
                        }
                    }
                    is TdApi.UpdateDeleteMessages -> {
                        val activeId = _openChatId.value
                        val removedSet = update.messageIds.toSet()
                        if (activeId != null && update.chatId == activeId && update.isPermanent) {
                            _activeMessages.update { list ->
                                list.filterNot { it.id in removedSet }.also { recentMessagesCache[update.chatId] = it }
                            }
                        } else if (update.isPermanent && recentMessagesCache.containsKey(update.chatId)) {
                            recentMessagesCache[update.chatId] = recentMessagesCache[update.chatId]
                                .orEmpty()
                                .filterNot { it.id in removedSet }
                        }
                    }
                    is TdApi.UpdateMessageSendSucceeded -> {
                        val activeId = _openChatId.value
                        if (activeId != null && update.message.chatId == activeId) {
                            replaceTempMessage(update.oldMessageId, mapMessageToUi(update.message))
                        }
                    }
                    is TdApi.UpdateMessageSendFailed -> {
                        val activeId = _openChatId.value
                        if (activeId != null && update.message.chatId == activeId) {
                            replaceTempMessage(
                                update.oldMessageId,
                                mapMessageToUi(update.message).copy(isFailed = true, isSending = false)
                            )
                        }
                    }
                    is TdApi.UpdateChatActiveStories -> {
                        handleChatActiveStoriesUpdate(update.activeStories)
                    }
                    is TdApi.UpdateStoryDeleted -> {
                        storiesMap[update.storyPosterChatId]?.let { existing ->
                            val remaining = existing.stories.filterNot { it.storyId == update.storyId }
                            if (remaining.isEmpty()) {
                                storiesMap.remove(update.storyPosterChatId)
                            } else {
                                storiesMap[update.storyPosterChatId] = existing.copy(
                                    stories = remaining,
                                    hasUnread = remaining.any { it.isUnread }
                                )
                            }
                            publishStories()
                        }
                    }
                    is TdApi.UpdateCall -> {
                        handleCallUpdate(update.call)
                    }
                    is TdApi.UpdateChatFolders -> {
                        handleChatFoldersUpdate(update.chatFolders)
                    }
                    is TdApi.UpdateMessageIsPinned -> {
                        if (_openChatId.value == update.chatId) {
                            scope.launch {
                                if (update.isPinned) {
                                    loadPinnedMessageForChat(update.chatId, update.messageId)
                                } else {
                                    loadLatestPinnedMessageForChat(update.chatId)
                                }
                            }
                        }
                    }
                    is TdApi.UpdateConnectionState -> {
                        if (update.state is TdApi.ConnectionStateReady && tdLibManager.authState.value is TdAuthState.Ready) {
                            syncChatsAsync(force = false)
                            scope.launch { loadActiveStories() }
                            _openChatId.value?.let { activeCid ->
                                scope.launch { refreshOpenChatMessages(activeCid) }
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    private suspend fun handleChatActiveStoriesUpdate(active: TdApi.ChatActiveStories) {
        val storyInfos = active.stories?.toList().orEmpty()
        if (storyInfos.isEmpty() || active.list !is TdApi.StoryListMain) {
            if (storyInfos.isEmpty()) {
                storiesMap.remove(active.chatId)
                publishStories()
            }
            return
        }

        val chatEntity = chatDao.getById(active.chatId) ?: runCatching {
            val chat = tdLibManager.send(TdApi.GetChat(active.chatId))
            buildChatEntity(chat).also { chatDao.upsert(it) }
        }.getOrNull()

        val uiStories = storyInfos
            .sortedBy { it.date }
            .map { info ->
                StoryInfoUi(
                    storyId = info.storyId,
                    dateSec = info.date,
                    isUnread = info.storyId > active.maxReadStoryId
                )
            }

        storiesMap[active.chatId] = ChatStoriesUi(
            posterChatId = active.chatId,
            title = chatEntity?.title ?: "Story",
            avatarPath = chatEntity?.avatarPath,
            hasUnread = uiStories.any { it.isUnread },
            maxReadStoryId = active.maxReadStoryId,
            order = active.order,
            stories = uiStories
        )
        publishStories()
    }

    private fun publishStories() {
        _stories.value = storiesMap.values
            .filter { it.stories.isNotEmpty() }
            .sortedWith(
                compareByDescending<ChatStoriesUi> { it.hasUnread }
                    .thenByDescending { it.order }
            )
    }

    suspend fun loadActiveStories() {
        if (tdLibManager.authState.value !is TdAuthState.Ready) return
        runCatching {
            tdLibManager.send(TdApi.LoadActiveStories(TdApi.StoryListMain()))
        }
    }

    suspend fun openStory(chatStories: ChatStoriesUi, index: Int = 0) {
        val safeIndex = index.coerceIn(0, (chatStories.stories.size - 1).coerceAtLeast(0))
        val target = chatStories.stories.getOrNull(safeIndex) ?: return
        _activeStoryViewer.value = ActiveStoryViewerState(
            chatStories = chatStories,
            currentIndex = safeIndex,
            isLoadingMedia = true
        )
        if (!sessionStore.anonymousStoryView.value) {
            runCatching { tdLibManager.send(TdApi.OpenStory(chatStories.posterChatId, target.storyId)) }
        }
        runCatching {
            val story = tdLibManager.send(TdApi.GetStory(chatStories.posterChatId, target.storyId, false))
            var isVideo = false
            var tdFile: TdApi.File? = null
            when (val content = story.content) {
                is TdApi.StoryContentPhoto -> {
                    tdFile = content.photo.sizes.lastOrNull()?.photo
                }
                is TdApi.StoryContentVideo -> {
                    isVideo = true
                    tdFile = content.video.video
                }
                else -> Unit
            }
            val caption = story.caption?.text.orEmpty()
            var localPath = tdFile?.local?.path?.takeIf {
                tdFile.local.isDownloadingCompleted && it.isNotBlank() && File(it).exists()
            }
            if (localPath == null && tdFile != null && tdFile.id > 0) {
                localPath = downloadMessageFile(tdFile.id).getOrNull()?.absolutePath
            }
            val currentViewer = _activeStoryViewer.value
            if (currentViewer != null &&
                currentViewer.chatStories.posterChatId == chatStories.posterChatId &&
                currentViewer.currentIndex == safeIndex
            ) {
                _activeStoryViewer.value = currentViewer.copy(
                    mediaPath = localPath,
                    isVideo = isVideo,
                    caption = caption,
                    isLoadingMedia = false
                )
            }
        }.onFailure {
            _activeStoryViewer.update { it?.copy(isLoadingMedia = false) }
        }
    }

    fun closeStoryViewer() {
        val viewer = _activeStoryViewer.value
        _activeStoryViewer.value = null
        if (viewer != null) {
            val storyId = viewer.chatStories.stories.getOrNull(viewer.currentIndex)?.storyId ?: return
            scope.launch {
                runCatching { tdLibManager.send(TdApi.CloseStory(viewer.chatStories.posterChatId, storyId)) }
            }
        }
    }

    fun syncChatsAsync(force: Boolean = false) {
        scope.launch {
            syncChats(force = force)
        }
    }

    suspend fun syncChats(force: Boolean = false) {
        if (tdLibManager.authState.value !is TdAuthState.Ready) return
        val hasLocalChats = runCatching { chatDao.count() > 0 }.getOrDefault(false)
        val now = System.currentTimeMillis()
        if (!force && hasLocalChats && now - lastSyncedAtMs < 15_000L) return

        syncMutex.withLock {
            if (tdLibManager.authState.value !is TdAuthState.Ready) return
            val currentNow = System.currentTimeMillis()
            val currentHasLocal = runCatching { chatDao.count() > 0 }.getOrDefault(false)
            if (!force && currentHasLocal && currentNow - lastSyncedAtMs < 15_000L) return

            lastSyncedAtMs = currentNow
            _isLoadingChats.value = true

            var loadedTopIds: List<Long> = emptyList()
            try {
                // Fast first batch: load top 80 chats concurrently so All/Channels/Groups/Bots/Private render immediately
                runCatching { tdLibManager.send(TdApi.LoadChats(TdApi.ChatListMain(), 80)) }
                var firstIds = runCatching {
                    tdLibManager.send(TdApi.GetChats(TdApi.ChatListMain(), 80)).chatIds
                }.getOrDefault(longArrayOf())
                if (firstIds.isEmpty()) {
                    delay(500L)
                    runCatching { tdLibManager.send(TdApi.LoadChats(TdApi.ChatListMain(), 80)) }
                    firstIds = runCatching {
                        tdLibManager.send(TdApi.GetChats(TdApi.ChatListMain(), 80)).chatIds
                    }.getOrDefault(longArrayOf())
                }
                loadedTopIds = firstIds.toList()
                fetchAndUpsertChatsParallel(loadedTopIds)
                _isLoadingChats.value = false

                // Background backfill until TDLib returns 404 (all loaded) or up to 250 chats
                repeat(4) {
                    val loadedMore = runCatching {
                        tdLibManager.send(TdApi.LoadChats(TdApi.ChatListMain(), 100))
                        true
                    }.getOrElse { false }
                    if (!loadedMore) return@repeat
                }
                val allIds = runCatching {
                    tdLibManager.send(TdApi.GetChats(TdApi.ChatListMain(), 250)).chatIds
                }.getOrDefault(longArrayOf())
                val firstSet = firstIds.toHashSet()
                val remainingIds = allIds.filter { it !in firstSet }
                if (remainingIds.isNotEmpty()) {
                    fetchAndUpsertChatsParallel(remainingIds)
                }
            } finally {
                _isLoadingChats.value = false
            }

            if (loadedTopIds.isNotEmpty()) {
                scope.launch {
                    preloadTopChatsMessages(loadedTopIds.take(20))
                }
            }
            if (_chatFolders.value.isNotEmpty()) {
                scope.launch {
                    _chatFolders.value.take(5).forEach { folder ->
                        loadChatsForFolder(folder.id)
                    }
                }
            }
        }
    }

    private suspend fun preloadTopChatsMessages(chatIds: List<Long>) {
        chatIds.chunked(4).forEach { batch ->
            coroutineScope {
                batch.map { cid ->
                    async {
                        if (!recentMessagesCache.containsKey(cid)) {
                            runCatching {
                                val history = tdLibManager.send(TdApi.GetChatHistory(cid, 0L, 0, 25, false))
                                if (history.messages.isNotEmpty()) {
                                    prefetchUsersForMessages(history.messages)
                                    val mapped = mapMessagesParallel(history.messages)
                                    recentMessagesCache[cid] = mapped
                                }
                            }
                        }
                    }
                }.awaitAll()
            }
        }
    }

    private suspend fun onChatAvatarResolved(cid: Long, path: String) {
        if (!File(path).exists()) return
        avatarPathsBySenderId[cid] = path
        chatDao.updateAvatarPath(cid, path)
        updateSenderAvatarInActiveMessages(cid, path)
        storiesMap[cid]?.let { st ->
            storiesMap[cid] = st.copy(avatarPath = path)
            publishStories()
        }
        val curCall = _callSession.value
        if (curCall != null && curCall.peerAvatarPath == null) {
            val chat = chatDao.getById(cid)
            if (chat != null && chat.peerUserId == curCall.peerUserId) {
                _callSession.value = curCall.copy(peerAvatarPath = path)
            }
        }
    }

    private suspend fun onUserAvatarResolved(uid: Long, path: String) {
        if (!File(path).exists()) return
        avatarPathsBySenderId[uid] = path
        updateSenderAvatarInActiveMessages(uid, path)
        chatDao.getByPeerUserId(uid)?.let { peerChat ->
            if (peerChat.avatarPath != path) {
                avatarPathsBySenderId[peerChat.chatId] = path
                chatDao.updateAvatarPath(peerChat.chatId, path)
            }
        }
    }

    private fun queueChatAvatarDownload(chatId: Long, fileId: Int) {
        if (fileId <= 0) return
        chatAvatarFileIdToChatIds.getOrPut(fileId) { ConcurrentHashMap.newKeySet() }.add(chatId)
        scope.launch {
            val file = runCatching {
                tdLibManager.send(TdApi.DownloadFile(fileId, 20, 0L, 0L, false))
            }.getOrNull()
            val path = file?.local?.path
            if (file != null && file.local.isDownloadingCompleted && !path.isNullOrBlank() && File(path).exists()) {
                onChatAvatarResolved(chatId, path)
            }
        }
    }

    private fun queueUserAvatarDownload(userId: Long, fileId: Int) {
        if (fileId <= 0) return
        userAvatarFileIdToUserIds.getOrPut(fileId) { ConcurrentHashMap.newKeySet() }.add(userId)
        scope.launch {
            val file = runCatching {
                tdLibManager.send(TdApi.DownloadFile(fileId, 20, 0L, 0L, false))
            }.getOrNull()
            val path = file?.local?.path
            if (file != null && file.local.isDownloadingCompleted && !path.isNullOrBlank() && File(path).exists()) {
                onUserAvatarResolved(userId, path)
            }
        }
    }

    private suspend fun fetchAndUpsertChatsParallel(chatIds: List<Long>) {
        if (chatIds.isEmpty()) return
        chatIds.chunked(20).forEach { chunk ->
            val resolved = coroutineScope {
                chunk.map { cid ->
                    async {
                        runCatching {
                            val chat = tdLibManager.send(TdApi.GetChat(cid))
                            buildChatEntity(chat)
                        }.getOrNull()
                    }
                }.awaitAll().filterNotNull()
            }
            if (resolved.isNotEmpty()) {
                chatDao.upsertAll(resolved)
            }
        }
    }

    private suspend fun buildChatEntity(chat: TdApi.Chat): ChatEntity {
        var category = ChatCategory.PRIVATE
        var peerUserId = 0L
        var isOnline = false
        var statusText = ""
        var memberCount = 0
        var phoneNumber = ""
        var username = ""

        when (val type = chat.type) {
            is TdApi.ChatTypePrivate -> {
                peerUserId = type.userId
                val user = getUserCached(type.userId)
                if (user?.type is TdApi.UserTypeBot) {
                    category = ChatCategory.BOT
                    statusText = "bot"
                } else {
                    category = ChatCategory.PRIVATE
                    val (online, status) = formatUserStatus(user?.status)
                    isOnline = online
                    statusText = status
                }
                phoneNumber = user?.phoneNumber.orEmpty()
                username = user?.usernames?.activeUsernames?.firstOrNull()
                    ?: user?.usernames?.editableUsername.orEmpty()
            }
            is TdApi.ChatTypeBasicGroup -> {
                category = ChatCategory.GROUP
                val group = basicGroupCache[type.basicGroupId] ?: runCatching {
                    tdLibManager.send(TdApi.GetBasicGroup(type.basicGroupId)).also {
                        basicGroupCache[type.basicGroupId] = it
                    }
                }.getOrNull()
                memberCount = group?.memberCount ?: 0
                statusText = if (memberCount > 0) "$memberCount members" else "group"
            }
            is TdApi.ChatTypeSupergroup -> {
                val sg = supergroupCache[type.supergroupId] ?: runCatching {
                    tdLibManager.send(TdApi.GetSupergroup(type.supergroupId)).also {
                        supergroupCache[type.supergroupId] = it
                    }
                }.getOrNull()
                memberCount = sg?.memberCount ?: 0
                username = sg?.usernames?.activeUsernames?.firstOrNull()
                    ?: sg?.usernames?.editableUsername.orEmpty()
                if (type.isChannel) {
                    category = ChatCategory.CHANNEL
                    statusText = if (memberCount > 0) "$memberCount subscribers" else "channel"
                } else {
                    category = ChatCategory.GROUP
                    statusText = if (memberCount > 0) "$memberCount members" else "group"
                }
            }
            else -> category = ChatCategory.PRIVATE
        }

        val existing = chatDao.getById(chat.id)
        val smallPhoto = chat.photo?.small
        var avatarPath = smallPhoto?.local?.path?.takeIf {
            smallPhoto.local.isDownloadingCompleted && it.isNotBlank() && File(it).exists()
        } ?: avatarPathsBySenderId[chat.id]?.takeIf { File(it).exists() }
        if (avatarPath == null && smallPhoto != null && smallPhoto.id > 0) {
            queueChatAvatarDownload(chat.id, smallPhoto.id)
        } else if (avatarPath != null) {
            avatarPathsBySenderId[chat.id] = avatarPath
        }
        if (avatarPath == null) {
            avatarPath = existing?.avatarPath?.takeIf { File(it).exists() }
        }

        val isPinned = chat.positions?.any { it.list is TdApi.ChatListMain && it.isPinned } == true
        val isMuted = (chat.notificationSettings?.muteFor ?: 0) > 0
        chatLastReadOutboxMap[chat.id] = chat.lastReadOutboxMessageId
        val lastMsg = chat.lastMessage
        val preview = lastMsg?.let { summarizeMessage(it) } ?: ""
        val dateSec = lastMsg?.date ?: 0
        val outgoing = lastMsg?.isOutgoing ?: false

        return ChatEntity(
            chatId = chat.id,
            title = chat.title.ifBlank { "Telegram Chat" },
            category = category.name,
            peerUserId = peerUserId,
            lastMessageId = lastMsg?.id ?: 0L,
            lastMessagePreview = preview,
            lastMessageDateSec = dateSec,
            lastMessageOutgoing = outgoing,
            unreadCount = chat.unreadCount,
            avatarPath = avatarPath,
            isOnline = isOnline,
            statusText = statusText,
            isPinned = isPinned,
            memberCount = memberCount,
            phoneNumber = phoneNumber,
            username = username,
            isMuted = isMuted,
            unreadMentionCount = chat.unreadMentionCount,
            lastReadOutboxMessageId = chat.lastReadOutboxMessageId,
            linkedChatId = existing?.linkedChatId ?: 0L,
            isBot = category == ChatCategory.BOT
        )
    }

    private suspend fun getUserCached(userId: Long): TdApi.User? {
        if (userId <= 0L) return null
        return userCache[userId] ?: runCatching {
            tdLibManager.send(TdApi.GetUser(userId)).also { userCache[userId] = it }
        }.getOrNull()
    }

    private suspend fun prefetchUsersForMessages(messages: Array<TdApi.Message>) {
        val missingIds = messages.mapNotNull { (it.senderId as? TdApi.MessageSenderUser)?.userId }
            .distinct()
            .filter { it > 0L && !userCache.containsKey(it) }
        if (missingIds.isEmpty()) return
        coroutineScope {
            missingIds.take(25).map { uid ->
                async { getUserCached(uid) }
            }.awaitAll()
        }
    }

    private fun handleChatActionUpdate(update: TdApi.UpdateChatAction) {
        val label = when (update.action) {
            is TdApi.ChatActionTyping -> "typing..."
            is TdApi.ChatActionRecordingVoiceNote -> "recording voice..."
            is TdApi.ChatActionUploadingVoiceNote -> "sending voice..."
            is TdApi.ChatActionUploadingPhoto -> "sending photo..."
            is TdApi.ChatActionUploadingVideo -> "sending video..."
            is TdApi.ChatActionUploadingDocument -> "sending file..."
            is TdApi.ChatActionCancel -> null
            else -> null
        }
        typingExpiryJobs.remove(update.chatId)?.cancel()
        if (label == null) {
            _typingStates.value = _typingStates.value - update.chatId
        } else {
            _typingStates.value = _typingStates.value + (update.chatId to label)
            typingExpiryJobs[update.chatId] = scope.launch {
                delay(5_500L)
                _typingStates.value = _typingStates.value - update.chatId
            }
        }
    }

    suspend fun openChat(chatId: Long) {
        val previous = _openChatId.value
        if (previous != null && previous != chatId) {
            scope.launch { runCatching { tdLibManager.send(TdApi.CloseChat(previous)) } }
        }
        _openChatId.value = chatId
        _botCommands.value = emptyList()
        _botMenuButton.value = null
        _activeReplyKeyboard.value = emptyList()
        _activeChannelRights.value = ChannelAdminRightsUi()
        _activeLinkedChatId.value = 0L
        _pinnedMessage.value = null

        val cached = recentMessagesCache[chatId].orEmpty()
        _activeMessages.value = cached
        _isLoadingMessages.value = cached.isEmpty()

        // Inform TDLib immediately that chat (including Group/Channel/Bot) is open so real-time messages stream in
        scope.launch {
            runCatching { tdLibManager.send(TdApi.OpenChat(chatId)) }
            loadChatMetadataForConversation(chatId)
        }

        var localCount = 0
        // Phase 1: Instant local DB read for sub-50ms render
        runCatching {
            val localHistory = tdLibManager.send(TdApi.GetChatHistory(chatId, 0L, 0, 50, true))
            localCount = localHistory.messages.size
            if (localHistory.messages.isNotEmpty() && _openChatId.value == chatId) {
                prefetchUsersForMessages(localHistory.messages)
                updateReplyKeyboardFromMessages(localHistory.messages)
                val mappedLocal = mapMessagesParallel(localHistory.messages)
                _activeMessages.update { cur ->
                    mergeMessages(cur, mappedLocal).also { recentMessagesCache[chatId] = it }
                }
                _isLoadingMessages.value = false
            }
        }

        // Phase 2: Server sync for newest group/channel/bot/private messages
        runCatching {
            var serverHistory = tdLibManager.send(TdApi.GetChatHistory(chatId, 0L, 0, 60, false))
            if (localCount == 0 && serverHistory.messages.isEmpty() && _openChatId.value == chatId) {
                delay(350L)
                serverHistory = tdLibManager.send(TdApi.GetChatHistory(chatId, 0L, 0, 60, false))
            }
            if (_openChatId.value == chatId) {
                prefetchUsersForMessages(serverHistory.messages)
                updateReplyKeyboardFromMessages(serverHistory.messages)
                val mappedServer = mapMessagesParallel(serverHistory.messages)
                _activeMessages.update { cur ->
                    mergeMessages(cur, mappedServer).also { recentMessagesCache[chatId] = it }
                }
                val latestId = serverHistory.messages.firstOrNull()?.id ?: 0L
                if (latestId > 0L) {
                    markMessageAsRead(chatId, latestId)
                }
            }
        }
        _isLoadingMessages.value = false
    }

    private suspend fun refreshOpenChatMessages(chatId: Long) {
        if (_openChatId.value != chatId || tdLibManager.authState.value !is TdAuthState.Ready) return
        runCatching {
            val serverHistory = tdLibManager.send(TdApi.GetChatHistory(chatId, 0L, 0, 60, false))
            if (_openChatId.value == chatId && serverHistory.messages.isNotEmpty()) {
                prefetchUsersForMessages(serverHistory.messages)
                updateReplyKeyboardFromMessages(serverHistory.messages)
                val mapped = mapMessagesParallel(serverHistory.messages)
                _activeMessages.update { cur ->
                    mergeMessages(cur, mapped).also { recentMessagesCache[chatId] = it }
                }
            }
        }
    }

    private suspend fun loadChatMetadataForConversation(chatId: Long) {
        val chat = runCatching { tdLibManager.send(TdApi.GetChat(chatId)) }.getOrNull() ?: return
        chatLastReadOutboxMap[chatId] = chat.lastReadOutboxMessageId
        scope.launch { loadLatestPinnedMessageForChat(chatId) }
        when (val t = chat.type) {
            is TdApi.ChatTypePrivate -> {
                val user = getUserCached(t.userId)
                if (user?.type is TdApi.UserTypeBot) {
                    val info = runCatching { tdLibManager.send(TdApi.GetUserFullInfo(t.userId)) }.getOrNull()
                    val cmds = info?.botInfo?.commands?.map {
                        BotCommandUi(it.command, it.description)
                    }.orEmpty()
                    val menu = info?.botInfo?.menuButton?.takeIf { it.url.isNotBlank() }?.let {
                        BotMenuButtonUi(it.text.ifBlank { "Menu" }, it.url)
                    }
                    if (_openChatId.value == chatId) {
                        _botCommands.value = cmds
                        _botMenuButton.value = menu
                    }
                }
            }
            is TdApi.ChatTypeSupergroup -> {
                val sg = runCatching { tdLibManager.send(TdApi.GetSupergroup(t.supergroupId)) }.getOrNull()
                if (sg != null) {
                    supergroupCache[t.supergroupId] = sg
                    val rights = when (val st = sg.status) {
                        is TdApi.ChatMemberStatusCreator -> ChannelAdminRightsUi(
                            canPost = true, canEdit = true, canDelete = true, canPin = true, canRestrict = true
                        )
                        is TdApi.ChatMemberStatusAdministrator -> ChannelAdminRightsUi(
                            canPost = st.rights.canPostMessages || !t.isChannel,
                            canEdit = st.rights.canEditMessages,
                            canDelete = st.rights.canDeleteMessages,
                            canPin = st.rights.canPinMessages,
                            canRestrict = st.rights.canRestrictMembers
                        )
                        else -> ChannelAdminRightsUi(
                            canPost = !t.isChannel,
                            canEdit = false,
                            canDelete = false,
                            canPin = false,
                            canRestrict = false
                        )
                    }
                    if (_openChatId.value == chatId) {
                        _activeChannelRights.value = rights
                    }
                }
                val full = runCatching { tdLibManager.send(TdApi.GetSupergroupFullInfo(t.supergroupId)) }.getOrNull()
                if (full != null) {
                    if (_openChatId.value == chatId) {
                        _activeLinkedChatId.value = full.linkedChatId
                    }
                    chatDao.getById(chatId)?.let { existing ->
                        if (existing.linkedChatId != full.linkedChatId) {
                            chatDao.upsert(existing.copy(linkedChatId = full.linkedChatId))
                        }
                    }
                }
                if (!t.isChannel) {
                    runCatching {
                        val admins = tdLibManager.send(
                            TdApi.GetSupergroupMembers(
                                t.supergroupId,
                                TdApi.SupergroupMembersFilterAdministrators(),
                                0,
                                50
                            )
                        )
                        val roles = ConcurrentHashMap<Long, String>()
                        admins.members.forEach { m ->
                            val uid = (m.memberId as? TdApi.MessageSenderUser)?.userId ?: return@forEach
                            when (m.status) {
                                is TdApi.ChatMemberStatusCreator -> roles[uid] = "Owner"
                                is TdApi.ChatMemberStatusAdministrator -> roles[uid] = "Admin"
                                else -> Unit
                            }
                        }
                        groupRoleMap[chatId] = roles
                        if (_openChatId.value == chatId && roles.isNotEmpty()) {
                            _activeMessages.update { list ->
                                list.map { msg ->
                                    val badge = roles[msg.senderId]
                                    if (badge != null && msg.senderRoleBadge != badge) msg.copy(senderRoleBadge = badge) else msg
                                }.also { recentMessagesCache[chatId] = it }
                            }
                        }
                    }
                }
            }
            is TdApi.ChatTypeBasicGroup -> {
                _activeChannelRights.value = ChannelAdminRightsUi(canPost = true)
                val full = runCatching { tdLibManager.send(TdApi.GetBasicGroupFullInfo(t.basicGroupId)) }.getOrNull()
                if (full != null) {
                    val roles = ConcurrentHashMap<Long, String>()
                    full.members.forEach { m ->
                        val uid = (m.memberId as? TdApi.MessageSenderUser)?.userId ?: return@forEach
                        when (m.status) {
                            is TdApi.ChatMemberStatusCreator -> roles[uid] = "Owner"
                            is TdApi.ChatMemberStatusAdministrator -> roles[uid] = "Admin"
                            else -> Unit
                        }
                    }
                    groupRoleMap[chatId] = roles
                }
            }
            else -> Unit
        }
    }

    private fun updateReplyKeyboardFromMessages(messages: Array<TdApi.Message>) {
        val markup = messages.firstOrNull { !it.isOutgoing && it.replyMarkup is TdApi.ReplyMarkupShowKeyboard }
            ?.replyMarkup as? TdApi.ReplyMarkupShowKeyboard ?: return
        val rows = markup.rows.map { row ->
            row.map { btn ->
                val webUrl = (btn.type as? TdApi.KeyboardButtonTypeWebApp)?.url.orEmpty()
                ReplyButtonUi(text = btn.text, webAppUrl = webUrl)
            }
        }
        _activeReplyKeyboard.value = rows
    }

    private suspend fun mapMessagesParallel(messages: Array<TdApi.Message>): List<ChatMessageUi> = coroutineScope {
        messages.map { msg -> async { mapMessageToUi(msg) } }
            .awaitAll()
            .sortedWith(compareBy<ChatMessageUi> { it.dateSec }.thenBy { it.id })
    }

    private fun mergeMessages(existing: List<ChatMessageUi>, incoming: List<ChatMessageUi>): List<ChatMessageUi> {
        if (existing.isEmpty()) return incoming.sortedWith(compareBy<ChatMessageUi> { it.dateSec }.thenBy { it.id })
        val byId = LinkedHashMap<Long, ChatMessageUi>(existing.size + incoming.size)
        existing.forEach { byId[it.id] = it }
        incoming.forEach { byId[it.id] = it }
        return byId.values.sortedWith(compareBy<ChatMessageUi> { it.dateSec }.thenBy { it.id })
    }

    suspend fun loadOlderMessages(chatId: Long) {
        val oldestId = _activeMessages.value.firstOrNull()?.id ?: return
        runCatching {
            val history = tdLibManager.send(TdApi.GetChatHistory(chatId, oldestId, 0, 40, false))
            prefetchUsersForMessages(history.messages)
            val older = mapMessagesParallel(history.messages)
            if (older.isNotEmpty() && _openChatId.value == chatId) {
                _activeMessages.update { mergeMessages(it, older) }
            }
        }
    }

    fun closeChat() {
        val cid = _openChatId.value
        _openChatId.value = null
        _activeMessages.value = emptyList()
        _botCommands.value = emptyList()
        _botMenuButton.value = null
        _activeReplyKeyboard.value = emptyList()
        _activeLinkedChatId.value = 0L
        _activeWebAppSession.value = null
        _pinnedMessage.value = null
        if (cid != null) {
            scope.launch {
                sendChatAction(cid, TdApi.ChatActionCancel())
                runCatching { tdLibManager.send(TdApi.CloseChat(cid)) }
            }
        }
    }

    private fun markMessageAsRead(chatId: Long, messageId: Long) {
        if (sessionStore.ghostMode.value) return
        scope.launch {
            runCatching {
                tdLibManager.send(
                    TdApi.ViewMessages(
                        chatId,
                        longArrayOf(messageId),
                        TdApi.MessageSourceChatHistory(),
                        true
                    )
                )
                chatDao.updateUnreadCount(chatId, 0)
            }
        }
    }

    suspend fun sendTextMessage(
        chatId: Long,
        text: String,
        replyToMessageId: Long = 0L
    ): Result<Unit> = runCatching {
        val trimmed = text.trim()
        require(trimmed.isNotEmpty())
        val content = TdApi.InputMessageText(
            TdApi.FormattedText(trimmed, emptyArray()),
            null,
            true
        )
        val replyTo: TdApi.InputMessageReplyTo? = if (replyToMessageId > 0L) {
            TdApi.InputMessageReplyToMessage(replyToMessageId, null, 0, "")
        } else {
            null
        }
        val pending = tdLibManager.send(
            TdApi.SendMessage(chatId, null, replyTo, null, null, content)
        )
        upsertActiveMessage(mapMessageToUi(pending))
        Unit
    }

    suspend fun editTextMessage(chatId: Long, messageId: Long, newText: String): Result<Unit> = runCatching {
        val trimmed = newText.trim()
        require(trimmed.isNotEmpty())
        val content = TdApi.InputMessageText(
            TdApi.FormattedText(trimmed, emptyArray()),
            null,
            true
        )
        val edited = tdLibManager.send(TdApi.EditMessageText(chatId, messageId, null, content))
        upsertActiveMessage(mapMessageToUi(edited))
        Unit
    }

    suspend fun deleteMessages(chatId: Long, messageIds: LongArray, revokeForAll: Boolean = true): Result<Unit> = runCatching {
        tdLibManager.send(TdApi.DeleteMessages(chatId, messageIds, revokeForAll))
        val idSet = messageIds.toSet()
        _activeMessages.update { list ->
            list.filterNot { it.id in idSet }.also { recentMessagesCache[chatId] = it }
        }
        Unit
    }

    suspend fun pinMessage(chatId: Long, messageId: Long): Result<Unit> = runCatching {
        tdLibManager.send(TdApi.PinChatMessage(chatId, messageId, false, false))
        loadPinnedMessageForChat(chatId, messageId)
        Unit
    }

    suspend fun unpinMessage(chatId: Long, messageId: Long): Result<Unit> = runCatching {
        tdLibManager.send(TdApi.UnpinChatMessage(chatId, messageId))
        loadLatestPinnedMessageForChat(chatId)
        Unit
    }

    private suspend fun loadLatestPinnedMessageForChat(chatId: Long) {
        if (_openChatId.value != chatId) return
        val res = runCatching {
            tdLibManager.send(
                TdApi.SearchChatMessages(
                    chatId,
                    null,
                    "",
                    null,
                    0L,
                    0,
                    1,
                    TdApi.SearchMessagesFilterPinned()
                )
            )
        }.getOrNull()
        if (_openChatId.value != chatId) return
        val msg = res?.messages?.firstOrNull()
        _pinnedMessage.value = msg?.let { mapMessageToUi(it) }
    }

    private suspend fun loadPinnedMessageForChat(chatId: Long, pinnedMsgId: Long) {
        if (_openChatId.value != chatId) return
        if (pinnedMsgId <= 0L) {
            _pinnedMessage.value = null
            return
        }
        val localMatch = _activeMessages.value.firstOrNull { it.id == pinnedMsgId }
        if (localMatch != null) {
            _pinnedMessage.value = localMatch
            return
        }
        runCatching { tdLibManager.send(TdApi.GetMessage(chatId, pinnedMsgId)) }
            .onSuccess { msg ->
                if (_openChatId.value == chatId) {
                    _pinnedMessage.value = mapMessageToUi(msg)
                }
            }
            .onFailure {
                if (_openChatId.value == chatId) {
                    _pinnedMessage.value = null
                }
            }
    }

    suspend fun getMessageLink(chatId: Long, messageId: Long, fallbackChat: ChatEntity? = null): Result<String> = runCatching {
        val remote = runCatching {
            tdLibManager.send(TdApi.GetMessageLink(chatId, messageId, 0, 0, "", false, false))
        }.getOrNull()?.link
        if (!remote.isNullOrBlank()) return@runCatching remote

        val uname = fallbackChat?.username?.takeIf { it.isNotBlank() }
            ?: chatDao.getById(chatId)?.username?.takeIf { it.isNotBlank() }
        if (!uname.isNullOrBlank()) {
            val serverMsgId = messageId shr 20
            return@runCatching "https://t.me/$uname/${if (serverMsgId > 0L) serverMsgId else messageId}"
        }
        val bareChannelId = (-1000000000000L - chatId).takeIf { it > 0L }
        val serverMsgId = messageId shr 20
        if (bareChannelId != null) {
            "https://t.me/c/$bareChannelId/${if (serverMsgId > 0L) serverMsgId else messageId}"
        } else {
            "https://t.me/c/${kotlin.math.abs(chatId)}/$messageId"
        }
    }

    suspend fun forwardMessages(
        targetChatId: Long,
        fromChatId: Long,
        messageIds: LongArray,
        hideSenderAndProForward: Boolean = false,
        removeCaption: Boolean = false
    ): Result<Unit> = runCatching {
        tdLibManager.send(
            TdApi.ForwardMessages(
                targetChatId,
                null,
                fromChatId,
                messageIds,
                TdApi.MessageSendOptions(),
                hideSenderAndProForward,
                removeCaption
            )
        )
        Unit
    }

    suspend fun saveMessageToSavedMessages(fromChatId: Long, messageId: Long): Result<Unit> = runCatching {
        val me = tdLibManager.send(TdApi.GetMe())
        val savedChat = tdLibManager.send(TdApi.CreatePrivateChat(me.id, false))
        tdLibManager.send(
            TdApi.ForwardMessages(
                savedChat.id,
                null,
                fromChatId,
                longArrayOf(messageId),
                TdApi.MessageSendOptions(),
                false,
                false
            )
        )
        Unit
    }

    suspend fun searchMessagesInChat(chatId: Long, query: String): List<ChatMessageUi> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return emptyList()
        return runCatching {
            val res = tdLibManager.send(
                TdApi.SearchChatMessages(
                    chatId,
                    null,
                    trimmed,
                    null,
                    0L,
                    0,
                    40,
                    TdApi.SearchMessagesFilterEmpty()
                )
            )
            prefetchUsersForMessages(res.messages)
            mapMessagesParallel(res.messages)
        }.getOrDefault(emptyList())
    }

    suspend fun isChatMuted(chatId: Long): Boolean {
        val chat = runCatching { tdLibManager.send(TdApi.GetChat(chatId)) }.getOrNull() ?: return false
        return (chat.notificationSettings?.muteFor ?: 0) > 0
    }

    suspend fun setChatMuted(chatId: Long, mute: Boolean): Result<Boolean> = runCatching {
        val existing = tdLibManager.send(TdApi.GetChat(chatId)).notificationSettings
        val settings = TdApi.ChatNotificationSettings(
            /* useDefaultMuteFor = */ false,
            /* muteFor = */ if (mute) Int.MAX_VALUE else 0,
            /* useDefaultSound = */ existing?.useDefaultSound ?: true,
            /* soundId = */ existing?.soundId ?: 0L,
            /* useDefaultShowPreview = */ existing?.useDefaultShowPreview ?: true,
            /* showPreview = */ existing?.showPreview ?: true,
            /* useDefaultMuteStories = */ existing?.useDefaultMuteStories ?: true,
            /* muteStories = */ existing?.muteStories ?: false,
            /* useDefaultStorySound = */ existing?.useDefaultStorySound ?: true,
            /* storySoundId = */ existing?.storySoundId ?: 0L,
            /* useDefaultShowStoryPoster = */ existing?.useDefaultShowStoryPoster ?: true,
            /* showStoryPoster = */ existing?.showStoryPoster ?: true,
            /* useDefaultDisablePinnedMessageNotifications = */ existing?.useDefaultDisablePinnedMessageNotifications ?: true,
            /* disablePinnedMessageNotifications = */ existing?.disablePinnedMessageNotifications ?: false,
            /* useDefaultDisableMentionNotifications = */ existing?.useDefaultDisableMentionNotifications ?: true,
            /* disableMentionNotifications = */ existing?.disableMentionNotifications ?: false
        )
        tdLibManager.send(TdApi.SetChatNotificationSettings(chatId, settings))
        mute
    }

    suspend fun reportChat(chatId: Long, reasonText: String): Result<Unit> = runCatching {
        tdLibManager.send(TdApi.ReportChat(chatId, byteArrayOf(), longArrayOf(), reasonText))
        Unit
    }

    suspend fun leaveChat(chatId: Long): Result<Unit> = runCatching {
        runCatching { tdLibManager.send(TdApi.LeaveChat(chatId)) }
        chatDao.deleteById(chatId)
        recentMessagesCache.remove(chatId)
        if (_openChatId.value == chatId) {
            closeChat()
        }
        Unit
    }

    suspend fun loadChatProfile(chatEntity: ChatEntity): ChatProfileInfo {
        val liveChat = runCatching { tdLibManager.send(TdApi.GetChat(chatEntity.chatId)) }.getOrNull()
        val refreshedEntity = if (liveChat != null) {
            buildChatEntity(liveChat).also { chatDao.upsert(it) }
        } else {
            chatEntity
        }
        val isMuted = (liveChat?.notificationSettings?.muteFor ?: 0) > 0

        var description = ""
        var tgLink = refreshedEntity.username.takeIf { it.isNotBlank() }?.let { "https://t.me/$it" }.orEmpty()
        var isBot = refreshedEntity.isBot || refreshedEntity.category == ChatCategory.BOT.name
        var canViewMembers = false
        var commonGroups: List<CommonGroupUi> = emptyList()

        when (val type = liveChat?.type) {
            is TdApi.ChatTypePrivate -> {
                val user = getUserCached(type.userId)
                isBot = isBot || (user?.type is TdApi.UserTypeBot)
                val info = runCatching { tdLibManager.send(TdApi.GetUserFullInfo(type.userId)) }.getOrNull()
                description = info?.bio?.text.orEmpty()
                if (tgLink.isBlank() && chatEntity.phoneNumber.isNotBlank()) {
                    tgLink = "https://t.me/+${chatEntity.phoneNumber.trimStart('+')}"
                }
                if (!isBot && (info?.groupInCommonCount ?: 0) > 0) {
                    val cg = runCatching { tdLibManager.send(TdApi.GetGroupsInCommon(type.userId, 0L, 25)) }.getOrNull()
                    commonGroups = cg?.chatIds?.toList()?.mapNotNull { cid ->
                        val c = chatDao.getById(cid) ?: runCatching { buildChatEntity(tdLibManager.send(TdApi.GetChat(cid))) }.getOrNull()
                        c?.let { CommonGroupUi(it.chatId, it.title, it.avatarPath, it.memberCount) }
                    }.orEmpty()
                }
            }
            is TdApi.ChatTypeBasicGroup -> {
                canViewMembers = true
                val info = runCatching { tdLibManager.send(TdApi.GetBasicGroupFullInfo(type.basicGroupId)) }.getOrNull()
                description = info?.description.orEmpty()
                if (tgLink.isBlank()) {
                    tgLink = info?.inviteLink?.inviteLink.orEmpty()
                }
            }
            is TdApi.ChatTypeSupergroup -> {
                val info = runCatching { tdLibManager.send(TdApi.GetSupergroupFullInfo(type.supergroupId)) }.getOrNull()
                description = info?.description.orEmpty()
                if (tgLink.isBlank()) {
                    tgLink = info?.inviteLink?.inviteLink.orEmpty()
                }
                canViewMembers = !type.isChannel || (info?.canGetMembers == true)
            }
            else -> Unit
        }

        val (mediaMsgs, fileMsgs, linkMsgs) = coroutineScope {
            val m = async {
                runCatching {
                    tdLibManager.send(
                        TdApi.SearchChatMessages(
                            chatEntity.chatId, null, "", null, 0L, 0, 30,
                            TdApi.SearchMessagesFilterPhotoAndVideo()
                        )
                    ).messages
                }.getOrDefault(emptyArray())
            }
            val f = async {
                runCatching {
                    tdLibManager.send(
                        TdApi.SearchChatMessages(
                            chatEntity.chatId, null, "", null, 0L, 0, 30,
                            TdApi.SearchMessagesFilterDocument()
                        )
                    ).messages
                }.getOrDefault(emptyArray())
            }
            val l = async {
                runCatching {
                    tdLibManager.send(
                        TdApi.SearchChatMessages(
                            chatEntity.chatId, null, "", null, 0L, 0, 30,
                            TdApi.SearchMessagesFilterUrl()
                        )
                    ).messages
                }.getOrDefault(emptyArray())
            }
            Triple(m.await(), f.await(), l.await())
        }

        val mappedMedia = mapMessagesParallel(mediaMsgs).asReversed()
        val mappedFiles = mapMessagesParallel(fileMsgs).asReversed()
        val urlRegex = Regex("(https?://\\S+|t\\.me/\\S+)", RegexOption.IGNORE_CASE)
        val mappedLinks = linkMsgs.mapNotNull { msg ->
            val txt = summarizeMessage(msg)
            val fullText = (msg.content as? TdApi.MessageText)?.text?.text ?: txt
            val match = urlRegex.find(fullText)?.value ?: return@mapNotNull null
            ChatLinkItem(
                messageId = msg.id,
                url = if (match.startsWith("http", ignoreCase = true)) match else "https://$match",
                title = match.removePrefix("https://").removePrefix("http://").substringBefore('/'),
                snippet = fullText.take(120),
                dateSec = msg.date
            )
        }

        return ChatProfileInfo(
            chat = refreshedEntity,
            description = description,
            telegramLink = tgLink,
            isMuted = isMuted,
            isBot = isBot,
            canViewMembers = canViewMembers,
            mediaItems = mappedMedia,
            fileItems = mappedFiles,
            linkItems = mappedLinks,
            commonGroups = commonGroups,
            isLoadingContent = false
        )
    }

    suspend fun sendChatAction(chatId: Long, action: TdApi.ChatAction) {
        runCatching {
            tdLibManager.send(TdApi.SendChatAction(chatId, null, "", action))
        }
    }

    suspend fun sendAttachmentUri(chatId: Long, uri: Uri): Result<Unit> = runCatching {
        val staged = deviceStorageHelper.stageContentUri(uri)
        val inputFile = TdApi.InputFileLocal(staged.file.absolutePath)
        val category = Formatters.categorizeFile(staged.displayName, staged.mimeType)
        val content: TdApi.InputMessageContent = when (category) {
            FileCategory.IMAGE -> TdApi.InputMessagePhoto().apply {
                photo = TdApi.InputPhoto().apply {
                    this.photo = inputFile
                }
            }
            FileCategory.VIDEO -> TdApi.InputMessageVideo().apply {
                video = TdApi.InputVideo().apply {
                    this.video = inputFile
                    this.supportsStreaming = true
                }
            }
            else -> TdApi.InputMessageDocument().apply {
                document = TdApi.InputDocument().apply {
                    this.document = inputFile
                    this.disableContentTypeDetection = false
                }
            }
        }
        val pending = tdLibManager.send(
            TdApi.SendMessage(chatId, null, null, null, null, content)
        )
        upsertActiveMessage(mapMessageToUi(pending))
        Unit
    }

    suspend fun sendVoiceNote(chatId: Long, file: File, durationSec: Int): Result<Unit> = runCatching {
        val inputVoice = TdApi.InputVoiceNote(
            TdApi.InputFileLocal(file.absolutePath),
            durationSec.coerceAtLeast(1),
            byteArrayOf()
        )
        val content = TdApi.InputMessageVoiceNote(inputVoice, null, null)
        val pending = tdLibManager.send(
            TdApi.SendMessage(chatId, null, null, null, null, content)
        )
        upsertActiveMessage(mapMessageToUi(pending))
        Unit
    }

    suspend fun downloadMessageFile(fileId: Int): Result<File> = runCatching {
        require(fileId > 0) { "No file available" }
        val deferred = CompletableDeferred<String>()
        pendingFileDownloads[fileId] = deferred
        val initiated = tdLibManager.send(TdApi.DownloadFile(fileId, 32, 0L, 0L, false))
        val path = if (initiated.local.isDownloadingCompleted && initiated.local.path.isNotBlank()) {
            pendingFileDownloads.remove(fileId)
            initiated.local.path
        } else {
            deferred.await()
        }
        File(path)
    }

    fun toCloudFileEntity(msg: ChatMessageUi): CloudFileEntity {
        val name = msg.fileName.ifBlank {
            when (msg.mediaType) {
                MessageMediaType.PHOTO -> "Photo_${msg.id}.jpg"
                MessageMediaType.VIDEO -> "Video_${msg.id}.mp4"
                MessageMediaType.VOICE -> "Voice_${msg.id}.ogg"
                MessageMediaType.AUDIO -> "Audio_${msg.id}.mp3"
                else -> "File_${msg.id}"
            }
        }
        val mime = msg.mimeType.ifBlank { Formatters.guessMimeType(name) }
        val cat = when (msg.mediaType) {
            MessageMediaType.PHOTO -> FileCategory.IMAGE.name
            MessageMediaType.VIDEO -> FileCategory.VIDEO.name
            MessageMediaType.VOICE, MessageMediaType.AUDIO -> FileCategory.AUDIO.name
            else -> Formatters.categorizeFile(name, mime).name
        }
        return CloudFileEntity(
            id = "chat_${msg.chatId}_${msg.id}",
            telegramChatId = msg.chatId,
            telegramMessageId = msg.id,
            telegramFileId = msg.tdFileId,
            remoteFileId = msg.remoteFileId,
            name = name,
            mimeType = mime,
            category = cat,
            sizeBytes = msg.fileSizeBytes,
            createdAt = msg.dateSec.toLong() * 1000L,
            updatedAt = msg.dateSec.toLong() * 1000L,
            localPath = msg.localPath,
            thumbnailPath = msg.thumbnailPath,
            durationSec = msg.durationSec
        )
    }

    suspend fun searchGlobal(query: String, filterTab: SearchFilterTab = SearchFilterTab.CHATS): GlobalSearchResults {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return GlobalSearchResults()

        val msgFilter: TdApi.SearchMessagesFilter = when (filterTab) {
            SearchFilterTab.MEDIA -> TdApi.SearchMessagesFilterPhotoAndVideo()
            SearchFilterTab.LINKS -> TdApi.SearchMessagesFilterUrl()
            else -> TdApi.SearchMessagesFilterEmpty()
        }

        val (localRes, serverRes, publicRes, msgRes) = coroutineScope {
            val l = async {
                if (filterTab == SearchFilterTab.CHATS) {
                    runCatching { tdLibManager.send(TdApi.SearchChats(trimmed, null, 30)) }.getOrNull()
                } else null
            }
            val s = async {
                if (filterTab == SearchFilterTab.CHATS) {
                    runCatching { tdLibManager.send(TdApi.SearchChatsOnServer(trimmed, null, 20)) }.getOrNull()
                } else null
            }
            val p = async {
                if (filterTab == SearchFilterTab.CHATS) {
                    runCatching { tdLibManager.send(TdApi.SearchPublicChats(trimmed, null)) }.getOrNull()
                } else null
            }
            val m = async {
                runCatching {
                    tdLibManager.send(
                        TdApi.SearchMessages(
                            TdApi.ChatListMain(),
                            trimmed,
                            "",
                            30,
                            msgFilter,
                            null,
                            0,
                            0
                        )
                    )
                }.getOrNull()
            }
            QuadSearch(l.await(), s.await(), p.await(), m.await())
        }

        val localChatIds = LinkedHashSet<Long>()
        localRes?.chatIds?.forEach { localChatIds.add(it) }
        serverRes?.chatIds?.forEach { localChatIds.add(it) }

        val myChats = coroutineScope {
            localChatIds.map { cid ->
                async {
                    chatDao.getById(cid) ?: runCatching {
                        buildChatEntity(tdLibManager.send(TdApi.GetChat(cid)))
                    }.getOrNull()
                }
            }.awaitAll().filterNotNull()
        }

        val publicChats = coroutineScope {
            (publicRes?.chatIds ?: longArrayOf())
                .filter { it !in localChatIds }
                .map { cid ->
                    async {
                        runCatching {
                            buildChatEntity(tdLibManager.send(TdApi.GetChat(cid)))
                        }.getOrNull()
                    }
                }.awaitAll().filterNotNull()
        }

        val hits = msgRes?.messages?.map { msg ->
            val chat = chatDao.getById(msg.chatId)
                ?: runCatching { buildChatEntity(tdLibManager.send(TdApi.GetChat(msg.chatId))) }.getOrNull()
            SearchMessageHit(
                messageId = msg.id,
                chatId = msg.chatId,
                chatTitle = chat?.title ?: "Chat ${msg.chatId}",
                avatarPath = chat?.avatarPath,
                previewText = summarizeMessage(msg),
                dateSec = msg.date
            )
        }.orEmpty()

        return GlobalSearchResults(
            myChats = myChats,
            publicChats = publicChats,
            messages = if (filterTab == SearchFilterTab.CHATS || filterTab == SearchFilterTab.MESSAGES) hits else emptyList(),
            mediaMessages = if (filterTab == SearchFilterTab.MEDIA) hits else emptyList(),
            linkMessages = if (filterTab == SearchFilterTab.LINKS) hits else emptyList()
        )
    }

    suspend fun toggleReaction(chatId: Long, messageId: Long, emoji: String): Result<Unit> = runCatching {
        val existing = _activeMessages.value.firstOrNull { it.id == messageId }
        val isChosen = existing?.reactions?.any { it.emoji == emoji && it.isChosen } == true
        if (isChosen) {
            tdLibManager.send(TdApi.RemoveMessageReaction(chatId, messageId, TdApi.ReactionTypeEmoji(emoji)))
        } else {
            tdLibManager.send(TdApi.AddMessageReaction(chatId, messageId, TdApi.ReactionTypeEmoji(emoji), false, true))
        }
        // Optimistic update for snappy feedback
        _activeMessages.update { list ->
            list.map { m ->
                if (m.id != messageId) m
                else {
                    val updated = m.reactions.toMutableList()
                    val idx = updated.indexOfFirst { it.emoji == emoji }
                    if (idx >= 0) {
                        val cur = updated[idx]
                        if (isChosen) {
                            val nextCount = (cur.count - 1).coerceAtLeast(0)
                            if (nextCount == 0) updated.removeAt(idx) else updated[idx] = cur.copy(count = nextCount, isChosen = false)
                        } else {
                            updated[idx] = cur.copy(count = cur.count + 1, isChosen = true)
                        }
                    } else if (!isChosen) {
                        updated.add(MessageReactionUi(emoji = emoji, count = 1, isChosen = true))
                    }
                    m.copy(reactions = updated)
                }
            }.also { recentMessagesCache[chatId] = it }
        }
        Unit
    }

    suspend fun loadChannelThreadComments(chatId: Long, postMessage: ChatMessageUi): Result<ThreadCommentsState> = runCatching {
        val thread = tdLibManager.send(TdApi.GetMessageThread(chatId, postMessage.id))
        val history = tdLibManager.send(TdApi.GetMessageThreadHistory(chatId, postMessage.id, 0L, 0, 50))
        prefetchUsersForMessages(history.messages)
        val mapped = mapMessagesParallel(history.messages)
        ThreadCommentsState(
            parentMessage = postMessage,
            threadId = thread.messageThreadId,
            comments = mapped,
            isLoading = false
        )
    }

    suspend fun sendThreadReply(chatId: Long, threadId: Long, replyToMessageId: Long, text: String): Result<ChatMessageUi> = runCatching {
        val trimmed = text.trim()
        require(trimmed.isNotEmpty())
        val topic = if (threadId > 0L) TdApi.MessageTopicThread(threadId) else null
        val content = TdApi.InputMessageText(TdApi.FormattedText(trimmed, emptyArray()), null, true)
        val replyTo = if (replyToMessageId > 0L) TdApi.InputMessageReplyToMessage(replyToMessageId, null, 0, "") else null
        val sent = tdLibManager.send(TdApi.SendMessage(chatId, topic, replyTo, null, null, content))
        mapMessageToUi(sent)
    }

    suspend fun loadChatMembers(chat: ChatEntity): Result<List<ChatMemberUi>> = runCatching {
        val live = tdLibManager.send(TdApi.GetChat(chat.chatId))
        val rawMembers: Array<TdApi.ChatMember> = when (val t = live.type) {
            is TdApi.ChatTypeSupergroup -> {
                tdLibManager.send(
                    TdApi.GetSupergroupMembers(t.supergroupId, TdApi.SupergroupMembersFilterRecent(), 0, 100)
                ).members
            }
            is TdApi.ChatTypeBasicGroup -> {
                tdLibManager.send(TdApi.GetBasicGroupFullInfo(t.basicGroupId)).members
            }
            else -> emptyArray()
        }
        coroutineScope {
            rawMembers.mapNotNull { m ->
                val uid = (m.memberId as? TdApi.MessageSenderUser)?.userId ?: return@mapNotNull null
                async {
                    val user = getUserCached(uid)
                    val resolved = resolveSender(m.memberId, isOutgoing = false)
                    val uname = user?.usernames?.activeUsernames?.firstOrNull()
                        ?: user?.usernames?.editableUsername.orEmpty()
                    val isCreator = m.status is TdApi.ChatMemberStatusCreator
                    val isAdmin = m.status is TdApi.ChatMemberStatusAdministrator
                    val isRestricted = m.status is TdApi.ChatMemberStatusRestricted || m.status is TdApi.ChatMemberStatusBanned
                    val role = when (m.status) {
                        is TdApi.ChatMemberStatusCreator -> "Owner"
                        is TdApi.ChatMemberStatusAdministrator -> "Admin"
                        is TdApi.ChatMemberStatusRestricted -> "Restricted"
                        is TdApi.ChatMemberStatusBanned -> "Banned"
                        else -> "Member"
                    }
                    ChatMemberUi(
                        userId = uid,
                        name = resolved.name,
                        username = uname,
                        avatarPath = resolved.avatarPath,
                        roleLabel = role,
                        isCreator = isCreator,
                        isAdmin = isAdmin,
                        isRestricted = isRestricted
                    )
                }
            }.awaitAll()
        }
    }

    suspend fun restrictOrBanMember(chatId: Long, userId: Long, restrictOnly: Boolean, restore: Boolean): Result<Unit> = runCatching {
        val sender = TdApi.MessageSenderUser(userId)
        if (restore) {
            tdLibManager.send(TdApi.SetChatMemberStatus(chatId, sender, TdApi.ChatMemberStatusMember()))
        } else if (restrictOnly) {
            val noSend = TdApi.ChatPermissions(
                false, false, false, false, false, false, false, false,
                false, false, false, false, false, false, false, false
            )
            tdLibManager.send(TdApi.SetChatMemberStatus(chatId, sender, TdApi.ChatMemberStatusRestricted(true, 0, noSend)))
        } else {
            tdLibManager.send(TdApi.BanChatMember(chatId, sender, 0, false))
        }
        Unit
    }

    suspend fun clickInlineButton(chat: ChatEntity, messageId: Long, btn: InlineButtonUi): Result<String?> = runCatching {
        when (btn.kind) {
            InlineButtonKind.CALLBACK -> {
                val ans = tdLibManager.send(
                    TdApi.GetCallbackQueryAnswer(
                        chat.chatId,
                        messageId,
                        TdApi.CallbackQueryPayloadData(btn.callbackData)
                    )
                )
                if (!ans.url.isNullOrBlank()) {
                    _activeWebAppSession.value = BotWebAppSession(title = btn.text, url = ans.url)
                }
                ans.text?.takeIf { it.isNotBlank() }
            }
            InlineButtonKind.URL -> {
                if (btn.url.isNotBlank()) {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(btn.url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
                null
            }
            InlineButtonKind.WEB_APP -> {
                openBotWebApp(chat, btn.url, btn.text)
                null
            }
        }
    }

    suspend fun openBotWebApp(chat: ChatEntity, rawUrl: String, title: String): Result<Unit> = runCatching {
        val botUid = chat.peerUserId
        if (botUid > 0L && rawUrl.isNotBlank()) {
            val opened = runCatching {
                tdLibManager.send(
                    TdApi.OpenWebApp(
                        chat.chatId,
                        botUid,
                        rawUrl,
                        null,
                        null,
                        TdApi.WebAppOpenParameters(null, "KDrive", null)
                    )
                )
            }.getOrNull()
            val launchUrl = opened?.url?.url?.takeIf { it.isNotBlank() } ?: rawUrl
            _activeWebAppSession.value = BotWebAppSession(title = title.ifBlank { chat.title }, url = launchUrl)
        } else if (rawUrl.isNotBlank()) {
            _activeWebAppSession.value = BotWebAppSession(title = title.ifBlank { chat.title }, url = rawUrl)
        }
        Unit
    }

    fun closeWebApp() {
        _activeWebAppSession.value = null
    }

    suspend fun sendLocation(chatId: Long, latitude: Double, longitude: Double): Result<Unit> = runCatching {
        val content = TdApi.InputMessageLocation(TdApi.Location(latitude, longitude, 15.0))
        val pending = tdLibManager.send(TdApi.SendMessage(chatId, null, null, null, null, content))
        upsertActiveMessage(mapMessageToUi(pending))
        Unit
    }

    suspend fun sendContact(chatId: Long, phoneNumber: String, firstName: String, lastName: String = ""): Result<Unit> = runCatching {
        val contact = TdApi.Contact(phoneNumber.trim(), firstName.trim(), lastName.trim(), "", 0L)
        val content = TdApi.InputMessageContact(contact)
        val pending = tdLibManager.send(TdApi.SendMessage(chatId, null, null, null, null, content))
        upsertActiveMessage(mapMessageToUi(pending))
        Unit
    }

    suspend fun sendEditedImage(chatId: Long, file: File, asSticker: Boolean): Result<Unit> = runCatching {
        val inputFile = TdApi.InputFileLocal(file.absolutePath)
        val content: TdApi.InputMessageContent = if (asSticker) {
            TdApi.InputMessageSticker(TdApi.InputSticker(inputFile, null, 512, 512), "🎨")
        } else {
            TdApi.InputMessagePhoto().apply {
                photo = TdApi.InputPhoto().apply { photo = inputFile }
            }
        }
        val pending = tdLibManager.send(TdApi.SendMessage(chatId, null, null, null, null, content))
        upsertActiveMessage(mapMessageToUi(pending))
        Unit
    }

    suspend fun sendLocalFilePath(chatId: Long, localPath: String, fileName: String): Result<Unit> = runCatching {
        val file = File(localPath)
        require(file.exists()) { "File not found on device" }
        val inputFile = TdApi.InputFileLocal(file.absolutePath)
        val ext = file.extension.lowercase(Locale.ROOT)
        val content: TdApi.InputMessageContent = when {
            ext in setOf("jpg", "jpeg", "png", "webp") -> TdApi.InputMessagePhoto().apply {
                photo = TdApi.InputPhoto().apply { photo = inputFile }
            }
            ext in setOf("mp3", "m4a", "flac", "wav", "ogg", "aac") -> TdApi.InputMessageAudio().apply {
                audio = TdApi.InputAudio().apply {
                    this.audio = inputFile
                    this.title = fileName.substringBeforeLast(".")
                }
            }
            else -> TdApi.InputMessageDocument().apply {
                document = TdApi.InputDocument().apply {
                    this.document = inputFile
                    this.disableContentTypeDetection = false
                }
            }
        }
        val pending = tdLibManager.send(TdApi.SendMessage(chatId, null, null, null, null, content))
        upsertActiveMessage(mapMessageToUi(pending))
        Unit
    }

    suspend fun sendPoll(
        chatId: Long,
        question: String,
        description: String,
        options: List<String>,
        isAnonymous: Boolean,
        allowsMultipleAnswers: Boolean = false
    ): Result<Unit> = runCatching {
        val cleanQuestion = question.trim()
        val cleanOptions = options.map { it.trim() }.filter { it.isNotEmpty() }.take(10)
        require(cleanQuestion.isNotEmpty()) { "Poll question cannot be empty" }
        require(cleanOptions.size >= 2) { "Add at least 2 poll options" }
        val tdOptions = cleanOptions.map { opt ->
            TdApi.InputPollOption(TdApi.FormattedText(opt, emptyArray()), null)
        }.toTypedArray()
        val descText = description.trim().takeIf { it.isNotEmpty() }?.let { TdApi.FormattedText(it, emptyArray()) }
        val pollContent = TdApi.InputMessagePoll(
            TdApi.FormattedText(cleanQuestion, emptyArray()),
            tdOptions,
            descText,
            null,
            isAnonymous,
            allowsMultipleAnswers,
            true,
            false,
            emptyArray(),
            false,
            false,
            TdApi.InputPollTypeRegular(false),
            0,
            0,
            false
        )
        val pending = tdLibManager.send(TdApi.SendMessage(chatId, null, null, null, null, pollContent))
        upsertActiveMessage(mapMessageToUi(pending))
        Unit
    }

    suspend fun votePoll(chatId: Long, messageId: Long, optionIds: IntArray): Result<Unit> = runCatching {
        tdLibManager.send(TdApi.SetPollAnswer(chatId, messageId, optionIds))
        runCatching { tdLibManager.send(TdApi.GetMessage(chatId, messageId)) }
            .onSuccess { updated -> upsertActiveMessage(mapMessageToUi(updated)) }
        Unit
    }

    suspend fun sendFormattedArticle(chatId: Long, title: String, markdownBody: String): Result<Unit> = runCatching {
        val fullMarkdown = buildString {
            if (title.isNotBlank()) {
                append("**").append(title.trim()).append("**\n\n")
            }
            append(markdownBody.trim())
        }
        val formatted = parseMarkdownToFormattedText(fullMarkdown)
        require(formatted.text.isNotBlank()) { "Article text cannot be empty" }
        val content = TdApi.InputMessageText(formatted, null, true)
        val pending = tdLibManager.send(TdApi.SendMessage(chatId, null, null, null, null, content))
        upsertActiveMessage(mapMessageToUi(pending))
        Unit
    }

    private fun parseMarkdownToFormattedText(input: String): TdApi.FormattedText {
        val sb = StringBuilder()
        val entities = mutableListOf<TdApi.TextEntity>()
        val lines = input.split("\n")
        lines.forEachIndexed { lineIndex, rawLine ->
            if (lineIndex > 0) sb.append("\n")
            val isQuote = rawLine.trimStart().startsWith("> ")
            val lineContent = if (isQuote) rawLine.trimStart().removePrefix("> ") else rawLine
            val lineStart = sb.length
            var i = 0
            while (i < lineContent.length) {
                when {
                    lineContent.startsWith("**", i) -> {
                        val end = lineContent.indexOf("**", i + 2)
                        if (end > i + 2) {
                            val startOffset = sb.length
                            val inner = lineContent.substring(i + 2, end)
                            sb.append(inner)
                            entities.add(TdApi.TextEntity(startOffset, inner.length, TdApi.TextEntityTypeBold()))
                            i = end + 2
                            continue
                        }
                    }
                    lineContent[i] == '_' -> {
                        val end = lineContent.indexOf('_', i + 1)
                        if (end > i + 1) {
                            val startOffset = sb.length
                            val inner = lineContent.substring(i + 1, end)
                            sb.append(inner)
                            entities.add(TdApi.TextEntity(startOffset, inner.length, TdApi.TextEntityTypeItalic()))
                            i = end + 1
                            continue
                        }
                    }
                    lineContent[i] == '`' -> {
                        val end = lineContent.indexOf('`', i + 1)
                        if (end > i + 1) {
                            val startOffset = sb.length
                            val inner = lineContent.substring(i + 1, end)
                            sb.append(inner)
                            entities.add(TdApi.TextEntity(startOffset, inner.length, TdApi.TextEntityTypeCode()))
                            i = end + 1
                            continue
                        }
                    }
                }
                sb.append(lineContent[i])
                i++
            }
            if (isQuote && sb.length > lineStart) {
                entities.add(TdApi.TextEntity(lineStart, sb.length - lineStart, TdApi.TextEntityTypeBlockQuote()))
            }
        }
        return TdApi.FormattedText(sb.toString(), entities.toTypedArray())
    }

    suspend fun getRecentFilesForAttach(): List<RecentLocalFileUi> {
        val result = mutableListOf<RecentLocalFileUi>()
        val seenNames = mutableSetOf<String>()
        // 1. KDrive exported / local files (including kdrive/kdrivev1.3.kapk etc.)
        val candidateDirs = listOfNotNull(
            File(context.filesDir, "kdrive"),
            context.filesDir,
            context.getExternalFilesDir(null),
            File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), "KDrive")
        )
        candidateDirs.forEach { dir ->
            if (dir.exists() && dir.isDirectory) {
                dir.walkTopDown().maxDepth(3)
                    .filter { it.isFile && !it.name.startsWith(".") && it.length() > 0L && !it.absolutePath.contains("tdlib_accounts") }
                    .sortedByDescending { it.lastModified() }
                    .take(15)
                    .forEach { file ->
                        if (seenNames.add(file.name)) {
                            result.add(
                                RecentLocalFileUi(
                                    name = file.name,
                                    path = file.absolutePath,
                                    uriString = null,
                                    sizeBytes = file.length(),
                                    extension = file.extension.lowercase(Locale.ROOT)
                                )
                            )
                        }
                    }
            }
        }
        // 2. Synced KDrive Cloud files
        cloudFileDao?.getAllOnce()?.sortedByDescending { it.createdAt }?.take(20)?.forEach { cf: CloudFileEntity ->
            if (seenNames.add(cf.name)) {
                val ext = cf.name.substringAfterLast(".", "").lowercase(Locale.ROOT)
                result.add(
                    RecentLocalFileUi(
                        name = cf.name,
                        path = cf.localPath,
                        uriString = null,
                        sizeBytes = cf.sizeBytes,
                        extension = ext,
                        cloudFile = cf
                    )
                )
            }
        }
        return result.take(25)
    }

    private fun handleChatFoldersUpdate(infos: Array<TdApi.ChatFolderInfo>) {
        val initial = infos.map { info ->
            ChatFolderUi(
                id = info.id,
                title = info.name?.text?.text?.takeIf { it.isNotBlank() } ?: "Folder ${info.id}",
                iconName = info.icon?.name ?: "Folder"
            )
        }
        _chatFolders.value = initial
        scope.launch {
            val detailed = infos.map { info ->
                val detail = runCatching { tdLibManager.send(TdApi.GetChatFolder(info.id)) }.getOrNull()
                ChatFolderUi(
                    id = info.id,
                    title = info.name?.text?.text?.takeIf { it.isNotBlank() } ?: "Folder ${info.id}",
                    iconName = info.icon?.name ?: "Folder",
                    includeContacts = detail?.includeContacts ?: false,
                    includeNonContacts = detail?.includeNonContacts ?: false,
                    includeBots = detail?.includeBots ?: false,
                    includeGroups = detail?.includeGroups ?: false,
                    includeChannels = detail?.includeChannels ?: false,
                    excludeMuted = detail?.excludeMuted ?: false,
                    excludeRead = detail?.excludeRead ?: false,
                    excludeArchived = detail?.excludeArchived ?: false
                )
            }
            _chatFolders.value = detailed
            detailed.take(5).forEach { folder ->
                loadChatsForFolder(folder.id)
            }
        }
    }

    suspend fun loadChatsForFolder(folderId: Int) {
        runCatching {
            val chats = tdLibManager.send(TdApi.GetChats(TdApi.ChatListFolder(folderId), 60))
            val entities = coroutineScope {
                chats.chatIds.toList().map { cid ->
                    async {
                        chatDao.getById(cid) ?: runCatching {
                            buildChatEntity(tdLibManager.send(TdApi.GetChat(cid))).also { chatDao.upsert(it) }
                        }.getOrNull()
                    }
                }.awaitAll().filterNotNull()
            }
            _folderChatsMap.update { it + (folderId to entities) }
        }
    }

    suspend fun createChatFolder(
        title: String,
        includeContacts: Boolean,
        includeNonContacts: Boolean,
        includeBots: Boolean,
        includeGroups: Boolean,
        includeChannels: Boolean,
        excludeMuted: Boolean
    ): Result<Unit> = runCatching {
        val clean = title.trim()
        require(clean.isNotEmpty()) { "Folder name is required" }
        val folder = TdApi.ChatFolder(
            TdApi.ChatFolderName(TdApi.FormattedText(clean, emptyArray()), false),
            TdApi.ChatFolderIcon("Folder"),
            0,
            false,
            longArrayOf(),
            longArrayOf(),
            longArrayOf(),
            excludeMuted,
            false,
            true,
            includeContacts,
            includeNonContacts,
            includeBots,
            includeGroups,
            includeChannels
        )
        tdLibManager.send(TdApi.CreateChatFolder(folder))
        Unit
    }

    suspend fun editChatFolder(
        folderId: Int,
        title: String,
        includeContacts: Boolean,
        includeNonContacts: Boolean,
        includeBots: Boolean,
        includeGroups: Boolean,
        includeChannels: Boolean,
        excludeMuted: Boolean
    ): Result<Unit> = runCatching {
        val clean = title.trim()
        require(clean.isNotEmpty()) { "Folder name is required" }
        val existing = runCatching { tdLibManager.send(TdApi.GetChatFolder(folderId)) }.getOrNull()
        val folder = TdApi.ChatFolder(
            TdApi.ChatFolderName(TdApi.FormattedText(clean, emptyArray()), false),
            existing?.icon ?: TdApi.ChatFolderIcon("Folder"),
            existing?.colorId ?: 0,
            existing?.isShareable ?: false,
            existing?.pinnedChatIds ?: longArrayOf(),
            existing?.includedChatIds ?: longArrayOf(),
            existing?.excludedChatIds ?: longArrayOf(),
            excludeMuted,
            existing?.excludeRead ?: false,
            existing?.excludeArchived ?: true,
            includeContacts,
            includeNonContacts,
            includeBots,
            includeGroups,
            includeChannels
        )
        tdLibManager.send(TdApi.EditChatFolder(folderId, folder))
        Unit
    }

    suspend fun deleteChatFolder(folderId: Int): Result<Unit> = runCatching {
        tdLibManager.send(TdApi.DeleteChatFolder(folderId, longArrayOf()))
        _chatFolders.update { list -> list.filterNot { it.id == folderId } }
        Unit
    }

    suspend fun openSavedMessagesChat(): Result<Long> = runCatching {
        val me = tdLibManager.send(TdApi.GetMe())
        val savedChat = tdLibManager.send(TdApi.CreatePrivateChat(me.id, false))
        _savedMessagesChatId.value = savedChat.id
        chatDao.upsert(buildChatEntity(savedChat))
        savedChat.id
    }

    suspend fun togglePinChat(chatId: Long, isPinned: Boolean): Result<Unit> = runCatching {
        tdLibManager.send(TdApi.ToggleChatIsPinned(TdApi.ChatListMain(), chatId, isPinned))
        chatDao.updatePinned(chatId, isPinned)
        Unit
    }

    suspend fun startCall(chat: ChatEntity, isVideo: Boolean): Result<Unit> = runCatching {
        require(chat.category == ChatCategory.PRIVATE.name && chat.peerUserId > 0L) {
            "Telegram calls are only supported for private user chats."
        }
        _callSession.value = CallSessionState(
            callId = 0,
            peerUserId = chat.peerUserId,
            peerName = chat.title,
            peerAvatarPath = chat.avatarPath,
            peerPhoneNumber = chat.phoneNumber,
            isOutgoing = true,
            isVideo = isVideo,
            phase = CallUiPhase.OUTGOING_RINGING,
            statusLabel = if (isVideo) "Starting Telegram video call..." else "Starting Telegram audio call..."
        )
        val protocol = createDefaultCallProtocol()
        val result = tdLibManager.send(TdApi.CreateCall(chat.peerUserId, protocol, isVideo))
        _callSession.value = _callSession.value?.copy(callId = result.id)
    }.onFailure { err ->
        _callSession.value = _callSession.value?.copy(
            phase = CallUiPhase.ENDED,
            statusLabel = "Call unavailable",
            errorMessage = err.message ?: "Unable to start Telegram call"
        )
    }

    suspend fun acceptIncomingCall(callId: Int) {
        if (callId <= 0) return
        runCatching {
            tdLibManager.send(TdApi.AcceptCall(callId, createDefaultCallProtocol()))
        }.onFailure { err ->
            _callSession.value = _callSession.value?.copy(
                phase = CallUiPhase.ENDED,
                statusLabel = "Could not accept call",
                errorMessage = err.message
            )
        }
    }

    suspend fun endCall() {
        val current = _callSession.value ?: return
        if (current.callId > 0 && current.phase != CallUiPhase.ENDED) {
            val durationSec = if (current.connectedAtMs > 0L) {
                ((System.currentTimeMillis() - current.connectedAtMs) / 1000L).toInt().coerceAtLeast(0)
            } else {
                0
            }
            runCatching {
                tdLibManager.send(
                    TdApi.DiscardCall(
                        current.callId,
                        false,
                        "",
                        durationSec,
                        current.isVideo,
                        0L
                    )
                )
            }
        }
        _callSession.value = null
    }

    fun dismissCallOverlay() {
        _callSession.value = null
    }

    fun openSystemDialer(phoneNumber: String): Boolean {
        val cleaned = phoneNumber.trim()
        if (cleaned.isEmpty()) return false
        val formatted = if (cleaned.startsWith("+")) cleaned else "+$cleaned"
        return runCatching {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$formatted")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun createDefaultCallProtocol(): TdApi.CallProtocol =
        TdApi.CallProtocol(
            true,
            true,
            65,
            92,
            arrayOf("5.0.0", "4.0.0")
        )

    private suspend fun handleCallUpdate(call: TdApi.Call) {
        val existingChat = chatDao.getByPeerUserId(call.userId)
        val user = if (existingChat == null) getUserCached(call.userId) else null
        val peerName = existingChat?.title ?: listOfNotNull(
            user?.firstName?.takeIf { it.isNotBlank() },
            user?.lastName?.takeIf { it.isNotBlank() }
        ).joinToString(" ").ifBlank { "Telegram User" }
        val peerPhone = existingChat?.phoneNumber?.takeIf { it.isNotBlank() } ?: user?.phoneNumber.orEmpty()
        var peerAvatar = existingChat?.avatarPath
        if (peerAvatar == null && user?.profilePhoto?.small != null) {
            val f = user.profilePhoto!!.small
            if (f.local.isDownloadingCompleted && f.local.path.isNotBlank()) {
                peerAvatar = f.local.path
            }
        }

        val current = _callSession.value
        val prevConnectedAt = current?.connectedAtMs ?: 0L

        val next = when (val st = call.state) {
            is TdApi.CallStatePending -> CallSessionState(
                callId = call.id,
                peerUserId = call.userId,
                peerName = peerName,
                peerAvatarPath = peerAvatar,
                peerPhoneNumber = peerPhone,
                isOutgoing = call.isOutgoing,
                isVideo = call.isVideo,
                phase = if (call.isOutgoing) CallUiPhase.OUTGOING_RINGING else CallUiPhase.INCOMING_RINGING,
                statusLabel = when {
                    !call.isOutgoing -> if (call.isVideo) "Incoming Telegram Video Call" else "Incoming Telegram Voice Call"
                    st.isReceived -> "Ringing..."
                    else -> "Calling..."
                }
            )
            is TdApi.CallStateExchangingKeys -> CallSessionState(
                callId = call.id,
                peerUserId = call.userId,
                peerName = peerName,
                peerAvatarPath = peerAvatar,
                peerPhoneNumber = peerPhone,
                isOutgoing = call.isOutgoing,
                isVideo = call.isVideo,
                phase = CallUiPhase.CONNECTING,
                statusLabel = "Exchanging encryption keys..."
            )
            is TdApi.CallStateReady -> CallSessionState(
                callId = call.id,
                peerUserId = call.userId,
                peerName = peerName,
                peerAvatarPath = peerAvatar,
                peerPhoneNumber = peerPhone,
                isOutgoing = call.isOutgoing,
                isVideo = call.isVideo,
                phase = CallUiPhase.CONNECTED,
                statusLabel = "Signaling Connected (Encrypted)",
                emojis = st.emojis?.toList().orEmpty(),
                connectedAtMs = if (prevConnectedAt > 0L) prevConnectedAt else System.currentTimeMillis()
            )
            is TdApi.CallStateHangingUp -> (current ?: CallSessionState()).copy(
                callId = call.id,
                phase = CallUiPhase.ENDED,
                statusLabel = "Hanging up..."
            )
            is TdApi.CallStateDiscarded -> {
                val reasonLabel = when (st.reason) {
                    is TdApi.CallDiscardReasonDeclined -> "Call declined"
                    is TdApi.CallDiscardReasonMissed -> "Missed call"
                    is TdApi.CallDiscardReasonHungUp -> "Call ended"
                    is TdApi.CallDiscardReasonDisconnected -> "Disconnected"
                    else -> "Call ended"
                }
                (current ?: CallSessionState(
                    callId = call.id,
                    peerUserId = call.userId,
                    peerName = peerName,
                    peerAvatarPath = peerAvatar,
                    peerPhoneNumber = peerPhone,
                    isOutgoing = call.isOutgoing,
                    isVideo = call.isVideo
                )).copy(
                    phase = CallUiPhase.ENDED,
                    statusLabel = reasonLabel
                )
            }
            is TdApi.CallStateError -> (current ?: CallSessionState(
                callId = call.id,
                peerUserId = call.userId,
                peerName = peerName,
                peerAvatarPath = peerAvatar,
                peerPhoneNumber = peerPhone,
                isOutgoing = call.isOutgoing,
                isVideo = call.isVideo
            )).copy(
                phase = CallUiPhase.ENDED,
                statusLabel = "Call failed",
                errorMessage = st.error?.message ?: "Unknown call error"
            )
            else -> current
        }

        _callSession.value = next
        if (next?.phase == CallUiPhase.ENDED && next.errorMessage == null) {
            scope.launch {
                delay(1_400L)
                if (_callSession.value?.callId == call.id && _callSession.value?.phase == CallUiPhase.ENDED) {
                    _callSession.value = null
                }
            }
        }
    }

    private suspend fun resolveReplyPreview(chatId: Long, replyTo: TdApi.MessageReplyTo?): Triple<Long, String?, String?> {
        val msgReply = replyTo as? TdApi.MessageReplyToMessage ?: return Triple(0L, null, null)
        val localMatch = _activeMessages.value.firstOrNull { it.id == msgReply.messageId }
        if (localMatch != null) {
            return Triple(
                msgReply.messageId,
                localMatch.senderName,
                localMatch.text.ifBlank { localMatch.fileName.ifBlank { localMatch.mediaType.name } }
            )
        }
        val quoteText = msgReply.quote?.text?.text?.takeIf { it.isNotBlank() }
        val inlineSummary = msgReply.content?.let { content ->
            when (content) {
                is TdApi.MessageText -> content.text?.text
                is TdApi.MessagePhoto -> "Photo"
                is TdApi.MessageVideo -> "Video"
                is TdApi.MessageDocument -> content.document.fileName
                else -> null
            }
        }
        val fetched = if (quoteText == null && inlineSummary == null && msgReply.messageId > 0L) {
            runCatching { tdLibManager.send(TdApi.GetMessage(msgReply.chatId.takeIf { it != 0L } ?: chatId, msgReply.messageId)) }.getOrNull()
        } else {
            null
        }
        val senderName = fetched?.let { resolveSender(it.senderId, it.isOutgoing).name }
        val snippet = quoteText ?: inlineSummary ?: fetched?.let { summarizeMessage(it) }
        return Triple(msgReply.messageId, senderName, snippet)
    }

    private suspend fun mapMessageToUi(msg: TdApi.Message): ChatMessageUi {
        val sender = resolveSender(msg.senderId, msg.isOutgoing)
        val isSending = msg.sendingState is TdApi.MessageSendingStatePending
        val isFailed = msg.sendingState is TdApi.MessageSendingStateFailed
        val replyInfo = resolveReplyPreview(msg.chatId, msg.replyTo)

        val base = when (val c = msg.content) {
            is TdApi.MessageText -> ChatMessageUi(
                id = msg.id,
                chatId = msg.chatId,
                senderId = sender.senderId,
                senderName = sender.name,
                senderInitials = sender.initials,
                senderAvatarPath = sender.avatarPath,
                isOutgoing = msg.isOutgoing,
                dateSec = msg.date,
                text = c.text?.text.orEmpty(),
                mediaType = MessageMediaType.TEXT,
                isSending = isSending,
                isFailed = isFailed
            )
            is TdApi.MessagePhoto -> {
                val best = c.photo.sizes.lastOrNull()?.photo
                val thumb = c.photo.sizes.firstOrNull()?.photo
                val local = best?.local?.path?.takeIf { best.local.isDownloadingCompleted && File(it).exists() }
                    ?: thumb?.local?.path?.takeIf { thumb.local.isDownloadingCompleted && File(it).exists() }
                if (local == null && best != null && best.id > 0) {
                    triggerBackgroundMediaDownload(best.id)
                }
                ChatMessageUi(
                    id = msg.id,
                    chatId = msg.chatId,
                    senderId = sender.senderId,
                    senderName = sender.name,
                    senderInitials = sender.initials,
                    senderAvatarPath = sender.avatarPath,
                    isOutgoing = msg.isOutgoing,
                    dateSec = msg.date,
                    text = c.caption?.text.orEmpty(),
                    mediaType = MessageMediaType.PHOTO,
                    tdFileId = best?.id ?: 0,
                    remoteFileId = best?.remote?.id.orEmpty(),
                    localPath = local,
                    thumbnailPath = local,
                    fileName = "Photo_${msg.id}.jpg",
                    mimeType = "image/jpeg",
                    fileSizeBytes = best?.size ?: best?.expectedSize ?: 0L,
                    isSending = isSending,
                    isFailed = isFailed
                )
            }
            is TdApi.MessageVideo -> {
                val vid = c.video.video
                val thumb = c.video.thumbnail?.file
                val thumbPath = thumb?.local?.path?.takeIf { thumb.local.isDownloadingCompleted && File(it).exists() }
                if (thumbPath == null && thumb != null && thumb.id > 0) {
                    triggerBackgroundMediaDownload(thumb.id)
                }
                val vidLocal = vid.local.path.takeIf { vid.local.isDownloadingCompleted && File(it).exists() }
                ChatMessageUi(
                    id = msg.id,
                    chatId = msg.chatId,
                    senderId = sender.senderId,
                    senderName = sender.name,
                    senderInitials = sender.initials,
                    senderAvatarPath = sender.avatarPath,
                    isOutgoing = msg.isOutgoing,
                    dateSec = msg.date,
                    text = c.caption?.text.orEmpty(),
                    mediaType = MessageMediaType.VIDEO,
                    tdFileId = vid.id,
                    remoteFileId = vid.remote?.id.orEmpty(),
                    thumbFileId = thumb?.id ?: 0,
                    localPath = vidLocal,
                    thumbnailPath = thumbPath,
                    fileName = c.video.fileName.ifBlank { "Video_${msg.id}.mp4" },
                    mimeType = c.video.mimeType.ifBlank { "video/mp4" },
                    fileSizeBytes = vid.size.takeIf { it > 0L } ?: vid.expectedSize,
                    durationSec = c.video.duration,
                    isSending = isSending,
                    isFailed = isFailed
                )
            }
            is TdApi.MessageAnimation -> {
                val anim = c.animation.animation
                val thumb = c.animation.thumbnail?.file
                val thumbPath = thumb?.local?.path?.takeIf { thumb.local.isDownloadingCompleted && File(it).exists() }
                if (thumbPath == null && thumb != null && thumb.id > 0) {
                    triggerBackgroundMediaDownload(thumb.id)
                }
                val animLocal = anim.local.path.takeIf { anim.local.isDownloadingCompleted && File(it).exists() }
                ChatMessageUi(
                    id = msg.id,
                    chatId = msg.chatId,
                    senderId = sender.senderId,
                    senderName = sender.name,
                    senderInitials = sender.initials,
                    senderAvatarPath = sender.avatarPath,
                    isOutgoing = msg.isOutgoing,
                    dateSec = msg.date,
                    text = c.caption?.text.orEmpty(),
                    mediaType = MessageMediaType.VIDEO,
                    tdFileId = anim.id,
                    remoteFileId = anim.remote?.id.orEmpty(),
                    thumbFileId = thumb?.id ?: 0,
                    localPath = animLocal,
                    thumbnailPath = thumbPath,
                    fileName = c.animation.fileName.ifBlank { "Animation_${msg.id}.mp4" },
                    mimeType = c.animation.mimeType.ifBlank { "video/mp4" },
                    fileSizeBytes = anim.size.takeIf { it > 0L } ?: anim.expectedSize,
                    durationSec = c.animation.duration,
                    isSending = isSending,
                    isFailed = isFailed
                )
            }
            is TdApi.MessageVoiceNote -> {
                val voice = c.voiceNote.voice
                val local = voice.local.path.takeIf { voice.local.isDownloadingCompleted && File(it).exists() }
                if (local == null && voice.id > 0) {
                    triggerBackgroundMediaDownload(voice.id)
                }
                ChatMessageUi(
                    id = msg.id,
                    chatId = msg.chatId,
                    senderId = sender.senderId,
                    senderName = sender.name,
                    senderInitials = sender.initials,
                    senderAvatarPath = sender.avatarPath,
                    isOutgoing = msg.isOutgoing,
                    dateSec = msg.date,
                    text = c.caption?.text.orEmpty(),
                    mediaType = MessageMediaType.VOICE,
                    tdFileId = voice.id,
                    remoteFileId = voice.remote?.id.orEmpty(),
                    localPath = local,
                    fileName = "Voice_${msg.id}.ogg",
                    mimeType = c.voiceNote.mimeType.ifBlank { "audio/ogg" },
                    fileSizeBytes = voice.size.takeIf { it > 0L } ?: voice.expectedSize,
                    durationSec = c.voiceNote.duration,
                    isSending = isSending,
                    isFailed = isFailed
                )
            }
            is TdApi.MessageAudio -> {
                val audio = c.audio.audio
                val local = audio.local.path.takeIf { audio.local.isDownloadingCompleted && File(it).exists() }
                val coverFile = c.audio.albumCoverThumbnail?.file
                val coverPath = coverFile?.local?.path?.takeIf { coverFile.local.isDownloadingCompleted && File(it).exists() }
                if (coverPath == null && coverFile != null && coverFile.id > 0) {
                    triggerBackgroundMediaDownload(coverFile.id)
                }
                val parsedTitle = c.audio.title.orEmpty().ifBlank { c.audio.fileName.substringBeforeLast(".") }.ifBlank { "Audio_${msg.id}" }
                val parsedPerformer = c.audio.performer.orEmpty().ifBlank { sender.name }
                val name = c.audio.fileName.ifBlank {
                    listOfNotNull(
                        c.audio.performer?.takeIf { it.isNotBlank() },
                        c.audio.title?.takeIf { it.isNotBlank() }
                    ).joinToString(" - ").ifBlank { "Audio_${msg.id}.mp3" }
                }
                ChatMessageUi(
                    id = msg.id,
                    chatId = msg.chatId,
                    senderId = sender.senderId,
                    senderName = sender.name,
                    senderInitials = sender.initials,
                    senderAvatarPath = sender.avatarPath,
                    isOutgoing = msg.isOutgoing,
                    dateSec = msg.date,
                    text = c.caption?.text.orEmpty(),
                    mediaType = MessageMediaType.AUDIO,
                    tdFileId = audio.id,
                    remoteFileId = audio.remote?.id.orEmpty(),
                    thumbFileId = coverFile?.id ?: 0,
                    localPath = local,
                    thumbnailPath = coverPath,
                    fileName = name,
                    mimeType = c.audio.mimeType.ifBlank { "audio/mpeg" },
                    fileSizeBytes = audio.size.takeIf { it > 0L } ?: audio.expectedSize,
                    durationSec = c.audio.duration,
                    audioTitle = parsedTitle,
                    audioPerformer = parsedPerformer,
                    audioCoverPath = coverPath,
                    audioLyrics = c.caption?.text.orEmpty(),
                    isSending = isSending,
                    isFailed = isFailed
                )
            }
            is TdApi.MessageDocument -> {
                val doc = c.document.document
                val local = doc.local.path.takeIf { doc.local.isDownloadingCompleted && File(it).exists() }
                val thumb = c.document.thumbnail?.file
                val thumbPath = thumb?.local?.path?.takeIf { thumb.local.isDownloadingCompleted && File(it).exists() }
                if (thumbPath == null && thumb != null && thumb.id > 0) {
                    triggerBackgroundMediaDownload(thumb.id)
                }
                ChatMessageUi(
                    id = msg.id,
                    chatId = msg.chatId,
                    senderId = sender.senderId,
                    senderName = sender.name,
                    senderInitials = sender.initials,
                    senderAvatarPath = sender.avatarPath,
                    isOutgoing = msg.isOutgoing,
                    dateSec = msg.date,
                    text = c.caption?.text.orEmpty(),
                    mediaType = MessageMediaType.DOCUMENT,
                    tdFileId = doc.id,
                    remoteFileId = doc.remote?.id.orEmpty(),
                    thumbFileId = thumb?.id ?: 0,
                    localPath = local,
                    thumbnailPath = thumbPath,
                    fileName = c.document.fileName.ifBlank { "Document_${msg.id}" },
                    mimeType = c.document.mimeType.ifBlank { "application/octet-stream" },
                    fileSizeBytes = doc.size.takeIf { it > 0L } ?: doc.expectedSize,
                    isSending = isSending,
                    isFailed = isFailed
                )
            }
            is TdApi.MessageSticker -> {
                val stickerFile = c.sticker.sticker
                val isStaticWebp = c.sticker.format is TdApi.StickerFormatWebp
                val thumbFile = c.sticker.thumbnail?.file
                val fullLocal = if (isStaticWebp) {
                    stickerFile.local.path.takeIf { stickerFile.local.isDownloadingCompleted && File(it).exists() }
                } else null
                val thumbLocal = thumbFile?.local?.path?.takeIf {
                    thumbFile.local.isDownloadingCompleted && File(it).exists()
                }
                if (isStaticWebp && fullLocal == null && stickerFile.id > 0) {
                    triggerBackgroundMediaDownload(stickerFile.id)
                } else if (thumbLocal == null && thumbFile != null && thumbFile.id > 0) {
                    triggerBackgroundMediaDownload(thumbFile.id)
                }
                ChatMessageUi(
                    id = msg.id,
                    chatId = msg.chatId,
                    senderId = sender.senderId,
                    senderName = sender.name,
                    senderInitials = sender.initials,
                    senderAvatarPath = sender.avatarPath,
                    isOutgoing = msg.isOutgoing,
                    dateSec = msg.date,
                    text = c.sticker.emoji.ifBlank { "Sticker" },
                    mediaType = MessageMediaType.STICKER,
                    tdFileId = if (isStaticWebp) stickerFile.id else (thumbFile?.id ?: 0),
                    remoteFileId = stickerFile.remote?.id.orEmpty(),
                    thumbFileId = thumbFile?.id ?: 0,
                    localPath = fullLocal ?: thumbLocal,
                    thumbnailPath = thumbLocal ?: fullLocal,
                    isSending = isSending,
                    isFailed = isFailed
                )
            }
            is TdApi.MessageCall -> {
                val prefix = if (c.isVideo) "Video Call" else "Voice Call"
                val detail = when (c.discardReason) {
                    is TdApi.CallDiscardReasonMissed -> "Missed"
                    is TdApi.CallDiscardReasonDeclined -> "Declined"
                    else -> if (c.duration > 0) "${c.duration}s" else "Ended"
                }
                ChatMessageUi(
                    id = msg.id,
                    chatId = msg.chatId,
                    senderId = sender.senderId,
                    senderName = sender.name,
                    senderInitials = sender.initials,
                    senderAvatarPath = sender.avatarPath,
                    isOutgoing = msg.isOutgoing,
                    dateSec = msg.date,
                    text = "$prefix · $detail",
                    mediaType = MessageMediaType.CALL,
                    durationSec = c.duration,
                    isSending = isSending,
                    isFailed = isFailed
                )
            }
            is TdApi.MessageLocation -> ChatMessageUi(
                id = msg.id,
                chatId = msg.chatId,
                senderId = sender.senderId,
                senderName = sender.name,
                senderInitials = sender.initials,
                senderAvatarPath = sender.avatarPath,
                isOutgoing = msg.isOutgoing,
                dateSec = msg.date,
                text = "Shared Location (${"%.4f".format(c.location.latitude)}, ${"%.4f".format(c.location.longitude)})",
                mediaType = MessageMediaType.LOCATION,
                latitude = c.location.latitude,
                longitude = c.location.longitude,
                isSending = isSending,
                isFailed = isFailed
            )
            is TdApi.MessageContact -> {
                val fullName = listOf(c.contact.firstName, c.contact.lastName)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .ifBlank { c.contact.phoneNumber }
                ChatMessageUi(
                    id = msg.id,
                    chatId = msg.chatId,
                    senderId = sender.senderId,
                    senderName = sender.name,
                    senderInitials = sender.initials,
                    senderAvatarPath = sender.avatarPath,
                    isOutgoing = msg.isOutgoing,
                    dateSec = msg.date,
                    text = "$fullName · ${c.contact.phoneNumber}",
                    mediaType = MessageMediaType.CONTACT,
                    contactName = fullName,
                    contactPhone = c.contact.phoneNumber,
                    isSending = isSending,
                    isFailed = isFailed
                )
            }
            is TdApi.MessagePoll -> {
                val opts = c.poll.options.mapIndexed { idx, opt ->
                    PollOptionUi(
                        index = idx,
                        text = opt.text?.text.orEmpty(),
                        voterCount = opt.voterCount,
                        votePercentage = opt.votePercentage,
                        isChosen = opt.isChosen
                    )
                }
                ChatMessageUi(
                    id = msg.id,
                    chatId = msg.chatId,
                    senderId = sender.senderId,
                    senderName = sender.name,
                    senderInitials = sender.initials,
                    senderAvatarPath = sender.avatarPath,
                    isOutgoing = msg.isOutgoing,
                    dateSec = msg.date,
                    text = c.description?.text.orEmpty(),
                    mediaType = MessageMediaType.POLL,
                    pollQuestion = c.poll.question?.text.orEmpty(),
                    pollOptions = opts,
                    pollTotalVoters = c.poll.totalVoterCount,
                    pollIsAnonymous = c.poll.isAnonymous,
                    pollAllowsMultiple = c.poll.allowsMultipleAnswers,
                    pollIsClosed = c.poll.isClosed,
                    isSending = isSending,
                    isFailed = isFailed
                )
            }
            is TdApi.MessageChatAddMembers -> {
                val names = c.memberUserIds.map { uid ->
                    val u = getUserCached(uid)
                    listOfNotNull(u?.firstName?.takeIf { it.isNotBlank() }, u?.lastName?.takeIf { it.isNotBlank() })
                        .joinToString(" ")
                        .ifBlank { "member" }
                }.joinToString(", ")
                ChatMessageUi(
                    id = msg.id,
                    chatId = msg.chatId,
                    senderId = sender.senderId,
                    senderName = sender.name,
                    senderInitials = sender.initials,
                    senderAvatarPath = sender.avatarPath,
                    isOutgoing = msg.isOutgoing,
                    dateSec = msg.date,
                    text = "$names joined the group",
                    mediaType = MessageMediaType.SYSTEM,
                    isSending = isSending,
                    isFailed = isFailed
                )
            }
            is TdApi.MessageChatJoinByLink -> ChatMessageUi(
                id = msg.id,
                chatId = msg.chatId,
                senderId = sender.senderId,
                senderName = sender.name,
                senderInitials = sender.initials,
                senderAvatarPath = sender.avatarPath,
                isOutgoing = msg.isOutgoing,
                dateSec = msg.date,
                text = "${sender.name} joined via invite link",
                mediaType = MessageMediaType.SYSTEM,
                isSending = isSending,
                isFailed = isFailed
            )
            is TdApi.MessageChatDeleteMember -> {
                val u = getUserCached(c.userId)
                val goneName = listOfNotNull(u?.firstName?.takeIf { it.isNotBlank() }, u?.lastName?.takeIf { it.isNotBlank() })
                    .joinToString(" ")
                    .ifBlank { sender.name }
                ChatMessageUi(
                    id = msg.id,
                    chatId = msg.chatId,
                    senderId = sender.senderId,
                    senderName = sender.name,
                    senderInitials = sender.initials,
                    senderAvatarPath = sender.avatarPath,
                    isOutgoing = msg.isOutgoing,
                    dateSec = msg.date,
                    text = "$goneName left the group",
                    mediaType = MessageMediaType.SYSTEM,
                    isSending = isSending,
                    isFailed = isFailed
                )
            }
            else -> ChatMessageUi(
                id = msg.id,
                chatId = msg.chatId,
                senderId = sender.senderId,
                senderName = sender.name,
                senderInitials = sender.initials,
                senderAvatarPath = sender.avatarPath,
                isOutgoing = msg.isOutgoing,
                dateSec = msg.date,
                text = summarizeMessage(msg),
                mediaType = MessageMediaType.OTHER,
                isSending = isSending,
                isFailed = isFailed
            )
        }
        val lastReadOutbox = chatLastReadOutboxMap[msg.chatId] ?: 0L
        val roleBadge = groupRoleMap[msg.chatId]?.get(sender.senderId)
        val inlineRows = (msg.replyMarkup as? TdApi.ReplyMarkupInlineKeyboard)?.rows?.map { row ->
            row.mapNotNull { b ->
                when (val bt = b.type) {
                    is TdApi.InlineKeyboardButtonTypeCallback -> InlineButtonUi(
                        text = b.text,
                        kind = InlineButtonKind.CALLBACK,
                        callbackData = bt.data
                    )
                    is TdApi.InlineKeyboardButtonTypeUrl -> InlineButtonUi(
                        text = b.text,
                        kind = InlineButtonKind.URL,
                        url = bt.url
                    )
                    is TdApi.InlineKeyboardButtonTypeWebApp -> InlineButtonUi(
                        text = b.text,
                        kind = InlineButtonKind.WEB_APP,
                        url = bt.url
                    )
                    else -> InlineButtonUi(text = b.text, kind = InlineButtonKind.CALLBACK)
                }
            }
        }.orEmpty()

        val forwardLabel: String? = msg.forwardInfo?.let { fInfo ->
            when (val origin = fInfo.origin) {
                is TdApi.MessageOriginChannel -> {
                    val chatTitle = chatDao.getById(origin.chatId)?.title
                        ?: runCatching { tdLibManager.send(TdApi.GetChat(origin.chatId)).title }.getOrNull()
                        ?: "Channel"
                    if (!origin.authorSignature.isNullOrBlank()) "$chatTitle (${origin.authorSignature})" else chatTitle
                }
                is TdApi.MessageOriginChat -> {
                    chatDao.getById(origin.senderChatId)?.title
                        ?: runCatching { tdLibManager.send(TdApi.GetChat(origin.senderChatId)).title }.getOrNull()
                        ?: "Group"
                }
                is TdApi.MessageOriginUser -> {
                    val u = getUserCached(origin.senderUserId)
                    listOfNotNull(u?.firstName?.takeIf { it.isNotBlank() }, u?.lastName?.takeIf { it.isNotBlank() })
                        .joinToString(" ")
                        .ifBlank { "User" }
                }
                is TdApi.MessageOriginHiddenUser -> origin.senderName.ifBlank { "Hidden User" }
                else -> null
            }
        }

        return base.copy(
            senderRoleBadge = roleBadge,
            isRead = !msg.isOutgoing || (lastReadOutbox > 0L && msg.id <= lastReadOutbox),
            isEdited = msg.editDate > 0,
            replyToMessageId = replyInfo.first,
            replyToSenderName = replyInfo.second,
            replyToSnippet = replyInfo.third,
            forwardedFromTitle = forwardLabel,
            authorSignature = msg.authorSignature?.takeIf { it.isNotBlank() },
            viewCount = msg.interactionInfo?.viewCount ?: 0,
            replyCount = msg.interactionInfo?.replyInfo?.replyCount ?: 0,
            reactions = mapReactions(msg.interactionInfo?.reactions),
            inlineButtons = inlineRows
        )
    }

    private fun mapReactions(reactions: TdApi.MessageReactions?): List<MessageReactionUi> {
        return reactions?.reactions?.mapNotNull { r ->
            val emoji = (r.type as? TdApi.ReactionTypeEmoji)?.emoji ?: return@mapNotNull null
            MessageReactionUi(emoji = emoji, count = r.totalCount, isChosen = r.isChosen)
        }.orEmpty()
    }

    private fun triggerBackgroundMediaDownload(fileId: Int) {
        mediaFileIdToMessages[fileId] = true
        scope.launch {
            runCatching { tdLibManager.send(TdApi.DownloadFile(fileId, 16, 0L, 0L, false)) }
        }
    }

    private fun updateLocalPathInActiveMessages(fileId: Int, localPath: String) {
        _activeMessages.update { current ->
            var changed = false
            val updated = current.map { msg ->
                when {
                    msg.tdFileId == fileId -> {
                        changed = true
                        msg.copy(
                            localPath = localPath,
                            thumbnailPath = msg.thumbnailPath ?: if (msg.mediaType == MessageMediaType.PHOTO) localPath else null
                        )
                    }
                    msg.thumbFileId == fileId -> {
                        changed = true
                        msg.copy(
                            thumbnailPath = localPath,
                            audioCoverPath = if (msg.mediaType == MessageMediaType.AUDIO) localPath else msg.audioCoverPath
                        )
                    }
                    else -> msg
                }
            }
            if (changed) {
                _openChatId.value?.let { cid -> recentMessagesCache[cid] = updated }
                updated
            } else {
                current
            }
        }
    }

    private fun updateSenderAvatarInActiveMessages(senderId: Long, avatarPath: String) {
        _activeMessages.update { current ->
            var changed = false
            val updated = current.map { msg ->
                if (msg.senderId == senderId && msg.senderAvatarPath != avatarPath) {
                    changed = true
                    msg.copy(senderAvatarPath = avatarPath)
                } else {
                    msg
                }
            }
            if (changed) {
                _openChatId.value?.let { cid -> recentMessagesCache[cid] = updated }
                updated
            } else {
                current
            }
        }
    }

    private fun upsertActiveMessage(item: ChatMessageUi) {
        _activeMessages.update { current ->
            val list = current.toMutableList()
            val idx = list.indexOfFirst { it.id == item.id }
            if (idx >= 0) {
                list[idx] = item
            } else {
                list.add(item)
            }
            list.sortedWith(compareBy<ChatMessageUi> { it.dateSec }.thenBy { it.id })
                .also { recentMessagesCache[item.chatId] = it }
        }
    }

    private fun replaceTempMessage(oldId: Long, replacement: ChatMessageUi) {
        _activeMessages.update { current ->
            val list = current.toMutableList()
            val idx = list.indexOfFirst { it.id == oldId }
            if (idx >= 0) {
                list[idx] = replacement
            } else if (list.none { it.id == replacement.id }) {
                list.add(replacement)
            }
            list.sortedWith(compareBy<ChatMessageUi> { it.dateSec }.thenBy { it.id })
                .also { recentMessagesCache[replacement.chatId] = it }
        }
    }

    private data class ResolvedSender(
        val senderId: Long,
        val name: String,
        val initials: String,
        val avatarPath: String?
    )

    private suspend fun resolveSender(sender: TdApi.MessageSender?, isOutgoing: Boolean): ResolvedSender {
        if (isOutgoing) return ResolvedSender(0L, "You", "Y", null)
        return when (sender) {
            is TdApi.MessageSenderUser -> {
                val user = getUserCached(sender.userId)
                val full = listOfNotNull(
                    user?.firstName?.takeIf { it.isNotBlank() },
                    user?.lastName?.takeIf { it.isNotBlank() }
                ).joinToString(" ").ifBlank { "User" }
                val initials = full.firstOrNull()?.uppercaseChar()?.toString() ?: "U"

                var avatar = avatarPathsBySenderId[sender.userId]?.takeIf { File(it).exists() }
                if (avatar == null) {
                    val small = user?.profilePhoto?.small
                    avatar = small?.local?.path?.takeIf {
                        small.local.isDownloadingCompleted && it.isNotBlank() && File(it).exists()
                    }
                    if (avatar != null) {
                        avatarPathsBySenderId[sender.userId] = avatar
                    } else if (small != null && small.id > 0) {
                        queueUserAvatarDownload(sender.userId, small.id)
                    }
                }
                ResolvedSender(sender.userId, full, initials, avatar)
            }
            is TdApi.MessageSenderChat -> {
                var chat = chatDao.getById(sender.chatId)
                var liveChat: TdApi.Chat? = null
                if (chat == null) {
                    liveChat = runCatching { tdLibManager.send(TdApi.GetChat(sender.chatId)) }.getOrNull()
                    if (liveChat != null) {
                        chat = buildChatEntity(liveChat).also { chatDao.upsert(it) }
                    }
                }
                val title = chat?.title ?: "Channel"
                val initials = title.firstOrNull()?.uppercaseChar()?.toString() ?: "C"
                var avatar = (chat?.avatarPath ?: avatarPathsBySenderId[sender.chatId])
                    ?.takeIf { File(it).exists() }
                if (avatar == null) {
                    val fetched = liveChat ?: runCatching { tdLibManager.send(TdApi.GetChat(sender.chatId)) }.getOrNull()
                    val small = fetched?.photo?.small
                    val completed = small?.local?.path?.takeIf {
                        small.local.isDownloadingCompleted && it.isNotBlank() && File(it).exists()
                    }
                    if (completed != null) {
                        avatar = completed
                        avatarPathsBySenderId[sender.chatId] = completed
                        chatDao.updateAvatarPath(sender.chatId, completed)
                    } else if (small != null && small.id > 0) {
                        queueChatAvatarDownload(sender.chatId, small.id)
                    }
                }
                ResolvedSender(sender.chatId, title, initials, avatar)
            }
            else -> ResolvedSender(0L, "Telegram", "T", null)
        }
    }

    private fun summarizeMessage(msg: TdApi.Message): String {
        return when (val c = msg.content) {
            is TdApi.MessageText -> c.text?.text.orEmpty().replace('\n', ' ')
            is TdApi.MessagePhoto -> {
                val cap = c.caption?.text.orEmpty()
                if (cap.isNotBlank()) "Photo: $cap" else "Photo"
            }
            is TdApi.MessageVideo -> {
                val cap = c.caption?.text.orEmpty()
                if (cap.isNotBlank()) "Video: $cap" else "Video"
            }
            is TdApi.MessageVoiceNote -> "Voice message (${c.voiceNote.duration}s)"
            is TdApi.MessageAudio -> c.audio.title.ifBlank { c.audio.fileName }.ifBlank { "Audio" }
            is TdApi.MessageDocument -> c.document.fileName.ifBlank { "Document" }
            is TdApi.MessageSticker -> "${c.sticker.emoji} Sticker".trim()
            is TdApi.MessageAnimation -> "GIF"
            is TdApi.MessageCall -> if (c.isVideo) "Video Call" else "Voice Call"
            is TdApi.MessageLocation -> "Location"
            is TdApi.MessageContact -> "Contact: ${c.contact.firstName}"
            is TdApi.MessagePoll -> "Poll: ${c.poll.question?.text.orEmpty()}"
            is TdApi.MessageChatAddMembers -> "joined the group"
            is TdApi.MessageChatJoinByLink -> "joined via invite link"
            is TdApi.MessageChatDeleteMember -> "left the group"
            else -> c.javaClass.simpleName.removePrefix("Message").ifBlank { "Message" }
        }
    }

    private fun formatUserStatus(status: TdApi.UserStatus?): Pair<Boolean, String> {
        return when (status) {
            is TdApi.UserStatusOnline -> true to "online"
            is TdApi.UserStatusRecently -> false to "last seen recently"
            is TdApi.UserStatusLastWeek -> false to "last seen within a week"
            is TdApi.UserStatusLastMonth -> false to "last seen within a month"
            is TdApi.UserStatusOffline -> {
                if (status.wasOnline <= 0) {
                    false to "last seen recently"
                } else {
                    val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                    false to "last seen ${fmt.format(Date(status.wasOnline.toLong() * 1000L))}"
                }
            }
            else -> false to "last seen recently"
        }
    }

    private data class QuadSearch(
        val localChats: TdApi.Chats?,
        val serverChats: TdApi.Chats?,
        val publicChats: TdApi.Chats?,
        val messages: TdApi.FoundMessages?
    )
}
