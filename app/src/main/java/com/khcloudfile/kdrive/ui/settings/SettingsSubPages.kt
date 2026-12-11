package com.khcloudfile.kdrive.ui.settings

import android.content.Intent
import android.net.Uri
import com.khcloudfile.kdrive.BuildConfig
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VideoSettings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.khcloudfile.kdrive.core.AppLanguage
import com.khcloudfile.kdrive.core.AppSortOrder
import com.khcloudfile.kdrive.core.AutoLockTimeout
import com.khcloudfile.kdrive.core.FontSizeOption
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.core.NetworkRule
import com.khcloudfile.kdrive.core.StorageBackendMode
import com.khcloudfile.kdrive.core.ThemeMode
import com.khcloudfile.kdrive.core.UploadPhotoQuality
import com.khcloudfile.kdrive.core.UploadVideoResolution
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.telegram.ChatFolderUi
import com.khcloudfile.kdrive.ui.extensions.ExtensionsScreen
import com.khcloudfile.kdrive.ui.extensions.ExtensionsUiState
import com.khcloudfile.kdrive.ui.extensions.ExtensionsViewModel
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import org.drinkless.tdlib.TdApi

enum class SettingsSubPage(
    val title: String,
    val subtitle: String,
    val accentHex: Long
) {
    ACCOUNT("Account", "Phone, username, bio & Telegram backend", 0xFFE53935),
    EXTENSIONS("Extensions", "CloudStream 3 (.cs3) plugins, repos & NSFW", 0xFF00BFA5),
    CHAT_SETTINGS("Chat Settings", "Theme, wallpaper, gradient bubbles & layout", 0xFF39A0FF),
    PRIVACY_SECURITY("Privacy & Security", "App lock, Last Seen, Secret Folder", 0xFF4CAF50),
    NOTIFICATIONS("Notifications", "App alerts & Telegram mute scopes", 0xFFFF9800),
    DATA_STORAGE("Data and Storage", "Backup, download location, cache & Trash", 0xFF2196F3),
    CHAT_FOLDERS("Chat Folders", "Organize Telegram chats into custom tabs", 0xFF7B4DFF),
    DEVICES("Devices", "Manage active Telegram login sessions", 0xFF00ACC1),
    POWER_SAVING("Power Saving", "Battery saver & reduced chat animations", 0xFFFFB300),
    LANGUAGE("Language", "App display language", 0xFFAB47BC)
}

