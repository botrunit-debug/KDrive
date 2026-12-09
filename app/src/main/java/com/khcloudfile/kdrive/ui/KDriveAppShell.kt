package com.khcloudfile.kdrive.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.khcloudfile.kdrive.core.KDriveStrings
import com.khcloudfile.kdrive.core.LocalKDriveStrings
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.telegram.ChatMessageUi
import com.khcloudfile.kdrive.data.telegram.MessageMediaType
import com.khcloudfile.kdrive.di.KDriveContainer
import com.khcloudfile.kdrive.ui.files.FilesScreen
import com.khcloudfile.kdrive.ui.files.FilesViewModel
import com.khcloudfile.kdrive.ui.home.HomeScreen
import com.khcloudfile.kdrive.ui.home.HomeViewModel
import com.khcloudfile.kdrive.ui.messages.CallOverlayScreen
import com.khcloudfile.kdrive.ui.messages.ChatConversationScreen
import com.khcloudfile.kdrive.ui.messages.ChatProfileOverlay
import com.khcloudfile.kdrive.ui.messages.MessagesScreen
import com.khcloudfile.kdrive.ui.messages.MessagesViewModel
import com.khcloudfile.kdrive.ui.messages.StoryViewerOverlay
import com.khcloudfile.kdrive.ui.navigation.KDriveRoute
import com.khcloudfile.kdrive.ui.preview.FullScreenMediaViewer
import com.khcloudfile.kdrive.ui.preview.FullScreenMusicPlayerOverlay
import com.khcloudfile.kdrive.ui.preview.MiniAudioPlayerBar
import com.khcloudfile.kdrive.ui.preview.PhotoViewerItem
import com.khcloudfile.kdrive.ui.preview.PreviewHostScreen
import com.khcloudfile.kdrive.ui.settings.SettingsScreen
import com.khcloudfile.kdrive.ui.settings.SettingsViewModel
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import com.khcloudfile.kdrive.ui.transfers.TransfersScreen
import com.khcloudfile.kdrive.ui.transfers.TransfersViewModel

