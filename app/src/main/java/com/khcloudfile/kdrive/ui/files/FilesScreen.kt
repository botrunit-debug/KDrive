package com.khcloudfile.kdrive.ui.files

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.khcloudfile.kdrive.core.FileCategory
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.local.db.FolderEntity
import com.khcloudfile.kdrive.ui.components.FileCategoryGlyph
import com.khcloudfile.kdrive.ui.components.ShimmerBox
import com.khcloudfile.kdrive.ui.home.CreateFolderDialog
import com.khcloudfile.kdrive.ui.theme.AmberWarm
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FilesScreen(
    uiState: FilesUiState,
    onOpenFolder: (String?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onTypeFilterChange: (TypeFilter) -> Unit,
    onDateFilterChange: (DateFilter) -> Unit,
    onSortChange: (SortField) -> Unit,
    onToggleViewMode: () -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onSyncNow: () -> Unit,
    onUploadUris: (List<Uri>) -> Unit,
    onDownloadFiles: (List<CloudFileEntity>) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameFolder: (FolderEntity, String) -> Unit,
    onDeleteFolder: (FolderEntity, Boolean) -> Unit,
    onRenameFile: (CloudFileEntity, String) -> Unit,
    onMoveFiles: (List<String>, String?) -> Unit,
    onCopyFile: (CloudFileEntity, String?) -> Unit,
    onSetStarred: (List<String>, Boolean) -> Unit,
    onTogglePinned: (CloudFileEntity) -> Unit,
    onToggleHideFromRecent: (CloudFileEntity) -> Unit,
    onMoveToSecret: (CloudFileEntity) -> Unit,
    onDeleteFiles: (List<CloudFileEntity>) -> Unit,
    onShareFiles: (List<CloudFileEntity>) -> Unit,
    onPreviewFile: (CloudFileEntity) -> Unit,
    onAddToMusicQueue: (CloudFileEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val kColors = LocalKDriveColors.current
    var showSortMenu by remember { mutableStateOf(false) }
    var showDateMenu by remember { mutableStateOf(false) }
    var showUploadSheet by remember { mutableStateOf(false) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var showCurrentFolderMenu by remember { mutableStateOf(false) }
    var folderActionTarget by remember { mutableStateOf<FolderEntity?>(null) }
    var renameFolderTarget by remember { mutableStateOf<FolderEntity?>(null) }
    var deleteFolderTarget by remember { mutableStateOf<FolderEntity?>(null) }
    var actionTargetFile by remember { mutableStateOf<CloudFileEntity?>(null) }
    var renameTarget by remember { mutableStateOf<CloudFileEntity?>(null) }
    var moveTargetIds by remember { mutableStateOf<List<String>?>(null) }
    var copyTargetFile by remember { mutableStateOf<CloudFileEntity?>(null) }
    var deleteConfirmTargets by remember { mutableStateOf<List<CloudFileEntity>?>(null) }

    BackHandler(enabled = uiState.isMultiSelect || uiState.currentFolderId != null) {
        when {
            uiState.isMultiSelect -> onClearSelection()
            uiState.currentFolderId != null -> onOpenFolder(null)
        }
    }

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

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (!uiState.isMultiSelect) {
                FloatingActionButton(
                    onClick = { showUploadSheet = true },
                    containerColor = kColors.telegramAccent,
                    contentColor = Color(0xFF061320),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.testTag("files_fab_upload")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Upload files")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // Top App Bar / Multi-Select Bar
            if (uiState.isMultiSelect) {
                val selectedFiles = uiState.files.filter { it.id in uiState.selectedIds }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                        }
                        Text(
                            text = "${uiState.selectedIds.size} selected",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onSelectAll) {
                            Icon(Icons.Rounded.SelectAll, contentDescription = "Select all")
                        }
                        IconButton(onClick = { onDownloadFiles(selectedFiles) }) {
                            Icon(Icons.Rounded.Download, contentDescription = "Batch download")
                        }
                        IconButton(onClick = { moveTargetIds = selectedFiles.map { it.id } }) {
                            Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = "Batch move")
                        }
                        IconButton(onClick = { onShareFiles(selectedFiles) }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Batch share")
                        }
                        IconButton(onClick = { deleteConfirmTargets = selectedFiles }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Batch delete",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.currentFolderId != null) {
                        IconButton(onClick = { onOpenFolder(null) }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to root")
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.currentFolderName ?: "Cloud Files",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${uiState.files.size} items · ${Formatters.formatBytes(uiState.files.sumOf { it.sizeBytes })}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val activeFolder = uiState.currentFolderId?.let { id ->
                        uiState.folders.firstOrNull { it.id == id }
                    }
                    if (activeFolder != null) {
                        Box {
                            IconButton(
                                onClick = { showCurrentFolderMenu = true },
                                modifier = Modifier.testTag("current_folder_more_btn")
                            ) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Folder options")
                            }
                            DropdownMenu(
                                expanded = showCurrentFolderMenu,
                                onDismissRequest = { showCurrentFolderMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Rename Folder") },
                                    leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
                                    onClick = {
                                        showCurrentFolderMenu = false
                                        renameFolderTarget = activeFolder
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete Folder", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showCurrentFolderMenu = false
                                        deleteFolderTarget = activeFolder
                                    }
                                )
                            }
                        }
                    } else {
                        IconButton(onClick = { showCreateFolder = true }, modifier = Modifier.testTag("files_new_folder_btn")) {
                            Icon(Icons.Rounded.CreateNewFolder, contentDescription = "New folder")
                        }
                    }
                    IconButton(onClick = onToggleViewMode, modifier = Modifier.testTag("files_toggle_view_btn")) {
                        Icon(
                            imageVector = if (uiState.isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                            contentDescription = "Toggle grid or list view"
                        )
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }, modifier = Modifier.testTag("files_sort_btn")) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort files")
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            SortField.entries.forEach { field ->
                                val selected = uiState.sortField == field
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "${field.label}${if (selected) (if (uiState.sortAscending) " ↑" else " ↓") else ""}",
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        onSortChange(field)
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                    IconButton(onClick = onSyncNow) {
                        Icon(Icons.Rounded.Sync, contentDescription = "Sync Telegram")
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search Input + Date Filter
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("files_search_input")
                )

                Box {
                    Surface(
                        modifier = Modifier
                            .height(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            .clickable { showDateMenu = true },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = "Date filter",
                                tint = if (uiState.dateFilter != DateFilter.ALL) kColors.telegramAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    DropdownMenu(expanded = showDateMenu, onDismissRequest = { showDateMenu = false }) {
                        DateFilter.entries.forEach { df ->
                            DropdownMenuItem(
                                text = { Text(df.label) },
                                onClick = {
                                    onDateFilterChange(df)
                                    showDateMenu = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Type Filter Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(TypeFilter.entries) { filter ->
                    val selected = uiState.typeFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { onTypeFilterChange(filter) },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = kColors.telegramAccent.copy(alpha = 0.2f),
                            selectedLabelColor = kColors.telegramAccent
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Subfolders Row (when at Root)
            AnimatedVisibility(visible = uiState.currentFolderId == null && uiState.folders.isNotEmpty() && uiState.searchQuery.isBlank()) {
                LazyRow(
                    modifier = Modifier.padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.folders, key = { it.id }) { folder ->
                        val count = uiState.folderCounts[folder.id] ?: 0
                        var showFolderMenu by remember(folder.id) { mutableStateOf(false) }
                        Box {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                                    .combinedClickable(
                                        onClick = { onOpenFolder(folder.id) },
                                        onLongClick = { folderActionTarget = folder }
                                    )
                                    .testTag("folder_chip_${folder.id}"),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = folder.name,
                                        tint = if (count > 0) kColors.telegramAccent else kColors.folderEmpty,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(folder.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "$count ${if (count == 1) "file" else "files"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconButton(
                                        onClick = { showFolderMenu = true },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("folder_more_${folder.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "Folder actions",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            DropdownMenu(
                                expanded = showFolderMenu,
                                onDismissRequest = { showFolderMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Rename Folder") },
                                    leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
                                    onClick = {
                                        showFolderMenu = false
                                        renameFolderTarget = folder
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete Folder", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showFolderMenu = false
                                        deleteFolderTarget = folder
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Loading skeleton during initial empty sync
            if (uiState.isSyncing && uiState.files.isEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(5) {
                        ShimmerBox(modifier = Modifier.fillMaxWidth().height(68.dp), cornerRadius = 18.dp)
                    }
                }
            } else if (uiState.files.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = null,
                            tint = kColors.telegramAccent,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (uiState.searchQuery.isNotBlank()) "No matching files" else "No files here yet",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tap + to upload photos, videos, PDFs, ZIPs, APKs, or any document.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (uiState.isGridView) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(uiState.gridColumns.coerceIn(2, 4)),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 84.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (uiState.gridColumns >= 3) 8.dp else 10.dp),
                    verticalArrangement = Arrangement.spacedBy(if (uiState.gridColumns >= 3) 8.dp else 10.dp)
                ) {
                    items(uiState.files, key = { it.id }) { file ->
                        val selected = file.id in uiState.selectedIds
                        GridFileCard(
                            file = file,
                            selected = selected,
                            isMultiSelect = uiState.isMultiSelect,
                            compact = uiState.gridColumns >= 3,
                            onClick = {
                                if (uiState.isMultiSelect) onToggleSelection(file.id) else onPreviewFile(file)
                            },
                            onLongClick = { onToggleSelection(file.id) },
                            onMoreClick = { actionTargetFile = file }
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.files, key = { it.id }) { file ->
                        val selected = file.id in uiState.selectedIds
                        ListFileCard(
                            file = file,
                            selected = selected,
                            isMultiSelect = uiState.isMultiSelect,
                            onClick = {
                                if (uiState.isMultiSelect) onToggleSelection(file.id) else onPreviewFile(file)
                            },
                            onLongClick = { onToggleSelection(file.id) },
                            onMoreClick = { actionTargetFile = file }
                        )
                    }
                }
            }
        }
    }

    // Single-file Action Bottom Sheet
    actionTargetFile?.let { file ->
        FileActionBottomSheet(
            file = file,
            onDismiss = { actionTargetFile = null },
            onPreview = {
                actionTargetFile = null
                onPreviewFile(file)
            },
            onDownload = {
                actionTargetFile = null
                onDownloadFiles(listOf(file))
            },
            onShare = {
                actionTargetFile = null
                onShareFiles(listOf(file))
            },
            onToggleStar = {
                actionTargetFile = null
                onSetStarred(listOf(file.id), !file.isStarred)
            },
            onTogglePin = {
                actionTargetFile = null
                onTogglePinned(file)
            },
            onToggleHideFromRecent = {
                actionTargetFile = null
                onToggleHideFromRecent(file)
            },
            onMoveToSecret = {
                actionTargetFile = null
                onMoveToSecret(file)
            },
            onRename = {
                actionTargetFile = null
                renameTarget = file
            },
            onMove = {
                actionTargetFile = null
                moveTargetIds = listOf(file.id)
            },
            onCopy = {
                actionTargetFile = null
                copyTargetFile = file
            },
            onAddToMusicQueue = {
                actionTargetFile = null
                onAddToMusicQueue(file)
            },
            onDelete = {
                actionTargetFile = null
                deleteConfirmTargets = listOf(file)
            }
        )
    }

    // Upload Picker Sheet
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
                Text("Upload Files", style = MaterialTheme.typography.titleLarge)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            showUploadSheet = false
                            mediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = kColors.telegramAccent)
                        Spacer(modifier = Modifier.width(14.dp))
                        Text("Photos & Videos (Multi-select)", style = MaterialTheme.typography.titleSmall)
                    }
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            showUploadSheet = false
                            documentPickerLauncher.launch(arrayOf("*/*"))
                        },
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = kColors.telegramAccent)
                        Spacer(modifier = Modifier.width(14.dp))
                        Text("Any Files (PDF, ZIP, APK, Docs)", style = MaterialTheme.typography.titleSmall)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showCreateFolder) {
        CreateFolderDialog(
            onDismiss = { showCreateFolder = false },
            onCreate = { name ->
                onCreateFolder(name)
                showCreateFolder = false
            }
        )
    }

    renameTarget?.let { file ->
        var newName by remember(file) { mutableStateOf(file.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename File") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newName.isNotBlank()) onRenameFile(file, newName)
                        renameTarget = null
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    moveTargetIds?.let { ids ->
        FolderPickerDialog(
            title = "Move ${ids.size} item(s) to",
            folders = uiState.folders,
            onDismiss = { moveTargetIds = null },
            onSelect = { folderId ->
                onMoveFiles(ids, folderId)
                moveTargetIds = null
            }
        )
    }

    copyTargetFile?.let { file ->
        FolderPickerDialog(
            title = "Copy '${file.name}' to",
            folders = uiState.folders,
            onDismiss = { copyTargetFile = null },
            onSelect = { folderId ->
                onCopyFile(file, folderId)
                copyTargetFile = null
            }
        )
    }

    folderActionTarget?.let { folder ->
        ModalBottomSheet(
            onDismissRequest = { folderActionTarget = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(folder.name, style = MaterialTheme.typography.titleMedium)
                val count = uiState.folderCounts[folder.id] ?: 0
                Text(
                    "$count ${if (count == 1) "file" else "files"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                SheetActionItem(
                    icon = Icons.Rounded.DriveFileRenameOutline,
                    label = "Rename Folder",
                    onClick = {
                        folderActionTarget = null
                        renameFolderTarget = folder
                    }
                )
                SheetActionItem(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "Delete Folder",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = {
                        folderActionTarget = null
                        deleteFolderTarget = folder
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    renameFolderTarget?.let { folder ->
        var newFolderName by remember(folder.id) { mutableStateOf(folder.name) }
        AlertDialog(
            onDismissRequest = { renameFolderTarget = null },
            title = { Text("Rename Folder") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_folder_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newFolderName.isNotBlank()) {
                            onRenameFolder(folder, newFolderName)
                        }
                        renameFolderTarget = null
                    },
                    enabled = newFolderName.isNotBlank(),
                    modifier = Modifier.testTag("confirm_rename_folder_btn")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameFolderTarget = null }) { Text("Cancel") }
            }
        )
    }

    deleteFolderTarget?.let { folder ->
        var moveFilesToTrash by remember(folder.id) { mutableStateOf(false) }
        val fileCount = uiState.folderCounts[folder.id] ?: 0
        AlertDialog(
            onDismissRequest = { deleteFolderTarget = null },
            title = { Text("Delete '${folder.name}'?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (fileCount == 0) {
                            "This empty folder will be removed."
                        } else {
                            "By default, $fileCount file(s) inside will move back to Root (Cloud Files)."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (fileCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { moveFilesToTrash = !moveFilesToTrash }
                        ) {
                            Checkbox(
                                checked = moveFilesToTrash,
                                onCheckedChange = { moveFilesToTrash = it }
                            )
                            Text(
                                "Also move files inside to Trash",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteFolder(folder, moveFilesToTrash)
                        deleteFolderTarget = null
                    },
                    modifier = Modifier.testTag("confirm_delete_folder_btn")
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteFolderTarget = null }) { Text("Cancel") }
            }
        )
    }

    deleteConfirmTargets?.let { targets ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTargets = null },
            title = { Text("Move ${targets.size} file(s) to Trash?") },
            text = { Text("Deleted files remain recoverable in Settings -> Trash / Recycle Bin for 30 days before permanent removal.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteFiles(targets)
                        deleteConfirmTargets = null
                    }
                ) { Text("Move to Trash", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteConfirmTargets = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListFileCard(
    file: CloudFileEntity,
    selected: Boolean,
    isMultiSelect: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    val category = runCatching { FileCategory.valueOf(file.category) }.getOrDefault(FileCategory.OTHER)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) kColors.telegramAccent else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(18.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("file_item_${file.id}"),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) kColors.telegramAccent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isMultiSelect) {
                Icon(
                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = "Select",
                    tint = if (selected) kColors.telegramAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 10.dp)
                )
            }

            val thumb = file.thumbnailPath?.takeIf { File(it).exists() }
                ?: file.localPath?.takeIf { category == FileCategory.IMAGE && File(it).exists() }
            if (thumb != null) {
                AsyncImage(
                    model = File(thumb),
                    contentDescription = file.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                FileCategoryGlyph(category = category, size = 48.dp)
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (file.isPinned) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "Pinned",
                            tint = kColors.telegramAccent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (file.isStarred) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            Icons.Rounded.Star,
                            contentDescription = "Starred",
                            tint = AmberWarm,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${Formatters.formatBytes(file.sizeBytes)} · ${Formatters.formatDate(file.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onMoreClick) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "File actions")
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GridFileCard(
    file: CloudFileEntity,
    selected: Boolean,
    isMultiSelect: Boolean,
    compact: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    val category = runCatching { FileCategory.valueOf(file.category) }.getOrDefault(FileCategory.OTHER)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact) 16.dp else 20.dp))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) kColors.telegramAccent else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(if (compact) 16.dp else 20.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(if (compact) 16.dp else 20.dp),
        color = if (selected) kColors.telegramAccent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(if (compact) 7.dp else 10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (compact) 1f else 1.25f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val thumb = file.thumbnailPath?.takeIf { File(it).exists() }
                    ?: file.localPath?.takeIf { category == FileCategory.IMAGE && File(it).exists() }
                if (thumb != null) {
                    AsyncImage(
                        model = File(thumb),
                        contentDescription = file.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    FileCategoryGlyph(category = category, size = if (compact) 38.dp else 54.dp)
                }

                if (isMultiSelect) {
                    Icon(
                        imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = "Select",
                        tint = if (selected) kColors.telegramAccent else Color.White,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    )
                }
                if (file.isStarred) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Starred",
                        tint = AmberWarm,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(if (compact) 14.dp else 18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(if (compact) 5.dp else 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = file.name,
                        style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = Formatters.formatBytes(file.sizeBytes),
                        style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                if (!compact) {
                    IconButton(onClick = onMoreClick, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "More", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FileActionBottomSheet(
    file: CloudFileEntity,
    onDismiss: () -> Unit,
    onPreview: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onToggleStar: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleHideFromRecent: () -> Unit,
    onMoveToSecret: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onCopy: () -> Unit,
    onAddToMusicQueue: () -> Unit,
    onDelete: () -> Unit
) {
    val isAudioFile = file.category == FileCategory.AUDIO.name ||
        file.mimeType.startsWith("audio/", ignoreCase = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                text = file.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${Formatters.formatBytes(file.sizeBytes)} · ${Formatters.formatFullDate(file.createdAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))

            SheetActionItem(Icons.Rounded.PhotoLibrary, "Open / Preview", onPreview)
            if (isAudioFile) {
                SheetActionItem(Icons.AutoMirrored.Rounded.QueueMusic, "Add to Music Playlist", onAddToMusicQueue)
            }
            SheetActionItem(Icons.Rounded.Download, "Download to Device", onDownload)
            SheetActionItem(Icons.Rounded.Share, "Share", onShare)
            SheetActionItem(
                if (file.isStarred) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                if (file.isStarred) "Remove from Starred" else "Add to Starred",
                onToggleStar
            )
            SheetActionItem(
                Icons.Rounded.PushPin,
                if (file.isPinned) "Unpin" else "Pin to Top",
                onTogglePin
            )
            SheetActionItem(
                if (file.isHiddenFromRecent) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                if (file.isHiddenFromRecent) "Show in Recent" else "Hide from Recent",
                onToggleHideFromRecent
            )
            SheetActionItem(Icons.Rounded.Lock, "Move to Secret Folder", onMoveToSecret)
            SheetActionItem(Icons.Rounded.DriveFileRenameOutline, "Rename", onRename)
            SheetActionItem(Icons.AutoMirrored.Rounded.DriveFileMove, "Move to Folder", onMove)
            SheetActionItem(Icons.Rounded.ContentCopy, "Copy to Folder", onCopy)
            SheetActionItem(
                Icons.Rounded.DeleteOutline,
                "Move to Trash",
                onDelete,
                tint = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SheetActionItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@Composable
private fun FolderPickerDialog(
    title: String,
    folders: List<FolderEntity>,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(null) },
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Folder, contentDescription = null)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Root (All Cloud Files)")
                    }
                }
                folders.forEach { folder ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(folder.id) },
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, tint = LocalKDriveColors.current.telegramAccent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(folder.name)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