@Composable
fun SettingsSubPageScreen(
    page: SettingsSubPage,
    uiState: SettingsUiState,
    viewModel: SettingsViewModel,
    extensionsState: ExtensionsUiState,
    extensionsViewModel: ExtensionsViewModel,
    onPreviewFile: (CloudFileEntity) -> Unit,
    onOpenChatFolder: (Int) -> Unit,
    onOpenProfileDetail: () -> Unit,
    onRequestLogout: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val kColors = LocalKDriveColors.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val screenBg = if (isDark) kColors.turboDeepNavy else MaterialTheme.colorScheme.background
    val cardBg = if (isDark) kColors.turboCardNavy else MaterialTheme.colorScheme.surface

    var showPinDialog by remember { mutableStateOf(false) }
    var showTrashSheet by remember { mutableStateOf(false) }
    var showSecretSheet by remember { mutableStateOf(false) }
    var showHideRecentSheet by remember { mutableStateOf(false) }
    var showPolicyDialog by remember { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<ChatFolderUi?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }

    var mutePrivate by remember { mutableStateOf(uiState.accountMuted) }
    var muteGroups by remember { mutableStateOf(uiState.accountMuted) }
    var muteChannels by remember { mutableStateOf(uiState.accountMuted) }

    val cameraFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.setCameraBackupTreeUri(uri)
        }
    }

    val downloadFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            viewModel.setCustomDownloadTreeUri(uri)
        }
    }

    LaunchedEffect(page) {
        if (page == SettingsSubPage.DEVICES) {
            viewModel.loadActiveSessions()
        } else if (page == SettingsSubPage.ACCOUNT) {
            viewModel.refreshProfileDetails()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(screenBg)
    ) {
        if (page == SettingsSubPage.EXTENSIONS) {
            ExtensionsScreen(
                uiState = extensionsState,
                onInstallCs3Uri = extensionsViewModel::installCs3File,
                onAddRepoUrl = extensionsViewModel::addRepositoryUrl,
                onDownloadExtension = extensionsViewModel::downloadExtension,
                onDownloadAllInRepo = extensionsViewModel::downloadAllInRepo,
                onToggleProvider = extensionsViewModel::toggleProviderEnabled,
                onUninstallProvider = extensionsViewModel::uninstallProvider,
                onRemoveRepo = extensionsViewModel::removeRepository,
                onToggleShowNsfw = extensionsViewModel::setShowNsfwContent,
                onBack = onBack,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Subpage Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("subpage_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = page.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = page.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (page) {
                    SettingsSubPage.EXTENSIONS -> Unit
                    SettingsSubPage.ACCOUNT -> {
                    item {
                        SubPageCard(cardBg = cardBg) {
                            SubPageActionRow(
                                icon = Icons.Rounded.Person,
                                title = "Edit Telegram Profile & Bio",
                                subtitle = uiState.profile?.username?.let { "@$it" }
                                    ?: uiState.profile?.phoneNumber?.let { "+$it" }
                                    ?: "Update name, photo, bio or username",
                                trailingText = "Open",
                                onClick = onOpenProfileDetail
                            )
                            SubPageDivider()
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Telegram Storage Backend", style = MaterialTheme.typography.titleSmall)
                                BackendChoiceRow(
                                    icon = Icons.Rounded.Bookmark,
                                    title = "Saved Messages",
                                    subtitle = "Private self-chat with local folder index",
                                    selected = uiState.storageMode == StorageBackendMode.SAVED_MESSAGES,
                                    onClick = viewModel::switchToSavedMessages
                                )
                                BackendChoiceRow(
                                    icon = Icons.Rounded.Forum,
                                    title = "KDrive Cloud Forum",
                                    subtitle = "Private supergroup with Topics",
                                    selected = uiState.storageMode == StorageBackendMode.CLOUD_FORUM,
                                    onClick = viewModel::enableCloudForum
                                )
                            }
                            SubPageDivider()
                            SubPageSwitchRow(
                                icon = Icons.Rounded.EnhancedEncryption,
                                title = "Index Files Locally",
                                subtitle = "Keep filenames & folder metadata on-device only",
                                checked = uiState.localIndexOnly,
                                onCheckedChange = viewModel::setLocalIndexOnly
                            )
                            SubPageDivider()
                            SubPageActionRow(
                                icon = Icons.Rounded.Info,
                                title = "KDrive v${BuildConfig.VERSION_NAME}",
                                subtitle = "Developer: TG : @KHCloudFile",
                                trailingText = "Telegram",
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/KHCloudFile"))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                            )
                        }
                    }
                    item {
                        Button(
                            onClick = viewModel::addNewAccount,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("account_add_btn")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Account (Replace Current)")
                        }
                    }
                    item {
                        Button(
                            onClick = onRequestLogout,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("subpage_logout_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Log Out / Wipe Data")
                        }
                    }
                }

                SettingsSubPage.CHAT_SETTINGS -> {
                    item {
                        SubPageCard(cardBg = cardBg) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Theme Mode", style = MaterialTheme.typography.titleSmall)
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    ThemeMode.entries.forEachIndexed { index, mode ->
                                        SegmentedButton(
                                            selected = uiState.themeMode == mode,
                                            onClick = { viewModel.setThemeMode(mode) },
                                            shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                                            icon = {
                                                Icon(
                                                    imageVector = when (mode) {
                                                        ThemeMode.DARK -> Icons.Rounded.DarkMode
                                                        ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                                        ThemeMode.SYSTEM -> Icons.Rounded.PhoneAndroid
                                                    },
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                                        )
                                    }
                                }
                            }
                            SubPageDivider()
                            SubPageSwitchRow(
                                icon = Icons.Rounded.Contrast,
                                title = "AMOLED Black",
                                subtitle = "Pure #000000 black background in Dark Mode",
                                checked = uiState.amoledBlack,
                                onCheckedChange = viewModel::setAmoledBlack
                            )
                            SubPageDivider()
                            SubPageSwitchRow(
                                icon = Icons.Rounded.PhotoCamera,
                                title = "Doodle Chat Wallpaper",
                                subtitle = "Subtle dark pattern inside conversations",
                                checked = uiState.doodleWallpaperEnabled,
                                onCheckedChange = viewModel::setDoodleWallpaperEnabled,
                                tag = "doodle_wallpaper_switch"
                            )
                            SubPageDivider()
                            SubPageSwitchRow(
                                icon = Icons.Rounded.HighQuality,
                                title = "Violet Gradient Bubbles",
                                subtitle = "Use vibrant violet gradient for outgoing messages",
                                checked = uiState.gradientBubblesEnabled,
                                onCheckedChange = viewModel::setGradientBubblesEnabled,
                                tag = "gradient_bubbles_switch"
                            )
                            SubPageDivider()
                            SubPageSwitchRow(
                                icon = Icons.Rounded.Forum,
                                title = "Chat Animations",
                                subtitle = "Smooth bubble & transition effects",
                                checked = uiState.chatAnimationsEnabled,
                                onCheckedChange = viewModel::setChatAnimationsEnabled
                            )
                            SubPageDivider()
                            SubPageDropdownRow(
                                icon = Icons.Rounded.FormatSize,
                                title = "Text Font Size",
                                currentValue = uiState.fontSizeOption.label,
                                options = FontSizeOption.entries.map { it.label },
                                onSelectIndex = { idx -> viewModel.setFontSizeOption(FontSizeOption.entries[idx]) }
                            )
                            SubPageDivider()
                            SubPageDropdownRow(
                                icon = Icons.Rounded.SortByAlpha,
                                title = "Default Sort Order",
                                currentValue = uiState.defaultSortOrder.label,
                                options = AppSortOrder.entries.map { it.label },
                                onSelectIndex = { idx -> viewModel.setDefaultSortOrder(AppSortOrder.entries[idx]) }
                            )
                            SubPageDivider()
                            SubPageDropdownRow(
                                icon = Icons.Rounded.GridView,
                                title = "Files Grid Size",
                                currentValue = "${uiState.gridColumns} per row",
                                options = listOf("2 per row", "3 per row", "4 per row"),
                                onSelectIndex = { idx -> viewModel.setGridColumns(idx + 2) }
                            )
                        }
                    }
                }

                SettingsSubPage.PRIVACY_SECURITY -> {
                    item {
                        SubPageCard(cardBg = cardBg) {
                            SubPageSwitchRow(
                                icon = Icons.Rounded.Lock,
                                title = "App Lock (PIN)",
                                subtitle = "Require 4-digit PIN when opening KDrive",
                                checked = uiState.appLockEnabled,
                                onCheckedChange = { checked -> if (checked) showPinDialog = true else viewModel.disableAppLock() },
                                tag = "app_lock_switch"
                            )
                            if (uiState.appLockEnabled) {
                                SubPageDivider()
                                SubPageSwitchRow(
                                    icon = Icons.Rounded.Fingerprint,
                                    title = "Biometric Unlock",
                                    subtitle = "Fingerprint or Face Unlock",
                                    checked = uiState.biometricEnabled,
                                    onCheckedChange = viewModel::setBiometricEnabled
                                )
                                SubPageDivider()
                                SubPageDropdownRow(
                                    icon = Icons.Rounded.Timer,
                                    title = "Auto-Lock Timer",
                                    currentValue = uiState.autoLockTimeout.label,
                                    options = AutoLockTimeout.entries.map { it.label },
                                    onSelectIndex = { idx -> viewModel.setAutoLockTimeout(AutoLockTimeout.entries[idx]) }
                                )
                            }
                            SubPageDivider()
                            val privacyLabels = listOf("Everybody", "My Contacts", "Nobody")
                            val privacyCodes = listOf("EVERYBODY", "CONTACTS", "NOBODY")
                            val currentPrivacyLabel = privacyLabels[privacyCodes.indexOf(uiState.lastSeenPrivacy).coerceAtLeast(0)]
                            SubPageDropdownRow(
                                icon = Icons.Rounded.Person,
                                title = "Last Seen & Online",
                                currentValue = currentPrivacyLabel,
                                options = privacyLabels,
                                onSelectIndex = { idx -> viewModel.setLastSeenPrivacy(privacyCodes[idx]) }
                            )
                            SubPageDivider()
                            SubPageActionRow(
                                icon = Icons.Rounded.Lock,
                                title = "Secret Folder",
                                subtitle = "${uiState.secretFiles.size} PIN-protected hidden file(s)",
                                trailingText = "Unlock",
                                onClick = { showSecretSheet = true }
                            )
                            SubPageDivider()
                            SubPageActionRow(
                                icon = Icons.Rounded.FolderOff,
                                title = "Hide Folders from Recent",
                                subtitle = "${uiState.folders.count { it.hideFromRecent }} folder(s) hidden",
                                trailingText = "Manage",
                                onClick = { showHideRecentSheet = true }
                            )
                            SubPageDivider()
                            SubPageActionRow(
                                icon = Icons.Rounded.Policy,
                                title = "Privacy Policy & Terms",
                                subtitle = "MTProto security & usage terms",
                                trailingText = "Read",
                                onClick = { showPolicyDialog = true }
                            )
                        }
                    }
                }

                SettingsSubPage.NOTIFICATIONS -> {
                    item {
                        SubPageCard(cardBg = cardBg) {
                            SubPageSwitchRow(
                                icon = Icons.Rounded.Notifications,
                                title = "Transfer Alerts",
                                subtitle = "Show alerts for uploads & downloads",
                                checked = uiState.notificationsEnabled,
                                onCheckedChange = viewModel::setNotificationsEnabled
                            )
                            SubPageDivider()
                            SubPageSwitchRow(
                                icon = Icons.Rounded.Person,
                                title = "Mute Private Chats",
                                subtitle = "Silence Telegram private message notifications",
                                checked = mutePrivate,
                                onCheckedChange = { mute ->
                                    mutePrivate = mute
                                    viewModel.setScopeMuted(TdApi.NotificationSettingsScopePrivateChats(), mute)
                                }
                            )
                            SubPageDivider()
                            SubPageSwitchRow(
                                icon = Icons.Rounded.Forum,
                                title = "Mute Group Chats",
                                subtitle = "Silence Telegram group notifications",
                                checked = muteGroups,
                                onCheckedChange = { mute ->
                                    muteGroups = mute
                                    viewModel.setScopeMuted(TdApi.NotificationSettingsScopeGroupChats(), mute)
                                }
                            )
                            SubPageDivider()
                            SubPageSwitchRow(
                                icon = Icons.Rounded.Notifications,
                                title = "Mute Channels",
                                subtitle = "Silence Telegram broadcast channels",
                                checked = muteChannels,
                                onCheckedChange = { mute ->
                                    muteChannels = mute
                                    viewModel.setScopeMuted(TdApi.NotificationSettingsScopeChannelChats(), mute)
                                }
                            )
                        }
                    }
                }

                SettingsSubPage.DATA_STORAGE -> {
                    item {
                        SubPageCard(cardBg = cardBg) {
                            SubPageSwitchRow(
                                icon = Icons.Rounded.PhotoCamera,
                                title = "Camera Backup (Auto-Upload)",
                                subtitle = uiState.cameraBackupFolderLabel,
                                checked = uiState.cameraBackupEnabled,
                                onCheckedChange = { on ->
                                    if (on && uiState.cameraBackupFolderLabel.startsWith("Tap")) {
                                        cameraFolderPicker.launch(null)
                                    } else {
                                        viewModel.setCameraBackupEnabled(on)
                                    }
                                }
                            )
                            SubPageDivider()
                            SubPageActionRow(
                                icon = Icons.Rounded.Folder,
                                title = "Select Camera Folder",
                                subtitle = "Choose DCIM/Camera via Android SAF",
                                trailingText = "Pick",
                                onClick = { cameraFolderPicker.launch(null) }
                            )
                            if (uiState.cameraBackupEnabled) {
                                SubPageDivider()
                                SubPageDropdownRow(
                                    icon = Icons.Rounded.CloudUpload,
                                    title = "Camera Backup Network",
                                    currentValue = uiState.cameraBackupRule.label,
                                    options = listOf(NetworkRule.WIFI_ONLY.label, NetworkRule.WIFI_AND_MOBILE.label),
                                    onSelectIndex = { idx ->
                                        viewModel.setCameraBackupRule(if (idx == 0) NetworkRule.WIFI_ONLY else NetworkRule.WIFI_AND_MOBILE)
                                    }
                                )
                                SubPageDivider()
                                SubPageActionRow(
                                    icon = Icons.Rounded.CloudDone,
                                    title = "Run Camera Backup Now",
                                    subtitle = "Upload new photos & videos from selected folder",
                                    trailingText = "Run",
                                    onClick = viewModel::backupCameraNow
                                )
                            }
                            SubPageDivider()
                            SubPageDropdownRow(
                                icon = Icons.Rounded.Download,
                                title = "Auto-Download Rules",
                                currentValue = uiState.autoDownloadRule.label,
                                options = NetworkRule.entries.map { it.label },
                                onSelectIndex = { idx -> viewModel.setAutoDownloadRule(NetworkRule.entries[idx]) }
                            )
                            SubPageDivider()
                            SubPageDropdownRow(
                                icon = Icons.Rounded.HighQuality,
                                title = "Photo Upload Quality",
                                currentValue = uiState.uploadPhotoQuality.label,
                                options = UploadPhotoQuality.entries.map { it.label },
                                onSelectIndex = { idx -> viewModel.setUploadPhotoQuality(UploadPhotoQuality.entries[idx]) }
                            )
                            SubPageDivider()
                            SubPageDropdownRow(
                                icon = Icons.Rounded.VideoSettings,
                                title = "Video Upload Resolution",
                                currentValue = uiState.uploadVideoResolution.label,
                                options = UploadVideoResolution.entries.map { it.label },
                                onSelectIndex = { idx -> viewModel.setUploadVideoResolution(UploadVideoResolution.entries[idx]) }
                            )
                            SubPageDivider()
                            SubPageActionRow(
                                icon = Icons.Rounded.Folder,
                                title = "Download Location",
                                subtitle = uiState.downloadLocationLabel,
                                trailingText = "Change",
                                onClick = { downloadFolderPicker.launch(null) }
                            )
                            SubPageDivider()
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Storage, contentDescription = null, tint = kColors.telegramAccent, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Cloud Storage Breakdown", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    Text(
                                        Formatters.formatBytes(uiState.storageBreakdown.totalBytes),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = kColors.telegramAccent
                                    )
                                }
                                val sb = uiState.storageBreakdown
                                Text(
                                    "Photos: ${Formatters.formatBytes(sb.photosBytes)} (${sb.photosCount})  ·  Videos: ${Formatters.formatBytes(sb.videosBytes)} (${sb.videosCount})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Documents: ${Formatters.formatBytes(sb.docsBytes)} (${sb.docsCount})  ·  Other: ${Formatters.formatBytes(sb.otherBytes)} (${sb.otherCount})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            SubPageDivider()
                            SubPageActionRow(
                                icon = Icons.Rounded.CleaningServices,
                                title = "Clear Cache / Downloads",
                                subtitle = "Using ${Formatters.formatBytes(uiState.localCacheBytes)} on device",
                                trailingText = "Clear",
                                onClick = viewModel::clearAppDownloads
                            )
                            SubPageDivider()
                            SubPageActionRow(
                                icon = Icons.Rounded.DeleteOutline,
                                title = "Trash / Recycle Bin (30 days)",
                                subtitle = "${uiState.trashFiles.size} deleted item(s) recoverable",
                                trailingText = "Open",
                                onClick = { showTrashSheet = true }
                            )
                        }
                    }
                }

                SettingsSubPage.CHAT_FOLDERS -> {
                    item {
                        Button(
                            onClick = { showCreateFolderDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_chat_folder_btn")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create Chat Folder")
                        }
                    }
                    if (uiState.chatFolders.isEmpty()) {
                        item {
                            SubPageCard(cardBg = cardBg) {
                                Text(
                                    text = "No custom Telegram folders yet. Create folders to group Channels, Groups, Bots, or Contacts.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                    } else {
                        items(uiState.chatFolders, key = { it.id }) { folder ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = cardBg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onOpenChatFolder(folder.id) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = kColors.telegramAccent)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(folder.title, style = MaterialTheme.typography.titleSmall)
                                        val tags = buildList {
                                            if (folder.includeContacts) add("Contacts")
                                            if (folder.includeNonContacts) add("Non-Contacts")
                                            if (folder.includeGroups) add("Groups")
                                            if (folder.includeChannels) add("Channels")
                                            if (folder.includeBots) add("Bots")
                                            if (folder.excludeMuted) add("No Muted")
                                        }.joinToString(" · ").ifBlank { "Custom chats" }
                                        Text(tags, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { editingFolder = folder }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit folder", tint = kColors.telegramAccent)
                                    }
                                    IconButton(onClick = { viewModel.deleteChatFolder(folder.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete folder", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsSubPage.DEVICES -> {
                    if (uiState.isLoadingSessions) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = kColors.telegramAccent)
                            }
                        }
                    } else if (uiState.activeSessions.isEmpty()) {
                        item {
                            SubPageCard(cardBg = cardBg) {
                                Text(
                                    text = "No active Telegram session metadata loaded yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                    } else {
                        items(uiState.activeSessions, key = { it.id }) { s ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = cardBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Devices,
                                        contentDescription = null,
                                        tint = if (s.isCurrent) kColors.onlineGreen else kColors.telegramAccent
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${s.applicationName} ${s.applicationVersion}".trim(), style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${s.deviceModel} · ${s.platform} ${s.systemVersion}".trim(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            "${s.location.ifBlank { "Unknown" }} · ${s.ipAddress}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (s.isCurrent) {
                                        Text("Current", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = kColors.onlineGreen)
                                    } else {
                                        TextButton(onClick = { viewModel.terminateSession(s.id) }) {
                                            Text("Terminate", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsSubPage.POWER_SAVING -> {
                    item {
                        SubPageCard(cardBg = cardBg) {
                            SubPageSwitchRow(
                                icon = Icons.Rounded.BatterySaver,
                                title = "Battery Saver",
                                subtitle = "Pause uploads & downloads below 15% battery",
                                checked = uiState.batterySaverEnabled,
                                onCheckedChange = viewModel::setBatterySaverEnabled
                            )
                            SubPageDivider()
                            SubPageSwitchRow(
                                icon = Icons.Rounded.Contrast,
                                title = "Reduce Heavy Animations",
                                subtitle = "Minimize visual motion to save CPU & battery",
                                checked = uiState.powerSavingAnimationsDisabled,
                                onCheckedChange = viewModel::setPowerSavingAnimationsDisabled
                            )
                        }
                    }
                }

                SettingsSubPage.LANGUAGE -> {
                    item {
                        SubPageCard(cardBg = cardBg) {
                            AppLanguage.entries.forEachIndexed { idx, lang ->
                                if (idx > 0) SubPageDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.setAppLanguage(lang) }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Language, contentDescription = null, tint = kColors.telegramAccent)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(lang.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    if (uiState.appLanguage == lang) {
                                        Text("Active", style = MaterialTheme.typography.labelMedium, color = kColors.telegramAccent)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
        }
    }

    if (showPinDialog) {
        var pin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set 4-Digit App PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Enter 4-digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { confirmPin = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Confirm PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.enableAppLockPin(pin, true)
                        showPinDialog = false
                    },
                    enabled = pin.length == 4 && pin == confirmPin
                ) { Text("Enable Lock") }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showTrashSheet) {
        TrashBinSheet(
            trashFiles = uiState.trashFiles,
            onRestore = viewModel::restoreFromTrash,
            onDeletePermanently = viewModel::deletePermanentlyFromTrash,
            onDismiss = { showTrashSheet = false }
        )
    }

    if (showSecretSheet) {
        SecretFolderSheet(
            hasPinConfigured = uiState.hasPinConfigured,
            secretFiles = uiState.secretFiles,
            onVerifyOrCreatePin = viewModel::setupOrVerifySecretPin,
            onPreviewFile = onPreviewFile,
            onUnhideFile = viewModel::removeFromSecretFolder,
            onUploadSecretUris = viewModel::uploadToSecretFolder,
            onDismiss = { showSecretSheet = false }
        )
    }

    if (showHideRecentSheet) {
        HideFromRecentSheet(
            folders = uiState.folders,
            onToggleFolder = viewModel::toggleFolderHideFromRecent,
            onDismiss = { showHideRecentSheet = false }
        )
    }

    if (showPolicyDialog) {
        PrivacyPolicyTermsDialog(onDismiss = { showPolicyDialog = false })
    }

    if (showCreateFolderDialog || editingFolder != null) {
        ChatFolderEditorDialog(
            initial = editingFolder,
            onSave = { title, contacts, nonContacts, bots, groups, channels, excludeMuted ->
                val target = editingFolder
                if (target != null) {
                    viewModel.editChatFolder(target.id, title, contacts, nonContacts, bots, groups, channels, excludeMuted)
                } else {
                    viewModel.createChatFolder(title, contacts, nonContacts, bots, groups, channels, excludeMuted)
                }
                showCreateFolderDialog = false
                editingFolder = null
            },
            onDismiss = {
                showCreateFolderDialog = false
                editingFolder = null
            }
        )
    }
}

@Composable
private fun ChatFolderEditorDialog(
    initial: ChatFolderUi?,
    onSave: (String, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var includeContacts by remember { mutableStateOf(initial?.includeContacts ?: true) }
    var includeNonContacts by remember { mutableStateOf(initial?.includeNonContacts ?: false) }
    var includeBots by remember { mutableStateOf(initial?.includeBots ?: false) }
    var includeGroups by remember { mutableStateOf(initial?.includeGroups ?: false) }
    var includeChannels by remember { mutableStateOf(initial?.includeChannels ?: false) }
    var excludeMuted by remember { mutableStateOf(initial?.excludeMuted ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Chat Folder" else "Edit Folder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(12) },
                    label = { Text("Folder Name (max 12 chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FolderToggleLine("Contacts", includeContacts) { includeContacts = it }
                FolderToggleLine("Non-Contacts", includeNonContacts) { includeNonContacts = it }
                FolderToggleLine("Groups", includeGroups) { includeGroups = it }
                FolderToggleLine("Channels", includeChannels) { includeChannels = it }
                FolderToggleLine("Bots", includeBots) { includeBots = it }
                FolderToggleLine("Exclude Muted", excludeMuted) { excludeMuted = it }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(title, includeContacts, includeNonContacts, includeBots, includeGroups, includeChannels, excludeMuted)
                },
                enabled = title.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun FolderToggleLine(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SubPageCard(cardBg: Color, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = cardBg
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun SubPageDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 14.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    )
}

@Composable
private fun SubPageSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String? = null
) {
    val kColors = LocalKDriveColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = kColors.telegramAccent, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (tag != null) Modifier.testTag(tag) else Modifier
        )
    }
}

@Composable
private fun SubPageActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingText: String,
    onClick: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = kColors.telegramAccent, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(trailingText, style = MaterialTheme.typography.labelMedium, color = kColors.telegramAccent)
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = kColors.telegramAccent)
    }
}

@Composable
private fun SubPageDropdownRow(
    icon: ImageVector,
    title: String,
    currentValue: String,
    options: List<String>,
    onSelectIndex: (Int) -> Unit
) {
    val kColors = LocalKDriveColors.current
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = kColors.telegramAccent, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(currentValue, style = MaterialTheme.typography.labelMedium, color = kColors.telegramAccent)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEachIndexed { index, label ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        expanded = false
                        onSelectIndex(index)
                    }
                )
            }
        }
    }
}

@Composable
private fun BackendChoiceRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) kColors.telegramAccent else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) kColors.telegramAccent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) kColors.telegramAccent else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