private enum class TopLevelTab(
    val route: KDriveRoute,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(KDriveRoute.Home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    FILES(KDriveRoute.Files(), Icons.Rounded.Folder, Icons.Outlined.Folder, "nav_files"),
    MESSAGES(KDriveRoute.Messages, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_messages"),
    TRANSFERS(KDriveRoute.Transfers, Icons.Rounded.SwapVert, Icons.Outlined.SwapVert, "nav_transfers"),
    SETTINGS(KDriveRoute.Settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings");

    fun label(strings: KDriveStrings): String = when (this) {
        HOME -> strings.navHome
        FILES -> strings.navFiles
        MESSAGES -> strings.navMessages
        TRANSFERS -> strings.navTransfers
        SETTINGS -> strings.navSettings
    }
}

@Composable
fun KDriveAppShell(
    container: KDriveContainer,
    homeViewModel: HomeViewModel,
    filesViewModel: FilesViewModel,
    messagesViewModel: MessagesViewModel,
    transfersViewModel: TransfersViewModel,
    settingsViewModel: SettingsViewModel
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val filesState by filesViewModel.uiState.collectAsStateWithLifecycle()
    val messagesState by messagesViewModel.uiState.collectAsStateWithLifecycle()
    val transfersState by transfersViewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val audioState by container.audioPlayerManager.state.collectAsStateWithLifecycle()

    var previewFile by remember { mutableStateOf<CloudFileEntity?>(null) }
    var photoViewerSession by remember { mutableStateOf<Pair<List<PhotoViewerItem>, Int>?>(null) }
    var scrollToChatMessageId by remember { mutableStateOf<Long?>(null) }

    fun openChatPhotoViewer(clicked: ChatMessageUi, sourceList: List<ChatMessageUi>) {
        val photos = sourceList.filter { it.mediaType == MessageMediaType.PHOTO }
            .ifEmpty { listOf(clicked) }
            .sortedBy { it.dateSec }
        val viewerItems = photos.map { m ->
            PhotoViewerItem(
                id = "${m.chatId}_${m.id}",
                messageId = m.id,
                chatId = m.chatId,
                senderName = m.senderName.ifBlank { messagesState.activeChat?.title ?: "Photo" },
                dateMillis = m.dateSec * 1000L,
                caption = m.text,
                fileName = m.fileName.ifBlank { "photo_${m.id}.jpg" },
                mimeType = m.mimeType.ifBlank { "image/jpeg" },
                localPath = m.localPath,
                tdFileId = m.tdFileId
            )
        }
        val startIndex = viewerItems.indexOfFirst { it.messageId == clicked.id }.coerceAtLeast(0)
        photoViewerSession = viewerItems to startIndex
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(filesState.statusBanner) {
        filesState.statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            filesViewModel.clearBanner()
        }
    }

    LaunchedEffect(messagesState.snackbarMessage) {
        messagesState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            messagesViewModel.clearSnackbar()
        }
    }

    LaunchedEffect(transfersState.snackbarMessage) {
        transfersState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            transfersViewModel.clearSnackbar()
        }
    }

    LaunchedEffect(settingsState.statusMessage) {
        settingsState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            settingsViewModel.clearStatusMessage()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination

    val activeTab = when {
        currentDest?.hasRoute<KDriveRoute.Files>() == true -> TopLevelTab.FILES
        currentDest?.hasRoute<KDriveRoute.Messages>() == true -> TopLevelTab.MESSAGES
        currentDest?.hasRoute<KDriveRoute.Transfers>() == true -> TopLevelTab.TRANSFERS
        currentDest?.hasRoute<KDriveRoute.Settings>() == true -> TopLevelTab.SETTINGS
        else -> TopLevelTab.HOME
    }

    fun navigateToTab(route: KDriveRoute, preserveState: Boolean = true) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = preserveState
            }
            launchSingleTop = true
            restoreState = preserveState
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val strings = LocalKDriveStrings.current
            if (useRail) {
                NavigationRail(
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding(),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    TopLevelTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        val tabLabel = tab.label(strings)
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tabLabel
                                )
                            },
                            label = { Text(tabLabel) }
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        MiniAudioPlayerBar(
                            state = audioState,
                            onOpenFullScreen = { container.audioPlayerManager.openFullScreen() },
                            onTogglePlayPause = { container.audioPlayerManager.togglePlayPause() },
                            onSeekBack = { container.audioPlayerManager.seekBy(-15_000L) },
                            onSeekForward = { container.audioPlayerManager.seekBy(15_000L) },
                            onClose = { container.audioPlayerManager.stopAndClose() }
                        )
                        if (!useRail) {
                            KDriveBottomNavBar(
                                activeTab = activeTab,
                                hasActiveTransfers = transfersState.active.isNotEmpty(),
                                hasUnreadMessages = messagesState.totalUnread > 0,
                                onSelectTab = { tab -> navigateToTab(tab.route) }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = KDriveRoute.Home,
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(innerPadding)
                ) {
                    composable<KDriveRoute.Home> {
                        HomeScreen(
                            uiState = homeState,
                            onOpenSearch = {
                                navigateToTab(KDriveRoute.Files(focusSearch = true), preserveState = false)
                            },
                            onOpenFolder = { folderId ->
                                navigateToTab(KDriveRoute.Files(folderId = folderId), preserveState = false)
                            },
                            onOpenCategoryFilter = { filter ->
                                navigateToTab(KDriveRoute.Files(initialFilter = filter), preserveState = false)
                            },
                            onOpenStarred = {
                                navigateToTab(KDriveRoute.Files(initialFilter = "STARRED"), preserveState = false)
                            },
                            onOpenTransfers = {
                                navigateToTab(KDriveRoute.Transfers)
                            },
                            onOpenSettings = {
                                navigateToTab(KDriveRoute.Settings)
                            },
                            onPreviewFile = { file -> previewFile = file },
                            onSyncNow = homeViewModel::syncNow,
                            onCreateFolder = homeViewModel::createFolder,
                            onUploadUris = { uris -> homeViewModel.uploadFiles(uris) }
                        )
                    }

                    composable<KDriveRoute.Files> { backStackEntry ->
                        val args = backStackEntry.toRoute<KDriveRoute.Files>()
                        LaunchedEffect(args.folderId, args.initialFilter) {
                            filesViewModel.applyRouteArgs(args.folderId, args.initialFilter)
                        }
                        FilesScreen(
                            uiState = filesState,
                            onOpenFolder = filesViewModel::openFolder,
                            onSearchQueryChange = filesViewModel::setSearchQuery,
                            onTypeFilterChange = filesViewModel::setTypeFilter,
                            onDateFilterChange = filesViewModel::setDateFilter,
                            onSortChange = filesViewModel::setSort,
                            onToggleViewMode = filesViewModel::toggleViewMode,
                            onToggleSelection = filesViewModel::toggleSelection,
                            onSelectAll = { filesViewModel.selectAll(filesState.files) },
                            onClearSelection = filesViewModel::clearSelection,
                            onSyncNow = filesViewModel::syncNow,
                            onUploadUris = filesViewModel::uploadFiles,
                            onDownloadFiles = filesViewModel::downloadFiles,
                            onCreateFolder = filesViewModel::createFolder,
                            onRenameFolder = filesViewModel::renameFolder,
                            onDeleteFolder = filesViewModel::deleteFolder,
                            onRenameFile = filesViewModel::renameFile,
                            onMoveFiles = filesViewModel::moveFiles,
                            onCopyFile = filesViewModel::copyFile,
                            onSetStarred = filesViewModel::setStarred,
                            onTogglePinned = filesViewModel::togglePinned,
                            onToggleHideFromRecent = filesViewModel::toggleHideFromRecent,
                            onMoveToSecret = filesViewModel::moveToSecretFolder,
                            onDeleteFiles = filesViewModel::deleteFiles,
                            onShareFiles = filesViewModel::shareFiles,
                            onPreviewFile = { file -> previewFile = file }
                        )
                    }

                    composable<KDriveRoute.Messages> {
                        LaunchedEffect(Unit) {
                            messagesViewModel.refreshChatsIfNeeded()
                        }
                        MessagesScreen(
                            uiState = messagesState,
                            onSelectSubTab = messagesViewModel::selectSubTab,
                            onOpenSearch = messagesViewModel::openGlobalSearch,
                            onCloseSearch = messagesViewModel::closeGlobalSearch,
                            onSelectSearchFilter = messagesViewModel::selectSearchFilterTab,
                            onSearchQueryChange = messagesViewModel::updateSearchQuery,
                            onOpenStory = messagesViewModel::openStory,
                            onOpenChat = messagesViewModel::openChat,
                            onToggleDayNight = messagesViewModel::toggleDayNightMode,
                            onOpenSavedMessages = messagesViewModel::openSavedMessages,
                            onToggleAnonymousStoryView = messagesViewModel::toggleAnonymousStoryView,
                            onToggleGhostMode = messagesViewModel::toggleGhostMode,
                            onTogglePinChat = messagesViewModel::togglePinChat,
                            onToggleMuteChat = messagesViewModel::toggleMuteChat,
                            onSelectCustomFolder = messagesViewModel::selectCustomFolder
                        )
                    }

                    composable<KDriveRoute.Transfers> {
                        TransfersScreen(
                            uiState = transfersState,
                            onSelectTab = transfersViewModel::selectTab,
                            onToggleSelection = transfersViewModel::toggleSelection,
                            onSelectAll = transfersViewModel::selectAllInCurrentTab,
                            onClearSelection = transfersViewModel::clearSelection,
                            onPause = transfersViewModel::pause,
                            onResume = transfersViewModel::resume,
                            onCancel = transfersViewModel::cancel,
                            onPauseAll = transfersViewModel::pauseAll,
                            onResumeAll = transfersViewModel::resumeAll,
                            onClearAllActive = transfersViewModel::clearAllActive,
                            onClearHistory = transfersViewModel::clearHistory,
                            onDeleteSingle = transfersViewModel::deleteSingleTransfer,
                            onDeleteBatch = transfersViewModel::deleteSelectedTransfers,
                            onOpenFile = { transfer ->
                                transfersViewModel.openTransferFile(transfer) { cloudFile ->
                                    previewFile = cloudFile
                                }
                            },
                            onLocateFile = transfersViewModel::locateTransferFile,
                            onDeleteFromDevice = transfersViewModel::deleteLocalDeviceFile
                        )
                    }

                    composable<KDriveRoute.Settings> {
                        LaunchedEffect(Unit) { settingsViewModel.refreshCacheStats() }
                        SettingsScreen(
                            uiState = settingsState,
                            viewModel = settingsViewModel,
                            onPreviewFile = { file -> previewFile = file },
                            onOpenChatFolder = { folderId ->
                                messagesViewModel.selectCustomFolder(folderId)
                                navigateToTab(KDriveRoute.Messages)
                            }
                        )
                    }
                }
            }
        }

        // Full-Screen Chat Conversation Overlay
        AnimatedVisibility(visible = messagesState.activeChat != null) {
            messagesState.activeChat?.let { activeChat ->
                ChatConversationScreen(
                    chat = activeChat,
                    allChats = messagesState.allChats,
                    messages = messagesState.activeMessages,
                    isLoadingMessages = messagesState.isLoadingMessages,
                    typingStatus = messagesState.typingStates[activeChat.chatId],
                    isRecordingVoice = messagesState.isRecordingVoice,
                    recordingSeconds = messagesState.recordingSeconds,
                    audioPlaybackState = audioState,
                    extras = messagesState.chatExtras,
                    botCommands = messagesState.botCommands,
                    botMenuButton = messagesState.botMenuButton,
                    replyKeyboard = messagesState.replyKeyboard,
                    channelRights = messagesState.channelRights,
                    linkedChatId = messagesState.linkedChatId,
                    webAppSession = messagesState.webAppSession,
                    scrollToMessageId = scrollToChatMessageId,
                    onScrolledToMessage = { scrollToChatMessageId = null },
                    onBack = messagesViewModel::closeChat,
                    onLoadOlder = messagesViewModel::loadOlderMessages,
                    onDraftChange = { draft -> messagesViewModel.onDraftChanged(activeChat.chatId, draft) },
                    onSendText = { text -> messagesViewModel.sendTextMessage(activeChat.chatId, text) },
                    onSendAttachments = { uris -> messagesViewModel.sendAttachments(activeChat.chatId, uris) },
                    onSendLocation = { lat, lon -> messagesViewModel.sendLocation(activeChat.chatId, lat, lon) },
                    onSendContact = { phone, first, last -> messagesViewModel.sendContact(activeChat.chatId, phone, first, last) },
                    onStartVoiceRecord = { messagesViewModel.startVoiceRecording(activeChat.chatId) },
                    onStopAndSendVoiceRecord = { messagesViewModel.stopAndSendVoiceRecording(activeChat.chatId) },
                    onCancelVoiceRecord = messagesViewModel::cancelVoiceRecording,
                    onPlayVoiceNote = messagesViewModel::playVoiceNote,
                    onOpenMediaOrFile = { msg ->
                        if (msg.mediaType == MessageMediaType.PHOTO) {
                            openChatPhotoViewer(msg, messagesState.activeMessages)
                        } else {
                            messagesViewModel.openMessageMediaOrFile(msg) { cloudFile ->
                                previewFile = cloudFile
                            }
                        }
                    },
                    onAudioCallClick = { messagesViewModel.startCall(activeChat, isVideo = false) },
                    onVideoCallClick = { messagesViewModel.startCall(activeChat, isVideo = true) },
                    onReply = messagesViewModel::startReply,
                    onCancelReply = messagesViewModel::cancelReply,
                    onCancelEdit = messagesViewModel::cancelEdit,
                    onCopyLink = { msg, onReady ->
                        messagesViewModel.copyMessageLink(activeChat, msg, onReady)
                    },
                    onForward = { msg -> messagesViewModel.requestForward(msg, isProForward = false) },
                    onProForward = { msg -> messagesViewModel.requestForward(msg, isProForward = true) },
                    onForwardMultiple = { msgs, isPro ->
                        messagesViewModel.requestForwardMessages(msgs, isProForward = isPro)
                    },
                    onSaveMessage = { msg -> messagesViewModel.saveMessageToSaved(activeChat.chatId, msg) },
                    onPin = { msg -> messagesViewModel.pinMessage(activeChat.chatId, msg) },
                    onEdit = messagesViewModel::startEdit,
                    onDelete = { msg -> messagesViewModel.deleteMessage(activeChat.chatId, msg) },
                    onDeleteMultiple = { msgs -> messagesViewModel.deleteMessages(activeChat.chatId, msgs) },
                    onExecuteForward = messagesViewModel::executeForward,
                    onDismissForward = messagesViewModel::dismissForwardPicker,
                    chatFolders = messagesState.chatFolders,
                    folderChatsMap = messagesState.folderChatsMap,
                    savedMessagesChatId = messagesState.savedMessagesChatId,
                    onLoadFolderChats = messagesViewModel::loadFolderChats,
                    onOpenSearch = messagesViewModel::openInChatSearch,
                    onCloseSearch = messagesViewModel::closeInChatSearch,
                    onSearchQueryChange = { q -> messagesViewModel.updateInChatSearchQuery(activeChat.chatId, q) },
                    onToggleMute = { messagesViewModel.toggleMuteChat(activeChat.chatId) },
                    onTogglePinChat = { messagesViewModel.togglePinChat(activeChat.chatId, activeChat.isPinned) },
                    onReportChat = { reason -> messagesViewModel.reportChat(activeChat.chatId, reason) },
                    onLeaveChat = { messagesViewModel.leaveChat(activeChat.chatId) },
                    onOpenProfile = { messagesViewModel.openChatProfile(activeChat) },
                    onToggleReaction = { msg, emoji -> messagesViewModel.toggleReaction(activeChat.chatId, msg.id, emoji) },
                    onOpenComments = { post -> messagesViewModel.openChannelComments(activeChat.chatId, post) },
                    onSendComment = { commentText -> messagesViewModel.sendChannelComment(activeChat.chatId, commentText) },
                    onCloseComments = messagesViewModel::closeChannelComments,
                    onOpenLinkedGroup = { linkedId -> messagesViewModel.openChat(linkedId) },
                    onOpenMembers = { messagesViewModel.openGroupMembers(activeChat) },
                    onCloseMembers = messagesViewModel::closeGroupMembers,
                    onRestrictMember = { userId ->
                        messagesViewModel.restrictOrBanMember(activeChat, userId, restrictOnly = true, restore = false)
                    },
                    onBanMember = { userId ->
                        messagesViewModel.restrictOrBanMember(activeChat, userId, restrictOnly = false, restore = false)
                    },
                    onRestoreMember = { userId ->
                        messagesViewModel.restrictOrBanMember(activeChat, userId, restrictOnly = false, restore = true)
                    },
                    onClickInlineButton = { msg, btn -> messagesViewModel.clickInlineButton(activeChat, msg.id, btn) },
                    onClickReplyButton = { btn -> messagesViewModel.clickReplyButton(activeChat, btn) },
                    onOpenBotWebApp = { url, title -> messagesViewModel.openBotMenuWebApp(activeChat, url, title) },
                    onCloseWebApp = messagesViewModel::closeWebApp,
                    doodleWallpaperEnabled = messagesState.doodleWallpaperEnabled,
                    gradientBubblesEnabled = messagesState.gradientBubblesEnabled,
                    recentAttachFiles = messagesState.recentAttachFiles,
                    onRefreshRecentAttachFiles = messagesViewModel::refreshRecentAttachFiles,
                    onSendLocalAttachFile = { fileItem ->
                        messagesViewModel.sendLocalAttachFile(activeChat.chatId, fileItem)
                    },
                    onSendPoll = { q, desc, opts, showVoters ->
                        messagesViewModel.sendPoll(activeChat.chatId, q, desc, opts, showVoters)
                    },
                    onVotePoll = { msg, optIdx ->
                        messagesViewModel.votePoll(activeChat.chatId, msg.id, optIdx, msg.pollOptions, msg.pollAllowsMultiple)
                    },
                    onSendArticle = { title, body ->
                        messagesViewModel.sendFormattedArticle(activeChat.chatId, title, body)
                    },
                    onPlayChatAudio = { msg, openFull ->
                        messagesViewModel.playChatAudio(msg, openFull)
                    },
                    onFindMusic = { messagesViewModel.findMusicInChat(activeChat.chatId) }
                )
            }
        }

        // Full-Screen Chat Profile Overlay (Description, TG Link, Media | Files | Links | Groups)
        AnimatedVisibility(visible = messagesState.chatExtras.isProfileOpen && messagesState.chatExtras.chatProfile != null) {
            messagesState.chatExtras.chatProfile?.let { profile ->
                ChatProfileOverlay(
                    profileInfo = profile,
                    onClose = messagesViewModel::closeChatProfile,
                    onToggleMute = { messagesViewModel.toggleMuteChat(profile.chat.chatId) },
                    onOpenSearch = messagesViewModel::openInChatSearch,
                    onViewMembers = {
                        messagesViewModel.closeChatProfile()
                        messagesViewModel.openGroupMembers(profile.chat)
                    },
                    onOpenChat = { targetChatId ->
                        messagesViewModel.closeChatProfile()
                        messagesViewModel.openChat(targetChatId)
                    },
                    onOpenMessageMediaOrFile = { msg ->
                        if (msg.mediaType == MessageMediaType.PHOTO) {
                            openChatPhotoViewer(msg, profile.mediaItems)
                        } else {
                            messagesViewModel.openMessageMediaOrFile(msg) { cloudFile ->
                                previewFile = cloudFile
                            }
                        }
                    }
                )
            }
        }

        // Full-Screen Preview Modal
        AnimatedVisibility(visible = previewFile != null) {
            previewFile?.let { file ->
                PreviewHostScreen(
                    targetFile = file,
                    allFiles = filesState.files.ifEmpty { homeState.recentFiles },
                    tdLibManager = container.tdLibManager,
                    storageRepository = container.storageRepository,
                    deviceStorageHelper = container.deviceStorageHelper,
                    sessionStore = container.sessionStore,
                    localProxyServer = container.localProxyServer,
                    cs3Engine = container.cs3Engine,
                    audioPlayerManager = container.audioPlayerManager,
                    onDownloadToDevice = { target ->
                        filesViewModel.downloadFiles(listOf(target))
                    },
                    onClose = { previewFile = null }
                )
            }
        }

        // Full-Screen Telegram Photo Viewer & Image Editor (Chat Photos + Profile Shared Media)
        AnimatedVisibility(visible = photoViewerSession != null) {
            photoViewerSession?.let { (items, startIdx) ->
                val targetChatId = items.firstOrNull()?.chatId ?: messagesState.activeChat?.chatId ?: 0L
                FullScreenMediaViewer(
                    items = items,
                    initialIndex = startIdx,
                    allowSendToChat = targetChatId != 0L,
                    deviceStorageHelper = container.deviceStorageHelper,
                    resolveFile = { item ->
                        messagesViewModel.resolveMessageImageFile(item.tdFileId, item.localPath)
                    },
                    onSaveToGallery = { file, displayName ->
                        messagesViewModel.savePhotoToGallery(file, displayName)
                    },
                    onShowAllMedia = messagesState.activeChat?.let { chat ->
                        {
                            photoViewerSession = null
                            messagesViewModel.openChatProfile(chat)
                        }
                    },
                    onShowInChat = { item ->
                        photoViewerSession = null
                        messagesViewModel.closeChatProfile()
                        scrollToChatMessageId = item.messageId
                    },
                    onReply = { item ->
                        photoViewerSession = null
                        messagesViewModel.closeChatProfile()
                        val matched = messagesState.activeMessages.firstOrNull { it.id == item.messageId }
                            ?: messagesState.chatExtras.chatProfile?.mediaItems?.firstOrNull { it.id == item.messageId }
                        if (matched != null) {
                            messagesViewModel.startReply(matched)
                        }
                    },
                    onDelete = { item ->
                        photoViewerSession = null
                        val matched = messagesState.activeMessages.firstOrNull { it.id == item.messageId }
                            ?: messagesState.chatExtras.chatProfile?.mediaItems?.firstOrNull { it.id == item.messageId }
                        if (matched != null && targetChatId != 0L) {
                            messagesViewModel.deleteMessage(targetChatId, matched)
                        }
                    },
                    onSendEditedPhoto = if (targetChatId != 0L) {
                        { editedFile ->
                            messagesViewModel.sendEditedImage(targetChatId, editedFile, asSticker = false)
                            photoViewerSession = null
                        }
                    } else null,
                    onCreateSticker = if (targetChatId != 0L) {
                        { stickerFile ->
                            messagesViewModel.sendEditedImage(targetChatId, stickerFile, asSticker = true)
                            photoViewerSession = null
                        }
                    } else null,
                    onStatusMessage = { msg ->
                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                    },
                    onClose = { photoViewerSession = null }
                )
            }
        }

        // Full-Screen Telegram Audio / Video Call Overlay
        AnimatedVisibility(visible = messagesState.callSession != null) {
            messagesState.callSession?.let { call ->
                CallOverlayScreen(
                    callSession = call,
                    onAccept = { messagesViewModel.acceptIncomingCall(call.callId) },
                    onEndCall = messagesViewModel::endCall,
                    onDismiss = messagesViewModel::dismissCallOverlay,
                    onOpenDialer = messagesViewModel::openSystemDialer
                )
            }
        }

        // Full-Screen Telegram Story Viewer Overlay
        AnimatedVisibility(visible = messagesState.activeStoryViewer != null) {
            messagesState.activeStoryViewer?.let { viewer ->
                StoryViewerOverlay(
                    viewer = viewer,
                    onPrevious = messagesViewModel::previousStory,
                    onNext = messagesViewModel::nextStory,
                    onClose = messagesViewModel::closeStoryViewer
                )
            }
        }

        // Full-Screen Spotify/Apple-Music Audio Player Overlay
        AnimatedVisibility(visible = audioState.isFullScreenOpen && audioState.activeFile != null) {
            FullScreenMusicPlayerOverlay(
                state = audioState,
                onTogglePlayPause = { container.audioPlayerManager.togglePlayPause() },
                onSeekTo = { pos -> container.audioPlayerManager.seekTo(pos) },
                onSkipNext = { container.audioPlayerManager.skipNext() },
                onSkipPrevious = { container.audioPlayerManager.skipPrevious() },
                onToggleShuffle = { container.audioPlayerManager.toggleShuffle() },
                onCycleRepeat = { container.audioPlayerManager.cycleRepeatMode() },
                onSelectQueueTrack = { idx ->
                    container.audioPlayerManager.playTrackQueue(audioState.queue, idx, openFullScreen = true)
                },
                onDownloadTrack = { track ->
                    filesViewModel.downloadFiles(listOf(track.cloudFile))
                },
                onClose = { container.audioPlayerManager.closeFullScreen() },
                onStopAndClose = { container.audioPlayerManager.stopAndClose() },
                onRemoveQueueTracks = { indices -> container.audioPlayerManager.removeTracksAtIndices(indices) },
                onClearQueue = { container.audioPlayerManager.clearQueue() }
            )
        }
    }
}

@Composable
private fun KDriveBottomNavBar(
    activeTab: TopLevelTab,
    hasActiveTransfers: Boolean,
    hasUnreadMessages: Boolean,
    onSelectTab: (TopLevelTab) -> Unit
) {
    val kColors = LocalKDriveColors.current
    val strings = LocalKDriveStrings.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(26.dp)),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TopLevelTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val bg = if (selected) kColors.navPillBackground else MaterialTheme.colorScheme.surface
                val fg = if (selected) kColors.navPillContent else MaterialTheme.colorScheme.onSurfaceVariant
                val tabLabel = tab.label(strings)

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(20.dp))
                        .background(bg)
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = if (selected) 12.dp else 10.dp, vertical = 10.dp)
                        .testTag(tab.testTag),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tabLabel,
                                tint = fg,
                                modifier = Modifier.size(21.dp)
                            )
                            val showDot = (tab == TopLevelTab.TRANSFERS && hasActiveTransfers) ||
                                (tab == TopLevelTab.MESSAGES && hasUnreadMessages)
                            if (showDot) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .align(Alignment.TopEnd)
                                        .clip(CircleShape)
                                        .background(kColors.onlineGreen)
                                )
                            }
                        }
                        if (selected) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = tabLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = fg,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
