package com.khcloudfile.kdrive.ui.messages

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.khcloudfile.kdrive.core.ThemeMode
import com.khcloudfile.kdrive.data.local.db.ChatCategory
import com.khcloudfile.kdrive.data.local.db.ChatEntity
import com.khcloudfile.kdrive.data.telegram.ActiveStoryViewerState
import com.khcloudfile.kdrive.data.telegram.ChatStoriesUi
import com.khcloudfile.kdrive.data.telegram.SearchFilterTab
import com.khcloudfile.kdrive.data.telegram.SearchMessageHit
import com.khcloudfile.kdrive.ui.components.ShimmerBox
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun MessagesScreen(
    uiState: MessagesUiState,
    onSelectSubTab: (MessageSubTab) -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onSelectSearchFilter: (SearchFilterTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenStory: (ChatStoriesUi) -> Unit,
    onOpenChat: (Long) -> Unit,
    onToggleDayNight: () -> Unit,
    onOpenSavedMessages: () -> Unit,
    onToggleAnonymousStoryView: () -> Unit,
    onToggleGhostMode: () -> Unit,
    onTogglePinChat: (Long, Boolean) -> Unit,
    onToggleMuteChat: (Long) -> Unit,
    onSelectCustomFolder: (Int?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val kColors = LocalKDriveColors.current
    var showOverflowMenu by remember { mutableStateOf(false) }

    if (uiState.isSearchOpen) {
        GlobalTelegramSearchOverlay(
            uiState = uiState,
            onSelectFilter = onSelectSearchFilter,
            onQueryChange = onSearchQueryChange,
            onClose = onCloseSearch,
            onOpenChat = onOpenChat,
            modifier = modifier
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // 1. Top Bar Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Messages",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            if (uiState.ghostMode || uiState.anonymousStoryView) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = kColors.telegramAccent.copy(alpha = 0.16f),
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (uiState.ghostMode) Icons.Rounded.Security else Icons.Rounded.VisibilityOff,
                            contentDescription = "Privacy mode active",
                            tint = kColors.telegramAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (uiState.ghostMode) "Ghost" else "Anon",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = kColors.telegramAccent
                        )
                    }
                }
            }
            if (uiState.totalUnread > 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = kColors.onlineGreen.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${uiState.totalUnread}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = kColors.onlineGreen,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { showOverflowMenu = true },
                    modifier = Modifier.testTag("messages_top_menu_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Telegram Options",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                DropdownMenu(
                    expanded = showOverflowMenu,
                    onDismissRequest = { showOverflowMenu = false }
                ) {
                    val isDark = uiState.themeMode == ThemeMode.DARK
                    DropdownMenuItem(
                        text = { Text(if (isDark) "Day Mode" else "Night Mode") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            showOverflowMenu = false
                            onToggleDayNight()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Saved Messages") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Bookmark, contentDescription = null)
                        },
                        onClick = {
                            showOverflowMenu = false
                            onOpenSavedMessages()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("View Stories Anonymously") },
                        leadingIcon = {
                            Icon(Icons.Rounded.VisibilityOff, contentDescription = null)
                        },
                        trailingIcon = {
                            if (uiState.anonymousStoryView) {
                                Icon(Icons.Rounded.Check, contentDescription = "Enabled", tint = kColors.telegramAccent)
                            }
                        },
                        onClick = {
                            showOverflowMenu = false
                            onToggleAnonymousStoryView()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Ghost Mode") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Security, contentDescription = null)
                        },
                        trailingIcon = {
                            if (uiState.ghostMode) {
                                Icon(Icons.Rounded.Check, contentDescription = "Enabled", tint = kColors.telegramAccent)
                            }
                        },
                        onClick = {
                            showOverflowMenu = false
                            onToggleGhostMode()
                        }
                    )
                }
            }
        }

        // 2. Search Box right below Top Bar ("Search Chats")
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(46.dp)
                .clip(RoundedCornerShape(23.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(23.dp))
                .clickable(onClick = onOpenSearch)
                .testTag("messages_search_button"),
            shape = RoundedCornerShape(23.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search Chats",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Search Chats",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 3. Telegram Stories Strip above Sub-tabs (ONLY shown when stories exist!)
        androidx.compose.animation.AnimatedVisibility(visible = uiState.stories.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(uiState.stories, key = { it.posterChatId }) { storyGroup ->
                    StoryAvatarItem(
                        storyGroup = storyGroup,
                        onClick = { onOpenStory(storyGroup) }
                    )
                }
            }
        }

        // 4. Animated Sub-tabs with Unread Counts: All | Channels | Groups | Bots | Private
        val unreadCounts = remember(
            uiState.allChats,
            uiState.channels,
            uiState.groups,
            uiState.bots,
            uiState.privateChats
        ) {
            mapOf(
                MessageSubTab.ALL to uiState.allChats.count { it.unreadCount > 0 },
                MessageSubTab.CHANNELS to uiState.channels.count { it.unreadCount > 0 },
                MessageSubTab.GROUPS to uiState.groups.count { it.unreadCount > 0 },
                MessageSubTab.BOTS to uiState.bots.count { it.unreadCount > 0 },
                MessageSubTab.PRIVATE to uiState.privateChats.count { it.unreadCount > 0 }
            )
        }

        AnimatedMessagesSubTabs(
            selectedTab = uiState.selectedSubTab,
            selectedFolderId = uiState.selectedFolderId,
            customFolders = uiState.chatFolders,
            unreadCounts = unreadCounts,
            onSelectTab = onSelectSubTab,
            onSelectFolder = onSelectCustomFolder,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(6.dp))

        // 5. Auto-updating Cross-fading / Sliding Sub-tab Content
        val contentKey: Any = uiState.selectedFolderId ?: uiState.selectedSubTab
        AnimatedContent(
            targetState = contentKey,
            transitionSpec = {
                fadeIn() togetherWith fadeOut()
            },
            label = "messages_subtab_content",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { activeKey ->
            val tab = (activeKey as? MessageSubTab) ?: MessageSubTab.ALL
            val chats = if (activeKey is Int) {
                uiState.selectedFolderChats
            } else {
                when (tab) {
                    MessageSubTab.ALL -> uiState.allChats
                    MessageSubTab.CHANNELS -> uiState.channels
                    MessageSubTab.GROUPS -> uiState.groups
                    MessageSubTab.BOTS -> uiState.bots
                    MessageSubTab.PRIVATE -> uiState.privateChats
                }
            }

            when {
                uiState.isLoadingChats && chats.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        repeat(6) {
                            ShimmerBox(modifier = Modifier.fillMaxWidth().height(72.dp), cornerRadius = 18.dp)
                        }
                    }
                }
                chats.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = when (tab) {
                                    MessageSubTab.ALL -> Icons.Rounded.Forum
                                    MessageSubTab.CHANNELS -> Icons.Rounded.Campaign
                                    MessageSubTab.GROUPS -> Icons.Rounded.Group
                                    MessageSubTab.BOTS -> Icons.Rounded.SmartToy
                                    MessageSubTab.PRIVATE -> Icons.Rounded.Forum
                                },
                                contentDescription = null,
                                tint = kColors.telegramAccent,
                                modifier = Modifier.size(46.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No ${tab.label} chats yet",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Chats update automatically as new messages arrive on Telegram.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(chats, key = { it.chatId }) { chat ->
                            ChatListItem(
                                chat = chat,
                                activeActionLabel = uiState.typingStates[chat.chatId],
                                onClick = { onOpenChat(chat.chatId) },
                                onTogglePin = { onTogglePinChat(chat.chatId, chat.isPinned) },
                                onToggleMute = { onToggleMuteChat(chat.chatId) }
                            )
                        }
                        item { Spacer(modifier = Modifier.height(14.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryAvatarItem(
    storyGroup: ChatStoriesUi,
    onClick: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    val ringBrush = if (storyGroup.hasUnread) {
        Brush.linearGradient(listOf(kColors.telegramAccent, kColors.onlineGreen))
    } else {
        Brush.linearGradient(listOf(MaterialTheme.colorScheme.outline, MaterialTheme.colorScheme.outline))
    }

    Column(
        modifier = Modifier
            .width(66.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("story_item_${storyGroup.posterChatId}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .border(2.5.dp, ringBrush, CircleShape)
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            ChatAvatar(
                title = storyGroup.title,
                avatarPath = storyGroup.avatarPath,
                chatId = storyGroup.posterChatId,
                sizeDp = 50
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = storyGroup.title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun StoryViewerOverlay(
    viewer: ActiveStoryViewerState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val kColors = LocalKDriveColors.current
    BackHandler(onBack = onClose)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when {
                viewer.isLoadingMedia -> {
                    CircularProgressIndicator(color = kColors.telegramAccent)
                }
                viewer.mediaPath != null && File(viewer.mediaPath).exists() && !viewer.isVideo -> {
                    AsyncImage(
                        model = File(viewer.mediaPath),
                        contentDescription = viewer.chatStories.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                viewer.mediaPath != null && viewer.isVideo -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                        Text(
                            text = "Video Story Ready",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = File(viewer.mediaPath).name,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                }
                else -> {
                    Text(
                        text = viewer.caption.ifBlank { "Story preview unavailable" },
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(onClick = onPrevious)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(onClick = onNext)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                viewer.chatStories.stories.forEachIndexed { idx, _ ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                if (idx <= viewer.currentIndex) Color.White else Color.White.copy(alpha = 0.35f)
                            )
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChatAvatar(
                    title = viewer.chatStories.title,
                    avatarPath = viewer.chatStories.avatarPath,
                    chatId = viewer.chatStories.posterChatId,
                    sizeDp = 36
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = viewer.chatStories.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close story", tint = Color.White)
                }
            }
        }

        if (viewer.caption.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Text(
                    text = viewer.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun AnimatedMessagesSubTabs(
    selectedTab: MessageSubTab,
    selectedFolderId: Int?,
    customFolders: List<com.khcloudfile.kdrive.data.telegram.ChatFolderUi>,
    unreadCounts: Map<MessageSubTab, Int>,
    onSelectTab: (MessageSubTab) -> Unit,
    onSelectFolder: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val kColors = LocalKDriveColors.current
    val baseTabs = MessageSubTab.entries
    val selectedIndex = if (selectedFolderId != null) {
        val folderIdx = customFolders.indexOfFirst { it.id == selectedFolderId }
        if (folderIdx >= 0) baseTabs.size + folderIdx else selectedTab.ordinal
    } else {
        selectedTab.ordinal
    }

    ScrollableTabRow(
        selectedTabIndex = selectedIndex,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        edgePadding = 12.dp,
        divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)) },
        indicator = { tabPositions ->
            if (selectedIndex in tabPositions.indices) {
                Box(
                    Modifier
                        .tabIndicatorOffset(tabPositions[selectedIndex])
                        .height(3.dp)
                        .padding(horizontal = 10.dp)
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                        .background(kColors.telegramAccent)
                )
            }
        }
    ) {
        baseTabs.forEach { tab ->
            val selected = selectedFolderId == null && tab == selectedTab
            val badgeCount = unreadCounts[tab] ?: 0
            Tab(
                selected = selected,
                onClick = { onSelectTab(tab) },
                modifier = Modifier.testTag("messages_subtab_${tab.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) kColors.telegramAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    if (badgeCount > 0) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) kColors.telegramAccent else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = badgeCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
        customFolders.forEach { folder ->
            val selected = selectedFolderId == folder.id
            Tab(
                selected = selected,
                onClick = { onSelectFolder(folder.id) },
                modifier = Modifier.testTag("messages_folder_tab_${folder.id}")
            ) {
                Text(
                    text = folder.title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (selected) kColors.telegramAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatListItem(
    chat: ChatEntity,
    activeActionLabel: String?,
    onClick: () -> Unit,
    onTogglePin: (() -> Unit)? = null,
    onToggleMute: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val kColors = LocalKDriveColors.current
    val category = runCatching { ChatCategory.valueOf(chat.category) }.getOrDefault(ChatCategory.PRIVATE)
    var showContextMenu by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        if (onTogglePin != null || onToggleMute != null) {
                            showContextMenu = true
                        }
                    }
                )
                .testTag("chat_item_${chat.chatId}"),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChatAvatar(
                    title = chat.title,
                    avatarPath = chat.avatarPath,
                    chatId = chat.chatId,
                    showOnlineDot = category == ChatCategory.PRIVATE && chat.isOnline,
                    sizeDp = 50
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (category == ChatCategory.CHANNEL) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = "Channel",
                                tint = kColors.telegramAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        } else if (category == ChatCategory.BOT || chat.isBot) {
                            Icon(
                                imageVector = Icons.Rounded.SmartToy,
                                contentDescription = "Bot",
                                tint = kColors.chipVideos,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = chat.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (chat.isMuted) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = "Muted",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (chat.isPinned) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Pinned",
                                tint = kColors.telegramAccent.copy(alpha = 0.85f),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        if (chat.lastMessageDateSec > 0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = formatChatTimestamp(chat.lastMessageDateSec),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (chat.unreadCount > 0 && !chat.isMuted) kColors.onlineGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val subtitle = activeActionLabel ?: chat.lastMessagePreview.ifBlank { chat.statusText.ifBlank { "No messages yet" } }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (activeActionLabel != null) kColors.onlineGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (chat.unreadMentionCount > 0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(21.dp)
                                    .clip(CircleShape)
                                    .background(kColors.telegramAccent),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "@",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                        if (chat.unreadCount > 0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (chat.isMuted) MaterialTheme.colorScheme.surfaceVariant else kColors.onlineGreen)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (chat.unreadCount > 9999) "${chat.unreadCount / 1000}k" else chat.unreadCount.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (chat.isMuted) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        DropdownMenu(
            expanded = showContextMenu,
            onDismissRequest = { showContextMenu = false }
        ) {
            onTogglePin?.let { pinFn ->
                DropdownMenuItem(
                    text = { Text(if (chat.isPinned) "Unpin Chat" else "Pin to Top") },
                    onClick = {
                        showContextMenu = false
                        pinFn()
                    }
                )
            }
            onToggleMute?.let { muteFn ->
                DropdownMenuItem(
                    text = { Text(if (chat.isMuted) "Unmute Notifications" else "Mute Notifications") },
                    onClick = {
                        showContextMenu = false
                        muteFn()
                    }
                )
            }
        }
    }
}

@Composable
fun ChatAvatar(
    title: String,
    avatarPath: String?,
    chatId: Long,
    showOnlineDot: Boolean = false,
    sizeDp: Int = 46
) {
    val kColors = LocalKDriveColors.current
    val palette = remember {
        listOf(
            Color(0xFF2B6CB0),
            Color(0xFF0F766E),
            Color(0xFF6D28D9),
            Color(0xFFC2410C),
            Color(0xFFBE185D),
            Color(0xFF1D4ED8)
        )
    }
    val bgColor = palette[(abs(chatId) % palette.size).toInt()]
    val initials = remember(title) {
        val parts = title.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.isNotEmpty() -> parts[0].take(2).uppercase()
            else -> "T"
        }
    }

    Box(modifier = Modifier.size(sizeDp.dp)) {
        if (!avatarPath.isNullOrBlank() && File(avatarPath).exists()) {
            AsyncImage(
                model = File(avatarPath),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(bgColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    style = (if (sizeDp <= 36) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall)
                        .copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }

        if (showOnlineDot) {
            Box(
                modifier = Modifier
                    .size((sizeDp * 0.28f).dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(kColors.onlineGreen)
            )
        }
    }
}

@Composable
private fun GlobalTelegramSearchOverlay(
    uiState: MessagesUiState,
    onSelectFilter: (SearchFilterTab) -> Unit,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onOpenChat: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val kColors = LocalKDriveColors.current
    val focusRequester = remember { FocusRequester() }

    BackHandler(onBack = onClose)

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("global_search_back_btn")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close search")
            }
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onQueryChange,
                placeholder = { Text("Search Chats, Messages, Media, Links...") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .testTag("global_search_input")
            )
        }

        // Unified Filter Tabs: Chats | Messages | Media | Links
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val filters = SearchFilterTab.entries
            val tabWidth = maxWidth / filters.size
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * uiState.searchFilterTab.ordinal,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "global_search_filter_indicator"
            )
            Column {
                Row(modifier = Modifier.fillMaxWidth()) {
                    filters.forEach { tab ->
                        val selected = tab == uiState.searchFilterTab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectFilter(tab) }
                                .padding(vertical = 10.dp)
                                .testTag("search_filter_${tab.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) kColors.telegramAccent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(3.dp)) {
                    Box(
                        modifier = Modifier
                            .offset(x = indicatorOffset)
                            .width(tabWidth)
                            .height(3.dp)
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                            .background(kColors.telegramAccent)
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

        // Quick Recent Chats Row
        val recentPeers = remember(uiState.allChats) { uiState.allChats.take(10) }
        if (uiState.searchQuery.isBlank() && recentPeers.isNotEmpty()) {
            Text(
                text = "Recent",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(recentPeers, key = { "rec_${it.chatId}" }) { chat ->
                    Column(
                        modifier = Modifier
                            .width(60.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenChat(chat.chatId) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ChatAvatar(
                            title = chat.title,
                            avatarPath = chat.avatarPath,
                            chatId = chat.chatId,
                            sizeDp = 48
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = chat.title,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
        }

        if (uiState.isSearching) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = kColors.telegramAccent, modifier = Modifier.size(28.dp))
            }
        } else if (uiState.searchQuery.isBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = kColors.telegramAccent,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Search Telegram", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Filter across Chats, Messages, Shared Media, and Links.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val res = uiState.searchResults
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (uiState.searchFilterTab) {
                    SearchFilterTab.CHATS -> {
                        if (res.myChats.isNotEmpty()) {
                            item {
                                Text(
                                    "Chats, Contacts & Groups",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = kColors.telegramAccent
                                )
                            }
                            items(res.myChats, key = { "my_${it.chatId}" }) { chat ->
                                ChatListItem(
                                    chat = chat,
                                    activeActionLabel = uiState.typingStates[chat.chatId],
                                    onClick = { onOpenChat(chat.chatId) }
                                )
                            }
                        }
                        if (res.publicChats.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "Global Search",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = kColors.telegramAccent
                                )
                            }
                            items(res.publicChats, key = { "pub_${it.chatId}" }) { chat ->
                                ChatListItem(
                                    chat = chat,
                                    activeActionLabel = null,
                                    onClick = { onOpenChat(chat.chatId) }
                                )
                            }
                        }
                        if (res.messages.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "Messages",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = kColors.telegramAccent
                                )
                            }
                            items(res.messages, key = { "msg_${it.chatId}_${it.messageId}" }) { hit ->
                                SearchMessageHitCard(hit = hit, onClick = { onOpenChat(hit.chatId) })
                            }
                        }
                        if (res.myChats.isEmpty() && res.publicChats.isEmpty() && res.messages.isEmpty()) {
                            item { EmptySearchNotice(uiState.searchQuery) }
                        }
                    }

                    SearchFilterTab.MESSAGES -> {
                        if (res.messages.isEmpty()) {
                            item { EmptySearchNotice(uiState.searchQuery) }
                        } else {
                            items(res.messages, key = { "fmsg_${it.chatId}_${it.messageId}" }) { hit ->
                                SearchMessageHitCard(hit = hit, onClick = { onOpenChat(hit.chatId) })
                            }
                        }
                    }

                    SearchFilterTab.MEDIA -> {
                        if (res.mediaMessages.isEmpty()) {
                            item { EmptySearchNotice(uiState.searchQuery) }
                        } else {
                            items(res.mediaMessages, key = { "fmed_${it.chatId}_${it.messageId}" }) { hit ->
                                SearchMessageHitCard(hit = hit, onClick = { onOpenChat(hit.chatId) })
                            }
                        }
                    }

                    SearchFilterTab.LINKS -> {
                        if (res.linkMessages.isEmpty()) {
                            item { EmptySearchNotice(uiState.searchQuery) }
                        } else {
                            items(res.linkMessages, key = { "flnk_${it.chatId}_${it.messageId}" }) { hit ->
                                SearchMessageHitCard(hit = hit, onClick = { onOpenChat(hit.chatId) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySearchNotice(query: String) {
    Text(
        "No results found for \"$query\"",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 24.dp)
    )
}

@Composable
private fun SearchMessageHitCard(
    hit: SearchMessageHit,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChatAvatar(title = hit.chatTitle, avatarPath = hit.avatarPath, chatId = hit.chatId, sizeDp = 42)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = hit.chatTitle,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatChatTimestamp(hit.dateSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = hit.previewText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

fun formatChatTimestamp(dateSec: Int): String {
    if (dateSec <= 0) return ""
    val date = Date(dateSec.toLong() * 1000L)
    val now = Calendar.getInstance()
    val cal = Calendar.getInstance().apply { time = date }
    return when {
        now.get(Calendar.YEAR) == cal.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == cal.get(Calendar.DAY_OF_YEAR) -> {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
        }
        now.get(Calendar.YEAR) == cal.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) - cal.get(Calendar.DAY_OF_YEAR) < 7 -> {
            SimpleDateFormat("EEE", Locale.getDefault()).format(date)
        }
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
    }
}
