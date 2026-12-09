package com.khcloudfile.kdrive.ui.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khcloudfile.kdrive.core.FileCategory
import com.khcloudfile.kdrive.data.device.DeviceStorageHelper
import com.khcloudfile.kdrive.data.device.DeviceStorageStats
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.local.db.FolderEntity
import com.khcloudfile.kdrive.data.local.db.TransferEntity
import com.khcloudfile.kdrive.data.telegram.TdLibManager
import com.khcloudfile.kdrive.data.telegram.TelegramStorageRepository
import com.khcloudfile.kdrive.data.telegram.TelegramUserProfile
import com.khcloudfile.kdrive.worker.TransferScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FolderWithCount(
    val folder: FolderEntity,
    val fileCount: Int
)

data class HomeUiState(
    val userProfile: TelegramUserProfile? = null,
    val totalStoredBytes: Long = 0L,
    val photosBytes: Long = 0L,
    val videosBytes: Long = 0L,
    val otherFilesBytes: Long = 0L,
    val totalFileCount: Int = 0,
    val photosCount: Int = 0,
    val videosCount: Int = 0,
    val audioCount: Int = 0,
    val starredCount: Int = 0,
    val folders: List<FolderWithCount> = emptyList(),
    val recentFiles: List<CloudFileEntity> = emptyList(),
    val activeTransfers: List<TransferEntity> = emptyList(),
    val isSyncing: Boolean = false,
    val syncMessage: String? = null,
    val phoneStorage: DeviceStorageStats = DeviceStorageStats(0L, 0L, 0L)
)

class HomeViewModel(
    private val tdLibManager: TdLibManager,
    private val storageRepository: TelegramStorageRepository,
    private val transferScheduler: TransferScheduler,
    private val deviceStorageHelper: DeviceStorageHelper
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        tdLibManager.userProfile,
        storageRepository.allFiles,
        storageRepository.allFolders,
        storageRepository.activeTransfers,
        storageRepository.isSyncing,
        storageRepository.syncMessage
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val profile = values[0] as TelegramUserProfile?
        @Suppress("UNCHECKED_CAST")
        val files = values[1] as List<CloudFileEntity>
        @Suppress("UNCHECKED_CAST")
        val folders = values[2] as List<FolderEntity>
        @Suppress("UNCHECKED_CAST")
        val activeTransfers = values[3] as List<TransferEntity>
        val syncing = values[4] as Boolean
        val syncMsg = values[5] as String?

        var totalBytes = 0L
        var photosBytes = 0L
        var videosBytes = 0L
        var otherBytes = 0L
        var photosCount = 0
        var videosCount = 0
        var audioCount = 0
        var starredCount = 0

        files.forEach { file ->
            totalBytes += file.sizeBytes
            if (file.isStarred) starredCount++
            when (file.category) {
                FileCategory.IMAGE.name -> {
                    photosBytes += file.sizeBytes
                    photosCount++
                }
                FileCategory.VIDEO.name -> {
                    videosBytes += file.sizeBytes
                    videosCount++
                }
                FileCategory.AUDIO.name -> {
                    otherBytes += file.sizeBytes
                    audioCount++
                }
                else -> otherBytes += file.sizeBytes
            }
        }

        val hiddenFolderIds = folders.filter { it.hideFromRecent }.map { it.id }.toSet()
        val recentVisible = files.filter { f ->
            !f.isHiddenFromRecent && (f.folderId == null || f.folderId !in hiddenFolderIds)
        }

        val countsByFolder = files.groupingBy { it.folderId }.eachCount()
        val foldersWithCount = folders.map { folder ->
            FolderWithCount(folder = folder, fileCount = countsByFolder[folder.id] ?: 0)
        }

        HomeUiState(
            userProfile = profile,
            totalStoredBytes = totalBytes,
            photosBytes = photosBytes,
            videosBytes = videosBytes,
            otherFilesBytes = otherBytes,
            totalFileCount = files.size,
            photosCount = photosCount,
            videosCount = videosCount,
            audioCount = audioCount,
            starredCount = starredCount,
            folders = foldersWithCount,
            recentFiles = recentVisible.take(8),
            activeTransfers = activeTransfers,
            isSyncing = syncing,
            syncMessage = syncMsg,
            phoneStorage = deviceStorageHelper.getPhoneStorageStats()
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    fun syncNow() {
        viewModelScope.launch {
            storageRepository.syncFromTelegram()
        }
    }

    fun createFolder(name: String) {
        viewModelScope.launch {
            storageRepository.createFolder(name)
        }
    }

    fun uploadFiles(uris: List<Uri>, folderId: String? = null) {
        if (uris.isNotEmpty()) {
            transferScheduler.enqueueUploads(uris, folderId)
        }
    }
}
