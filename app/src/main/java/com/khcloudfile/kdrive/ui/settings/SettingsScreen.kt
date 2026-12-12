package com.khcloudfile.kdrive.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.khcloudfile.kdrive.BuildConfig
import com.khcloudfile.kdrive.core.LocalKDriveStrings
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.ui.extensions.ExtensionsUiState
import com.khcloudfile.kdrive.ui.extensions.ExtensionsViewModel
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import java.io.File

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    viewModel: SettingsViewModel,
    extensionsState: ExtensionsUiState,
    extensionsViewModel: ExtensionsViewModel,
    onPreviewFile: (CloudFileEntity) -> Unit,
    onOpenChatFolder: (Int) -> Unit = {},
    isGuest: Boolean = false,
    onRequestLogin: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val kColors = LocalKDriveColors.current
    val strings = LocalKDriveStrings.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val screenBg = if (isDark) kColors.turboDeepNavy else MaterialTheme.colorScheme.background
    val cardBg = if (isDark) kColors.turboCardNavy else MaterialTheme.colorScheme.surface

    var activeSubPage by remember { mutableStateOf<SettingsSubPage?>(null) }
    var showProfileDetail by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showSoundPopup by remember { mutableStateOf(false) }
    var showTopMenu by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    val profilePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.setProfilePhoto(uri)
    }

    if (showProfileDetail) {
        ProfileDetailScreen(
            uiState = uiState,
            onSetProfilePhoto = viewModel::setProfilePhoto,
            onUpdateProfileInfo = viewModel::updateProfileInfo,
            onRequestLogout = { showLogoutDialog = true },
            onBack = { showProfileDetail = false },
            modifier = modifier
        )
    } else if (activeSubPage != null) {
        SettingsSubPageScreen(
            page = activeSubPage!!,
            uiState = uiState,
            viewModel = viewModel,
            extensionsState = extensionsState,
            extensionsViewModel = extensionsViewModel,
            onPreviewFile = onPreviewFile,
            onOpenChatFolder = onOpenChatFolder,
            onOpenProfileDetail = { showProfileDetail = true },
            onRequestLogout = { showLogoutDialog = true },
            onBack = { activeSubPage = null },
            modifier = modifier
        )
    } else {
        val visiblePages = remember(searchQuery, isGuest) {
            val availablePages = if (isGuest) {
                // Telegram-account-only pages make no sense for a guest.
                SettingsSubPage.entries.filter {
                    it != SettingsSubPage.ACCOUNT && it != SettingsSubPage.DEVICES
                }
            } else {
                SettingsSubPage.entries
            }
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) {
                availablePages
            } else {
                availablePages.filter { page ->
                    page.title.lowercase().contains(q) ||
                        page.subtitle.lowercase().contains(q) ||
                        searchKeywordsForPage(page).contains(q)
                }
            }
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(screenBg)
        ) {
            // Top Bar: Title · Search · Sound/Mute Popup · 3-Dot Menu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        searchOpen = !searchOpen
                        if (!searchOpen) searchQuery = ""
                    },
                    modifier = Modifier.testTag("settings_search_btn")
                ) {
                    Icon(
                        imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Search settings",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(
                    onClick = { showSoundPopup = true },
                    modifier = Modifier.testTag("settings_sound_popup_btn")
                ) {
                    Icon(
                        imageVector = if (uiState.accountMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.Rounded.Notifications,
                        contentDescription = "Account notification quick toggle",
                        tint = if (uiState.accountMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground
                    )
                }
                Box {
                    IconButton(
                        onClick = { showTopMenu = true },
                        modifier = Modifier.testTag("settings_more_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More options",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    DropdownMenu(
                        expanded = showTopMenu,
                        onDismissRequest = { showTopMenu = false }
                    ) {
                        if (isGuest) {
                            DropdownMenuItem(
                                text = { Text("Log in with Telegram") },
                                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                onClick = {
                                    showTopMenu = false
                                    onRequestLogin()
                                },
                                modifier = Modifier.testTag("settings_login_menu_item")
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Edit Profile") },
                                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                onClick = {
                                    showTopMenu = false
                                    showProfileDetail = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Log Out", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                },
                                onClick = {
                                    showTopMenu = false
                                    showLogoutDialog = true
                                }
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = searchOpen) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("settings_search_input")
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Guest-mode login card (replaces the Telegram profile header)
                if (searchQuery.isBlank() && isGuest) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = cardBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                                .testTag("settings_guest_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(kColors.telegramAccent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = kColors.telegramAccent
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Guest mode",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Telegram access is off. Log in to use your cloud drive, chats and transfers.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = onRequestLogin,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = kColors.telegramAccent,
                                        contentColor = Color(0xFF061320)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("settings_guest_login_btn")
                                ) {
                                    Text("Log in with Telegram", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }

                // Centered Profile Header with Blue Camera Badge
                if (searchQuery.isBlank() && !isGuest) {
                    item {
                        val profile = uiState.profile
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { showProfileDetail = true }
                                .padding(vertical = 8.dp)
                                .testTag("settings_profile_header"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                val photoPath = profile?.profilePhotoPath?.takeIf { it.isNotBlank() && File(it).exists() }
                                if (photoPath != null) {
                                    AsyncImage(
                                        model = File(photoPath),
                                        contentDescription = "Profile photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(88.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(88.dp)
                                            .clip(CircleShape)
                                            .background(kColors.telegramAccent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = profile?.initials ?: "K",
                                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .offset(x = 2.dp, y = 2.dp)
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(kColors.telegramAccent)
                                        .border(2.dp, screenBg, CircleShape)
                                        .clickable {
                                            profilePhotoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                        .testTag("settings_camera_badge_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CameraAlt,
                                        contentDescription = "Change profile photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = profile?.displayName ?: "Telegram User",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            val subtitle = listOfNotNull(
                                profile?.phoneNumber?.takeIf { it.isNotBlank() }?.let { "+$it" },
                                profile?.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
                            ).joinToString(" · ")
                            if (subtitle.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Single-Account Card: "Current Account" + "+ Add Account"
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = cardBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Current Account",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = kColors.telegramAccent,
                                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 6.dp)
                                )
                                val profile = uiState.profile
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showProfileDetail = true }
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val photoPath = profile?.profilePhotoPath?.takeIf { it.isNotBlank() && File(it).exists() }
                                    if (photoPath != null) {
                                        AsyncImage(
                                            model = File(photoPath),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(40.dp).clip(CircleShape)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(kColors.telegramAccent.copy(alpha = 0.2f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = profile?.initials ?: "K",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = kColors.telegramAccent
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = profile?.displayName ?: "Telegram Account",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        val accSub = listOfNotNull(
                                            profile?.phoneNumber?.takeIf { it.isNotBlank() }?.let { "+$it" },
                                            profile?.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
                                        ).joinToString(" · ").ifBlank { "Active session" }
                                        Text(
                                            text = accSub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Active account",
                                        tint = kColors.onlineGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.addNewAccount() }
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                        .testTag("settings_add_account_btn"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(kColors.telegramAccent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Add Account",
                                            tint = kColors.telegramAccent
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "+ Add Account",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = kColors.telegramAccent
                                        )
                                        Text(
                                            text = "Sign in to switch and replace current account",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Main Categorized Settings Card with Colored Circular Icon Badges
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = cardBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (visiblePages.isEmpty()) {
                                Text(
                                    text = "No settings match \"$searchQuery\"",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(18.dp)
                                )
                            } else {
                                visiblePages.forEachIndexed { idx, page ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 64.dp, end = 16.dp),
                                            thickness = 0.5.dp,
                                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { activeSubPage = page }
                                            .padding(horizontal = 14.dp, vertical = 12.dp)
                                            .testTag("settings_row_${page.name.lowercase()}"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(Color(page.accentHex)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = iconForSubPage(page),
                                                contentDescription = page.title,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = page.title,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = page.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "KDrive v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .testTag("settings_version_label")
                    )
                }
            }
        }
    }

    // Dimmed Centered Sound / Account Quick-Controls Dialog
    if (showSoundPopup) {
        Dialog(onDismissRequest = { showSoundPopup = false }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = cardBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
                    .testTag("settings_sound_popup_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Account Quick Controls",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    SoundPopupToggleRow(
                        icon = Icons.Rounded.NotificationsOff,
                        title = "Mute Account",
                        subtitle = "Silence Telegram private, group & channel alerts",
                        checked = uiState.accountMuted,
                        onToggle = viewModel::toggleAccountMuted
                    )
                    SoundPopupToggleRow(
                        icon = Icons.Rounded.PowerSettingsNew,
                        title = "Turn off Account",
                        subtitle = "Pause background activity for this account",
                        checked = uiState.accountTurnedOff,
                        onToggle = viewModel::toggleAccountTurnedOff
                    )
                    SoundPopupToggleRow(
                        icon = Icons.Rounded.VisibilityOff,
                        title = "Hide Account",
                        subtitle = "Hide notification previews & badges",
                        checked = uiState.accountHidden,
                        onToggle = viewModel::toggleAccountHidden
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showSoundPopup = false }) {
                            Text("Done")
                        }
                    }
                }
            }
        }
    }

    if (showLogoutDialog) {
        var wipeAllData by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Log out of Telegram?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Your Telegram files remain safely in your Telegram account.")
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { wipeAllData = !wipeAllData }
                    ) {
                        Checkbox(checked = wipeAllData, onCheckedChange = { wipeAllData = it })
                        Text("Wipe local database, thumbnails & cache", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        viewModel.logout(wipeAllLocalData = wipeAllData)
                    },
                    modifier = Modifier.testTag("confirm_logout_button")
                ) { Text("Log Out", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SoundPopupToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = LocalKDriveColors.current.telegramAccent)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}

private fun iconForSubPage(page: SettingsSubPage): ImageVector = when (page) {
    SettingsSubPage.ACCOUNT -> Icons.Rounded.Person
    SettingsSubPage.EXTENSIONS -> Icons.Rounded.Extension
    SettingsSubPage.CHAT_SETTINGS -> Icons.AutoMirrored.Rounded.Chat
    SettingsSubPage.PRIVACY_SECURITY -> Icons.Rounded.Lock
    SettingsSubPage.NOTIFICATIONS -> Icons.Rounded.Notifications
    SettingsSubPage.DATA_STORAGE -> Icons.Rounded.Storage
    SettingsSubPage.CHAT_FOLDERS -> Icons.Rounded.Folder
    SettingsSubPage.DEVICES -> Icons.Rounded.Devices
    SettingsSubPage.POWER_SAVING -> Icons.Rounded.BatterySaver
    SettingsSubPage.LANGUAGE -> Icons.Rounded.Language
}

private fun searchKeywordsForPage(page: SettingsSubPage): String = when (page) {
    SettingsSubPage.ACCOUNT -> "profile bio username phone cloud forum saved messages logout api id hash credentials"
    SettingsSubPage.EXTENSIONS -> "extensions cs3 cloudstream plugins repository watch providers nsfw adult streaming"
    SettingsSubPage.CHAT_SETTINGS -> "theme dark light amoled wallpaper doodle gradient bubble animation font sort grid"
    SettingsSubPage.PRIVACY_SECURITY -> "pin lock biometric fingerprint auto lock last seen online secret folder recent"
    SettingsSubPage.NOTIFICATIONS -> "mute sound alerts groups channels private"
    SettingsSubPage.DATA_STORAGE -> "camera backup download quality cache clear trash recycle bin storage"
    SettingsSubPage.CHAT_FOLDERS -> "folders tabs filters groups channels bots"
    SettingsSubPage.DEVICES -> "sessions login active devices terminate"
    SettingsSubPage.POWER_SAVING -> "battery saver animation performance"
    SettingsSubPage.LANGUAGE -> "language english bangla"
}
