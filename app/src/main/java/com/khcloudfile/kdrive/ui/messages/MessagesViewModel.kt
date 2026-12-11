package com.khcloudfile.kdrive.ui.messages

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khcloudfile.kdrive.core.ThemeMode
import com.khcloudfile.kdrive.data.device.DeviceStorageHelper
import com.khcloudfile.kdrive.data.local.db.ChatEntity
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.security.SecureSessionStore
import com.khcloudfile.kdrive.data.telegram.ActiveStoryViewerState
import com.khcloudfile.kdrive.data.telegram.BotCommandUi
import com.khcloudfile.kdrive.data.telegram.BotMenuButtonUi
import com.khcloudfile.kdrive.data.telegram.BotWebAppSession
import com.khcloudfile.kdrive.data.telegram.CallSessionState
import com.khcloudfile.kdrive.data.telegram.ChannelAdminRightsUi
import com.khcloudfile.kdrive.data.telegram.ChatFolderUi
import com.khcloudfile.kdrive.data.telegram.ChatMemberUi
import com.khcloudfile.kdrive.data.telegram.ChatMessageUi
import com.khcloudfile.kdrive.data.telegram.ChatProfileInfo
import com.khcloudfile.kdrive.data.telegram.ChatStoriesUi
import com.khcloudfile.kdrive.data.telegram.GlobalSearchResults
import com.khcloudfile.kdrive.data.telegram.InlineButtonUi
import com.khcloudfile.kdrive.data.telegram.MessageMediaType
import com.khcloudfile.kdrive.data.telegram.MessagesRepository
import com.khcloudfile.kdrive.data.telegram.PollOptionUi
import com.khcloudfile.kdrive.data.telegram.RecentLocalFileUi
import com.khcloudfile.kdrive.data.telegram.ReplyButtonUi
import com.khcloudfile.kdrive.data.telegram.SearchFilterTab
import com.khcloudfile.kdrive.data.telegram.ThreadCommentsState
import com.khcloudfile.kdrive.ui.preview.AudioPlayerManager
import com.khcloudfile.kdrive.ui.preview.AudioTrackItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi
import java.io.File

enum class MessageSubTab(val label: String) {
    ALL("All"),
    CHANNELS("Channels"),
    GROUPS("Groups"),
    BOTS("Bots"),
    PRIVATE("Private")
}

const val SAVED_MESSAGES_SENTINEL_ID = Long.MIN_VALUE + 42L

data class ForwardRequest(
    val messages: List<ChatMessageUi>,
    val isProForward: Boolean = false
) {
    val message: ChatMessageUi get() = messages.first()
}

data class ChatConversationUiExtras(
    val replyingTo: ChatMessageUi? = null,
    val editingMessage: ChatMessageUi? = null,
    val forwardRequest: ForwardRequest? = null,
    val inChatSearchOpen: Boolean = false,
    val inChatSearchQuery: String = "",
    val inChatSearchResults: List<ChatMessageUi> = emptyList(),
    val isSearchingInChat: Boolean = false,
    val isActiveChatMuted: Boolean = false,
    val chatProfile: ChatProfileInfo? = null,
    val isProfileOpen: Boolean = false,
    val threadComments: ThreadCommentsState? = null,
    val isMembersOpen: Boolean = false,
    val members: List<ChatMemberUi> = emptyList(),
    val isLoadingMembers: Boolean = false
)

data class MessagesUiState(
    val selectedSubTab: MessageSubTab = MessageSubTab.ALL,
    val allChats: List<ChatEntity> = emptyList(),
    val channels: List<ChatEntity> = emptyList(),
    val groups: List<ChatEntity> = emptyList(),
    val bots: List<ChatEntity> = emptyList(),
    val privateChats: List<ChatEntity> = emptyList(),
    val stories: List<ChatStoriesUi> = emptyList(),
    val activeStoryViewer: ActiveStoryViewerState? = null,
    val typingStates: Map<Long, String> = emptyMap(),
    val totalUnread: Int = 0,
    val isLoadingChats: Boolean = false,
    val isSearchOpen: Boolean = false,
    val searchQuery: String = "",
    val searchFilterTab: SearchFilterTab = SearchFilterTab.CHATS,
    val isSearching: Boolean = false,
    val searchResults: GlobalSearchResults = GlobalSearchResults(),
    val activeChat: ChatEntity? = null,
    val activeMessages: List<ChatMessageUi> = emptyList(),
    val isLoadingMessages: Boolean = false,
    val isRecordingVoice: Boolean = false,
    val recordingSeconds: Int = 0,
    val callSession: CallSessionState? = null,
    val botCommands: List<BotCommandUi> = emptyList(),
    val botMenuButton: BotMenuButtonUi? = null,
    val replyKeyboard: List<List<ReplyButtonUi>> = emptyList(),
    val channelRights: ChannelAdminRightsUi = ChannelAdminRightsUi(),
    val linkedChatId: Long = 0L,
    val webAppSession: BotWebAppSession? = null,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val anonymousStoryView: Boolean = false,
    val ghostMode: Boolean = false,
    val doodleWallpaperEnabled: Boolean = true,
    val gradientBubblesEnabled: Boolean = true,
    val chatAnimationsEnabled: Boolean = true,
    val chatFolders: List<ChatFolderUi> = emptyList(),
    val selectedFolderId: Int? = null,
    val selectedFolderChats: List<ChatEntity> = emptyList(),
    val folderChatsMap: Map<Int, List<ChatEntity>> = emptyMap(),
    val savedMessagesChatId: Long? = null,
    val pinnedMessage: ChatMessageUi? = null,
    val recentAttachFiles: List<RecentLocalFileUi> = emptyList(),
    val chatExtras: ChatConversationUiExtras = ChatConversationUiExtras(),
    val snackbarMessage: String? = null
)

