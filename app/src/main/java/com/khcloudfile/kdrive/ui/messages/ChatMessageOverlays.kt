package com.khcloudfile.kdrive.ui.messages

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.khcloudfile.kdrive.data.local.db.ChatCategory
import com.khcloudfile.kdrive.data.local.db.ChatEntity
import com.khcloudfile.kdrive.data.telegram.ChatFolderUi
import com.khcloudfile.kdrive.data.telegram.ChatMessageUi
import com.khcloudfile.kdrive.data.telegram.MessageMediaType
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageActionSheet(
    message: ChatMessageUi,
    allowEdit: Boolean = message.isOutgoing && message.mediaType == MessageMediaType.TEXT && message.text.isNotBlank(),
    allowPin: Boolean = true,
    allowDelete: Boolean = true,
    onDismiss: () -> Unit,
    onReply: () -> Unit,
    onCopyText: () -> Unit,
    onCopyLink: () -> Unit,
    onForward: () -> Unit,
    onProForward: () -> Unit,
    onSaveMessage: () -> Unit,
    onPin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDownloadMedia: (() -> Unit)? = null,
    onAddAudioToPlaylist: (() -> Unit)? = null
) {
    val kColors = LocalKDriveColors.current
    val canCopyText = message.text.isNotBlank() || message.fileName.isNotBlank()
    val canEdit = allowEdit && message.mediaType == MessageMediaType.TEXT && message.text.isNotBlank()
    val isDownloadableMedia = message.mediaType in setOf(
        MessageMediaType.PHOTO,
        MessageMediaType.VIDEO,
        MessageMediaType.VOICE,
        MessageMediaType.AUDIO,
        MessageMediaType.DOCUMENT
    ) && (message.tdFileId > 0 || !message.localPath.isNullOrBlank())
    val lowerFile = message.fileName.lowercase()
    val isAudioAddable = message.mediaType == MessageMediaType.AUDIO ||
        (message.mediaType == MessageMediaType.DOCUMENT &&
            (message.mimeType.startsWith("audio/", ignoreCase = true) ||
                lowerFile.endsWith(".mp3") || lowerFile.endsWith(".m4a") ||
                lowerFile.endsWith(".flac") || lowerFile.endsWith(".wav") ||
                lowerFile.endsWith(".aac") || lowerFile.endsWith(".ogg")))

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp)
        ) {
            // Message preview snippet
            val preview = message.text.ifBlank { message.fileName }.ifBlank { message.mediaType.name.lowercase() }
            Text(
                text = preview,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            MessageActionRow(
                icon = Icons.AutoMirrored.Rounded.Reply,
                label = "Reply",
                tag = "msg_action_reply",
                onClick = {
                    onDismiss()
                    onReply()
                }
            )
            if (canCopyText) {
                MessageActionRow(
                    icon = Icons.Rounded.ContentCopy,
                    label = "Copy",
                    tag = "msg_action_copy",
                    onClick = {
                        onDismiss()
                        onCopyText()
                    }
                )
            }
            MessageActionRow(
                icon = Icons.Rounded.Link,
                label = "Copy Link",
                tag = "msg_action_copy_link",
                onClick = {
                    onDismiss()
                    onCopyLink()
                }
            )
            MessageActionRow(
                icon = Icons.AutoMirrored.Rounded.Forward,
                label = "Forward",
                tag = "msg_action_forward",
                onClick = {
                    onDismiss()
                    onForward()
                }
            )
            MessageActionRow(
                icon = Icons.Rounded.Shield,
                label = "Pro Forward",
                subtitle = "Hide sender & quote attribution",
                tint = kColors.telegramAccent,
                tag = "msg_action_pro_forward",
                onClick = {
                    onDismiss()
                    onProForward()
                }
            )
            MessageActionRow(
                icon = Icons.Rounded.BookmarkBorder,
                label = "Save Message",
                tag = "msg_action_save",
                onClick = {
                    onDismiss()
                    onSaveMessage()
                }
            )
            if (isDownloadableMedia && onDownloadMedia != null) {
                MessageActionRow(
                    icon = Icons.Rounded.Download,
                    label = "Download to Transfers",
                    tint = kColors.telegramAccent,
                    tag = "msg_action_download",
                    onClick = {
                        onDismiss()
                        onDownloadMedia()
                    }
                )
            }
            if (isAudioAddable && onAddAudioToPlaylist != null) {
                MessageActionRow(
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    label = "Add to Music Playlist",
                    tint = kColors.telegramAccent,
                    tag = "msg_action_add_playlist",
                    onClick = {
                        onDismiss()
                        onAddAudioToPlaylist()
                    }
                )
            }
            if (allowPin) {
                MessageActionRow(
                    icon = Icons.Rounded.PushPin,
                    label = "Pin",
                    tag = "msg_action_pin",
                    onClick = {
                        onDismiss()
                        onPin()
                    }
                )
            }
            if (canEdit) {
                MessageActionRow(
                    icon = Icons.Rounded.Edit,
                    label = "Edit",
                    tag = "msg_action_edit",
                    onClick = {
                        onDismiss()
                        onEdit()
                    }
                )
            }
            if (allowDelete) {
                MessageActionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "Delete",
                    tint = MaterialTheme.colorScheme.error,
                    tag = "msg_action_delete",
                    onClick = {
                        onDismiss()
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun MessageActionRow(
    icon: ImageVector,
    label: String,
    subtitle: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = tint
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForwardChatPickerSheet(
    forwardRequest: ForwardRequest,
    chats: List<ChatEntity>,
    chatFolders: List<ChatFolderUi> = emptyList(),
    folderChatsMap: Map<Int, List<ChatEntity>> = emptyMap(),
    savedMessagesChatId: Long? = null,
    onLoadFolderChats: (Int) -> Unit = {},
    onDismiss: () -> Unit,
    onSelectChats: (targetChatIds: List<Long>, includeText: Boolean, includeQuote: Boolean) -> Unit,
    onSystemShare: (() -> Unit)? = null
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectAllMode by remember { mutableStateOf(false) }
    var includeText by remember { mutableStateOf(true) }
    var includeQuote by remember(forwardRequest.isProForward) { mutableStateOf(!forwardRequest.isProForward) }
    var selectedChipKey by remember { mutableStateOf("ALL") }
    var selectedChatIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var forwardingChatId by remember { mutableStateOf<Long?>(null) }

    val baseChatsForChip = remember(selectedChipKey, chats, chatFolders, folderChatsMap) {
        when {
            selectedChipKey == "ALL" -> chats
            selectedChipKey == "BOT" -> chats.filter { it.category == ChatCategory.BOT.name || it.isBot }
            selectedChipKey == "CHANNEL" -> chats.filter { it.category == ChatCategory.CHANNEL.name }
            selectedChipKey == "GROUP" -> chats.filter { it.category == ChatCategory.GROUP.name }
            selectedChipKey == "PRIVATE" -> chats.filter { it.category == ChatCategory.PRIVATE.name && !it.isBot }
            selectedChipKey.startsWith("FOLDER_") -> {
                val fid = selectedChipKey.removePrefix("FOLDER_").toIntOrNull()
                val loaded = fid?.let { folderChatsMap[it] }
                if (!loaded.isNullOrEmpty()) {
                    loaded
                } else {
                    val folder = chatFolders.firstOrNull { it.id == fid }
                    if (folder == null) chats
                    else chats.filter { c ->
                        (folder.includeBots && (c.isBot || c.category == ChatCategory.BOT.name)) ||
                            (folder.includeChannels && c.category == ChatCategory.CHANNEL.name) ||
                            (folder.includeGroups && c.category == ChatCategory.GROUP.name) ||
                            ((folder.includeContacts || folder.includeNonContacts) && c.category == ChatCategory.PRIVATE.name)
                    }
                }
            }
            else -> chats
        }
    }

    val savedId = savedMessagesChatId ?: SAVED_MESSAGES_SENTINEL_ID
    val includeSavedCard = remember(selectedChipKey, searchQuery) {
        val chipAllowsSaved = selectedChipKey == "ALL" || selectedChipKey == "PRIVATE"
        val queryAllowsSaved = searchQuery.isBlank() ||
            "saved messages".contains(searchQuery.trim().lowercase())
        chipAllowsSaved && queryAllowsSaved
    }

    val filteredChats = remember(baseChatsForChip, searchQuery, savedMessagesChatId) {
        val q = searchQuery.trim().lowercase()
        baseChatsForChip.filter { chat ->
            val isSavedDuplicate = savedMessagesChatId != null && chat.chatId == savedMessagesChatId
            val matchesQuery = q.isBlank() ||
                chat.title.lowercase().contains(q) ||
                chat.username.lowercase().contains(q)
            !isSavedDuplicate && matchesQuery
        }
    }

    val allVisibleTargetIds = remember(includeSavedCard, savedId, filteredChats) {
        buildList {
            if (includeSavedCard) add(savedId)
            filteredChats.forEach { add(it.chatId) }
        }
    }

    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1E1E24),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 8.dp)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF565B66))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .padding(horizontal = 14.dp)
                .padding(bottom = 18.dp)
        ) {
            // Fixed Top Row: Search Bar ("Send to...") + All / Text / Quote Switches
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF2B2D36),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Rounded.Search,
                            contentDescription = "Search chats",
                            tint = Color(0xFF8E95A2),
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF8E95A2)
                                )
                            }
                            androidx.compose.foundation.text.BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFF4BA3F2)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("forward_search_input")
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            androidx.compose.material3.IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = androidx.compose.material.icons.Icons.Rounded.Close,
                                    contentDescription = "Clear",
                                    tint = Color(0xFF8E95A2),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }

                ForwardCompactToggleSwitch(
                    label = "All",
                    checked = selectAllMode,
                    testTag = "forward_toggle_all",
                    onCheckedChange = { checked ->
                        selectAllMode = checked
                        selectedChatIds = if (checked) allVisibleTargetIds.toSet() else emptySet()
                    }
                )
                ForwardCompactToggleSwitch(
                    label = "Text",
                    checked = includeText,
                    testTag = "forward_toggle_text",
                    onCheckedChange = { includeText = it }
                )
                ForwardCompactToggleSwitch(
                    label = "Quote",
                    checked = includeQuote,
                    testTag = "forward_toggle_quote",
                    onCheckedChange = { includeQuote = it }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Horizontal Category & Custom Folder Filter Chips
            val chipItems = remember(chatFolders) {
                buildList {
                    add("ALL" to "All")
                    add("BOT" to "Bots")
                    add("CHANNEL" to "Channels")
                    add("GROUP" to "Groups")
                    add("PRIVATE" to "Private")
                    chatFolders.forEach { folder ->
                        add("FOLDER_${folder.id}" to folder.title)
                    }
                }
            }
            androidx.compose.foundation.lazy.LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(chipItems.size) { index ->
                    val (key, label) = chipItems[index]
                    val selected = selectedChipKey == key
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) Color(0xFF284D76) else Color.Transparent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                selectedChipKey = key
                                if (key.startsWith("FOLDER_")) {
                                    key.removePrefix("FOLDER_").toIntOrNull()?.let(onLoadFolderChats)
                                }
                            }
                            .testTag("forward_chip_$key")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) Color(0xFF6AB2F2) else Color(0xFF8E95A2),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 4-Column Chat Grid
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(4),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 380.dp)
                    .testTag("forward_chat_grid"),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (includeSavedCard) {
                    item(key = "saved_messages_item") {
                        ForwardChatGridItem(
                            title = "Saved Messages",
                            avatarPath = null,
                            chatId = savedId,
                            isSavedMessages = true,
                            isSelected = selectAllMode && savedId in selectedChatIds,
                            isSending = forwardingChatId == savedId,
                            onClick = {
                                if (selectAllMode) {
                                    selectedChatIds = if (savedId in selectedChatIds) {
                                        selectedChatIds - savedId
                                    } else {
                                        selectedChatIds + savedId
                                    }
                                } else {
                                    forwardingChatId = savedId
                                    onSelectChats(listOf(savedId), includeText, includeQuote)
                                }
                            }
                        )
                    }
                }

                items(
                    count = filteredChats.size,
                    key = { idx -> filteredChats[idx].chatId }
                ) { idx ->
                    val target = filteredChats[idx]
                    ForwardChatGridItem(
                        title = target.title,
                        avatarPath = target.avatarPath,
                        chatId = target.chatId,
                        isSavedMessages = false,
                        isSelected = selectAllMode && target.chatId in selectedChatIds,
                        isSending = forwardingChatId == target.chatId,
                        onClick = {
                            if (selectAllMode) {
                                selectedChatIds = if (target.chatId in selectedChatIds) {
                                    selectedChatIds - target.chatId
                                } else {
                                    selectedChatIds + target.chatId
                                }
                            } else {
                                forwardingChatId = target.chatId
                                onSelectChats(listOf(target.chatId), includeText, includeQuote)
                            }
                        }
                    )
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = selectAllMode && selectedChatIds.isNotEmpty()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(12.dp))
                    androidx.compose.material3.Button(
                        onClick = {
                            onSelectChats(selectedChatIds.toList(), includeText, includeQuote)
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF3390EC),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("forward_send_multi_btn")
                    ) {
                        Text(
                            text = "Send to ${selectedChatIds.size} ${if (selectedChatIds.size == 1) "chat" else "chats"}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }

            if (onSystemShare != null && !selectAllMode) {
                Spacer(modifier = Modifier.height(10.dp))
                androidx.compose.material3.OutlinedButton(
                    onClick = {
                        onDismiss()
                        onSystemShare()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .testTag("forward_system_share_btn")
                ) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Share externally...")
                }
            }
        }
    }
}

