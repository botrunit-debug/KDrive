package com.khcloudfile.kdrive.ui.messages

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.data.local.db.ChatCategory
import com.khcloudfile.kdrive.data.telegram.ChatLinkItem
import com.khcloudfile.kdrive.data.telegram.ChatMessageUi
import com.khcloudfile.kdrive.data.telegram.ChatProfileInfo
import com.khcloudfile.kdrive.data.telegram.MessageMediaType
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import java.io.File

private enum class ProfileSharedTab(val label: String) {
    MEDIA("Media"),
    FILES("Files"),
    LINKS("Links"),
    GROUPS("Groups")
}

@Composable
fun ChatProfileOverlay(
    profileInfo: ChatProfileInfo,
    onClose: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenSearch: () -> Unit,
    onViewMembers: () -> Unit,
    onOpenChat: (Long) -> Unit,
    onOpenMessageMediaOrFile: (ChatMessageUi) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val kColors = LocalKDriveColors.current
    val chat = profileInfo.chat
    val category = runCatching { ChatCategory.valueOf(chat.category) }.getOrDefault(ChatCategory.PRIVATE)

    var selectedTab by remember { mutableStateOf(ProfileSharedTab.MEDIA) }
    var copiedNotice by remember { mutableStateOf(false) }

    BackHandler(onBack = onClose)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top App Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("profile_back_btn")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Chat Info",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        onClose()
                        onOpenSearch()
                    },
                    modifier = Modifier.testTag("profile_search_btn")
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search in chat")
                }
            }
        }

        // Profile Hero Section
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ChatAvatar(
                    title = chat.title,
                    avatarPath = chat.avatarPath,
                    chatId = chat.chatId,
                    showOnlineDot = category == ChatCategory.PRIVATE && chat.isOnline,
                    sizeDp = 84
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (category == ChatCategory.CHANNEL) {
                        Icon(
                            Icons.Rounded.Campaign,
                            contentDescription = null,
                            tint = kColors.telegramAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    } else if (category == ChatCategory.BOT) {
                        Icon(
                            Icons.Rounded.SmartToy,
                            contentDescription = null,
                            tint = kColors.chipVideos,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = chat.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (profileInfo.isBot) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = kColors.chipVideos.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "BOT",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = kColors.chipVideos,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = chat.statusText.ifBlank { "last seen recently" },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (category == ChatCategory.PRIVATE && chat.isOnline) {
                        kColors.onlineGreen
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Quick Action Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProfileQuickActionPill(
                        icon = if (profileInfo.isMuted) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications,
                        label = if (profileInfo.isMuted) "Unmute" else "Mute",
                        accent = if (profileInfo.isMuted) MaterialTheme.colorScheme.error else kColors.telegramAccent,
                        onClick = onToggleMute,
                        tag = "profile_mute_btn"
                    )
                    ProfileQuickActionPill(
                        icon = Icons.Rounded.Search,
                        label = "Search",
                        accent = kColors.telegramAccent,
                        onClick = {
                            onClose()
                            onOpenSearch()
                        },
                        tag = "profile_quick_search_btn"
                    )
                    if (profileInfo.canViewMembers) {
                        ProfileQuickActionPill(
                            icon = Icons.Rounded.Group,
                            label = "Members",
                            accent = kColors.onlineGreen,
                            onClick = onViewMembers,
                            tag = "profile_members_btn"
                        )
                    }
                }
            }
        }

        // Description + Telegram Link Info Section
        if (profileInfo.description.isNotBlank() || profileInfo.telegramLink.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (profileInfo.description.isNotBlank()) {
                        Column {
                            Text(
                                text = "Description",
                                style = MaterialTheme.typography.labelMedium,
                                color = kColors.telegramAccent
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = profileInfo.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (profileInfo.description.isNotBlank() && profileInfo.telegramLink.isNotBlank()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    }

                    if (profileInfo.telegramLink.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    clipboard.setText(AnnotatedString(profileInfo.telegramLink))
                                    copiedNotice = true
                                }
                                .padding(vertical = 4.dp)
                                .testTag("profile_tg_link_row"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Telegram Link",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = kColors.telegramAccent
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = profileInfo.telegramLink,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (copiedNotice) {
                                Text(
                                    text = "Copied",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = kColors.onlineGreen
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy Telegram link",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Animated Sliding Media | Files | Links Sub-Tabs
        val tabs = remember(category, profileInfo.isBot) {
            if (category == ChatCategory.PRIVATE && !profileInfo.isBot) {
                listOf(ProfileSharedTab.MEDIA, ProfileSharedTab.FILES, ProfileSharedTab.LINKS, ProfileSharedTab.GROUPS)
            } else {
                listOf(ProfileSharedTab.MEDIA, ProfileSharedTab.FILES, ProfileSharedTab.LINKS)
            }
        }
        val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val tabWidth = maxWidth / tabs.size
                val indicatorOffset by animateDpAsState(
                    targetValue = tabWidth * selectedIndex,
                    animationSpec = tween(durationMillis = 240),
                    label = "profile_tab_indicator"
                )
                Column {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        tabs.forEach { tab ->
                            val isSelected = selectedTab == tab
                            val count = when (tab) {
                                ProfileSharedTab.MEDIA -> profileInfo.mediaItems.size
                                ProfileSharedTab.FILES -> profileInfo.fileItems.size
                                ProfileSharedTab.LINKS -> profileInfo.linkItems.size
                                ProfileSharedTab.GROUPS -> profileInfo.commonGroups.size
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedTab = tab }
                                    .padding(vertical = 12.dp)
                                    .testTag("profile_tab_${tab.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (count > 0) "${tab.label} ($count)" else tab.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isSelected) kColors.telegramAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                }
            }
        }

        // Animated Content Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (profileInfo.isLoadingContent) {
                CircularProgressIndicator(
                    color = kColors.telegramAccent,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(160)) },
                    label = "profile_shared_content"
                ) { tab ->
                    when (tab) {
                        ProfileSharedTab.MEDIA -> {
                            if (profileInfo.mediaItems.isEmpty()) {
                                EmptySharedState("No shared photos or videos")
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(3),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    items(profileInfo.mediaItems, key = { it.id }) { msg ->
                                        MediaGridCell(
                                            msg = msg,
                                            onClick = { onOpenMessageMediaOrFile(msg) }
                                        )
                                    }
                                }
                            }
                        }

                        ProfileSharedTab.FILES -> {
                            if (profileInfo.fileItems.isEmpty()) {
                                EmptySharedState("No shared files yet")
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(profileInfo.fileItems, key = { it.id }) { msg ->
                                        SharedFileRow(
                                            msg = msg,
                                            onClick = { onOpenMessageMediaOrFile(msg) }
                                        )
                                    }
                                }
                            }
                        }

                        ProfileSharedTab.LINKS -> {
                            if (profileInfo.linkItems.isEmpty()) {
                                EmptySharedState("No shared links found")
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(profileInfo.linkItems, key = { "${it.messageId}_${it.url}" }) { item ->
                                        SharedLinkRow(
                                            item = item,
                                            onClick = {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(item.url))
                                                    )
                                                }.onFailure {
                                                    clipboard.setText(AnnotatedString(item.url))
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        ProfileSharedTab.GROUPS -> {
                            if (profileInfo.commonGroups.isEmpty()) {
                                EmptySharedState("No groups in common")
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(profileInfo.commonGroups, key = { it.chatId }) { grp ->
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                                    RoundedCornerShape(14.dp)
                                                )
                                                .clickable {
                                                    onClose()
                                                    onOpenChat(grp.chatId)
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                ChatAvatar(
                                                    title = grp.title,
                                                    avatarPath = grp.avatarPath,
                                                    chatId = grp.chatId,
                                                    sizeDp = 42
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = grp.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (grp.memberCount > 0) {
                                                        Text(
                                                            text = "${grp.memberCount} members",
                                                            style = MaterialTheme.typography.bodySmall,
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
        }
    }
}

@Composable
private fun ProfileQuickActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.14f),
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = accent
            )
        }
    }
}

@Composable
private fun MediaGridCell(
    msg: ChatMessageUi,
    onClick: () -> Unit
) {
    val thumbPath = msg.thumbnailPath?.takeIf { File(it).exists() }
        ?: msg.localPath?.takeIf { File(it).exists() }
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
    ) {
        if (thumbPath != null) {
            AsyncImage(
                model = File(thumbPath),
                contentDescription = msg.fileName.ifBlank { "Shared media" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (msg.mediaType == MessageMediaType.VIDEO) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.58f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Video", tint = Color.White)
            }
            if (msg.durationSec > 0) {
                Text(
                    text = Formatters.formatVideoTime(msg.durationSec * 1000L),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun SharedFileRow(
    msg: ChatMessageUi,
    onClick: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(kColors.telegramAccent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.InsertDriveFile,
                    contentDescription = null,
                    tint = kColors.telegramAccent
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = msg.fileName.ifBlank { "Document" },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${Formatters.formatBytes(msg.fileSizeBytes)} · ${formatChatTimestamp(msg.dateSec)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SharedLinkRow(
    item: ChatLinkItem,
    onClick: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(kColors.onlineGreen.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Link, contentDescription = null, tint = kColors.onlineGreen)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.url,
                    style = MaterialTheme.typography.titleSmall,
                    color = kColors.telegramAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.snippet.isNotBlank()) {
                    Text(
                        text = item.snippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptySharedState(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
