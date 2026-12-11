package com.khcloudfile.kdrive.ui.transfers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khcloudfile.kdrive.core.FileCategory
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.data.device.DeviceStorageHelper
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.local.db.TransferEntity
import com.khcloudfile.kdrive.data.telegram.TelegramStorageRepository
import com.khcloudfile.kdrive.worker.TransferScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class TransfersSubTab {
    ACTIVE,
    HISTORY
}

data class TransfersUiState(
    val selectedTab: TransfersSubTab = TransfersSubTab.ACTIVE,
    val active: List<TransferEntity> = emptyList(),
    val history: List<TransferEntity> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    val thumbnailsByFileId: Map<String, String> = emptyMap(),
    val snackbarMessage: String? = null
) {
    val isMultiSelect: Boolean get() = selectedIds.isNotEmpty()
}

class TransfersViewModel(
    private val storageRepository: TelegramStorageRepository,
    private val transferScheduler: TransferScheduler,
    private val deviceStorageHelper: DeviceStorageHelper
) : ViewModel() {

    private val selectedTab = MutableStateFlow(TransfersSubTab.ACTIVE)
    private val selectedIds = MutableStateFlow<Set<String>>(emptySet())
    private val snackbarMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<TransfersUiState> = combine(
        storageRepository.allTransfers,
        storageRepository.allFiles,
        selectedTab,
        selectedIds,
        snackbarMessage
    ) { list, cloudFiles, tab, selected, msg ->
        val activeStatuses = setOf(
            TransferEntity.STATUS_QUEUED,
            TransferEntity.STATUS_RUNNING,
            TransferEntity.STATUS_PAUSED
        )
        val thumbMap = cloudFiles.mapNotNull { cf ->
            val path = cf.thumbnailPath ?: cf.localPath?.takeIf { cf.category == "IMAGE" }
            if (!path.isNullOrBlank()) cf.id to path else null
        }.toMap()

        TransfersUiState(
            selectedTab = tab,
            active = list.filter { it.status in activeStatuses },
            history = list.filter { it.status !in activeStatuses },
            selectedIds = selected,
            thumbnailsByFileId = thumbMap,
            snackbarMessage = msg
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TransfersUiState())

    fun selectTab(tab: TransfersSubTab) {
        selectedTab.value = tab
        selectedIds.value = emptySet()
    }

    fun toggleSelection(id: String) {
        val current = selectedIds.value
        selectedIds.value = if (id in current) current - id else current + id
    }

    fun selectAllInCurrentTab() {
        val state = uiState.value
        val items = if (state.selectedTab == TransfersSubTab.ACTIVE) state.active else state.history
        selectedIds.value = items.map { it.id }.toSet()
    }

    fun clearSelection() {
        selectedIds.value = emptySet()
    }

    fun pause(transfer: TransferEntity) = transferScheduler.pauseTransfer(transfer)
    fun resume(transfer: TransferEntity) = transferScheduler.resumeTransfer(transfer)
    fun cancel(transfer: TransferEntity) = transferScheduler.cancelTransfer(transfer)
    fun pauseAll() = transferScheduler.pauseAll()
    fun resumeAll() = transferScheduler.resumeAll()
    fun clearAllActive() {
        transferScheduler.clearAllActive()
        snackbarMessage.value = "All active transfers cleared"
    }

    fun clearHistory() {
        transferScheduler.clearFinished()
        snackbarMessage.value = "Transfer history cleared"
    }

    fun deleteSingleTransfer(transfer: TransferEntity) {
        transferScheduler.deleteTransfers(listOf(transfer), deleteLocalFiles = false)
        selectedIds.value = selectedIds.value - transfer.id
        snackbarMessage.value = "Transfer removed"
    }

    fun deleteSelectedTransfers(deleteLocalFiles: Boolean) {
        val ids = selectedIds.value
        val state = uiState.value
        val targets = (state.active + state.history).filter { it.id in ids }
        transferScheduler.deleteTransfers(targets, deleteLocalFiles = deleteLocalFiles)
        selectedIds.value = emptySet()
        snackbarMessage.value = "${targets.size} transfer(s) removed"
    }

    fun locateTransferFile() {
        if (!deviceStorageHelper.openDownloadsLocation()) {
            snackbarMessage.value = "Saved in Downloads/KDrive"
        }
    }

    fun deleteLocalDeviceFile(transfer: TransferEntity) {
        val deleted = deviceStorageHelper.deleteLocalTransferFile(transfer.localPath, transfer.exportedUri)
        snackbarMessage.value = if (deleted) {
            "Local downloaded file deleted"
        } else {
            "Local file already removed or moved"
        }
    }

    fun openTransferFile(transfer: TransferEntity, onOpenCloudPreview: (CloudFileEntity) -> Unit) {
        viewModelScope.launch {
            val localFile = transfer.localPath.takeIf { it.isNotBlank() }?.let(::File)
                ?.takeIf { it.exists() && it.length() > 0L }
            val exportedContentUri = transfer.exportedUri?.takeIf { uri ->
                uri.startsWith("content://", ignoreCase = true) && deviceStorageHelper.canOpenContentUri(uri)
            }
            val resolvedLocalPath = localFile?.absolutePath ?: exportedContentUri

            val existingCloudFile = transfer.cloudFileId?.let { storageRepository.getFileById(it) }
            if (existingCloudFile != null) {
                val updated = existingCloudFile.copy(
                    localPath = resolvedLocalPath ?: existingCloudFile.localPath,
                    mimeType = existingCloudFile.mimeType.ifBlank { transfer.mimeType }
                )
                onOpenCloudPreview(updated)
                return@launch
            }

            val resolvedMime = transfer.mimeType.ifBlank { Formatters.guessMimeType(transfer.fileName) }
            val category = Formatters.categorizeFile(transfer.fileName, resolvedMime)
            val isInAppMedia = category == FileCategory.VIDEO ||
                category == FileCategory.AUDIO ||
                category == FileCategory.IMAGE ||
                category == FileCategory.PDF

            val hasRemoteStream = transfer.telegramFileId > 0 ||
                transfer.sourceUri.startsWith("http://", ignoreCase = true) ||
                transfer.sourceUri.startsWith("https://", ignoreCase = true)

            if (resolvedLocalPath != null || (isInAppMedia && hasRemoteStream)) {
                if (isInAppMedia || resolvedLocalPath == null) {
                    onOpenCloudPreview(
                        CloudFileEntity(
                            id = transfer.cloudFileId ?: "transfer_${transfer.id}",
                            telegramChatId = transfer.telegramChatId,
                            telegramMessageId = 0L,
                            telegramFileId = transfer.telegramFileId,
                            remoteFileId = transfer.sourceUri,
                            folderId = transfer.folderId,
                            name = transfer.fileName,
                            mimeType = resolvedMime,
                            category = category.name,
                            sizeBytes = localFile?.length()?.takeIf { it > 0L } ?: transfer.totalBytes,
                            createdAt = transfer.createdAt,
                            updatedAt = transfer.updatedAt,
                            localPath = resolvedLocalPath
                        )
                    )
                } else if (localFile != null) {
                    deviceStorageHelper.openWithExternalApp(localFile, resolvedMime)
                } else {
                    snackbarMessage.value = "Saved in Downloads/KDrive"
                }
            } else {
                snackbarMessage.value = "File is no longer available locally"
            }
        }
    }

    fun clearSnackbar() {
        snackbarMessage.value = null
    }
}
