package com.khcloudfile.kdrive.ui.messages

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.data.local.db.ChatCategory
import com.khcloudfile.kdrive.data.local.db.ChatEntity
import com.khcloudfile.kdrive.data.telegram.BotCommandUi
import com.khcloudfile.kdrive.data.telegram.BotMenuButtonUi
import com.khcloudfile.kdrive.data.telegram.BotWebAppSession
import com.khcloudfile.kdrive.data.telegram.ChannelAdminRightsUi
import com.khcloudfile.kdrive.data.telegram.ChatFolderUi
import com.khcloudfile.kdrive.data.telegram.ChatMessageUi
import com.khcloudfile.kdrive.data.telegram.InlineButtonKind
import com.khcloudfile.kdrive.data.telegram.InlineButtonUi
import com.khcloudfile.kdrive.data.telegram.MessageMediaType
import com.khcloudfile.kdrive.data.telegram.PollOptionUi
import com.khcloudfile.kdrive.data.telegram.RecentLocalFileUi
import com.khcloudfile.kdrive.data.telegram.ReplyButtonUi
import com.khcloudfile.kdrive.ui.preview.AudioPlaybackState
import com.khcloudfile.kdrive.ui.theme.DarkIncomingBubble
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import com.khcloudfile.kdrive.ui.theme.VioletBubbleEnd
import com.khcloudfile.kdrive.ui.theme.VioletBubbleStart
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatConversationScreen(
    chat: ChatEntity,
    allChats: List<ChatEntity>,
    messages: List<ChatMessageUi>,
    isLoadingMessages: Boolean,
    typingStatus: String?,
    isRecordingVoice: Boolean,
    recordingSeconds: Int,
    audioPlaybackState: AudioPlaybackState,
    extras: ChatConversationUiExtras,
    botCommands: List<BotCommandUi> = emptyList(),
    botMenuButton: BotMenuButtonUi? = null,
    replyKeyboard: List<List<ReplyButtonUi>> = emptyList(),
    channelRights: ChannelAdminRightsUi = ChannelAdminRightsUi(),
    linkedChatId: Long = 0L,
    webAppSession: BotWebAppSession? = null,
    scrollToMessageId: Long? = null,
    onScrolledToMessage: () -> Unit = {},
    onBack: () -> Unit,
    onLoadOlder: () -> Unit,
    onDraftChange: (String) -> Unit,
    onSendText: (String) -> Unit,
    onSendAttachments: (List<Uri>) -> Unit,
    onSendLocation: (Double, Double) -> Unit = { _, _ -> },
    onSendContact: (String, String, String) -> Unit = { _, _, _ -> },
    onStartVoiceRecord: () -> Unit,
    onStopAndSendVoiceRecord: () -> Unit,
    onCancelVoiceRecord: () -> Unit,
    onPlayVoiceNote: (ChatMessageUi) -> Unit,
    onOpenMediaOrFile: (ChatMessageUi) -> Unit,
    onAudioCallClick: () -> Unit,
    onVideoCallClick: () -> Unit,
    onReply: (ChatMessageUi) -> Unit,
    onCancelReply: () -> Unit,
    onCancelEdit: () -> Unit,
    onCopyLink: (ChatMessageUi, (String) -> Unit) -> Unit,
    onForward: (ChatMessageUi) -> Unit,
    onProForward: (ChatMessageUi) -> Unit,
    onForwardMultiple: (List<ChatMessageUi>, Boolean) -> Unit = { msgs, pro ->
        msgs.firstOrNull()?.let { if (pro) onProForward(it) else onForward(it) }
    },
    onSaveMessage: (ChatMessageUi) -> Unit,
    onPin: (ChatMessageUi) -> Unit,
    onEdit: (ChatMessageUi) -> Unit,
    onDelete: (ChatMessageUi) -> Unit,
    onDeleteMultiple: (List<ChatMessageUi>) -> Unit = { msgs -> msgs.forEach(onDelete) },
    onExecuteForward: (List<Long>, Boolean, Boolean) -> Unit,
    onDismissForward: () -> Unit,
    chatFolders: List<ChatFolderUi> = emptyList(),
    folderChatsMap: Map<Int, List<ChatEntity>> = emptyMap(),
    savedMessagesChatId: Long? = null,
    onLoadFolderChats: (Int) -> Unit = {},
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleMute: () -> Unit,
    onTogglePinChat: () -> Unit = {},
    onReportChat: (String) -> Unit,
    onLeaveChat: () -> Unit,
    onOpenProfile: () -> Unit,
    onToggleReaction: (ChatMessageUi, String) -> Unit = { _, _ -> },
    onOpenComments: (ChatMessageUi) -> Unit = {},
    onSendComment: (String) -> Unit = {},
    onCloseComments: () -> Unit = {},
    onOpenLinkedGroup: (Long) -> Unit = {},
    onOpenMembers: () -> Unit = {},
    onCloseMembers: () -> Unit = {},
    onRestrictMember: (Long) -> Unit = {},
    onBanMember: (Long) -> Unit = {},
    onRestoreMember: (Long) -> Unit = {},
    onClickInlineButton: (ChatMessageUi, InlineButtonUi) -> Unit = { _, _ -> },
    onClickReplyButton: (ReplyButtonUi) -> Unit = {},
    onOpenBotWebApp: (String, String) -> Unit = { _, _ -> },
    onCloseWebApp: () -> Unit = {},
    doodleWallpaperEnabled: Boolean = true,
    gradientBubblesEnabled: Boolean = true,
    recentAttachFiles: List<RecentLocalFileUi> = emptyList(),
    onRefreshRecentAttachFiles: () -> Unit = {},
    onSendLocalAttachFile: (RecentLocalFileUi) -> Unit = {},
    onSendPoll: (String, String, List<String>, Boolean) -> Unit = { _, _, _, _ -> },
    onVotePoll: (ChatMessageUi, Int) -> Unit = { _, _ -> },
    onSendArticle: (String, String) -> Unit = { _, _ -> },
    onPlayChatAudio: (ChatMessageUi, Boolean) -> Unit = { _, _ -> },
    onFindMusic: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val kColors = LocalKDriveColors.current
    val scope = rememberCoroutineScope()
    val category = runCatching { ChatCategory.valueOf(chat.category) }.getOrDefault(ChatCategory.PRIVATE)
    val isChannel = category == ChatCategory.CHANNEL
    val isBot = category == ChatCategory.BOT || chat.isBot
    val isGroup = category == ChatCategory.GROUP
    val isPrivate = category == ChatCategory.PRIVATE && !isBot
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var showContactDialog by remember { mutableStateOf(false) }
    var micPermissionHint by remember { mutableStateOf(false) }
    var selectedMessageForMenu by remember { mutableStateOf<ChatMessageUi?>(null) }
    var showTopMoreMenu by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var showBotCommandsPopup by remember(chat.chatId) { mutableStateOf(false) }

    // Long-press contextual selection & reaction state
    var selectedMessageIds by remember(chat.chatId) { mutableStateOf<Set<Long>>(emptySet()) }
    var primarySelectedMessageId by remember(chat.chatId) { mutableStateOf<Long?>(null) }
    var emojiPickerTargetMessage by remember(chat.chatId) { mutableStateOf<ChatMessageUi?>(null) }
    val anchoredBoundsMap = remember(chat.chatId) { mutableStateMapOf<Long, IntRect>() }

    val selectedMessages = remember(messages, selectedMessageIds) {
        messages.filter { it.id in selectedMessageIds }
    }
    val isSelectionMode = selectedMessages.isNotEmpty()
    val primarySelectedMsg = remember(selectedMessages, primarySelectedMessageId) {
        selectedMessages.firstOrNull { it.id == primarySelectedMessageId } ?: selectedMessages.lastOrNull()
    }

    fun clearSelection() {
        selectedMessageIds = emptySet()
        primarySelectedMessageId = null
        emojiPickerTargetMessage = null
    }

    val listState = rememberLazyListState()
    val reversedMessages = remember(messages) { messages.asReversed() }
    val showScrollToBottom by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 3 }
    }

    val mentionCandidates = remember(messages, isGroup) {
        if (!isGroup) emptyList()
        else messages.asSequence()
            .filter { !it.isOutgoing && it.senderName.isNotBlank() }
            .map { it.senderName.replace(" ", "_") }
            .distinct()
            .take(15)
            .toList()
    }

    LaunchedEffect(scrollToMessageId, reversedMessages.size) {
        if (scrollToMessageId != null) {
            val idx = reversedMessages.indexOfFirst { it.id == scrollToMessageId }
            if (idx >= 0) {
                listState.animateScrollToItem(idx)
            }
            onScrolledToMessage()
        }
    }

    BackHandler {
        when {
            emojiPickerTargetMessage != null -> emojiPickerTargetMessage = null
            isSelectionMode -> clearSelection()
            webAppSession != null -> onCloseWebApp()
            extras.inChatSearchOpen -> onCloseSearch()
            showBotCommandsPopup -> showBotCommandsPopup = false
            extras.editingMessage != null -> onCancelEdit()
            extras.replyingTo != null -> onCancelReply()
            else -> onBack()
        }
    }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) onSendAttachments(uris)
    }

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onSendAttachments(uris)
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        micPermissionHint = !granted
    }

    val newestMessageId = messages.lastOrNull()?.id
    LaunchedEffect(newestMessageId) {
        if (newestMessageId != null && listState.firstVisibleItemIndex <= 2) {
            listState.scrollToItem(0)
        }
    }

    val chatBackdropBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                listOf(Color(0xFF0A0F1A), Color(0xFF0F172A), Color(0xFF090E18))
            )
        } else {
            Brush.verticalGradient(
                listOf(Color(0xFFD6E4F0), Color(0xFFE3EDF6), Color(0xFFDCE8F3))
            )
        }
    }

    val bottomUnionInsets = WindowInsets.ime.union(WindowInsets.navigationBars)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (isDark) Color(0xFF0A0F1A) else MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .windowInsetsPadding(bottomUnionInsets)
            .consumeWindowInsets(bottomUnionInsets)
    ) {
        // Animated Telegram Top Bar <-> Contextual Selection Top Bar
        val singleSelected = selectedMessages.singleOrNull()
        val canEditSelection = singleSelected != null &&
            (if (isChannel) channelRights.canEdit else singleSelected.isOutgoing) &&
            singleSelected.mediaType == MessageMediaType.TEXT &&
            singleSelected.text.isNotBlank()
        val canCopySelection = selectedMessages.any { it.text.isNotBlank() || it.fileName.isNotBlank() }
        val canPinSelection = singleSelected != null && (!isChannel || channelRights.canPin)
        val canDeleteSelection = !isChannel || channelRights.canDelete

        Surface(
            color = if (isSelectionMode) Color(0xFF121922) else if (isDark) Color(0xFF17212B) else MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column {
                androidx.compose.animation.AnimatedVisibility(
                    visible = isSelectionMode,
                    enter = fadeIn(tween(150)) + expandVertically(tween(160)),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(140))
                ) {
                    ChatContextualTopBar(
                        selectedCount = selectedMessages.size,
                        canEdit = canEditSelection,
                        canCopy = canCopySelection,
                        canPin = canPinSelection,
                        canDelete = canDeleteSelection,
                        onClose = { clearSelection() },
                        onEdit = {
                            singleSelected?.let { onEdit(it) }
                            clearSelection()
                        },
                        onCopy = {
                            val combined = selectedMessages
                                .mapNotNull { m -> m.text.ifBlank { m.fileName }.takeIf { it.isNotBlank() } }
                                .joinToString("\n")
                            if (combined.isNotBlank()) clipboard.setText(AnnotatedString(combined))
                            clearSelection()
                        },
                        onPin = {
                            singleSelected?.let { onPin(it) }
                            clearSelection()
                        },
                        onForward = {
                            onForwardMultiple(selectedMessages, false)
                            clearSelection()
                        },
                        onDelete = {
                            onDeleteMultiple(selectedMessages)
                            clearSelection()
                        }
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = !isSelectionMode,
                    enter = fadeIn(tween(150)) + expandVertically(tween(160)),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(140))
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenProfile)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("chat_header_profile_btn"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChatAvatar(
                            title = chat.title,
                            avatarPath = chat.avatarPath,
                            chatId = chat.chatId,
                            showOnlineDot = isPrivate && chat.isOnline,
                            sizeDp = 40
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isChannel) {
                                    Icon(
                                        Icons.Rounded.Campaign,
                                        contentDescription = null,
                                        tint = kColors.telegramAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                } else if (isBot) {
                                    Icon(
                                        Icons.Rounded.SmartToy,
                                        contentDescription = null,
                                        tint = kColors.chipVideos,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = chat.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val subtitle = typingStatus ?: chat.statusText.ifBlank {
                                when {
                                    isBot -> "bot"
                                    isChannel -> "channel"
                                    isGroup -> "group"
                                    else -> "last seen recently"
                                }
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    typingStatus != null -> kColors.onlineGreen
                                    isPrivate && chat.isOnline -> kColors.onlineGreen
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Audio & Video Call Icons ONLY for Private User Chats (never for Bots, Groups, or Channels)
                    if (isPrivate && chat.peerUserId > 0L) {
                        IconButton(
                            onClick = onAudioCallClick,
                            modifier = Modifier.testTag("chat_audio_call_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = "Audio call",
                                tint = kColors.telegramAccent
                            )
                        }
                        IconButton(
                            onClick = onVideoCallClick,
                            modifier = Modifier.testTag("chat_video_call_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Videocam,
                                contentDescription = "Video call",
                                tint = kColors.telegramAccent
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("chat_search_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search in chat",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showTopMoreMenu = true },
                            modifier = Modifier.testTag("chat_more_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More options",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        DropdownMenu(
                            expanded = showTopMoreMenu,
                            onDismissRequest = { showTopMoreMenu = false }
                        ) {
                            if (isGroup) {
                                DropdownMenuItem(
                                    text = { Text("View Members") },
                                    leadingIcon = { Icon(Icons.Rounded.Group, contentDescription = null) },
                                    onClick = {
                                        showTopMoreMenu = false
                                        onOpenMembers()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(if (extras.isActiveChatMuted) "Unmute" else "Mute") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (extras.isActiveChatMuted) {
                                            Icons.Rounded.NotificationsActive
                                        } else {
                                            Icons.Rounded.NotificationsOff
                                        },
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showTopMoreMenu = false
                                    onToggleMute()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (chat.isPinned) "Unpin Chat" else "Pin Chat") },
                                leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                                onClick = {
                                    showTopMoreMenu = false
                                    onTogglePinChat()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Search") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                onClick = {
                                    showTopMoreMenu = false
                                    onOpenSearch()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Report") },
                                leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null) },
                                onClick = {
                                    showTopMoreMenu = false
                                    showReportDialog = true
                                }
                            )
                            val leaveLabel = when (category) {
                                ChatCategory.CHANNEL -> "Leave Channel"
                                ChatCategory.GROUP -> "Leave Group"
                                else -> "Leave Chat"
                            }
                            DropdownMenuItem(
                                text = { Text(leaveLabel, color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ExitToApp,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    showTopMoreMenu = false
                                    showLeaveConfirm = true
                                }
                            )
                        }
                    }
                }

                // Inline In-Chat Search Bar & Results
                androidx.compose.animation.AnimatedVisibility(visible = extras.inChatSearchOpen) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        OutlinedTextField(
                            value = extras.inChatSearchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text("Search messages in ${chat.title}...") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            trailingIcon = {
                                IconButton(onClick = onCloseSearch) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close search")
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("in_chat_search_input")
                        )
                        if (extras.isSearchingInChat) {
                            Row(
                                modifier = Modifier.padding(top = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = kColors.telegramAccent
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Searching...", style = MaterialTheme.typography.labelSmall)
                            }
                        } else if (extras.inChatSearchQuery.isNotBlank() && extras.inChatSearchResults.isNotEmpty()) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                                    .padding(top = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(extras.inChatSearchResults, key = { "srch_${it.id}" }) { hit ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                val idx = reversedMessages.indexOfFirst { it.id == hit.id }
                                                onCloseSearch()
                                                if (idx >= 0) {
                                                    scope.launch { listState.animateScrollToItem(idx) }
                                                }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = hit.senderName,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = kColors.telegramAccent
                                                )
                                                Text(
                                                    text = hit.text.ifBlank { hit.fileName },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = formatMessageTime(hit.dateSec),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                    }
                }
            }
        }

        HorizontalDivider(
            color = if (isDark) Color(0xFF0E1621) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        )

        // Message Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(chatBackdropBrush)
        ) {
            if (doodleWallpaperEnabled) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val motifColor = if (isDark) Color.White.copy(alpha = 0.035f) else Color(0xFF334155).copy(alpha = 0.055f)
                    val step = 110f
                    var y = 36f
                    var row = 0
                    while (y < size.height + step) {
                        var x = if (row % 2 == 0) 28f else 78f
                        while (x < size.width + step) {
                            when ((row + (x / step).toInt()) % 3) {
                                0 -> drawCircle(color = motifColor, radius = 14f, center = Offset(x, y), style = Stroke(2.2f))
                                1 -> drawLine(color = motifColor, start = Offset(x - 10f, y - 10f), end = Offset(x + 10f, y + 10f), strokeWidth = 2.2f)
                                else -> drawArc(
                                    color = motifColor,
                                    startAngle = 20f,
                                    sweepAngle = 210f,
                                    useCenter = false,
                                    topLeft = Offset(x - 12f, y - 12f),
                                    size = androidx.compose.ui.geometry.Size(24f, 24f),
                                    style = Stroke(2.2f)
                                )
                            }
                            x += step
                        }
                        y += step
                        row++
                    }
                }
            }
            when {
                isLoadingMessages && reversedMessages.isEmpty() -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = kColors.telegramAccent
                    )
                }
                reversedMessages.isEmpty() -> {
                    Surface(
                        modifier = Modifier.align(Alignment.Center),
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDark) Color(0x9917212B) else Color.White.copy(alpha = 0.85f)
                    ) {
                        Text(
                            text = if (isBot) "Tap /start to begin using this bot" else "No messages yet. Say hello!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isDark) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        reverseLayout = true,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        itemsIndexed(
                            items = reversedMessages,
                            key = { _, item -> item.id }
                        ) { index, msg ->
                            val olderMsg = reversedMessages.getOrNull(index + 1)
                            val newerMsg = reversedMessages.getOrNull(index - 1)

                            val sameDayAsOlder = olderMsg != null && isSameCalendarDay(msg.dateSec, olderMsg.dateSec)
                            val sameDayAsNewer = newerMsg != null && isSameCalendarDay(msg.dateSec, newerMsg.dateSec)

                            val isFirstInGroup = olderMsg == null ||
                                !sameDayAsOlder ||
                                olderMsg.mediaType == MessageMediaType.CALL ||
                                msg.mediaType == MessageMediaType.CALL ||
                                olderMsg.mediaType == MessageMediaType.SYSTEM ||
                                msg.mediaType == MessageMediaType.SYSTEM ||
                                olderMsg.isOutgoing != msg.isOutgoing ||
                                olderMsg.senderId != msg.senderId ||
                                (msg.dateSec - olderMsg.dateSec) > 300

                            val isLastInGroup = newerMsg == null ||
                                !sameDayAsNewer ||
                                newerMsg.mediaType == MessageMediaType.CALL ||
                                msg.mediaType == MessageMediaType.CALL ||
                                newerMsg.mediaType == MessageMediaType.SYSTEM ||
                                msg.mediaType == MessageMediaType.SYSTEM ||
                                newerMsg.isOutgoing != msg.isOutgoing ||
                                newerMsg.senderId != msg.senderId ||
                                (newerMsg.dateSec - msg.dateSec) > 300

                            val showDatePill = olderMsg == null || !sameDayAsOlder
                            val fallbackChatAvatar = if (isPrivate || isBot || isChannel) chat.avatarPath else null
                            val resolvedAvatar = msg.senderAvatarPath ?: fallbackChatAvatar
                            val showSenderName = !msg.isOutgoing && isFirstInGroup && (isGroup || isChannel)
                            val isPlayingThisVoice = audioPlaybackState.activeFile?.telegramChatId == msg.chatId &&
                                audioPlaybackState.activeFile?.telegramMessageId == msg.id &&
                                audioPlaybackState.isPlaying

                            Column(modifier = Modifier.fillMaxWidth()) {
                                if (showDatePill && msg.dateSec > 0) {
                                    DateSeparatorPill(
                                        label = formatDateHeader(msg.dateSec),
                                        isDark = isDark
                                    )
                                }

                                val isPlayingThisAudio = audioPlaybackState.activeFile?.telegramChatId == msg.chatId &&
                                    audioPlaybackState.activeFile?.telegramMessageId == msg.id
                                val audioProgressFraction = if (isPlayingThisAudio && audioPlaybackState.durationMs > 0L) {
                                    (audioPlaybackState.positionMs.toFloat() / audioPlaybackState.durationMs.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }

                                MessageBubbleRow(
                                    msg = msg,
                                    isChannel = isChannel,
                                    isBot = isBot,
                                    hasLinkedComments = isChannel && (msg.replyCount > 0 || linkedChatId != 0L),
                                    resolvedAvatarPath = resolvedAvatar,
                                    isDark = isDark,
                                    gradientBubblesEnabled = gradientBubblesEnabled,
                                    isFirstInGroup = isFirstInGroup,
                                    isLastInGroup = isLastInGroup,
                                    showSenderName = showSenderName,
                                    isSelectionMode = isSelectionMode,
                                    isSelected = msg.id in selectedMessageIds,
                                    isPlayingVoice = isPlayingThisVoice,
                                    isThisAudioLoaded = isPlayingThisAudio,
                                    isThisAudioPlaying = isPlayingThisAudio && audioPlaybackState.isPlaying,
                                    isThisAudioBuffering = isPlayingThisAudio && audioPlaybackState.isBuffering && !audioPlaybackState.isPlaying,
                                    audioProgressFraction = audioProgressFraction,
                                    audioPositionMs = if (isPlayingThisAudio) audioPlaybackState.positionMs else 0L,
                                    audioDurationMs = if (isPlayingThisAudio && audioPlaybackState.durationMs > 0L) audioPlaybackState.durationMs else msg.durationSec * 1000L,
                                    onPlayVoiceNote = { onPlayVoiceNote(msg) },
                                    onToggleAudioInline = { onPlayChatAudio(msg, false) },
                                    onOpenAudioFullScreen = { onPlayChatAudio(msg, true) },
                                    onFindMusic = onFindMusic,
                                    onVotePoll = { optIdx -> onVotePoll(msg, optIdx) },
                                    onOpenAttachment = { onOpenMediaOrFile(msg) },
                                    onSwipeToReply = { onReply(msg) },
                                    onClickBubble = {
                                        if (isSelectionMode) {
                                            selectedMessageIds = if (msg.id in selectedMessageIds) {
                                                selectedMessageIds - msg.id
                                            } else {
                                                primarySelectedMessageId = msg.id
                                                selectedMessageIds + msg.id
                                            }
                                        } else {
                                            selectedMessageForMenu = msg
                                        }
                                    },
                                    onOpenMenu = { selectedMessageForMenu = msg },
                                    onQuickEditOrReply = {
                                        if (msg.isOutgoing && msg.mediaType == MessageMediaType.TEXT) {
                                            onEdit(msg)
                                        } else {
                                            onReply(msg)
                                        }
                                    },
                                    onLongClickBubble = {
                                        if (msg.id in selectedMessageIds) {
                                            primarySelectedMessageId = msg.id
                                        } else {
                                            selectedMessageIds = selectedMessageIds + msg.id
                                            primarySelectedMessageId = msg.id
                                        }
                                    },
                                    onBoundsChanged = { rect ->
                                        anchoredBoundsMap[msg.id] = rect
                                    },
                                    onToggleReaction = { emoji -> onToggleReaction(msg, emoji) },
                                    onQuickForward = { onForward(msg) },
                                    onOpenComments = { onOpenComments(msg) },
                                    onClickInlineButton = { btn -> onClickInlineButton(msg, btn) }
                                )

                                Spacer(modifier = Modifier.height(if (isLastInGroup) 7.dp else 2.dp))
                            }
                        }

                        item(key = "load_older_header") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isDark) Color(0x8817212B) else Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable(onClick = onLoadOlder)
                                ) {
                                    Text(
                                        text = "Load older messages",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = kColors.telegramAccent,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = showScrollToBottom,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = 14.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isDark) Color(0xEE1F2C39) else Color.White,
                    tonalElevation = 4.dp,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable {
                            scope.launch { listState.animateScrollToItem(0) }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Scroll to latest message",
                            tint = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (micPermissionHint) {
            Text(
                text = "Microphone permission is needed to record voice notes.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        // Contextual Floating Bottom Bar vs Channel Read-Only Bar vs Full Composer
        if (isSelectionMode) {
            ChatContextualBottomBar(
                canReply = singleSelected != null,
                canDelete = canDeleteSelection,
                onReply = {
                    primarySelectedMsg?.let { onReply(it) }
                    clearSelection()
                },
                onDelete = {
                    onDeleteMultiple(selectedMessages)
                    clearSelection()
                },
                onForward = {
                    onForwardMultiple(selectedMessages, false)
                    clearSelection()
                },
                onShare = {
                    onForwardMultiple(selectedMessages, true)
                    clearSelection()
                }
            )
        } else if (isChannel && !channelRights.canPost) {
            ChannelReadOnlyBar(
                isMuted = extras.isActiveChatMuted,
                hasDiscussionGroup = linkedChatId != 0L,
                isDark = isDark,
                onToggleMute = onToggleMute,
                onOpenDiscuss = { onOpenLinkedGroup(linkedChatId) }
            )
        } else {
            val activeReply = extras.replyingTo
            val activeEdit = extras.editingMessage
            if (activeReply != null || activeEdit != null) {
                Surface(
                    color = if (isDark) Color(0xFF1A2634) else Color(0xFFEDF3F9),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (activeEdit != null) Icons.Rounded.Edit else Icons.AutoMirrored.Rounded.Reply,
                            contentDescription = null,
                            tint = kColors.telegramAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(30.dp)
                                .background(kColors.telegramAccent, RoundedCornerShape(2.dp))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (activeEdit != null) "Edit Message" else "Reply to ${activeReply?.senderName.orEmpty()}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = kColors.telegramAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val snippet = if (activeEdit != null) activeEdit.text else activeReply?.text?.ifBlank { activeReply.fileName }.orEmpty()
                            Text(
                                text = snippet.ifBlank { "Media message" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { if (activeEdit != null) onCancelEdit() else onCancelReply() },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("composer_context_close_btn")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            ChatComposerBar(
                chatId = chat.chatId,
                isBot = isBot,
                isGroup = isGroup,
                botCommands = botCommands,
                botMenuButton = botMenuButton,
                replyKeyboard = replyKeyboard,
                mentionCandidates = mentionCandidates,
                showBotCommandsPopup = showBotCommandsPopup,
                onToggleBotCommandsPopup = { showBotCommandsPopup = !showBotCommandsPopup },
                onOpenBotWebApp = onOpenBotWebApp,
                onClickReplyButton = onClickReplyButton,
                editingMessage = extras.editingMessage,
                isDark = isDark,
                isRecordingVoice = isRecordingVoice,
                recordingSeconds = recordingSeconds,
                onDraftChange = onDraftChange,
                onSendText = { outgoing ->
                    showBotCommandsPopup = false
                    onSendText(outgoing)
                    scope.launch { listState.scrollToItem(0) }
                },
                onOpenAttachSheet = { showAttachmentSheet = true },
                onRequestMicPermission = {
                    recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                hasMicPermission = {
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                },
                onMicPermissionNeeded = { micPermissionHint = true },
                onStartVoiceRecord = {
                    micPermissionHint = false
                    onStartVoiceRecord()
                },
                onStopAndSendVoiceRecord = onStopAndSendVoiceRecord,
                onCancelVoiceRecord = onCancelVoiceRecord
            )
        }
    }

    selectedMessageForMenu?.let { targetMsg ->
        val allowEdit = if (isChannel) channelRights.canEdit && targetMsg.mediaType == MessageMediaType.TEXT else targetMsg.isOutgoing
        val allowPin = if (isChannel) channelRights.canPin else true
        val allowDelete = if (isChannel) channelRights.canDelete else true
        MessageActionSheet(
            message = targetMsg,
            allowEdit = allowEdit,
            allowPin = allowPin,
            allowDelete = allowDelete,
            onDismiss = { selectedMessageForMenu = null },
            onReply = { onReply(targetMsg) },
            onCopyText = {
                val content = targetMsg.text.ifBlank { targetMsg.fileName }
                if (content.isNotBlank()) clipboard.setText(AnnotatedString(content))
            },
            onCopyLink = {
                onCopyLink(targetMsg) { link -> clipboard.setText(AnnotatedString(link)) }
            },
            onForward = { onForward(targetMsg) },
            onProForward = { onProForward(targetMsg) },
            onSaveMessage = { onSaveMessage(targetMsg) },
            onPin = { onPin(targetMsg) },
            onEdit = { onEdit(targetMsg) },
            onDelete = { onDelete(targetMsg) }
        )
    }

    // Floating Quick Reaction Bar anchored to the primary selected message bubble
    if (isSelectionMode && emojiPickerTargetMessage == null && primarySelectedMsg != null) {
        val anchorBounds = anchoredBoundsMap[primarySelectedMsg.id]
        if (anchorBounds != null) {
            val chosenSet = remember(primarySelectedMsg.reactions) {
                primarySelectedMsg.reactions.filter { it.isChosen }.map { it.emoji }.toSet()
            }
            FloatingReactionBarPopup(
                anchorBounds = anchorBounds,
                chosenEmojis = chosenSet,
                onEmojiSelected = { emoji ->
                    onToggleReaction(primarySelectedMsg, emoji)
                    clearSelection()
                },
                onOpenEmojiPicker = {
                    emojiPickerTargetMessage = primarySelectedMsg
                },
                onDismissRequest = { clearSelection() }
            )
        }
    }

    emojiPickerTargetMessage?.let { targetMsg ->
        ReactionEmojiPickerSheet(
            onEmojiSelected = { emoji ->
                onToggleReaction(targetMsg, emoji)
                clearSelection()
            },
            onDismiss = { emojiPickerTargetMessage = null }
        )
    }

    extras.forwardRequest?.let { fwd ->
        ForwardChatPickerSheet(
            forwardRequest = fwd,
            chats = allChats,
            chatFolders = chatFolders,
            folderChatsMap = folderChatsMap,
            savedMessagesChatId = savedMessagesChatId,
            onLoadFolderChats = onLoadFolderChats,
            onDismiss = onDismissForward,
            onSelectChats = onExecuteForward,
            onSystemShare = {
                val shareBody = fwd.messages
                    .mapNotNull { m -> m.text.ifBlank { m.fileName }.takeIf { it.isNotBlank() } }
                    .joinToString("\n")
                if (shareBody.isNotBlank()) {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareBody)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "Share message"))
                    }
                }
            }
        )
    }

    extras.threadComments?.let { threadState ->
        ChannelCommentsSheet(
            state = threadState,
            onSendComment = onSendComment,
            onDismiss = onCloseComments
        )
    }

    if (extras.isMembersOpen) {
        GroupMembersDialog(
            chatTitle = chat.title,
            members = extras.members,
            isLoading = extras.isLoadingMembers,
            canRestrict = channelRights.canRestrict,
            onRestrict = onRestrictMember,
            onBan = onBanMember,
            onRestore = onRestoreMember,
            onDismiss = onCloseMembers
        )
    }

    webAppSession?.let { session ->
        BotWebAppOverlay(
            session = session,
            onClose = onCloseWebApp
        )
    }

    if (showLocationDialog) {
        LocationSendDialog(
            onDismiss = { showLocationDialog = false },
            onSendLocation = { lat, lon ->
                showLocationDialog = false
                onSendLocation(lat, lon)
            }
        )
    }

    if (showContactDialog) {
        ContactSendDialog(
            onDismiss = { showContactDialog = false },
            onSendContact = { phone, first, last ->
                showContactDialog = false
                onSendContact(phone, first, last)
            }
        )
    }

    if (showReportDialog) {
        ReportChatDialog(
            chatTitle = chat.title,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason ->
                showReportDialog = false
                onReportChat(reason)
            }
        )
    }

    if (showLeaveConfirm) {
        LeaveChatConfirmDialog(
            chat = chat,
            onDismiss = { showLeaveConfirm = false },
            onConfirm = {
                showLeaveConfirm = false
                onLeaveChat()
            }
        )
    }

    if (showAttachmentSheet) {
        ChatAttachmentSheet(
            recentAttachFiles = recentAttachFiles,
            onRefreshRecentFiles = onRefreshRecentAttachFiles,
            onPickGalleryUris = { uris -> onSendAttachments(uris) },
            onPickDocumentUris = { uris -> onSendAttachments(uris) },
            onSendRecentLocalFile = onSendLocalAttachFile,
            onSendLocation = onSendLocation,
            onSendArticle = onSendArticle,
            onSendPoll = onSendPoll,
            onSendContact = onSendContact,
            onDismiss = { showAttachmentSheet = false }
        )
    }
}

@Composable
private fun AttachmentOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = label, tint = LocalKDriveColors.current.telegramAccent)
            Spacer(modifier = Modifier.width(14.dp))
            Text(label, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun ChannelReadOnlyBar(
    isMuted: Boolean,
    hasDiscussionGroup: Boolean,
    isDark: Boolean,
    onToggleMute: () -> Unit,
    onOpenDiscuss: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    Surface(
        color = if (isDark) Color(0xFF17212B) else MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(
                color = if (isDark) Color(0xFF0E1621) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onToggleMute,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("channel_mute_footer_btn")
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isMuted) "UNMUTE" else "MUTE")
                }

                if (hasDiscussionGroup) {
                    OutlinedButton(
                        onClick = onOpenDiscuss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("channel_discuss_footer_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Chat,
                            contentDescription = null,
                            tint = kColors.telegramAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("DISCUSS", color = kColors.telegramAccent)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatComposerBar(
    chatId: Long,
    isBot: Boolean,
    isGroup: Boolean,
    botCommands: List<BotCommandUi>,
    botMenuButton: BotMenuButtonUi?,
    replyKeyboard: List<List<ReplyButtonUi>>,
    mentionCandidates: List<String>,
    showBotCommandsPopup: Boolean,
    onToggleBotCommandsPopup: () -> Unit,
    onOpenBotWebApp: (String, String) -> Unit,
    onClickReplyButton: (ReplyButtonUi) -> Unit,
    editingMessage: ChatMessageUi?,
    isDark: Boolean,
    isRecordingVoice: Boolean,
    recordingSeconds: Int,
    onDraftChange: (String) -> Unit,
    onSendText: (String) -> Unit,
    onOpenAttachSheet: () -> Unit,
    onRequestMicPermission: () -> Unit,
    hasMicPermission: () -> Boolean,
    onMicPermissionNeeded: () -> Unit,
    onStartVoiceRecord: () -> Unit,
    onStopAndSendVoiceRecord: () -> Unit,
    onCancelVoiceRecord: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    var messageDraft by remember(chatId) { mutableStateOf("") }
    var showEmojiBar by remember(chatId) { mutableStateOf(false) }

    LaunchedEffect(editingMessage?.id) {
        if (editingMessage != null) {
            messageDraft = editingMessage.text
        }
    }

    val matchingCommands = remember(messageDraft, botCommands, showBotCommandsPopup) {
        when {
            showBotCommandsPopup -> botCommands
            isBot && messageDraft.startsWith("/") -> {
                val filter = messageDraft.removePrefix("/").lowercase()
                botCommands.filter { it.command.lowercase().contains(filter) }
            }
            else -> emptyList()
        }
    }

    val mentionQuery = remember(messageDraft, isGroup) {
        if (!isGroup) null
        else {
            val match = Regex("(?:^|\\s)@([A-Za-z0-9_]*)$").find(messageDraft)
            match?.groupValues?.getOrNull(1)
        }
    }
    val matchingMentions = remember(mentionQuery, mentionCandidates) {
        if (mentionQuery == null) emptyList()
        else mentionCandidates.filter { it.lowercase().contains(mentionQuery.lowercase()) }.take(5)
    }

    Surface(
        color = if (isDark) Color(0xFF0E1624) else MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Emoji Quick Picker Row
            androidx.compose.animation.AnimatedVisibility(visible = showEmojiBar) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDark) Color(0xFF151F2E) else Color(0xFFF3F6FA))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("😀", "😂", "❤️", "🔥", "👍", "👏", "😍", "🥳", "🎵", "🎧", "✨", "🙏", "😎", "⚡").forEach { em ->
                        Text(
                            text = em,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val updated = "$messageDraft$em"
                                    messageDraft = updated
                                    onDraftChange(updated)
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Bot Slash Commands Popup
            androidx.compose.animation.AnimatedVisibility(visible = matchingCommands.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .background(if (isDark) Color(0xFF1E2B38) else Color(0xFFF6F9FC)),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(matchingCommands, key = { it.command }) { cmd ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSendText("/${cmd.command.trimStart('/')}") }
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "/${cmd.command.trimStart('/')}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = kColors.telegramAccent
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = cmd.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Group @mention Autocomplete Popup
            androidx.compose.animation.AnimatedVisibility(visible = matchingMentions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDark) Color(0xFF1E2B38) else Color(0xFFF6F9FC))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    matchingMentions.forEach { handle ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = kColors.telegramAccent.copy(alpha = 0.16f),
                            modifier = Modifier.clickable {
                                val updated = messageDraft.replace(Regex("@[A-Za-z0-9_]*$"), "@$handle ")
                                messageDraft = updated
                                onDraftChange(updated)
                            }
                        ) {
                            Text(
                                text = "@$handle",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = kColors.telegramAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = if (isDark) Color(0xFF16202F) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                if (isBot && botMenuButton != null) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = VioletBubbleStart,
                        modifier = Modifier
                            .padding(end = 6.dp, bottom = 5.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onOpenBotWebApp(botMenuButton.url, botMenuButton.text) }
                            .testTag("bot_menu_webapp_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Menu, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = botMenuButton.text,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                } else if (isBot && botCommands.isNotEmpty()) {
                    IconButton(
                        onClick = onToggleBotCommandsPopup,
                        modifier = Modifier.testTag("bot_commands_menu_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = "Bot commands",
                            tint = VioletBubbleStart
                        )
                    }
                }

                if (isRecordingVoice) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            val mins = recordingSeconds / 60
                            val secs = recordingSeconds % 60
                            Text(
                                text = "Recording %d:%02d · Release to send".format(mins, secs),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(min = 0.dp),
                        shape = RoundedCornerShape(24.dp),
                        color = if (isDark) Color(0xFF1A2332) else Color(0xFFF1F4F8)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { showEmojiBar = !showEmojiBar },
                                modifier = Modifier.size(38.dp).testTag("chat_emoji_toggle_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEmotions,
                                    contentDescription = "Emoji",
                                    tint = if (showEmojiBar) VioletBubbleStart else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp, vertical = 8.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (messageDraft.isEmpty()) {
                                    Text(
                                        text = if (isBot) "Message or /command" else "Message",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                BasicTextField(
                                    value = messageDraft,
                                    onValueChange = {
                                        messageDraft = it
                                        onDraftChange(it)
                                    },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(VioletBubbleStart),
                                    maxLines = 5,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("chat_message_input")
                                )
                            }
                            if (isBot && botCommands.isNotEmpty() && messageDraft.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White.copy(alpha = 0.08f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onToggleBotCommandsPopup)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("/", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = kColors.telegramAccent)
                                }
                            }
                            IconButton(
                                onClick = onOpenAttachSheet,
                                modifier = Modifier.size(38.dp).testTag("chat_attach_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AttachFile,
                                    contentDescription = "Attach file",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                if (messageDraft.isNotBlank() && !isRecordingVoice) {
                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                val outgoing = messageDraft
                                messageDraft = ""
                                showEmojiBar = false
                                onSendText(outgoing)
                            }
                            .testTag("chat_send_btn"),
                        shape = CircleShape,
                        color = VioletBubbleStart
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send message",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                } else {
                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .pointerInput(chatId) {
                                detectTapGestures(
                                    onPress = {
                                        if (!hasMicPermission()) {
                                            onMicPermissionNeeded()
                                            onRequestMicPermission()
                                            return@detectTapGestures
                                        }
                                        onStartVoiceRecord()
                                        val released = tryAwaitRelease()
                                        if (released) {
                                            onStopAndSendVoiceRecord()
                                        } else {
                                            onCancelVoiceRecord()
                                        }
                                    }
                                )
                            }
                            .testTag("chat_voice_mic_btn"),
                        shape = CircleShape,
                        color = if (isRecordingVoice) {
                            MaterialTheme.colorScheme.error
                        } else if (isDark) {
                            Color(0xFF1A2332)
                        } else {
                            Color(0xFFEAF0F6)
                        }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Hold to record voice message",
                                tint = if (isRecordingVoice) Color.White else VioletBubbleStart,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }
                }
            }

            // Custom Bot Reply Keyboard Grid below composer
            if (isBot && replyKeyboard.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDark) Color(0xFF141E28) else Color(0xFFF3F6FA))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    replyKeyboard.take(4).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.forEach { btn ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isDark) Color(0xFF22303F) else Color.White,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onClickReplyButton(btn) }
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = btn.text,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DateSeparatorPill(
    label: String,
    isDark: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isDark) Color(0xAA182533) else Color(0x8832495E)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = Color.White,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleRow(
    msg: ChatMessageUi,
    isChannel: Boolean,
    isBot: Boolean,
    hasLinkedComments: Boolean,
    resolvedAvatarPath: String?,
    isDark: Boolean,
    gradientBubblesEnabled: Boolean,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    showSenderName: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    isPlayingVoice: Boolean,
    isThisAudioLoaded: Boolean,
    isThisAudioPlaying: Boolean,
    isThisAudioBuffering: Boolean,
    audioProgressFraction: Float,
    audioPositionMs: Long,
    audioDurationMs: Long,
    onPlayVoiceNote: () -> Unit,
    onToggleAudioInline: () -> Unit,
    onOpenAudioFullScreen: () -> Unit,
    onFindMusic: () -> Unit,
    onVotePoll: (Int) -> Unit,
    onOpenAttachment: () -> Unit,
    onSwipeToReply: () -> Unit,
    onClickBubble: () -> Unit,
    onOpenMenu: () -> Unit,
    onQuickEditOrReply: () -> Unit,
    onLongClickBubble: () -> Unit,
    onBoundsChanged: (IntRect) -> Unit,
    onToggleReaction: (String) -> Unit,
    onQuickForward: () -> Unit,
    onOpenComments: () -> Unit,
    onClickInlineButton: (InlineButtonUi) -> Unit
) {
    val context = LocalContext.current
    val kColors = LocalKDriveColors.current
    val isOutgoing = msg.isOutgoing && !isChannel
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val dragOffsetPx = remember(msg.id) { Animatable(0f) }
    val maxDragPx = with(density) { 68.dp.toPx() }
    val triggerThresholdPx = with(density) { 48.dp.toPx() }
    var triggeredHaptic by remember(msg.id) { mutableStateOf(false) }

    val bubbleBrush = when {
        isOutgoing && gradientBubblesEnabled -> Brush.linearGradient(listOf(VioletBubbleStart, VioletBubbleEnd))
        isOutgoing -> SolidColor(VioletBubbleEnd)
        !isOutgoing && isDark -> SolidColor(DarkIncomingBubble)
        else -> SolidColor(Color.White)
    }
    val bubbleText = when {
        isOutgoing -> Color.White
        isDark -> Color(0xFFF3F4F6)
        else -> Color(0xFF101820)
    }
    val metaText = if (isOutgoing || isDark) Color.White.copy(alpha = 0.68f) else Color(0xFF6B7C8C)

    if (msg.mediaType == MessageMediaType.CALL || msg.mediaType == MessageMediaType.SYSTEM) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isDark) Color(0xAA182533) else Color(0xAA32495E)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (msg.mediaType == MessageMediaType.CALL) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = null,
                            tint = kColors.onlineGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = if (msg.mediaType == MessageMediaType.CALL) {
                            "${msg.text} · ${formatMessageTime(msg.dateSec)}"
                        } else {
                            msg.text
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }
        return
    }

    val bubbleShape = if (isOutgoing) {
        RoundedCornerShape(
            topStart = 18.dp,
            topEnd = if (isFirstInGroup) 18.dp else 7.dp,
            bottomStart = 18.dp,
            bottomEnd = if (isLastInGroup) 4.dp else 7.dp
        )
    } else {
        RoundedCornerShape(
            topStart = if (isFirstInGroup) 18.dp else 7.dp,
            topEnd = 18.dp,
            bottomStart = if (isLastInGroup) 4.dp else 7.dp,
            bottomEnd = 18.dp
        )
    }

    val senderPalette = remember {
        listOf(
            Color(0xFF5EB5F7),
            Color(0xFF7BC862),
            Color(0xFFE5A046),
            Color(0xFFB683E6),
            Color(0xFF4CC6D9),
            Color(0xFFEC709B)
        )
    }
    val senderNameColor = if (isDark) {
        senderPalette[(abs(msg.senderId) % senderPalette.size).toInt()]
    } else {
        kColors.telegramAccent
    }
    val mentionColor = if (isOutgoing) Color(0xFFBCE3FF) else kColors.telegramAccent

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isSelectionMode) {
                    Modifier.clickable(onClick = onClickBubble)
                } else {
                    Modifier.pointerInput(msg.id) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragOffsetPx.value >= triggerThresholdPx) {
                                    onSwipeToReply()
                                }
                                triggeredHaptic = false
                                scope.launch { dragOffsetPx.animateTo(0f, animationSpec = tween(180)) }
                            },
                            onDragCancel = {
                                triggeredHaptic = false
                                scope.launch { dragOffsetPx.animateTo(0f, animationSpec = tween(180)) }
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                val next = (dragOffsetPx.value + dragAmount).coerceIn(0f, maxDragPx)
                                scope.launch { dragOffsetPx.snapTo(next) }
                                if (!triggeredHaptic && next >= triggerThresholdPx) {
                                    triggeredHaptic = true
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        )
                    }
                }
            )
    ) {
        val replyProgress = (dragOffsetPx.value / triggerThresholdPx).coerceIn(0f, 1f)
        if (replyProgress > 0.08f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .size(30.dp)
                    .alpha(replyProgress)
                    .clip(CircleShape)
                    .background(kColors.telegramAccent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Reply,
                    contentDescription = "Reply",
                    tint = kColors.telegramAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(dragOffsetPx.value.roundToInt(), 0) },
            horizontalAlignment = if (isOutgoing) Alignment.End else Alignment.Start
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (isOutgoing) Arrangement.End else Arrangement.Start,
                verticalAlignment = Alignment.Bottom
            ) {
                androidx.compose.animation.AnimatedVisibility(visible = isSelectionMode) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .padding(start = 2.dp, end = 6.dp, bottom = 6.dp)
                                .size(22.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected message",
                                    tint = Color(0xFF5BBF4E),
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                                )
                            }
                        }
                    }
                }

                if (!isOutgoing) {
                    if (isLastInGroup) {
                        ChatAvatar(
                            title = msg.senderName,
                            avatarPath = resolvedAvatarPath,
                            chatId = if (msg.senderId != 0L) msg.senderId else msg.chatId,
                            sizeDp = 34
                        )
                    } else {
                        Spacer(modifier = Modifier.width(34.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }

                if (msg.mediaType == MessageMediaType.DOCUMENT && isOutgoing && !isSelectionMode) {
                    Surface(
                        shape = CircleShape,
                        color = if (isDark) Color(0xCC1E2632) else Color(0xCCFFFFFF),
                        modifier = Modifier
                            .padding(end = 6.dp, bottom = 4.dp)
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onQuickEditOrReply)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Reply or edit",
                                tint = if (isDark) Color.White.copy(alpha = 0.85f) else kColors.telegramAccent,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.widthIn(
                        min = if (msg.mediaType == MessageMediaType.DOCUMENT) 232.dp else 84.dp,
                        max = if (isChannel) 326.dp else 306.dp
                    )
                ) {
                    if (msg.mediaType == MessageMediaType.DOCUMENT) {
                        val fileExt = msg.fileName.substringAfterLast('.', "")
                            .ifBlank { msg.mimeType.substringAfterLast('/', "") }
                            .uppercase()
                            .ifBlank { "FILE" }
                        val isLocalDownloaded = !msg.localPath.isNullOrBlank() && File(msg.localPath).exists()
                        val rightRoleBadge = msg.senderRoleBadge
                            ?: msg.authorSignature?.takeIf { it.isNotBlank() }
                            ?: if (isChannel) "Admin" else null
                        FileMessageBubble(
                            fileName = msg.fileName.ifBlank { "Attachment" },
                            fileSize = Formatters.formatBytes(msg.fileSizeBytes),
                            fileType = fileExt,
                            isOutgoing = isOutgoing,
                            time = formatMessageTime(msg.dateSec),
                            thumbnailUrl = msg.thumbnailPath,
                            isRead = msg.isRead,
                            isSending = msg.isSending,
                            isFailed = msg.isFailed,
                            isEdited = msg.isEdited,
                            isDownloaded = isLocalDownloaded,
                            caption = msg.text,
                            mentionColor = mentionColor,
                            isDark = isDark,
                            gradientBubblesEnabled = gradientBubblesEnabled,
                            isChannel = isChannel,
                            viewCount = msg.viewCount,
                            senderName = msg.senderName,
                            showSenderName = showSenderName,
                            senderNameColor = senderNameColor,
                            senderRoleBadge = rightRoleBadge,
                            forwardedFromTitle = msg.forwardedFromTitle,
                            replyToSenderName = msg.replyToSenderName,
                            replyToSnippet = msg.replyToSnippet,
                            reactions = msg.reactions,
                            hasLinkedComments = hasLinkedComments,
                            replyCount = msg.replyCount,
                            bubbleShape = bubbleShape,
                            isSelected = isSelected,
                            bubbleTag = "message_bubble_${msg.id}",
                            onOpenFile = {
                                if (isSelectionMode) onClickBubble() else onOpenAttachment()
                            },
                            onOpenMenu = {
                                if (isSelectionMode) onClickBubble() else onOpenMenu()
                            },
                            onClickBubble = onClickBubble,
                            onLongClickBubble = onLongClickBubble,
                            onQuickForward = onQuickForward,
                            onToggleReaction = onToggleReaction,
                            onOpenComments = onOpenComments,
                            onBoundsChanged = onBoundsChanged
                        )
                    } else {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                val pos = coords.positionInWindow()
                                val sz = coords.size
                                onBoundsChanged(
                                    IntRect(
                                        left = pos.x.roundToInt(),
                                        top = pos.y.roundToInt(),
                                        right = (pos.x + sz.width).roundToInt(),
                                        bottom = (pos.y + sz.height).roundToInt()
                                    )
                                )
                            }
                            .clip(bubbleShape)
                            .background(bubbleBrush)
                            .then(
                                if (isSelected) {
                                    Modifier
                                        .background(Color(0xFF4BA3F2).copy(alpha = 0.16f))
                                        .border(
                                            width = 1.5.dp,
                                            color = Color(0xFF5BBF4E).copy(alpha = 0.85f),
                                            shape = bubbleShape
                                        )
                                } else Modifier
                            )
                            .combinedClickable(
                                onClick = onClickBubble,
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onLongClickBubble()
                                }
                            )
                            .testTag("message_bubble_${msg.id}"),
                        shape = bubbleShape,
                        color = Color.Transparent,
                        shadowElevation = if (isDark) 0.dp else 1.dp
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            if (!msg.forwardedFromTitle.isNullOrBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Forward,
                                        contentDescription = "Forwarded",
                                        tint = if (isOutgoing) Color.White.copy(alpha = 0.85f) else VioletBubbleStart,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Forwarded from ${msg.forwardedFromTitle}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isOutgoing) Color.White.copy(alpha = 0.85f) else VioletBubbleStart,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            val rightRoleBadge = msg.senderRoleBadge
                                ?: msg.authorSignature?.takeIf { it.isNotBlank() }
                                ?: if (isChannel) "Admin" else null

                            if (showSenderName || (isChannel && rightRoleBadge != null)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (showSenderName) {
                                        Text(
                                            text = msg.senderName,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = senderNameColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                    if (rightRoleBadge != null) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isOutgoing) Color.White.copy(alpha = 0.16f) else VioletBubbleStart.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = rightRoleBadge,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (isOutgoing) Color.White else VioletBubbleStart,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                            }

                            if (msg.replyToMessageId > 0L && (!msg.replyToSnippet.isNullOrBlank() || !msg.replyToSenderName.isNullOrBlank())) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 5.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (isOutgoing || isDark) Color.White.copy(alpha = 0.12f) else kColors.telegramAccent.copy(alpha = 0.1f)
                                        )
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.5.dp)
                                            .height(26.dp)
                                            .background(
                                                if (isOutgoing) Color.White else kColors.telegramAccent,
                                                RoundedCornerShape(2.dp)
                                            )
                                    )
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Column {
                                        Text(
                                            text = msg.replyToSenderName ?: "Reply",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (isOutgoing) Color.White else kColors.telegramAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = msg.replyToSnippet ?: "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = metaText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            when (msg.mediaType) {
                                MessageMediaType.PHOTO -> {
                                    val imageFile = msg.localPath?.takeIf { File(it).exists() }
                                        ?: msg.thumbnailPath?.takeIf { File(it).exists() }
                                    val mediaHeight = if (isChannel) 220.dp else 190.dp
                                    if (imageFile != null) {
                                        AsyncImage(
                                            model = File(imageFile),
                                            contentDescription = "Photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(mediaHeight)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable(onClick = onOpenAttachment)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(140.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isDark) Color(0xFF182230) else Color(0xFFE6EDF5))
                                                .clickable(onClick = onOpenAttachment),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Image,
                                                    contentDescription = "Photo preview",
                                                    tint = metaText,
                                                    modifier = Modifier.size(28.dp)
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text("Tap to view photo", color = bubbleText, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                    if (msg.text.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = formatMentionHighlightedText(msg.text, mentionColor),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = bubbleText
                                        )
                                    }
                                }

                                MessageMediaType.VIDEO -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(if (isChannel) 210.dp else 180.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isDark) Color(0xFF182230) else Color(0xFFE6EDF5))
                                            .clickable(onClick = onOpenAttachment)
                                            .testTag("chat_video_thumb_${msg.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val thumb = msg.thumbnailPath?.takeIf { File(it).exists() }
                                        if (thumb != null) {
                                            AsyncImage(
                                                model = File(thumb),
                                                contentDescription = "Video thumbnail",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.62f),
                                            modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Play video",
                                                tint = Color.White,
                                                modifier = Modifier
                                                    .padding(10.dp)
                                                    .size(30.dp)
                                            )
                                        }
                                        if (msg.durationSec > 0) {
                                            Text(
                                                text = Formatters.formatVideoTime(msg.durationSec * 1000L),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(8.dp)
                                                    .background(Color.Black.copy(alpha = 0.58f), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (msg.text.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = formatMentionHighlightedText(msg.text, mentionColor),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = bubbleText
                                        )
                                    }
                                }

                                MessageMediaType.VOICE -> {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(onClick = onPlayVoiceNote)
                                            .padding(vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isOutgoing) Color.White.copy(alpha = 0.22f) else kColors.telegramAccent.copy(alpha = 0.2f),
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = if (isPlayingVoice) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = "Play voice note",
                                                    tint = if (isOutgoing) Color.White else kColors.telegramAccent
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Rounded.GraphicEq,
                                                    contentDescription = null,
                                                    tint = bubbleText,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Voice Message", style = MaterialTheme.typography.labelLarge, color = bubbleText)
                                            }
                                            Text("${msg.durationSec}s", style = MaterialTheme.typography.labelSmall, color = metaText)
                                        }
                                    }
                                }

                                MessageMediaType.LOCATION -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isOutgoing || isDark) Color.Black.copy(alpha = 0.18f) else Color(0xFFF2F5F8))
                                            .clickable {
                                                val geoUri = Uri.parse("geo:${msg.latitude},${msg.longitude}?q=${msg.latitude},${msg.longitude}")
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                                                }
                                            }
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Rounded.LocationOn,
                                            contentDescription = "Location pin",
                                            tint = kColors.onlineGreen,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text("Location", style = MaterialTheme.typography.labelLarge, color = bubbleText)
                                            Text(
                                                text = "${"%.4f".format(msg.latitude)}, ${"%.4f".format(msg.longitude)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = metaText
                                            )
                                        }
                                    }
                                }

                                MessageMediaType.CONTACT -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isOutgoing || isDark) Color.Black.copy(alpha = 0.18f) else Color(0xFFF2F5F8))
                                            .clickable {
                                                if (msg.contactPhone.isNotBlank()) {
                                                    runCatching {
                                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${msg.contactPhone}")))
                                                    }
                                                }
                                            }
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Rounded.PersonAdd,
                                            contentDescription = "Shared contact",
                                            tint = kColors.telegramAccent,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(msg.contactName.ifBlank { "Contact" }, style = MaterialTheme.typography.labelLarge, color = bubbleText)
                                            if (msg.contactPhone.isNotBlank()) {
                                                Text(msg.contactPhone, style = MaterialTheme.typography.labelSmall, color = metaText)
                                            }
                                        }
                                    }
                                }

                                MessageMediaType.AUDIO -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (isOutgoing || isDark) Color.Black.copy(alpha = 0.2f) else Color(0xFFF2F5F8))
                                            .clickable(onClick = onOpenAudioFullScreen)
                                            .padding(10.dp)
                                            .testTag("chat_audio_card_${msg.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Circular Play/Pause Button with Progress Ring
                                            Box(
                                                modifier = Modifier
                                                    .size(46.dp)
                                                    .clip(CircleShape)
                                                    .background(VioletBubbleStart.copy(alpha = 0.22f))
                                                    .clickable(onClick = onToggleAudioInline),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isThisAudioBuffering) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.fillMaxSize(),
                                                        color = VioletBubbleStart,
                                                        trackColor = Color.White.copy(alpha = 0.14f),
                                                        strokeWidth = 2.5.dp
                                                    )
                                                } else {
                                                    CircularProgressIndicator(
                                                        progress = { if (isThisAudioLoaded) audioProgressFraction else 0f },
                                                        modifier = Modifier.fillMaxSize(),
                                                        color = VioletBubbleStart,
                                                        trackColor = Color.White.copy(alpha = 0.14f),
                                                        strokeWidth = 2.5.dp
                                                    )
                                                }
                                                Icon(
                                                    imageVector = if (isThisAudioPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = if (isThisAudioPlaying) "Pause track" else "Play track",
                                                    tint = if (isOutgoing) Color.White else VioletBubbleStart,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = msg.audioTitle.ifBlank { msg.fileName.substringBeforeLast(".") },
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = bubbleText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = msg.audioPerformer.ifBlank { msg.senderName },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = metaText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${Formatters.formatBytes(msg.fileSizeBytes)} · ${Formatters.formatDuration((audioPositionMs / 1000L).toInt())} / ${Formatters.formatDuration((audioDurationMs / 1000L).toInt())}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = metaText
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        LinearProgressIndicator(
                                            progress = { if (isThisAudioLoaded) audioProgressFraction else 0f },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(3.dp)
                                                .clip(RoundedCornerShape(2.dp)),
                                            color = VioletBubbleStart,
                                            trackColor = Color.White.copy(alpha = 0.14f)
                                        )
                                        if (isBot) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(VioletBubbleStart.copy(alpha = 0.18f))
                                                    .clickable(onClick = onFindMusic)
                                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.MusicNote,
                                                    contentDescription = "Find Music",
                                                    tint = if (isOutgoing) Color.White else VioletBubbleStart,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Find Music",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = if (isOutgoing) Color.White else VioletBubbleStart
                                                )
                                            }
                                        }
                                    }
                                    if (msg.text.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = formatMentionHighlightedText(msg.text, mentionColor),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = bubbleText
                                        )
                                    }
                                }

                                MessageMediaType.POLL -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = msg.pollQuestion.ifBlank { "Poll" },
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = bubbleText
                                        )
                                        Text(
                                            text = "${if (msg.pollIsAnonymous) "Anonymous Poll" else "Public Poll"} · ${msg.pollTotalVoters} votes",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = metaText
                                        )
                                        if (msg.text.isNotBlank()) {
                                            Text(
                                                text = msg.text,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = metaText
                                            )
                                        }
                                        val hasVotedAny = msg.pollOptions.any { it.isChosen }
                                        msg.pollOptions.forEach { opt ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (opt.isChosen) VioletBubbleStart.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable(enabled = !msg.pollIsClosed) { onVotePoll(opt.index) }
                                            ) {
                                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        if (opt.isChosen) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.CheckCircle,
                                                                contentDescription = "Selected",
                                                                tint = VioletBubbleStart,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                        }
                                                        Text(
                                                            text = opt.text,
                                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                            color = bubbleText,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        if (hasVotedAny || msg.pollIsClosed) {
                                                            Text(
                                                                text = "${opt.votePercentage}%",
                                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                                color = VioletBubbleStart
                                                            )
                                                        }
                                                    }
                                                    if (hasVotedAny || msg.pollIsClosed) {
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        LinearProgressIndicator(
                                                            progress = { (opt.votePercentage / 100f).coerceIn(0f, 1f) },
                                                            modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                                                            color = VioletBubbleStart,
                                                            trackColor = Color.White.copy(alpha = 0.14f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                else -> {
                                    Text(
                                        text = formatMentionHighlightedText(msg.text, mentionColor),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = bubbleText
                                    )
                                }
                            }

                            // Emoji Reactions Row (Channel & Group posts)
                            if (msg.reactions.isNotEmpty() || isChannel) {
                                Spacer(modifier = Modifier.height(5.dp))
                                val quickEmojis = remember(msg.reactions) {
                                    val base = mutableListOf("👍", "❤️", "🔥")
                                    msg.reactions.forEach { if (it.emoji !in base) base.add(it.emoji) }
                                    base.take(5)
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    quickEmojis.forEach { em ->
                                        val existing = msg.reactions.firstOrNull { it.emoji == em }
                                        val count = existing?.count ?: 0
                                        val chosen = existing?.isChosen == true
                                        if (count > 0 || isChannel) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = when {
                                                    chosen -> kColors.telegramAccent.copy(alpha = 0.28f)
                                                    isDark -> Color.White.copy(alpha = 0.08f)
                                                    else -> Color(0xFFEAEFF5)
                                                },
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { onToggleReaction(em) }
                                            ) {
                                                Text(
                                                    text = if (count > 0) "$em $count" else em,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (chosen) kColors.telegramAccent else bubbleText,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(3.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isChannel) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Forward,
                                        contentDescription = "Forward post",
                                        tint = metaText,
                                        modifier = Modifier
                                            .size(15.dp)
                                            .clickable(onClick = onQuickForward)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    if (msg.viewCount > 0) {
                                        Icon(
                                            imageVector = Icons.Rounded.RemoveRedEye,
                                            contentDescription = "Views",
                                            tint = metaText,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = formatCompactCount(msg.viewCount),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = metaText
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                }
                                if (msg.isEdited) {
                                    Text(
                                        text = "edited",
                                        style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                                        color = metaText
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = formatMessageTime(msg.dateSec),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = metaText
                                )
                                if (isOutgoing) {
                                    Spacer(modifier = Modifier.width(3.dp))
                                    val statusIcon = when {
                                        msg.isSending -> Icons.Rounded.Schedule
                                        msg.isRead -> Icons.Rounded.DoneAll
                                        else -> Icons.Rounded.Done
                                    }
                                    Icon(
                                        imageVector = statusIcon,
                                        contentDescription = if (msg.isRead) "Read" else "Sent",
                                        tint = when {
                                            msg.isFailed -> MaterialTheme.colorScheme.error
                                            msg.isRead && isDark -> Color(0xFF6BB7F7)
                                            msg.isRead -> Color.White
                                            else -> metaText
                                        },
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            // Channel Comments Thread Bar
                            if (hasLinkedComments) {
                                Spacer(modifier = Modifier.height(6.dp))
                                HorizontalDivider(color = metaText.copy(alpha = 0.2f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onOpenComments)
                                        .padding(top = 6.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                                        contentDescription = null,
                                        tint = kColors.telegramAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (msg.replyCount > 0) "${msg.replyCount} Comments" else "Leave a Comment",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = kColors.telegramAccent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "›",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = kColors.telegramAccent
                                    )
                                }
                            }
                        }
                    }
                    }

                    // Inline Bot Keyboard Rows directly below bubble
                    if (msg.inlineButtons.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            msg.inlineButtons.forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    row.forEach { btn ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isDark) Color(0xCC1E2C3A) else Color(0xCCFFFFFF),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { onClickInlineButton(btn) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (btn.kind == InlineButtonKind.WEB_APP) {
                                                    Icon(
                                                        Icons.Rounded.Web,
                                                        contentDescription = null,
                                                        tint = kColors.telegramAccent,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                }
                                                Text(
                                                    text = btn.text,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                                    color = if (isDark) Color.White else kColors.telegramAccent,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (msg.mediaType == MessageMediaType.DOCUMENT && !isOutgoing && !isSelectionMode) {
                    Surface(
                        shape = CircleShape,
                        color = if (isDark) Color(0xCC1E2632) else Color(0xCCFFFFFF),
                        modifier = Modifier
                            .padding(start = 6.dp, bottom = 4.dp)
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onQuickForward)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Forward,
                                contentDescription = "Forward file",
                                tint = if (isDark) Color.White.copy(alpha = 0.85f) else kColors.telegramAccent,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatMentionHighlightedText(text: String, mentionColor: Color): AnnotatedString {
    val mentionRegex = Regex("@[A-Za-z0-9_]{3,}")
    return buildAnnotatedString {
        var cursor = 0
        mentionRegex.findAll(text).forEach { match ->
            if (match.range.first > cursor) {
                append(text.substring(cursor, match.range.first))
            }
            withStyle(SpanStyle(color = mentionColor, fontWeight = FontWeight.SemiBold)) {
                append(match.value)
            }
            cursor = match.range.last + 1
        }
        if (cursor < text.length) {
            append(text.substring(cursor))
        }
    }
}

private fun formatCompactCount(count: Int): String {
    return when {
        count >= 1_000_000 -> "${"%.1f".format(count / 1_000_000f)}M"
        count >= 1_000 -> "${"%.1f".format(count / 1_000f)}K"
        else -> count.toString()
    }
}

private fun isSameCalendarDay(secA: Int, secB: Int): Boolean {
    if (secA <= 0 || secB <= 0) return true
    val calA = Calendar.getInstance().apply { timeInMillis = secA.toLong() * 1000L }
    val calB = Calendar.getInstance().apply { timeInMillis = secB.toLong() * 1000L }
    return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
        calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
}

private fun formatDateHeader(dateSec: Int): String {
    if (dateSec <= 0) return ""
    val target = Calendar.getInstance().apply { timeInMillis = dateSec.toLong() * 1000L }
    val today = Calendar.getInstance()
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    return when {
        target.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
            target.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) -> "Today"
        target.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) &&
            target.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR) -> "Yesterday"
        target.get(Calendar.YEAR) == today.get(Calendar.YEAR) -> {
            SimpleDateFormat("MMMM d", Locale.getDefault()).format(target.time)
        }
        else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(target.time)
    }
}

private fun formatMessageTime(dateSec: Int): String {
    if (dateSec <= 0) return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(dateSec.toLong() * 1000L))
}