private data class ChatBuckets(
    val allChats: List<ChatEntity>,
    val channels: List<ChatEntity>,
    val groups: List<ChatEntity>,
    val bots: List<ChatEntity>,
    val privateChats: List<ChatEntity>,
    val totalUnread: Int
)

private data class ConversationSlice(
    val activeChatId: Long?,
    val messages: List<ChatMessageUi>,
    val isLoadingMessages: Boolean,
    val callSession: CallSessionState?,
    val typingStates: Map<Long, String>,
    val stories: List<ChatStoriesUi>,
    val storyViewer: ActiveStoryViewerState?,
    val pinnedMessage: ChatMessageUi?
)

private data class ChatCapabilitiesSlice(
    val botCommands: List<BotCommandUi>,
    val botMenuButton: BotMenuButtonUi?,
    val replyKeyboard: List<List<ReplyButtonUi>>,
    val channelRights: ChannelAdminRightsUi,
    val linkedChatId: Long,
    val webAppSession: BotWebAppSession?
)

private data class PrefsSlice(
    val themeMode: ThemeMode,
    val anonymousStoryView: Boolean,
    val ghostMode: Boolean,
    val doodleWallpaper: Boolean,
    val gradientBubbles: Boolean,
    val chatAnimations: Boolean
)

private data class LocalUiSlice(
    val subTab: MessageSubTab,
    val isLoadingChats: Boolean,
    val isSearchOpen: Boolean,
    val searchQuery: String,
    val searchFilterTab: SearchFilterTab,
    val isSearching: Boolean,
    val searchResults: GlobalSearchResults,
    val isRecordingVoice: Boolean,
    val recordingSeconds: Int,
    val snackbar: String?
)

private data class SearchUiHolder(
    val open: Boolean,
    val query: String,
    val filterTab: SearchFilterTab,
    val searching: Boolean,
    val results: GlobalSearchResults
)

private data class FolderExtraSlice(
    val folders: List<ChatFolderUi>,
    val selectedFolderId: Int?,
    val folderChatsMap: Map<Int, List<ChatEntity>>,
    val savedMessagesChatId: Long?,
    val recentAttachFiles: List<RecentLocalFileUi>
)

