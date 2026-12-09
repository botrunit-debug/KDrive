package com.khcloudfile.kdrive.ui.home

import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.khcloudfile.kdrive.core.FileCategory
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.core.LocalKDriveStrings
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.local.db.TransferEntity
import com.khcloudfile.kdrive.ui.components.FileCategoryGlyph
import com.khcloudfile.kdrive.ui.components.KDriveBrandBadge
import com.khcloudfile.kdrive.ui.components.TelegramPaperPlaneBadge
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onOpenSearch: () -> Unit,
    onOpenFolder: (String?) -> Unit,
    onOpenCategoryFilter: (String) -> Unit,
    onOpenStarred: () -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenSettings: () -> Unit,
    onPreviewFile: (CloudFileEntity) -> Unit,
    onSyncNow: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onUploadUris: (List<Uri>) -> Unit,
    modifier: Modifier = Modifier
) {
    val kColors = LocalKDriveColors.current
    val strings = LocalKDriveStrings.current
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showUploadSheet by remember { mutableStateOf(false) }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) onUploadUris(uris)
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onUploadUris(uris)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 1. Header matching UI Sample
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                KDriveBrandBadge(
                    size = 44.dp,
                    badgeColor = kColors.heroCardBackground,
                    cloudColor = kColors.heroCardOnBackground,
                    planeColor = kColors.telegramAccent
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = Formatters.greetingForHour(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = uiState.userProfile?.displayName ?: "KDrive Cloud",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clickable { onOpenSettings() }
                        .testTag("home_avatar_button")
                ) {
                    val photoPath = uiState.userProfile?.profilePhotoPath
                    if (!photoPath.isNullOrBlank() && File(photoPath).exists()) {
                        AsyncImage(
                            model = File(photoPath),
                            contentDescription = "Profile avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(kColors.heroCardBackground),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = uiState.userProfile?.initials ?: "K",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = kColors.heroCardOnBackground
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .align(Alignment.BottomEnd)
                            .clip(CircleShape)
                            .background(kColors.onlineGreen)
                            .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                    )
                }
            }
        }

        // 2. Search Pill
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onOpenSearch() }
                    .testTag("home_search_bar"),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search files",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = strings.searchFilesHint,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 3. Hero Storage Card (Inverted high-contrast surface matching UI Sample)
        item {
            HeroStorageCard(
                uiState = uiState,
                onUploadClick = { showUploadSheet = true },
                onFolderClick = { showCreateFolderDialog = true },
                onSyncClick = onSyncNow
            )
        }

        // 3b. Active Transfers Progress Strip (live upload/download progress bar)
        item {
            AnimatedVisibility(visible = uiState.activeTransfers.isNotEmpty()) {
                ActiveTransferBanner(
                    transfers = uiState.activeTransfers,
                    onOpenTransfers = onOpenTransfers
                )
            }
        }

        // 4. Folders Section
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.folders,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = uiState.folders.size.toString(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = { onOpenFolder(null) }) {
                        Text("See all", color = kColors.telegramAccent)
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.folders, key = { it.folder.id }) { item ->
                        FolderCarouselCard(
                            name = item.folder.name,
                            fileCount = item.fileCount,
                            onClick = { onOpenFolder(item.folder.id) }
                        )
                    }
                    item {
                        NewFolderCarouselCard(onClick = { showCreateFolderDialog = true })
                    }
                }
            }
        }

        // 5. Library Section
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = strings.library,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column {
                        LibraryRow(
                            icon = Icons.Rounded.PhotoLibrary,
                            title = "Photos & videos",
                            subtitle = if (uiState.photosCount + uiState.videosCount > 0) {
                                "${uiState.photosCount + uiState.videosCount} items in cloud gallery"
                            } else {
                                "Your cloud gallery, by date"
                            },
                            onClick = { onOpenCategoryFilter("MEDIA") },
                            tag = "library_photos_videos"
                        )
                        LibraryDivider()
                        LibraryRow(
                            icon = Icons.Rounded.StarOutline,
                            title = "Starred",
                            subtitle = if (uiState.starredCount == 0) {
                                "Nothing starred yet"
                            } else {
                                "${uiState.starredCount} starred files"
                            },
                            onClick = onOpenStarred,
                            tag = "library_starred"
                        )
                        LibraryDivider()
                        LibraryRow(
                            icon = Icons.Rounded.FolderOpen,
                            title = "Cloud files",
                            subtitle = "Folders and everything you stored",
                            onClick = { onOpenFolder(null) },
                            tag = "library_cloud_files"
                        )
                        LibraryDivider()
                        LibraryRow(
                            icon = Icons.Rounded.SwapVert,
                            title = "Transfers",
                            subtitle = if (uiState.activeTransfers.isNotEmpty()) {
                                "${uiState.activeTransfers.size} active transfer(s)"
                            } else {
                                "Uploads and downloads"
                            },
                            onClick = onOpenTransfers,
                            tag = "library_transfers"
                        )
                        LibraryDivider()
                        LibraryRow(
                            icon = Icons.Rounded.PersonOutline,
                            title = "Account & backup",
                            subtitle = "Storage mode, app lock, log out",
                            onClick = onOpenSettings,
                            tag = "library_account"
                        )
                    }
                }
            }
        }

        // 6. On this device Section (Zero-permission StatFs + Quick Pickers)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = strings.onThisDevice,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeviceMediaChip(
                        dotColor = kColors.chipImages,
                        label = "Images",
                        count = uiState.photosCount,
                        onClick = {
                            mediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    DeviceMediaChip(
                        dotColor = kColors.chipVideos,
                        label = "Videos",
                        count = uiState.videosCount,
                        onClick = {
                            mediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    DeviceMediaChip(
                        dotColor = kColors.chipAudio,
                        label = "Audio",
                        count = uiState.audioCount,
                        onClick = { documentPickerLauncher.launch(arrayOf("audio/*")) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp)),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Phone storage",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${uiState.phoneStorage.usedPercent}%",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { uiState.phoneStorage.usedPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = MaterialTheme.colorScheme.onSurface,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "${Formatters.formatBytes(uiState.phoneStorage.usedBytes)} of ${Formatters.formatBytes(uiState.phoneStorage.totalBytes)} used",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 7. Recent in cloud Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.recentInCloud,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                if (uiState.recentFiles.isNotEmpty()) {
                    TextButton(onClick = { onOpenFolder(null) }) {
                        Text("View all", color = kColors.telegramAccent)
                    }
                }
            }
        }

        if (uiState.recentFiles.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp)),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = null,
                            tint = kColors.telegramAccent,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Your cloud drive is ready",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap Upload to store photos, videos, PDFs, APKs, or tap Sync to index existing Telegram files.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(uiState.recentFiles, key = { it.id }) { file ->
                RecentCloudFileCard(
                    file = file,
                    onClick = { onPreviewFile(file) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showCreateFolderDialog) {
        CreateFolderDialog(
            onDismiss = { showCreateFolderDialog = false },
            onCreate = { name ->
                onCreateFolder(name)
                showCreateFolderDialog = false
            }
        )
    }

    if (showUploadSheet) {
        ModalBottomSheet(
            onDismissRequest = { showUploadSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Upload to Telegram Cloud",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Files up to 2 GB upload directly; larger files automatically split into resumable parts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            showUploadSheet = false
                            mediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        }
                        .testTag("pick_media_upload"),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = kColors.telegramAccent)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text("Photos & Videos", style = MaterialTheme.typography.titleSmall)
                            Text("Multi-select from gallery", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            showUploadSheet = false
                            documentPickerLauncher.launch(arrayOf("*/*"))
                        }
                        .testTag("pick_any_files_upload"),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = kColors.telegramAccent)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text("Documents, ZIPs, APKs & Any File", style = MaterialTheme.typography.titleSmall)
                            Text("Multi-select any file type", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun HeroStorageCard(
    uiState: HomeUiState,
    onUploadClick: () -> Unit,
    onFolderClick: () -> Unit,
    onSyncClick: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    val strings = LocalKDriveStrings.current
    val total = uiState.totalStoredBytes.coerceAtLeast(1L).toFloat()
    val photosFraction = (uiState.photosBytes / total).coerceIn(0f, 1f)
    val videosFraction = (uiState.videosBytes / total).coerceIn(0f, 1f)
    val otherFraction = (uiState.otherFilesBytes / total).coerceIn(0f, 1f)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = kColors.heroCardBackground
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TelegramPaperPlaneBadge(
                    size = 24.dp,
                    backgroundColor = kColors.heroCardOnBackground,
                    iconColor = kColors.heroCardBackground
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Telegram Cloud",
                    style = MaterialTheme.typography.titleSmall,
                    color = kColors.heroCardOnBackground,
                    modifier = Modifier.weight(1f)
                )
                if (uiState.isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = kColors.heroCardOnBackground
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = Formatters.formatBytes(uiState.totalStoredBytes),
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                    color = kColors.heroCardOnBackground
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "stored",
                    style = MaterialTheme.typography.bodyMedium,
                    color = kColors.heroCardSecondary,
                    modifier = Modifier.padding(bottom = 5.dp)
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "∞ Unlimited",
                    style = MaterialTheme.typography.labelLarge,
                    color = kColors.heroCardSecondary,
                    modifier = Modifier.padding(bottom = 5.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Segmented Storage Breakdown Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(kColors.heroCardButtonBg),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (uiState.totalStoredBytes > 0L) {
                    if (photosFraction > 0.01f) {
                        Box(
                            modifier = Modifier
                                .weight(photosFraction)
                                .height(6.dp)
                                .background(kColors.chipImages)
                        )
                    }
                    if (videosFraction > 0.01f) {
                        Box(
                            modifier = Modifier
                                .weight(videosFraction)
                                .height(6.dp)
                                .background(kColors.heroCardSecondary)
                        )
                    }
                    if (otherFraction > 0.01f) {
                        Box(
                            modifier = Modifier
                                .weight(otherFraction)
                                .height(6.dp)
                                .background(kColors.heroCardOnBackground.copy(alpha = 0.72f))
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Photos ${Formatters.formatBytes(uiState.photosBytes)}   Videos ${Formatters.formatBytes(uiState.videosBytes)}   Files ${Formatters.formatBytes(uiState.otherFilesBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = kColors.heroCardSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "${uiState.totalFileCount} files · ${uiState.folders.size} folders · no storage limit",
                style = MaterialTheme.typography.bodySmall,
                color = kColors.heroCardSecondary
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeroActionTile(
                    icon = Icons.Rounded.CloudUpload,
                    label = strings.upload,
                    onClick = onUploadClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hero_upload_button")
                )
                HeroActionTile(
                    icon = Icons.Rounded.CreateNewFolder,
                    label = strings.folder,
                    onClick = onFolderClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hero_folder_button")
                )
                HeroActionTile(
                    icon = Icons.Rounded.Sync,
                    label = if (uiState.isSyncing) "Syncing" else strings.sync,
                    onClick = onSyncClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hero_sync_button")
                )
            }
        }
    }
}

@Composable
private fun HeroActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val kColors = LocalKDriveColors.current
    Surface(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = kColors.heroCardButtonBg
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = kColors.heroCardOnBackground,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = kColors.heroCardOnBackground
            )
        }
    }
}

@Composable
private fun ActiveTransferBanner(
    transfers: List<TransferEntity>,
    onOpenTransfers: () -> Unit
) {
    val primary = transfers.first()
    val kColors = LocalKDriveColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, kColors.telegramAccent.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
            .clickable { onOpenTransfers() }
            .testTag("home_active_transfer_banner"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.SwapVert,
                    contentDescription = null,
                    tint = kColors.telegramAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${if (primary.direction == TransferEntity.DIR_UPLOAD) "Uploading" else "Downloading"} ${primary.fileName}",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (transfers.size > 1) "+${transfers.size - 1} more" else "${(primary.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = kColors.telegramAccent
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (primary.totalBytes > 0L && primary.transferredBytes > 0L) {
                LinearProgressIndicator(
                    progress = { primary.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = kColors.telegramAccent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = kColors.telegramAccent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FolderCarouselCard(
    name: String,
    fileCount: Int,
    onClick: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    Surface(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = name,
                tint = if (fileCount > 0) kColors.telegramAccent else kColors.folderEmpty,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "$fileCount ${if (fileCount == 1) "file" else "files"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun NewFolderCarouselCard(onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .width(120.dp)
            .height(114.dp)
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "New Folder",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "New folder",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LibraryRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LibraryDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 70.dp, end = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outline
    )
}

@Composable
private fun DeviceMediaChip(
    dotColor: Color,
    label: String,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RecentCloudFileCard(
    file: CloudFileEntity,
    onClick: () -> Unit
) {
    val category = runCatching { FileCategory.valueOf(file.category) }.getOrDefault(FileCategory.OTHER)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val thumb = file.thumbnailPath?.takeIf { File(it).exists() }
                ?: file.localPath?.takeIf { category == FileCategory.IMAGE && File(it).exists() }
            if (thumb != null) {
                AsyncImage(
                    model = File(thumb),
                    contentDescription = file.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                FileCategoryGlyph(category = category, size = 46.dp)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${Formatters.formatBytes(file.sizeBytes)} · ${Formatters.formatDate(file.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun CreateFolderDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Cloud Folder") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Folder name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("folder_name_input")
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onCreate(name) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_create_folder")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
