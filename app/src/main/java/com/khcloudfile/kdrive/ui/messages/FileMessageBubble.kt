package com.khcloudfile.kdrive.ui.messages

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.khcloudfile.kdrive.data.telegram.MessageReactionUi
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import com.khcloudfile.kdrive.ui.theme.TelegramDarkIncoming
import com.khcloudfile.kdrive.ui.theme.TelegramDarkOutgoingEnd
import com.khcloudfile.kdrive.ui.theme.TelegramDarkOutgoingStart
import com.khcloudfile.kdrive.ui.theme.TelegramDarkReadTick
import com.khcloudfile.kdrive.ui.theme.TelegramLightOutgoing
import com.khcloudfile.kdrive.ui.theme.TelegramLightReadTick
import com.khcloudfile.kdrive.ui.theme.TelegramPrimaryBlue
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileMessageBubble(
    fileName: String,
    fileSize: String,
    fileType: String,
    isOutgoing: Boolean,
    time: String,
    thumbnailUrl: String?,
    modifier: Modifier = Modifier,
    isRead: Boolean = false,
    isSending: Boolean = false,
    isFailed: Boolean = false,
    isEdited: Boolean = false,
    isDownloaded: Boolean = false,
    caption: String = "",
    mentionColor: Color = Color(0xFF4CA8FF),
    isDark: Boolean = true,
    gradientBubblesEnabled: Boolean = true,
    isChannel: Boolean = false,
    viewCount: Int = 0,
    senderName: String = "",
    showSenderName: Boolean = false,
    senderNameColor: Color = Color(0xFF5EB5F7),
    senderRoleBadge: String? = null,
    forwardedFromTitle: String? = null,
    replyToSenderName: String? = null,
    replyToSnippet: String? = null,
    reactions: List<MessageReactionUi> = emptyList(),
    hasLinkedComments: Boolean = false,
    replyCount: Int = 0,
    bubbleShape: Shape = if (isOutgoing) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
    } else {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp)
    },
    isSelected: Boolean = false,
    bubbleTag: String? = null,
    onOpenFile: () -> Unit = {},
    onOpenMenu: () -> Unit = {},
    onClickBubble: () -> Unit = onOpenFile,
    onLongClickBubble: () -> Unit = {},
    onQuickForward: () -> Unit = {},
    onToggleReaction: (String) -> Unit = {},
    onOpenComments: () -> Unit = {},
    onBoundsChanged: (IntRect) -> Unit = {}
) {
    val kColors = LocalKDriveColors.current
    val haptics = LocalHapticFeedback.current

    val backgroundBrush = when {
        isOutgoing && isDark && gradientBubblesEnabled -> Brush.linearGradient(
            listOf(TelegramDarkOutgoingStart, TelegramDarkOutgoingEnd)
        )
        isOutgoing && isDark -> SolidColor(TelegramDarkOutgoingEnd)
        isOutgoing -> SolidColor(TelegramLightOutgoing)
        isDark -> SolidColor(TelegramDarkIncoming)
        else -> SolidColor(Color.White)
    }

    val primaryTextColor = when {
        isOutgoing && isDark -> Color.White
        isOutgoing -> Color(0xFF101820)
        isDark -> Color(0xFFF3F4F6)
        else -> Color(0xFF101820)
    }
    val secondaryMetaColor = when {
        isOutgoing && isDark -> Color(0xFFA9C3DD)
        isOutgoing -> Color(0xFF4B7E4D)
        isDark -> Color(0xFF7D8E9E)
        else -> Color(0xFF6B7C8C)
    }
    val menuIconTint = when {
        isOutgoing && isDark -> Color.White.copy(alpha = 0.82f)
        isOutgoing -> Color(0xFF4B7E4D)
        isDark -> Color(0xFF7D8E9E)
        else -> Color(0xFF6B7C8C)
    }
    val outgoingAccent = if (isDark) Color(0xFF64B5F6) else TelegramLightReadTick

    Surface(
        modifier = modifier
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
            .background(backgroundBrush)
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
            .then(if (bubbleTag != null) Modifier.testTag(bubbleTag) else Modifier),
        shape = bubbleShape,
        color = Color.Transparent,
        shadowElevation = if (isDark) 0.dp else 1.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            if (!forwardedFromTitle.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Forward,
                        contentDescription = "Forwarded",
                        tint = if (isOutgoing) outgoingAccent else TelegramPrimaryBlue,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Forwarded from $forwardedFromTitle",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isOutgoing) outgoingAccent else TelegramPrimaryBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (showSenderName || (isChannel && senderRoleBadge != null)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showSenderName && senderName.isNotBlank()) {
                        Text(
                            text = senderName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = senderNameColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    if (senderRoleBadge != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isOutgoing) outgoingAccent.copy(alpha = 0.16f) else TelegramPrimaryBlue.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = senderRoleBadge,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isOutgoing) outgoingAccent else TelegramPrimaryBlue,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
            }

            if (!replyToSnippet.isNullOrBlank() || !replyToSenderName.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            when {
                                isOutgoing && isDark -> Color.White.copy(alpha = 0.10f)
                                isOutgoing -> TelegramLightReadTick.copy(alpha = 0.12f)
                                isDark -> Color.White.copy(alpha = 0.08f)
                                else -> TelegramPrimaryBlue.copy(alpha = 0.10f)
                            }
                        )
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height(26.dp)
                            .background(
                                if (isOutgoing) outgoingAccent else TelegramPrimaryBlue,
                                RoundedCornerShape(2.dp)
                            )
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Column {
                        Text(
                            text = replyToSenderName ?: "Reply",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isOutgoing) outgoingAccent else TelegramPrimaryBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = replyToSnippet.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryMetaColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Main File Attachment Card Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenFile),
                verticalAlignment = Alignment.Top
            ) {
                if (isOutgoing) {
                    Surface(
                        shape = CircleShape,
                        color = if (isDark) Color(0xFF4BA3E3) else TelegramLightReadTick,
                        modifier = Modifier
                            .size(46.dp)
                            .align(Alignment.CenterVertically)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isDownloaded) Icons.AutoMirrored.Rounded.InsertDriveFile else Icons.Rounded.ArrowDownward,
                                contentDescription = if (isDownloaded) "Open file" else "Download or stream file",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                } else {
                    val resolvedThumbModel = remember(thumbnailUrl) {
                        when {
                            thumbnailUrl.isNullOrBlank() -> null
                            thumbnailUrl.startsWith("http", ignoreCase = true) ||
                                thumbnailUrl.startsWith("content://") ||
                                thumbnailUrl.startsWith("file://") -> thumbnailUrl
                            else -> File(thumbnailUrl).takeIf { it.exists() }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isDark) Color(0xFF282B36) else Color(0xFFE6ECF3)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (resolvedThumbModel != null) {
                            AsyncImage(
                                model = resolvedThumbModel,
                                contentDescription = "File preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.25f))
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.56f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isDownloaded) Icons.AutoMirrored.Rounded.InsertDriveFile else Icons.Rounded.ArrowDownward,
                                contentDescription = if (isDownloaded) "Open file" else "Download or stream file",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .align(Alignment.CenterVertically)
                ) {
                    Text(
                        text = fileName.ifBlank { "Document" },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            lineHeight = 19.sp
                        ),
                        color = primaryTextColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    val sizeAndType = listOf(fileSize.trim(), fileType.trim().uppercase())
                        .filter { it.isNotEmpty() }
                        .joinToString(" ")
                    if (sizeAndType.isNotEmpty()) {
                        Text(
                            text = sizeAndType,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                            color = secondaryMetaColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenMenu),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "File options",
                        tint = menuIconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Optional Caption below file card
            if (caption.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = formatFileBubbleCaption(caption, if (isOutgoing) outgoingAccent else mentionColor),
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = primaryTextColor
                )
            }

            // Emoji Reactions Row
            if (reactions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                val quickEmojis = remember(reactions) {
                    val base = mutableListOf("👍", "❤️", "🔥")
                    reactions.forEach { if (it.emoji !in base) base.add(it.emoji) }
                    base.take(5)
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    quickEmojis.forEach { em ->
                        val existing = reactions.firstOrNull { it.emoji == em }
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
                                    color = if (chosen) kColors.telegramAccent else primaryTextColor,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom-right Timestamp + Double-Tick / View Count Footer
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isChannel) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Forward,
                        contentDescription = "Forward post",
                        tint = secondaryMetaColor,
                        modifier = Modifier
                            .size(15.dp)
                            .clickable(onClick = onQuickForward)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    if (viewCount > 0) {
                        Icon(
                            imageVector = Icons.Rounded.RemoveRedEye,
                            contentDescription = "Views",
                            tint = secondaryMetaColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = formatFileCompactCount(viewCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryMetaColor
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                }
                if (isEdited) {
                    Text(
                        text = "edited",
                        style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                        color = secondaryMetaColor
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                if (time.isNotBlank()) {
                    Text(
                        text = time,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = secondaryMetaColor
                    )
                }
                if (isOutgoing) {
                    Spacer(modifier = Modifier.width(4.dp))
                    val statusIcon = when {
                        isSending -> Icons.Rounded.Schedule
                        isRead -> Icons.Rounded.DoneAll
                        else -> Icons.Rounded.Done
                    }
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = if (isRead) "Read" else "Sent",
                        tint = when {
                            isFailed -> MaterialTheme.colorScheme.error
                            isRead && isDark -> TelegramDarkReadTick
                            isRead -> TelegramLightReadTick
                            else -> secondaryMetaColor
                        },
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            if (hasLinkedComments) {
                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(color = secondaryMetaColor.copy(alpha = 0.2f))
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
                        text = if (replyCount > 0) "$replyCount Comments" else "Leave a Comment",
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

private fun formatFileBubbleCaption(text: String, mentionColor: Color): AnnotatedString {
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

private fun formatFileCompactCount(count: Int): String {
    return when {
        count >= 1_000_000 -> "${"%.1f".format(count / 1_000_000f)}M"
        count >= 1_000 -> "${"%.1f".format(count / 1_000f)}K"
        else -> count.toString()
    }
}