class MessagesViewModel(
    private val messagesRepository: MessagesRepository,
    private val audioPlayerManager: AudioPlayerManager,
    private val sessionStore: SecureSessionStore,
    private val deviceStorageHelper: DeviceStorageHelper
) : ViewModel() {

    private val selectedSubTab = MutableStateFlow(MessageSubTab.ALL)
    private val selectedFolderId = MutableStateFlow<Int?>(null)
    private val recentAttachFiles = MutableStateFlow<List<RecentLocalFileUi>>(emptyList())
    private val isSearchOpen = MutableStateFlow(false)
    private val searchQuery = MutableStateFlow("")
    private val searchFilterTab = MutableStateFlow(SearchFilterTab.CHATS)
    private val isSearching = MutableStateFlow(false)
    private val searchResults = MutableStateFlow(GlobalSearchResults())
    private val isRecordingVoice = MutableStateFlow(false)
    private val recordingSeconds = MutableStateFlow(0)
    private val snackbar = MutableStateFlow<String?>(null)
    private val chatExtras = MutableStateFlow(ChatConversationUiExtras())

    private var searchJob: Job? = null
    private var inChatSearchJob: Job? = null
    private var recordingTickerJob: Job? = null
    private var lastTypingSentMs: Long = 0L

    private var lastAutoRefreshMs: Long = 0L

    init {
        viewModelScope.launch {
            messagesRepository.syncChats(force = false)
            messagesRepository.loadActiveStories()
        }
    }

    fun refreshChatsIfNeeded(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastAutoRefreshMs < 10_000L && uiState.value.allChats.isNotEmpty()) return
        lastAutoRefreshMs = now
        viewModelScope.launch {
            messagesRepository.syncChats(force = force)
            messagesRepository.loadActiveStories()
        }
    }

    private val chatBucketsFlow = combine(
        messagesRepository.allChats,
        messagesRepository.channels,
        messagesRepository.groups,
        messagesRepository.bots,
        messagesRepository.privateChats,
        messagesRepository.totalUnread
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val all = values[0] as List<ChatEntity>
        @Suppress("UNCHECKED_CAST")
        val ch = values[1] as List<ChatEntity>
        @Suppress("UNCHECKED_CAST")
        val gr = values[2] as List<ChatEntity>
        @Suppress("UNCHECKED_CAST")
        val bots = values[3] as List<ChatEntity>
        @Suppress("UNCHECKED_CAST")
        val priv = values[4] as List<ChatEntity>
        val unread = values[5] as Int?
        ChatBuckets(
            allChats = all,
            channels = ch,
            groups = gr,
            bots = bots,
            privateChats = priv,
            totalUnread = unread ?: 0
        )
    }

    private val storiesSliceFlow = combine(
        messagesRepository.stories,
        messagesRepository.activeStoryViewer,
        messagesRepository.pinnedMessage
    ) { stories, viewer, pinned -> Triple(stories, viewer, pinned) }

    private val conversationFlow = combine(
        messagesRepository.openChatId,
        messagesRepository.activeMessages,
        messagesRepository.isLoadingMessages,
        messagesRepository.callSession,
        messagesRepository.typingStates,
        storiesSliceFlow
    ) { values ->
        val chatId = values[0] as Long?
        @Suppress("UNCHECKED_CAST")
        val msgs = values[1] as List<ChatMessageUi>
        val loadingMsgs = values[2] as Boolean
        val call = values[3] as CallSessionState?
        @Suppress("UNCHECKED_CAST")
        val typing = values[4] as Map<Long, String>
        @Suppress("UNCHECKED_CAST")
        val storyTriple = values[5] as Triple<List<ChatStoriesUi>, ActiveStoryViewerState?, ChatMessageUi?>
        ConversationSlice(
            activeChatId = chatId,
            messages = msgs,
            isLoadingMessages = loadingMsgs,
            callSession = call,
            typingStates = typing,
            stories = storyTriple.first,
            storyViewer = storyTriple.second,
            pinnedMessage = storyTriple.third
        )
    }

    private val capabilitiesFlow = combine(
        messagesRepository.botCommands,
        messagesRepository.botMenuButton,
        messagesRepository.activeReplyKeyboard,
        messagesRepository.activeChannelRights,
        messagesRepository.activeLinkedChatId,
        messagesRepository.activeWebAppSession
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        ChatCapabilitiesSlice(
            botCommands = values[0] as List<BotCommandUi>,
            botMenuButton = values[1] as BotMenuButtonUi?,
            replyKeyboard = values[2] as List<List<ReplyButtonUi>>,
            channelRights = values[3] as ChannelAdminRightsUi,
            linkedChatId = values[4] as Long,
            webAppSession = values[5] as BotWebAppSession?
        )
    }

    private val prefsFlow = combine<Any?, PrefsSlice>(
        sessionStore.themeMode,
        sessionStore.anonymousStoryView,
        sessionStore.ghostMode,
        sessionStore.doodleWallpaperEnabled,
        sessionStore.gradientBubblesEnabled,
        sessionStore.chatAnimationsEnabled
    ) { values ->
        PrefsSlice(
            themeMode = values[0] as ThemeMode,
            anonymousStoryView = values[1] as Boolean,
            ghostMode = values[2] as Boolean,
            doodleWallpaper = values[3] as Boolean,
            gradientBubbles = values[4] as Boolean,
            chatAnimations = values[5] as Boolean
        )
    }

    private val folderExtraFlow = combine(
        messagesRepository.chatFolders,
        selectedFolderId,
        messagesRepository.folderChatsMap,
        messagesRepository.savedMessagesChatId,
        recentAttachFiles
    ) { folders, selId, fMap, savedId, recentFiles ->
        FolderExtraSlice(folders, selId, fMap, savedId, recentFiles)
    }

    private val searchSliceFlow = combine(
        isSearchOpen,
        searchQuery,
        searchFilterTab,
        isSearching,
        searchResults
    ) { open, q, filterTab, searching, res ->
        SearchUiHolder(open, q, filterTab, searching, res)
    }

    private val localUiFlow = combine(
        selectedSubTab,
        messagesRepository.isLoadingChats,
        searchSliceFlow,
        isRecordingVoice,
        recordingSeconds,
        snackbar
    ) { values ->
        val tab = values[0] as MessageSubTab
        val loading = values[1] as Boolean
        val srch = values[2] as SearchUiHolder
        val rec = values[3] as Boolean
        val recSec = values[4] as Int
        val msg = values[5] as String?
        LocalUiSlice(
            subTab = tab,
            isLoadingChats = loading,
            isSearchOpen = srch.open,
            searchQuery = srch.query,
            searchFilterTab = srch.filterTab,
            isSearching = srch.searching,
            searchResults = srch.results,
            isRecordingVoice = rec,
            recordingSeconds = recSec,
            snackbar = msg
        )
    }

    private val metaFlow = combine(
        capabilitiesFlow,
        prefsFlow,
        chatExtras,
        folderExtraFlow
    ) { caps, prefs, extras, folderSlice ->
        QuadMeta(caps, prefs, extras, folderSlice)
    }

    private data class QuadMeta(
        val caps: ChatCapabilitiesSlice,
        val prefs: PrefsSlice,
        val extras: ChatConversationUiExtras,
        val folderSlice: FolderExtraSlice
    )

    val uiState: StateFlow<MessagesUiState> = combine(
        chatBucketsFlow,
        conversationFlow,
        localUiFlow,
        metaFlow
    ) { buckets, conv, local, meta ->
        val caps = meta.caps
        val prefs = meta.prefs
        val extras = meta.extras
        val folderSlice = meta.folderSlice
        val activeChat = conv.activeChatId?.let { id ->
            buckets.allChats.firstOrNull { it.chatId == id }
                ?: folderSlice.selectedFolderId?.let { fid ->
                    folderSlice.folderChatsMap[fid]?.firstOrNull { it.chatId == id }
                }
                ?: (local.searchResults.myChats + local.searchResults.publicChats)
                    .firstOrNull { it.chatId == id }
        }
        MessagesUiState(
            selectedSubTab = local.subTab,
            allChats = buckets.allChats,
            channels = buckets.channels,
            groups = buckets.groups,
            bots = buckets.bots,
            privateChats = buckets.privateChats,
            stories = conv.stories,
            activeStoryViewer = conv.storyViewer,
            typingStates = conv.typingStates,
            totalUnread = buckets.totalUnread,
            isLoadingChats = local.isLoadingChats,
            isSearchOpen = local.isSearchOpen,
            searchQuery = local.searchQuery,
            searchFilterTab = local.searchFilterTab,
            isSearching = local.isSearching,
            searchResults = local.searchResults,
            activeChat = activeChat,
            activeMessages = conv.messages,
            isLoadingMessages = conv.isLoadingMessages,
            isRecordingVoice = local.isRecordingVoice,
            recordingSeconds = local.recordingSeconds,
            callSession = conv.callSession,
            botCommands = caps.botCommands,
            botMenuButton = caps.botMenuButton,
            replyKeyboard = caps.replyKeyboard,
            channelRights = caps.channelRights,
            linkedChatId = caps.linkedChatId,
            webAppSession = caps.webAppSession,
            themeMode = prefs.themeMode,
            anonymousStoryView = prefs.anonymousStoryView,
            ghostMode = prefs.ghostMode,
            doodleWallpaperEnabled = prefs.doodleWallpaper,
            gradientBubblesEnabled = prefs.gradientBubbles,
            chatAnimationsEnabled = prefs.chatAnimations,
            chatFolders = folderSlice.folders,
            selectedFolderId = folderSlice.selectedFolderId,
            selectedFolderChats = folderSlice.selectedFolderId?.let { folderSlice.folderChatsMap[it].orEmpty() }.orEmpty(),
            folderChatsMap = folderSlice.folderChatsMap,
            savedMessagesChatId = folderSlice.savedMessagesChatId,
            pinnedMessage = conv.pinnedMessage,
            recentAttachFiles = folderSlice.recentAttachFiles,
            chatExtras = extras,
            snackbarMessage = local.snackbar
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MessagesUiState())

    fun selectSubTab(tab: MessageSubTab) {
        selectedFolderId.value = null
        selectedSubTab.value = tab
    }

    fun selectCustomFolder(folderId: Int?) {
        selectedFolderId.value = folderId
        if (folderId != null) {
            viewModelScope.launch { messagesRepository.loadChatsForFolder(folderId) }
        }
    }

    fun loadFolderChats(folderId: Int) {
        viewModelScope.launch { messagesRepository.loadChatsForFolder(folderId) }
    }

    fun refreshRecentAttachFiles() {
        viewModelScope.launch {
            recentAttachFiles.value = messagesRepository.getRecentFilesForAttach()
        }
    }

    fun sendLocalAttachFile(chatId: Long, fileItem: RecentLocalFileUi) {
        viewModelScope.launch {
            val localPath = fileItem.path?.takeIf { File(it).exists() }
                ?: fileItem.cloudFile?.telegramFileId?.takeIf { it > 0 }?.let { fid ->
                    messagesRepository.downloadMessageFile(fid).getOrNull()?.absolutePath
                }
            if (localPath != null) {
                messagesRepository.sendLocalFilePath(chatId, localPath, fileItem.name)
                    .onSuccess { snackbar.value = "Sent ${fileItem.name}" }
                    .onFailure { snackbar.value = it.message ?: "Failed to send file" }
            } else {
                snackbar.value = "File is not cached on device yet"
            }
        }
    }

    fun sendPoll(
        chatId: Long,
        question: String,
        description: String,
        options: List<String>,
        showWhoVoted: Boolean
    ) {
        viewModelScope.launch {
            messagesRepository.sendPoll(
                chatId = chatId,
                question = question,
                description = description,
                options = options,
                isAnonymous = !showWhoVoted
            )
                .onSuccess { snackbar.value = "Poll created" }
                .onFailure { snackbar.value = it.message ?: "Failed to create poll" }
        }
    }

    fun votePoll(
        chatId: Long,
        messageId: Long,
        optionIndex: Int,
        currentOptions: List<PollOptionUi>,
        allowsMultiple: Boolean
    ) {
        viewModelScope.launch {
            val nextSelected = if (allowsMultiple) {
                val chosen = currentOptions.filter { it.isChosen }.map { it.index }.toMutableSet()
                if (!chosen.add(optionIndex)) chosen.remove(optionIndex)
                chosen.toIntArray()
            } else {
                val alreadyChosen = currentOptions.firstOrNull { it.index == optionIndex }?.isChosen == true
                if (alreadyChosen) intArrayOf() else intArrayOf(optionIndex)
            }
            messagesRepository.votePoll(chatId, messageId, nextSelected)
                .onFailure { snackbar.value = it.message ?: "Could not submit vote" }
        }
    }

    fun sendFormattedArticle(chatId: Long, title: String, markdownBody: String) {
        viewModelScope.launch {
            messagesRepository.sendFormattedArticle(chatId, title, markdownBody)
                .onFailure { snackbar.value = it.message ?: "Failed to send article" }
        }
    }

    fun playChatAudio(msg: ChatMessageUi, openFullScreen: Boolean = false) {
        val currentPlayback = audioPlayerManager.state.value
        val isSameTrack = currentPlayback.activeFile?.telegramChatId == msg.chatId &&
            currentPlayback.activeFile?.telegramMessageId == msg.id
        if (isSameTrack && currentPlayback.errorMessage == null && currentPlayback.activeTrack != null) {
            if (openFullScreen) {
                if (!currentPlayback.isPlaying && !currentPlayback.isBuffering) {
                    audioPlayerManager.togglePlayPause()
                }
                audioPlayerManager.openFullScreen()
            } else {
                audioPlayerManager.togglePlayPause()
            }
            return
        }
        val audioMsgs = uiState.value.activeMessages.filter { it.mediaType == MessageMediaType.AUDIO }
            .ifEmpty { listOf(msg) }
        val tracks = audioMsgs.map { m ->
            AudioTrackItem(
                cloudFile = messagesRepository.toCloudFileEntity(m),
                title = m.audioTitle.ifBlank { m.fileName.substringBeforeLast(".") },
                artist = m.audioPerformer.ifBlank { m.senderName },
                coverPath = m.audioCoverPath ?: m.thumbnailPath,
                lyrics = m.audioLyrics.ifBlank { m.text },
                localUri = m.localPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }?.let { Uri.fromFile(it) },
                tdFileId = m.tdFileId
            )
        }
        val idx = audioMsgs.indexOfFirst { it.id == msg.id }.coerceAtLeast(0)
        audioPlayerManager.playTrackQueue(tracks, idx, openFullScreen = openFullScreen)
    }

    fun addChatAudioToPlaylist(msg: ChatMessageUi) {
        val cloudFile = messagesRepository.toCloudFileEntity(msg)
        val alreadyQueued = audioPlayerManager.state.value.queue.any { it.cloudFile.id == cloudFile.id }
        if (alreadyQueued) {
            snackbar.value = "Already in Music Playlist"
            return
        }
        val track = AudioTrackItem(
            cloudFile = cloudFile,
            title = msg.audioTitle.ifBlank { msg.fileName.substringBeforeLast(".") },
            artist = msg.audioPerformer.ifBlank { msg.senderName },
            coverPath = msg.audioCoverPath ?: msg.thumbnailPath,
            lyrics = msg.audioLyrics.ifBlank { msg.text },
            localUri = msg.localPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }?.let { Uri.fromFile(it) },
            tdFileId = msg.tdFileId
        )
        audioPlayerManager.addTracksToQueue(listOf(track), playAddedIfEmpty = false)
        snackbar.value = "Added \"${track.title}\" to Music Playlist"
    }

    fun cycleVoicePlaybackSpeed() {
        audioPlayerManager.cyclePlaybackSpeed()
    }

    fun openFullScreenAudio() {
        audioPlayerManager.openFullScreen()
    }

    fun findMusicInChat(chatId: Long) {
        sendTextMessage(chatId, "/music")
    }

    fun toggleDayNightMode() {
        val next = if (sessionStore.themeMode.value == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
        sessionStore.setThemeMode(next)
        snackbar.value = if (next == ThemeMode.DARK) "Night Mode enabled" else "Day Mode enabled"
    }

    fun toggleAnonymousStoryView() {
        val next = !sessionStore.anonymousStoryView.value
        sessionStore.setAnonymousStoryView(next)
        snackbar.value = if (next) "View Stories Anonymously ON" else "View Stories Anonymously OFF"
    }

    fun toggleGhostMode() {
        val next = !sessionStore.ghostMode.value
        sessionStore.setGhostMode(next)
        snackbar.value = if (next) "Ghost Mode ON (read receipts suppressed)" else "Ghost Mode OFF"
    }

    fun openSavedMessages() {
        viewModelScope.launch {
            messagesRepository.openSavedMessagesChat()
                .onSuccess { chatId -> openChat(chatId) }
                .onFailure { snackbar.value = it.message ?: "Could not open Saved Messages" }
        }
    }

    fun togglePinChat(chatId: Long, currentlyPinned: Boolean) {
        viewModelScope.launch {
            messagesRepository.togglePinChat(chatId, !currentlyPinned)
                .onSuccess { snackbar.value = if (!currentlyPinned) "Chat pinned to top" else "Chat unpinned" }
                .onFailure { snackbar.value = it.message ?: "Unable to update pin" }
        }
    }

    fun openStory(chatStories: ChatStoriesUi) {
        viewModelScope.launch {
            messagesRepository.openStory(chatStories, index = 0)
        }
    }

    fun nextStory() {
        val viewer = uiState.value.activeStoryViewer ?: return
        val nextIdx = viewer.currentIndex + 1
        if (nextIdx < viewer.chatStories.stories.size) {
            viewModelScope.launch {
                messagesRepository.openStory(viewer.chatStories, nextIdx)
            }
        } else {
            val all = uiState.value.stories
            val chatIdx = all.indexOfFirst { it.posterChatId == viewer.chatStories.posterChatId }
            val nextUser = all.getOrNull(chatIdx + 1)
            if (nextUser != null) {
                viewModelScope.launch {
                    messagesRepository.openStory(nextUser, 0)
                }
            } else {
                messagesRepository.closeStoryViewer()
            }
        }
    }

    fun previousStory() {
        val viewer = uiState.value.activeStoryViewer ?: return
        val prevIdx = viewer.currentIndex - 1
        if (prevIdx >= 0) {
            viewModelScope.launch {
                messagesRepository.openStory(viewer.chatStories, prevIdx)
            }
        } else {
            val all = uiState.value.stories
            val chatIdx = all.indexOfFirst { it.posterChatId == viewer.chatStories.posterChatId }
            val prevUser = all.getOrNull(chatIdx - 1)
            if (prevUser != null) {
                viewModelScope.launch {
                    messagesRepository.openStory(prevUser, 0)
                }
            }
        }
    }

    fun closeStoryViewer() {
        messagesRepository.closeStoryViewer()
    }

    fun openGlobalSearch() {
        isSearchOpen.value = true
    }

    fun closeGlobalSearch() {
        isSearchOpen.value = false
        searchQuery.value = ""
        searchFilterTab.value = SearchFilterTab.CHATS
        searchResults.value = GlobalSearchResults()
    }

    fun selectSearchFilterTab(tab: SearchFilterTab) {
        searchFilterTab.value = tab
        val q = searchQuery.value
        if (q.isNotBlank()) {
            updateSearchQuery(q)
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
        searchJob?.cancel()
        if (query.isBlank()) {
            isSearching.value = false
            searchResults.value = GlobalSearchResults()
            return
        }
        val activeTab = searchFilterTab.value
        searchJob = viewModelScope.launch {
            isSearching.value = true
            delay(250L)
            searchResults.value = messagesRepository.searchGlobal(query, activeTab)
            isSearching.value = false
        }
    }

    fun openChat(chatId: Long) {
        isSearchOpen.value = false
        chatExtras.value = ChatConversationUiExtras()
        viewModelScope.launch {
            messagesRepository.openChat(chatId)
            val muted = messagesRepository.isChatMuted(chatId)
            chatExtras.update { it.copy(isActiveChatMuted = muted) }
        }
    }

    fun closeChat() {
        cancelVoiceRecording()
        chatExtras.value = ChatConversationUiExtras()
        messagesRepository.closeChat()
    }

    fun loadOlderMessages() {
        val chatId = messagesRepository.openChatId.value ?: return
        viewModelScope.launch {
            messagesRepository.loadOlderMessages(chatId)
        }
    }

    fun onDraftChanged(chatId: Long, text: String) {
        val now = System.currentTimeMillis()
        if (text.isNotBlank() && now - lastTypingSentMs > 3_500L) {
            lastTypingSentMs = now
            viewModelScope.launch {
                messagesRepository.sendChatAction(chatId, TdApi.ChatActionTyping())
            }
        } else if (text.isBlank()) {
            lastTypingSentMs = 0L
            viewModelScope.launch {
                messagesRepository.sendChatAction(chatId, TdApi.ChatActionCancel())
            }
        }
    }

    fun startReply(msg: ChatMessageUi) {
        chatExtras.update { it.copy(replyingTo = msg, editingMessage = null) }
    }

    fun cancelReply() {
        chatExtras.update { it.copy(replyingTo = null) }
    }

    fun startEdit(msg: ChatMessageUi) {
        chatExtras.update { it.copy(editingMessage = msg, replyingTo = null) }
    }

    fun cancelEdit() {
        chatExtras.update { it.copy(editingMessage = null) }
    }

    fun sendTextMessage(chatId: Long, text: String) {
        if (text.isBlank()) return
        val editing = chatExtras.value.editingMessage
        val replyToId = chatExtras.value.replyingTo?.id ?: 0L
        chatExtras.update { it.copy(replyingTo = null, editingMessage = null) }

        viewModelScope.launch {
            if (editing != null) {
                messagesRepository.editTextMessage(chatId, editing.id, text)
                    .onFailure { snackbar.value = it.message ?: "Failed to edit message" }
            } else {
                messagesRepository.sendTextMessage(chatId, text, replyToId)
                    .onFailure { snackbar.value = it.message ?: "Failed to send message" }
            }
        }
    }

    fun toggleReaction(chatId: Long, messageId: Long, emoji: String) {
        viewModelScope.launch {
            messagesRepository.toggleReaction(chatId, messageId, emoji)
                .onFailure { snackbar.value = it.message ?: "Reaction failed" }
        }
    }

    fun openChannelComments(chatId: Long, post: ChatMessageUi) {
        chatExtras.update {
            it.copy(threadComments = ThreadCommentsState(parentMessage = post, isLoading = true))
        }
        viewModelScope.launch {
            messagesRepository.loadChannelThreadComments(chatId, post)
                .onSuccess { loaded ->
                    chatExtras.update { cur ->
                        if (cur.threadComments != null) cur.copy(threadComments = loaded) else cur
                    }
                }
                .onFailure { err ->
                    chatExtras.update { cur ->
                        cur.copy(
                            threadComments = cur.threadComments?.copy(
                                isLoading = false,
                                error = err.message ?: "Comments unavailable"
                            )
                        )
                    }
                }
        }
    }

    fun closeChannelComments() {
        chatExtras.update { it.copy(threadComments = null) }
    }

    fun sendChannelComment(chatId: Long, text: String) {
        val state = chatExtras.value.threadComments ?: return
        viewModelScope.launch {
            messagesRepository.sendThreadReply(chatId, state.threadId, state.parentMessage.id, text)
                .onSuccess { sent ->
                    chatExtras.update { cur ->
                        val tc = cur.threadComments ?: return@update cur
                        cur.copy(threadComments = tc.copy(comments = tc.comments + sent))
                    }
                }
                .onFailure { snackbar.value = it.message ?: "Could not post comment" }
        }
    }

    fun openGroupMembers(chat: ChatEntity) {
        chatExtras.update { it.copy(isMembersOpen = true, isLoadingMembers = true) }
        viewModelScope.launch {
            messagesRepository.loadChatMembers(chat)
                .onSuccess { members ->
                    chatExtras.update { it.copy(members = members, isLoadingMembers = false) }
                }
                .onFailure { err ->
                    chatExtras.update { it.copy(isLoadingMembers = false) }
                    snackbar.value = err.message ?: "Could not load members"
                }
        }
    }

    fun closeGroupMembers() {
        chatExtras.update { it.copy(isMembersOpen = false) }
    }

    fun restrictOrBanMember(chat: ChatEntity, userId: Long, restrictOnly: Boolean, restore: Boolean) {
        viewModelScope.launch {
            messagesRepository.restrictOrBanMember(chat.chatId, userId, restrictOnly, restore)
                .onSuccess {
                    snackbar.value = when {
                        restore -> "Member permissions restored"
                        restrictOnly -> "Member muted in group"
                        else -> "Member banned from group"
                    }
                    openGroupMembers(chat)
                }
                .onFailure { snackbar.value = it.message ?: "Action not permitted" }
        }
    }

    fun clickInlineButton(chat: ChatEntity, messageId: Long, btn: InlineButtonUi) {
        viewModelScope.launch {
            messagesRepository.clickInlineButton(chat, messageId, btn)
                .onSuccess { feedback ->
                    if (!feedback.isNullOrBlank()) snackbar.value = feedback
                }
                .onFailure { snackbar.value = it.message ?: "Button action failed" }
        }
    }

    fun clickReplyButton(chat: ChatEntity, btn: ReplyButtonUi) {
        if (btn.webAppUrl.isNotBlank()) {
            openBotMenuWebApp(chat, btn.webAppUrl, btn.text)
        } else if (btn.text.isNotBlank()) {
            sendTextMessage(chat.chatId, btn.text)
        }
    }

    fun openBotMenuWebApp(chat: ChatEntity, url: String, title: String) {
        viewModelScope.launch {
            messagesRepository.openBotWebApp(chat, url, title)
                .onFailure { snackbar.value = it.message ?: "Could not open Web App" }
        }
    }

    fun closeWebApp() {
        messagesRepository.closeWebApp()
    }

    fun sendLocation(chatId: Long, latitude: Double, longitude: Double) {
        viewModelScope.launch {
            messagesRepository.sendLocation(chatId, latitude, longitude)
                .onFailure { snackbar.value = it.message ?: "Failed to send location" }
        }
    }

    fun sendContact(chatId: Long, phone: String, firstName: String, lastName: String) {
        viewModelScope.launch {
            messagesRepository.sendContact(chatId, phone, firstName, lastName)
                .onFailure { snackbar.value = it.message ?: "Failed to send contact" }
        }
    }

    fun sendEditedImage(chatId: Long, file: File, asSticker: Boolean) {
        viewModelScope.launch {
            messagesRepository.sendEditedImage(chatId, file, asSticker)
                .onSuccess { snackbar.value = if (asSticker) "Sticker sent" else "Edited photo sent" }
                .onFailure { snackbar.value = it.message ?: "Could not send edited image" }
        }
    }

    fun savePhotoToGallery(file: File, displayName: String) {
        viewModelScope.launch {
            runCatching {
                deviceStorageHelper.exportImageFileToGallery(file, displayName)
            }.onSuccess {
                snackbar.value = "Saved to Gallery (Pictures/KDrive)"
            }.onFailure {
                snackbar.value = it.message ?: "Failed to save to Gallery"
            }
        }
    }

    fun deleteMessage(chatId: Long, msg: ChatMessageUi) {
        deleteMessages(chatId, listOf(msg))
    }

    fun deleteMessages(chatId: Long, msgs: List<ChatMessageUi>) {
        if (msgs.isEmpty()) return
        val ids = msgs.map { it.id }.toLongArray()
        viewModelScope.launch {
            messagesRepository.deleteMessages(chatId, ids, revokeForAll = true)
                .onSuccess {
                    snackbar.value = if (msgs.size == 1) "Message deleted" else "${msgs.size} messages deleted"
                }
                .onFailure { snackbar.value = it.message ?: "Unable to delete message(s)" }
        }
    }

    fun pinMessage(chatId: Long, msg: ChatMessageUi) {
        viewModelScope.launch {
            messagesRepository.pinMessage(chatId, msg.id)
                .onSuccess { snackbar.value = "Message pinned" }
                .onFailure { snackbar.value = it.message ?: "Unable to pin message" }
        }
    }

    fun unpinChatMessage(chatId: Long, messageId: Long) {
        viewModelScope.launch {
            messagesRepository.unpinMessage(chatId, messageId)
                .onSuccess { snackbar.value = "Message unpinned" }
                .onFailure { snackbar.value = it.message ?: "Unable to unpin message" }
        }
    }

    fun copyMessageLink(chat: ChatEntity, msg: ChatMessageUi, onLinkReady: (String) -> Unit) {
        viewModelScope.launch {
            messagesRepository.getMessageLink(chat.chatId, msg.id, chat)
                .onSuccess { link ->
                    onLinkReady(link)
                    snackbar.value = "Link copied to clipboard"
                }
                .onFailure { snackbar.value = it.message ?: "Could not copy link" }
        }
    }

    fun requestForward(msg: ChatMessageUi, isProForward: Boolean) {
        requestForwardMessages(listOf(msg), isProForward)
    }

    fun requestForwardMessages(msgs: List<ChatMessageUi>, isProForward: Boolean = false) {
        if (msgs.isEmpty()) return
        chatExtras.update { it.copy(forwardRequest = ForwardRequest(msgs, isProForward)) }
    }

    fun dismissForwardPicker() {
        chatExtras.update { it.copy(forwardRequest = null) }
    }

    fun executeForward(
        targetChatIds: List<Long>,
        includeText: Boolean = true,
        includeQuote: Boolean = true
    ) {
        val req = chatExtras.value.forwardRequest ?: return
        if (targetChatIds.isEmpty()) return
        chatExtras.update { it.copy(forwardRequest = null) }
        val sortedIds = req.messages.sortedBy { it.dateSec }.map { it.id }.toLongArray()
        val fromChatId = req.message.chatId
        val hideSenderAndProForward = !includeQuote
        val removeCaption = !includeText

        viewModelScope.launch {
            var successCount = 0
            var lastError: Throwable? = null
            targetChatIds.distinct().forEach { rawTargetId ->
                val resolvedTargetId = if (rawTargetId == SAVED_MESSAGES_SENTINEL_ID) {
                    messagesRepository.openSavedMessagesChat().getOrNull() ?: rawTargetId
                } else {
                    rawTargetId
                }
                if (resolvedTargetId != SAVED_MESSAGES_SENTINEL_ID) {
                    val result = messagesRepository.forwardMessages(
                        targetChatId = resolvedTargetId,
                        fromChatId = fromChatId,
                        messageIds = sortedIds,
                        hideSenderAndProForward = hideSenderAndProForward,
                        removeCaption = removeCaption
                    )
                    result.onSuccess { successCount++ }.onFailure { lastError = it }
                }
            }
            snackbar.value = when {
                successCount > 0 && targetChatIds.size > 1 ->
                    "Forwarded to $successCount chats"
                successCount > 0 && hideSenderAndProForward ->
                    "Forwarded without sender attribution"
                successCount > 0 ->
                    if (sortedIds.size > 1) "${sortedIds.size} messages forwarded" else "Message forwarded"
                else -> lastError?.message ?: "Forward failed"
            }
        }
    }

    fun saveMessageToSaved(chatId: Long, msg: ChatMessageUi) {
        viewModelScope.launch {
            messagesRepository.saveMessageToSavedMessages(chatId, msg.id)
                .onSuccess { snackbar.value = "Saved to Saved Messages" }
                .onFailure { snackbar.value = it.message ?: "Could not save message" }
        }
    }

    fun openInChatSearch() {
        chatExtras.update { it.copy(inChatSearchOpen = true) }
    }

    fun closeInChatSearch() {
        inChatSearchJob?.cancel()
        chatExtras.update {
            it.copy(
                inChatSearchOpen = false,
                inChatSearchQuery = "",
                inChatSearchResults = emptyList(),
                isSearchingInChat = false
            )
        }
    }

    fun updateInChatSearchQuery(chatId: Long, query: String) {
        chatExtras.update { it.copy(inChatSearchQuery = query) }
        inChatSearchJob?.cancel()
        if (query.isBlank()) {
            chatExtras.update { it.copy(inChatSearchResults = emptyList(), isSearchingInChat = false) }
            return
        }
        inChatSearchJob = viewModelScope.launch {
            chatExtras.update { it.copy(isSearchingInChat = true) }
            delay(250L)
            val hits = messagesRepository.searchMessagesInChat(chatId, query)
            chatExtras.update { it.copy(inChatSearchResults = hits, isSearchingInChat = false) }
        }
    }

    fun toggleMuteChat(chatId: Long) {
        val nextMute = !chatExtras.value.isActiveChatMuted
        viewModelScope.launch {
            messagesRepository.setChatMuted(chatId, nextMute)
                .onSuccess { muted ->
                    chatExtras.update {
                        it.copy(
                            isActiveChatMuted = muted,
                            chatProfile = it.chatProfile?.copy(isMuted = muted)
                        )
                    }
                    snackbar.value = if (muted) "Notifications muted" else "Notifications unmuted"
                }
                .onFailure { snackbar.value = it.message ?: "Could not change mute status" }
        }
    }

    fun reportChat(chatId: Long, reason: String) {
        viewModelScope.launch {
            messagesRepository.reportChat(chatId, reason)
                .onSuccess { snackbar.value = "Report submitted" }
                .onFailure { snackbar.value = it.message ?: "Unable to submit report" }
        }
    }

    fun leaveChat(chatId: Long) {
        viewModelScope.launch {
            chatExtras.value = ChatConversationUiExtras()
            messagesRepository.leaveChat(chatId)
                .onSuccess { snackbar.value = "Left chat" }
                .onFailure { snackbar.value = it.message ?: "Unable to leave chat" }
        }
    }

    fun openChatProfile(chat: ChatEntity) {
        chatExtras.update {
            it.copy(
                isProfileOpen = true,
                chatProfile = ChatProfileInfo(
                    chat = chat,
                    isMuted = it.isActiveChatMuted,
                    isLoadingContent = true
                )
            )
        }
        viewModelScope.launch {
            val loaded = messagesRepository.loadChatProfile(chat)
            chatExtras.update {
                if (it.isProfileOpen) it.copy(chatProfile = loaded, isActiveChatMuted = loaded.isMuted) else it
            }
        }
    }

    fun closeChatProfile() {
        chatExtras.update { it.copy(isProfileOpen = false) }
    }

    fun sendAttachments(chatId: Long, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            uris.forEach { uri ->
                messagesRepository.sendAttachmentUri(chatId, uri)
                    .onFailure { snackbar.value = it.message ?: "Failed to send attachment" }
            }
        }
    }

    fun startVoiceRecording(chatId: Long) {
        if (isRecordingVoice.value) return
        val started = messagesRepository.voiceRecorder.startRecording()
        if (!started) {
            snackbar.value = "Could not start voice recording"
            return
        }
        isRecordingVoice.value = true
        recordingSeconds.value = 0
        recordingTickerJob?.cancel()
        recordingTickerJob = viewModelScope.launch {
            messagesRepository.sendChatAction(chatId, TdApi.ChatActionRecordingVoiceNote())
            while (isRecordingVoice.value) {
                delay(1_000L)
                recordingSeconds.value = recordingSeconds.value + 1
            }
        }
    }

    fun stopAndSendVoiceRecording(chatId: Long) {
        if (!isRecordingVoice.value) return
        isRecordingVoice.value = false
        recordingTickerJob?.cancel()
        recordingSeconds.value = 0
        val recorded = messagesRepository.voiceRecorder.stopRecording()
        viewModelScope.launch {
            messagesRepository.sendChatAction(chatId, TdApi.ChatActionCancel())
            if (recorded != null) {
                messagesRepository.sendVoiceNote(chatId, recorded.file, recorded.durationSec)
                    .onFailure { snackbar.value = it.message ?: "Failed to send voice note" }
            }
        }
    }

    fun cancelVoiceRecording() {
        if (!isRecordingVoice.value) return
        isRecordingVoice.value = false
        recordingTickerJob?.cancel()
        recordingSeconds.value = 0
        messagesRepository.voiceRecorder.cancelRecording()
    }

    fun playVoiceNote(msg: ChatMessageUi) {
        val currentPlayback = audioPlayerManager.state.value
        val isSameVoice = currentPlayback.activeFile?.telegramChatId == msg.chatId &&
            currentPlayback.activeFile?.telegramMessageId == msg.id
        if (isSameVoice && currentPlayback.errorMessage == null && currentPlayback.activeTrack != null) {
            audioPlayerManager.togglePlayPause()
            return
        }
        val localUri = msg.localPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }?.let(Uri::fromFile)
        val track = AudioTrackItem(
            cloudFile = messagesRepository.toCloudFileEntity(msg),
            title = "Voice Message (${msg.senderName})",
            artist = "${msg.durationSec}s",
            localUri = localUri,
            tdFileId = msg.tdFileId
        )
        audioPlayerManager.playTrackQueue(listOf(track), 0, openFullScreen = false)
    }

    fun openMessageMediaOrFile(msg: ChatMessageUi, onPreviewFile: (CloudFileEntity) -> Unit) {
        onPreviewFile(messagesRepository.toCloudFileEntity(msg))
    }

    suspend fun resolveMessageImageFile(fileId: Int, existingPath: String?): File? {
        existingPath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }?.let { return it }
        if (fileId <= 0) return null
        return messagesRepository.downloadMessageFile(fileId).getOrNull()
    }

    fun startCall(chat: ChatEntity, isVideo: Boolean) {
        viewModelScope.launch {
            messagesRepository.startCall(chat, isVideo)
        }
    }

    fun acceptIncomingCall(callId: Int) {
        viewModelScope.launch {
            messagesRepository.acceptIncomingCall(callId)
        }
    }

    fun endCall() {
        viewModelScope.launch {
            messagesRepository.endCall()
        }
    }

    fun dismissCallOverlay() {
        messagesRepository.dismissCallOverlay()
    }

    fun openSystemDialer(phoneNumber: String) {
        if (!messagesRepository.openSystemDialer(phoneNumber)) {
            snackbar.value = "Phone number not available for this user"
        }
    }

    fun clearSnackbar() {
        snackbar.value = null
    }
}
