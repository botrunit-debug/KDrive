package com.khcloudfile.kdrive.ui.transfers

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.core.LocalKDriveStrings
import com.khcloudfile.kdrive.data.local.db.TransferEntity
import com.khcloudfile.kdrive.ui.theme.AmberWarm
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TransfersScreen(
    uiState: TransfersUiState,
    onSelectTab: (TransfersSubTab) -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onPause: (TransferEntity) -> Unit,
    onResume: (TransferEntity) -> Unit,
    onCancel: (TransferEntity) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onClearAllActive: () -> Unit,
    onClearHistory: () -> Unit,
    onDeleteSingle: (TransferEntity) -> Unit,
    onDeleteBatch: (deleteLocalFiles: Boolean) -> Unit,
    onOpenFile: (TransferEntity) -> Unit,
    onLocateFile: () -> Unit,
    onDeleteFromDevice: (TransferEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val kColors = LocalKDriveColors.current
    val strings = LocalKDriveStrings.current
    var showClearActiveDialog by remember { mutableStateOf(false) }
    var showBatchDeleteDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = uiState.isMultiSelect) {
        onClearSelection()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(14.dp))

        // Top Bar or Animated Multi-Select Bar
        AnimatedContent(
            targetState = uiState.isMultiSelect,
            label = "transfers_topbar"
        ) { multi ->
            if (multi) {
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
                            Icon(Icons.Rounded.Close, contentDescription = "Exit multi-select")
                        }
                        Text(
                            text = "${uiState.selectedIds.size} selected",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onSelectAll, modifier = Modifier.testTag("transfers_select_all")) {
                            Icon(Icons.Rounded.SelectAll, contentDescription = "Select all")
                        }
                        IconButton(
                            onClick = { showBatchDeleteDialog = true },
                            modifier = Modifier.testTag("transfers_batch_delete")
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete selected transfers",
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.navTransfers,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${uiState.active.size} active · ${uiState.history.size} history",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (uiState.selectedTab == TransfersSubTab.HISTORY && uiState.history.isNotEmpty()) {
                        TextButton(
                            onClick = onClearHistory,
                            modifier = Modifier.testTag("clear_transfer_history_btn")
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.clearHistory, color = kColors.telegramAccent)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Segmented Tabs: Active | History
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = uiState.selectedTab == TransfersSubTab.ACTIVE,
                onClick = { onSelectTab(TransfersSubTab.ACTIVE) },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
                modifier = Modifier.testTag("transfers_tab_active"),
                label = {
                    Text("${strings.activeTab} (${uiState.active.size})")
                }
            )
            SegmentedButton(
                selected = uiState.selectedTab == TransfersSubTab.HISTORY,
                onClick = { onSelectTab(TransfersSubTab.HISTORY) },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
                modifier = Modifier.testTag("transfers_tab_history"),
                label = {
                    Text("${strings.historyTab} (${uiState.history.size})")
                }
            )
        }

        // Global Active Actions Bar
        AnimatedVisibility(
            visible = uiState.selectedTab == TransfersSubTab.ACTIVE && uiState.active.isNotEmpty() && !uiState.isMultiSelect,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val hasRunning = uiState.active.any {
                it.status == TransferEntity.STATUS_RUNNING || it.status == TransferEntity.STATUS_QUEUED
            }
            val hasPaused = uiState.active.any { it.status == TransferEntity.STATUS_PAUSED }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasRunning) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onPauseAll)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.pauseAll, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                if (hasPaused) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = kColors.telegramAccent.copy(alpha = 0.16f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onResumeAll)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = kColors.telegramAccent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.resumeAll, style = MaterialTheme.typography.labelMedium, color = kColors.telegramAccent)
                        }
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = { showClearActiveDialog = true }) {
                    Text(strings.clearAllActive, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val displayedList = if (uiState.selectedTab == TransfersSubTab.ACTIVE) uiState.active else uiState.history

        if (displayedList.isEmpty()) {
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
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = null,
                            tint = kColors.telegramAccent,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (uiState.selectedTab == TransfersSubTab.ACTIVE) {
                            "No active transfers"
                        } else {
                            "No transfers yet"
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (uiState.selectedTab == TransfersSubTab.ACTIVE) {
                            "Upload something or tap Download on any file to track progress here. Video streaming plays directly without crowding transfers."
                        } else {
                            "Completed and past uploads/downloads appear here. Swipe left on any item or long-press to batch delete."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(displayedList, key = { it.id }) { transfer ->
                    val thumbPath = transfer.cloudFileId?.let { uiState.thumbnailsByFileId[it] }
                    val isSelected = transfer.id in uiState.selectedIds
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                onDeleteSingle(transfer)
                                true
                            } else {
                                false
                            }
                        }
                    )

                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = false,
                        enableDismissFromEndToStart = !uiState.isMultiSelect,
                        backgroundContent = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.85f))
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete",
                                        tint = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Delete", color = Color.White, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    ) {
                        if (uiState.selectedTab == TransfersSubTab.ACTIVE) {
                            ActiveTransferCard(
                                transfer = transfer,
                                thumbPath = thumbPath,
                                isMultiSelect = uiState.isMultiSelect,
                                isSelected = isSelected,
                                onClick = {
                                    if (uiState.isMultiSelect) onToggleSelection(transfer.id)
                                },
                                onLongClick = { onToggleSelection(transfer.id) },
                                onPause = { onPause(transfer) },
                                onResume = { onResume(transfer) },
                                onCancel = { onCancel(transfer) }
                            )
                        } else {
                            HistoryTransferCard(
                                transfer = transfer,
                                thumbPath = thumbPath,
                                isMultiSelect = uiState.isMultiSelect,
                                isSelected = isSelected,
                                onClick = {
                                    if (uiState.isMultiSelect) onToggleSelection(transfer.id) else onOpenFile(transfer)
                                },
                                onLongClick = { onToggleSelection(transfer.id) },
                                onOpenFile = { onOpenFile(transfer) },
                                onLocateFile = onLocateFile,
                                onDeleteFromDevice = { onDeleteFromDevice(transfer) },
                                onRetry = { onResume(transfer) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearActiveDialog) {
        AlertDialog(
            onDismissRequest = { showClearActiveDialog = false },
            title = { Text("Clear all active transfers?") },
            text = { Text("This stops all ongoing and paused uploads/downloads and removes them from the queue.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearActiveDialog = false
                        onClearAllActive()
                    }
                ) { Text("Clear All", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearActiveDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showBatchDeleteDialog) {
        var alsoDeleteLocal by remember { mutableStateOf(false) }
        val includesHistory = uiState.selectedTab == TransfersSubTab.HISTORY
        AlertDialog(
            onDismissRequest = { showBatchDeleteDialog = false },
            title = { Text("Delete ${uiState.selectedIds.size} transfers?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (includesHistory) {
                            "Are you sure you want to delete ${uiState.selectedIds.size} transfer history records?"
                        } else {
                            "Are you sure you want to stop and delete ${uiState.selectedIds.size} active transfers?"
                        }
                    )
                    if (includesHistory) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { alsoDeleteLocal = !alsoDeleteLocal }
                        ) {
                            Checkbox(
                                checked = alsoDeleteLocal,
                                onCheckedChange = { alsoDeleteLocal = it }
                            )
                            Text("Also delete local downloaded files?", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBatchDeleteDialog = false
                        onDeleteBatch(alsoDeleteLocal)
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ActiveTransferCard(
    transfer: TransferEntity,
    thumbPath: String?,
    isMultiSelect: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    val isUpload = transfer.direction == TransferEntity.DIR_UPLOAD
    val isRunningOrQueued = transfer.status == TransferEntity.STATUS_RUNNING || transfer.status == TransferEntity.STATUS_QUEUED
    val isPaused = transfer.status == TransferEntity.STATUS_PAUSED

    val statusLabel = when (transfer.status) {
        TransferEntity.STATUS_PAUSED -> "Paused"
        TransferEntity.STATUS_QUEUED -> "Queued"
        TransferEntity.STATUS_FAILED -> "Failed"
        else -> if (isUpload) "Uploading" else "Downloading"
    }
    val statusColor = when (transfer.status) {
        TransferEntity.STATUS_PAUSED -> AmberWarm
        TransferEntity.STATUS_FAILED -> MaterialTheme.colorScheme.error
        else -> kColors.telegramAccent
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) kColors.telegramAccent else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(18.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) kColors.telegramAccent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isMultiSelect) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = "Select",
                        tint = if (isSelected) kColors.telegramAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                }

                TransferThumb(thumbPath = thumbPath, isUpload = isUpload, accent = statusColor)
                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = transfer.fileName,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = statusColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${Formatters.formatBytes(transfer.transferredBytes)} / ${Formatters.formatBytes(transfer.totalBytes)} · ${(transfer.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isRunningOrQueued && transfer.speedBytesPerSec > 0L) {
                        val remaining = (transfer.totalBytes - transfer.transferredBytes).coerceAtLeast(0L)
                        val etaText = Formatters.formatEta(remaining, transfer.speedBytesPerSec)
                        Text(
                            text = listOfNotNull(
                                Formatters.formatSpeed(transfer.speedBytesPerSec),
                                etaText.takeIf { it.isNotBlank() }
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = kColors.telegramAccent
                        )
                    } else if (!transfer.errorMessage.isNullOrBlank()) {
                        Text(
                            text = transfer.errorMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberWarm,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!isMultiSelect) {
                    if (isRunningOrQueued) {
                        IconButton(onClick = onPause) {
                            Icon(Icons.Rounded.Pause, contentDescription = "Pause")
                        }
                    } else if (isPaused) {
                        IconButton(onClick = onResume) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = kColors.telegramAccent)
                        }
                    }
                    IconButton(onClick = onCancel) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel")
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            if (transfer.totalBytes > 0L && transfer.transferredBytes > 0L) {
                LinearProgressIndicator(
                    progress = { transfer.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryTransferCard(
    transfer: TransferEntity,
    thumbPath: String?,
    isMultiSelect: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOpenFile: () -> Unit,
    onLocateFile: () -> Unit,
    onDeleteFromDevice: () -> Unit,
    onRetry: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    val isUpload = transfer.direction == TransferEntity.DIR_UPLOAD
    val isCompleted = transfer.status == TransferEntity.STATUS_COMPLETED
    val isFailed = transfer.status == TransferEntity.STATUS_FAILED

    val accent = when {
        isCompleted -> kColors.onlineGreen
        isFailed -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) kColors.telegramAccent else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(18.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) kColors.telegramAccent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isMultiSelect) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = "Select",
                        tint = if (isSelected) kColors.telegramAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                }

                TransferThumb(thumbPath = thumbPath, isUpload = isUpload, accent = accent)
                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = transfer.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val sub = when {
                        isCompleted -> "${Formatters.formatBytes(transfer.totalBytes)} · ${Formatters.formatCompletedDate(transfer.updatedAt)}"
                        isFailed -> transfer.errorMessage ?: "Failed · ${Formatters.formatBytes(transfer.totalBytes)}"
                        else -> "Cancelled · ${Formatters.formatBytes(transfer.totalBytes)}"
                    }
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isFailed && !isMultiSelect) {
                    IconButton(onClick = onRetry) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Retry", tint = kColors.telegramAccent)
                    }
                } else if (isCompleted) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = "Completed",
                        tint = kColors.onlineGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (isCompleted && !isMultiSelect) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = kColors.telegramAccent.copy(alpha = 0.14f),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenFile)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = kColors.telegramAccent, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Open", style = MaterialTheme.typography.labelMedium, color = kColors.telegramAccent)
                        }
                    }

                    if (!isUpload) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onLocateFile)
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Locate", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onDeleteFromDevice)
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Free Space", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransferThumb(
    thumbPath: String?,
    isUpload: Boolean,
    accent: Color
) {
    if (!thumbPath.isNullOrBlank() && File(thumbPath).exists()) {
        AsyncImage(
            model = File(thumbPath),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isUpload) Icons.Rounded.CloudUpload else Icons.Rounded.CloudDownload,
                contentDescription = null,
                tint = accent
            )
        }
    }
}
