package com.khcloudfile.kdrive.ui.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khcloudfile.kdrive.data.telegram.ThreadCommentsState
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import com.khcloudfile.kdrive.ui.theme.TelegramDarkBackground
import com.khcloudfile.kdrive.ui.theme.TelegramDarkDivider
import com.khcloudfile.kdrive.ui.theme.TelegramDarkIncoming
import com.khcloudfile.kdrive.ui.theme.TelegramDarkOutgoingEnd
import com.khcloudfile.kdrive.ui.theme.TelegramDarkSurface
import com.khcloudfile.kdrive.ui.theme.TelegramLightDivider
import com.khcloudfile.kdrive.ui.theme.TelegramLightOutgoing
import com.khcloudfile.kdrive.ui.theme.TelegramLightWallpaperTop
import com.khcloudfile.kdrive.ui.theme.TelegramPrimaryBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelCommentsSheet(
    state: ThreadCommentsState,
    onSendComment: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    var draft by remember { mutableStateOf("") }

    val sheetSurfaceBg = if (isDark) TelegramDarkSurface else Color.White
    val threadCanvasBg = if (isDark) TelegramDarkBackground else TelegramLightWallpaperTop
    val dividerColor = if (isDark) TelegramDarkDivider else TelegramLightDivider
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = sheetSurfaceBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp, max = 580.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.comments.isNotEmpty()) "${state.comments.size} Comments" else "Comments",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = state.parentMessage.text.ifBlank { state.parentMessage.fileName.ifBlank { "Channel post" } },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("comments_close_btn")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close comments")
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = dividerColor)

            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 420.dp)
                    .background(threadCanvasBg)
            ) {
                when {
                    state.isLoading -> {
                        CircularProgressIndicator(
                            color = kColors.telegramAccent,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    state.error != null -> {
                        Text(
                            text = state.error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(20.dp)
                        )
                    }
                    state.comments.isEmpty() -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isDark) Color(0xAA17212B) else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Text(
                                text = "No comments yet. Be the first to reply!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(state.comments, key = { it.id }) { comment ->
                                val isOutgoingComment = comment.isOutgoing
                                val bubbleColor = when {
                                    isOutgoingComment && isDark -> TelegramDarkOutgoingEnd
                                    isOutgoingComment -> TelegramLightOutgoing
                                    isDark -> TelegramDarkIncoming
                                    else -> Color.White
                                }
                                val senderColor = if (isDark) {
                                    senderPalette[(abs(comment.senderId) % senderPalette.size).toInt()]
                                } else {
                                    TelegramPrimaryBlue
                                }
                                val bodyTextColor = if (isDark) Color(0xFFF3F4F6) else Color(0xFF101820)
                                val timeTextColor = when {
                                    isOutgoingComment && isDark -> Color.White.copy(alpha = 0.65f)
                                    isOutgoingComment -> Color(0xFF4B7E4D)
                                    isDark -> Color.White.copy(alpha = 0.58f)
                                    else -> Color(0xFF6B7C8C)
                                }
                                val bubbleShape = if (isOutgoingComment) {
                                    RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 2.dp)
                                } else {
                                    RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 2.dp, bottomEnd = 16.dp)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = if (isOutgoingComment) Arrangement.End else Arrangement.Start,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    if (!isOutgoingComment) {
                                        ChatAvatar(
                                            title = comment.senderName,
                                            avatarPath = comment.senderAvatarPath,
                                            chatId = if (comment.senderId != 0L) comment.senderId else comment.id,
                                            sizeDp = 34
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }

                                    Box(
                                        modifier = Modifier
                                            .widthIn(min = 96.dp, max = 290.dp)
                                            .padding(
                                                start = if (!isOutgoingComment) 4.dp else 0.dp,
                                                end = if (isOutgoingComment) 4.dp else 0.dp
                                            )
                                            .drawBehind {
                                                val tailW = 5.dp.toPx()
                                                val tailH = 9.dp.toPx()
                                                val path = Path().apply {
                                                    if (isOutgoingComment) {
                                                        moveTo(size.width - 2f, size.height - tailH)
                                                        quadraticTo(
                                                            size.width + tailW * 0.25f,
                                                            size.height - tailH * 0.2f,
                                                            size.width + tailW,
                                                            size.height
                                                        )
                                                        lineTo(size.width - 6f, size.height)
                                                        close()
                                                    } else {
                                                        moveTo(2f, size.height - tailH)
                                                        quadraticTo(
                                                            -tailW * 0.25f,
                                                            size.height - tailH * 0.2f,
                                                            -tailW,
                                                            size.height
                                                        )
                                                        lineTo(6f, size.height)
                                                        close()
                                                    }
                                                }
                                                drawPath(path = path, color = bubbleColor)
                                            }
                                    ) {
                                        Surface(
                                            shape = bubbleShape,
                                            color = bubbleColor,
                                            shadowElevation = if (isDark) 0.dp else 1.dp
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                            ) {
                                                if (!isOutgoingComment) {
                                                    Text(
                                                        text = comment.senderName,
                                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                        color = senderColor,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                }
                                                Text(
                                                    text = comment.text.ifBlank { comment.fileName.ifBlank { "Media comment" } },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = bodyTextColor
                                                )
                                                if (comment.dateSec > 0) {
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = SimpleDateFormat("HH:mm", Locale.getDefault())
                                                            .format(Date(comment.dateSec.toLong() * 1000L)),
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                        color = timeTextColor,
                                                        modifier = Modifier.align(Alignment.End)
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

            HorizontalDivider(thickness = 0.5.dp, color = dividerColor)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(sheetSurfaceBg)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (draft.isEmpty()) {
                        Text(
                            text = "Add a comment...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(TelegramPrimaryBlue),
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("comment_reply_input")
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = if (draft.trim().isNotEmpty()) TelegramPrimaryBlue else Color.Transparent,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(enabled = draft.trim().isNotEmpty()) {
                            val trimmed = draft.trim()
                            if (trimmed.isNotEmpty()) {
                                draft = ""
                                onSendComment(trimmed)
                            }
                        }
                        .testTag("comment_send_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send comment",
                            tint = if (draft.trim().isNotEmpty()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LocationSendDialog(
    onDismiss: () -> Unit,
    onSendLocation: (Double, Double) -> Unit
) {
    var latText by remember { mutableStateOf("23.8103") }
    var lonText by remember { mutableStateOf("90.4125") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
        title = { Text("Send Location") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Enter coordinates to share a live pin on Telegram:",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = latText,
                    onValueChange = { latText = it },
                    label = { Text("Latitude") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = lonText,
                    onValueChange = { lonText = it },
                    label = { Text("Longitude") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val lat = latText.toDoubleOrNull() ?: 23.8103
                    val lon = lonText.toDoubleOrNull() ?: 90.4125
                    onSendLocation(lat, lon)
                }
            ) { Text("Send Pin") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ContactSendDialog(
    onDismiss: () -> Unit,
    onSendContact: (phone: String, firstName: String, lastName: String) -> Unit
) {
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null) },
        title = { Text("Send Contact") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = firstName,
                    onValueChange = { firstName = it },
                    label = { Text("First Name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = lastName,
                    onValueChange = { lastName = it },
                    label = { Text("Last Name (Optional)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number (e.g. +880...)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                enabled = firstName.isNotBlank() && phone.isNotBlank(),
                onClick = { onSendContact(phone, firstName, lastName) }
            ) { Text("Share Contact") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