@Composable
private fun ForwardCompactToggleSwitch(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = if (checked) Color(0xFF4BA3F2) else Color(0xFF9AA0AA)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = androidx.compose.material3.SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF4BA3F2),
                checkedTrackColor = Color(0xFF284D76),
                uncheckedThumbColor = Color(0xFF9AA0AA),
                uncheckedTrackColor = Color(0xFF2B2D36),
                uncheckedBorderColor = Color(0xFF565B66)
            ),
            modifier = Modifier
                .height(26.dp)
                .scale(0.72f)
                .testTag(testTag)
        )
    }
}

@Composable
private fun ForwardChatGridItem(
    title: String,
    avatarPath: String?,
    chatId: Long,
    isSavedMessages: Boolean,
    isSelected: Boolean,
    isSending: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag("forward_grid_item_$chatId")
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier.size(56.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isSavedMessages) {
                Surface(
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = Color(0xFF4BA3F2),
                    modifier = Modifier.size(56.dp)
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Rounded.Bookmark,
                            contentDescription = "Saved Messages",
                            tint = Color.White,
                            modifier = Modifier.size(27.dp)
                        )
                    }
                }
            } else {
                ChatAvatar(
                    title = title,
                    avatarPath = avatarPath,
                    chatId = chatId,
                    sizeDp = 56
                )
            }

            if (isSending) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(Color.Black.copy(alpha = 0.52f)),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.5.dp,
                        color = Color.White
                    )
                }
            } else if (isSelected) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(20.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(Color(0xFF1E1E24)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = Color(0xFF5BBF4E),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFECEDF1),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            lineHeight = androidx.compose.ui.unit.TextUnit(14f, androidx.compose.ui.unit.TextUnitType.Sp)
        )
    }
}

@Composable
fun ReportChatDialog(
    chatTitle: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    val reasons = remember { listOf("Spam", "Violence", "Pornography", "Fake / Scam", "Copyright", "Other") }
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report $chatTitle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                reasons.forEach { reason ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selectedReason = reason }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selectedReason == reason, onClick = { selectedReason = reason })
                        Text(reason, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = { Text("Additional details (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val combined = if (note.isBlank()) selectedReason else "$selectedReason: ${note.trim()}"
                    onSubmit(combined)
                },
                modifier = Modifier.testTag("report_submit_btn")
            ) {
                Text("Report", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun LeaveChatConfirmDialog(
    chat: ChatEntity,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val category = runCatching { ChatCategory.valueOf(chat.category) }.getOrDefault(ChatCategory.PRIVATE)
    val actionTitle = when (category) {
        ChatCategory.CHANNEL -> "Leave Channel"
        ChatCategory.GROUP -> "Leave Group"
        else -> "Leave Chat"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(actionTitle) },
        text = { Text("Are you sure you want to leave \"${chat.title}\"?") },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("leave_chat_confirm_btn")
            ) {
                Text("Leave", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
