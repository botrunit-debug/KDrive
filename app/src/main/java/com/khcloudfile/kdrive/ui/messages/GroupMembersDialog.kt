package com.khcloudfile.kdrive.ui.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.khcloudfile.kdrive.data.telegram.ChatMemberUi
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupMembersDialog(
    chatTitle: String,
    members: List<ChatMemberUi>,
    isLoading: Boolean,
    canRestrict: Boolean,
    onRestrict: (userId: Long) -> Unit,
    onBan: (userId: Long) -> Unit,
    onRestore: (userId: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val kColors = LocalKDriveColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 260.dp, max = 560.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Members",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "$chatTitle · ${members.size} loaded",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("members_close_btn")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close members list")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = kColors.telegramAccent)
                    }
                }
                members.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Member list hidden or unavailable",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(members, key = { it.userId }) { member ->
                            MemberRowCard(
                                member = member,
                                canRestrict = canRestrict && !member.isCreator,
                                onRestrict = { onRestrict(member.userId) },
                                onBan = { onBan(member.userId) },
                                onRestore = { onRestore(member.userId) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberRowCard(
    member: ChatMemberUi,
    canRestrict: Boolean,
    onRestrict: () -> Unit,
    onBan: () -> Unit,
    onRestore: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    var showAdminMenu by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChatAvatar(
                title = member.name,
                avatarPath = member.avatarPath,
                chatId = member.userId,
                sizeDp = 42
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = member.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (member.username.isNotBlank()) {
                    Text(
                        text = "@${member.username}",
                        style = MaterialTheme.typography.bodySmall,
                        color = kColors.telegramAccent,
                        maxLines = 1
                    )
                }
            }

            if (member.isCreator || member.isAdmin || member.isRestricted) {
                val badgeColor = when {
                    member.isCreator -> Color(0xFFE5A046)
                    member.isAdmin -> kColors.telegramAccent
                    else -> MaterialTheme.colorScheme.error
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = member.roleLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            if (canRestrict) {
                Box {
                    IconButton(
                        onClick = { showAdminMenu = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = "Manage member",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = showAdminMenu,
                        onDismissRequest = { showAdminMenu = false }
                    ) {
                        if (member.isRestricted) {
                            DropdownMenuItem(
                                text = { Text("Restore Permissions") },
                                leadingIcon = { Icon(Icons.Rounded.Restore, contentDescription = null) },
                                onClick = {
                                    showAdminMenu = false
                                    onRestore()
                                }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Restrict Sending") },
                                leadingIcon = { Icon(Icons.Rounded.VolumeOff, contentDescription = null) },
                                onClick = {
                                    showAdminMenu = false
                                    onRestrict()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Ban Member", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Block,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                showAdminMenu = false
                                onBan()
                            }
                        )
                    }
                }
            }
        }
    }
}
