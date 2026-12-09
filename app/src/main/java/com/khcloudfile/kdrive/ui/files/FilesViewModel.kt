package com.khcloudfile.kdrive.ui.files

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khcloudfile.kdrive.core.AppSortOrder
import com.khcloudfile.kdrive.core.FileCategory
import com.khcloudfile.kdrive.data.device.DeviceStorageHelper
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.local.db.FolderEntity
import com.khcloudfile.kdrive.data.security.SecureSessionStore
import com.khcloudfile.kdrive.data.telegram.TelegramStorageRepository
import com.khcloudfile.kdrive.worker.TransferScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class SortField(val label: String) {
    DATE("Date"),
    NAME("Name"),
    SIZE("Size"),
    TYPE("Type")
}

enum class DateFilter(val label: String) {
    ALL("Any time"),
    TODAY("Today"),
    WEEK("Last 7 days"),
    MONTH("Last 30 days")
}

enum class TypeFilter(val label: String) {
    ALL("All"),
    STARRED("Starred"),
    MEDIA("Photos & Videos"),
    IMAGES("Photos"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    PDF("PDF"),
    DOCUMENTS("Documents"),
    ARCHIVES("Archives & APK")
}

data class FilesUiState(
    val files: List<CloudFileEntity> = emptyList(),
    val folders: List<FolderEntity> = emptyList(),
    val folderCounts: Map<String, Int> = emptyMap(),
    val currentFolderId: String? = null,
    val currentFolderName: String? = null,
    val searchQuery: String = "",
    val typeFilter: TypeFilter = TypeFilter.ALL,
    val dateFilter: DateFilter = DateFilter.ALL,
    val sortField: SortField = SortField.DATE,
    val sortAscending: Boolean = false,
    val isGridView: Boolean = false,
    val gridColumns: Int = 2,
    val selectedIds: Set<String> = emptySet(),
    val isSyncing: Boolean = false,
    val statusBanner: String? = null
) {
    val isMultiSelect: Boolean get() = selectedIds.isNotEmpty()
}

private data class FilesFilterParams(
    val folderId: String? = null,
    val query: String = "",
    val typeFilter: TypeFilter = TypeFilter.ALL,
    val dateFilter: DateFilter = DateFilter.ALL,
    val sortField: SortField? = null,
    val sortAscending: Boolean = false,
    val isGridView: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    val statusBanner: String? = null
)

class FilesViewModel(
    private val storageRepository: TelegramStorageRepository,
    private val transferScheduler: TransferScheduler,
    private val deviceStorageHelper: DeviceStorageHelper,
    private val sessionStore: SecureSessionStore
) : ViewModel() {

    private val params = MutableStateFlow(FilesFilterParams())

    private val appearancePrefs = combine(
        sessionStore.gridColumns,
        sessionStore.defaultSortOrder
    ) { cols, defaultSort -> cols to defaultSort }

    val uiState: StateFlow<FilesUiState> = combine(
        storageRepository.allFiles,
        storageRepository.allFolders,
        storageRepository.isSyncing,
        params,
        appearancePrefs
    ) { allFiles, folders, isSyncing, p, (gridCols, defaultSort) ->
        val folderMap = folders.associateBy { it.id }
        val countsByFolder = allFiles.mapNotNull { it.folderId }.groupingBy { it }.eachCount()

        val now = System.currentTimeMillis()
        val cutoffMillis = when (p.dateFilter) {
            DateFilter.ALL -> 0L
            DateFilter.TODAY -> now - 24L * 3600L * 1000L
            DateFilter.WEEK -> now - 7L * 24L * 3600L * 1000L
            DateFilter.MONTH -> now - 30L * 24L * 3600L * 1000L
        }

        val filtered = allFiles.filter { file ->
            val folderMatches = if (p.query.isNotBlank() || p.typeFilter != TypeFilter.ALL) {
                if (p.currentFolderIdMatches(file)) true else p.folderId == null
            } else {
                file.folderId == p.folderId
            }

            val queryMatches = p.query.isBlank() ||
                file.name.contains(p.query, ignoreCase = true) ||
                file.mimeType.contains(p.query, ignoreCase = true) ||
                file.category.contains(p.query, ignoreCase = true)

            val typeMatches = when (p.typeFilter) {
                TypeFilter.ALL -> true
                TypeFilter.STARRED -> file.isStarred
                TypeFilter.MEDIA -> file.category == FileCategory.IMAGE.name || file.category == FileCategory.VIDEO.name
                TypeFilter.IMAGES -> file.category == FileCategory.IMAGE.name
                TypeFilter.VIDEOS -> file.category == FileCategory.VIDEO.name
                TypeFilter.AUDIO -> file.category == FileCategory.AUDIO.name
                TypeFilter.PDF -> file.category == FileCategory.PDF.name
                TypeFilter.DOCUMENTS -> file.category == FileCategory.DOCUMENT.name
                TypeFilter.ARCHIVES -> file.category == FileCategory.ARCHIVE.name || file.category == FileCategory.APK.name
            }

            val dateMatches = cutoffMillis == 0L || file.createdAt >= cutoffMillis
            folderMatches && queryMatches && typeMatches && dateMatches
        }

        val effectiveSort = p.sortField ?: defaultSort.toSortField()
        val comparator: Comparator<CloudFileEntity> = when (effectiveSort) {
            SortField.DATE -> compareBy<CloudFileEntity> { it.createdAt }
            SortField.NAME -> compareBy<CloudFileEntity, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortField.SIZE -> compareBy<CloudFileEntity> { it.sizeBytes }
            SortField.TYPE -> compareBy<CloudFileEntity> { it.category }.thenBy { it.name }
        }

        val sorted = if (p.sortAscending) {
            filtered.sortedWith(compareByDescending<CloudFileEntity> { it.isPinned }.then(comparator))
        } else {
            filtered.sortedWith(compareByDescending<CloudFileEntity> { it.isPinned }.then(comparator.reversed()))
        }

        FilesUiState(
            files = sorted,
            folders = folders,
            folderCounts = countsByFolder,
            currentFolderId = p.folderId,
            currentFolderName = p.folderId?.let { folderMap[it]?.name },
            searchQuery = p.query,
            typeFilter = p.typeFilter,
            dateFilter = p.dateFilter,
            sortField = effectiveSort,
            sortAscending = p.sortAscending,
            isGridView = p.isGridView,
            gridColumns = gridCols.coerceIn(2, 4),
            selectedIds = p.selectedIds,
            isSyncing = isSyncing,
            statusBanner = p.statusBanner
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FilesUiState())

    private fun AppSortOrder.toSortField(): SortField = when (this) {
        AppSortOrder.DATE -> SortField.DATE
        AppSortOrder.NAME -> SortField.NAME
        AppSortOrder.SIZE -> SortField.SIZE
        AppSortOrder.TYPE -> SortField.TYPE
    }

    private fun FilesFilterParams.currentFolderIdMatches(file: CloudFileEntity): Boolean =
        folderId == null || file.folderId == folderId

    fun applyRouteArgs(folderId: String?, initialFilter: String?) {
        val typeFilter = when (initialFilter) {
            "STARRED" -> TypeFilter.STARRED
            "MEDIA" -> TypeFilter.MEDIA
            else -> TypeFilter.ALL
        }
        params.value = params.value.copy(
            folderId = folderId,
            typeFilter = typeFilter,
            selectedIds = emptySet()
        )
    }

    fun openFolder(folderId: String?) {
        params.value = params.value.copy(folderId = folderId, selectedIds = emptySet())
    }

    fun setSearchQuery(q: String) {
        params.value = params.value.copy(query = q)
    }

    fun setTypeFilter(filter: TypeFilter) {
        params.value = params.value.copy(typeFilter = filter)
    }

    fun setDateFilter(filter: DateFilter) {
        params.value = params.value.copy(dateFilter = filter)
    }

    fun setSort(field: SortField) {
        val current = params.value
        val activeField = current.sortField ?: sessionStore.defaultSortOrder.value.toSortField()
        val nextAsc = if (activeField == field) !current.sortAscending else false
        params.value = current.copy(sortField = field, sortAscending = nextAsc)
    }

    fun toggleViewMode() {
        params.value = params.value.copy(isGridView = !params.value.isGridView)
    }

    fun toggleSelection(fileId: String) {
        val cur = params.value.selectedIds
        val next = if (fileId in cur) cur - fileId else cur + fileId
        params.value = params.value.copy(selectedIds = next)
    }

    fun selectAll(files: List<CloudFileEntity>) {
        params.value = params.value.copy(selectedIds = files.map { it.id }.toSet())
    }

    fun clearSelection() {
        params.value = params.value.copy(selectedIds = emptySet())
    }

    fun syncNow() {
        viewModelScope.launch {
            storageRepository.syncFromTelegram()
        }
    }

    fun uploadFiles(uris: List<Uri>) {
        if (uris.isNotEmpty()) {
            transferScheduler.enqueueUploads(uris, params.value.folderId)
            params.value = params.value.copy(statusBanner = "Added ${uris.size} upload(s) to queue")
        }
    }

    fun downloadFiles(files: List<CloudFileEntity>) {
        if (files.isNotEmpty()) {
            transferScheduler.enqueueDownloads(files, exportToDownloads = true)
            clearSelection()
            params.value = params.value.copy(statusBanner = "Downloading ${files.size} file(s) to device")
        }
    }

    fun createFolder(name: String) {
        viewModelScope.launch {
            storageRepository.createFolder(name)
        }
    }

    fun renameFolder(folder: FolderEntity, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            storageRepository.renameFolder(folder.id, trimmed)
            params.value = params.value.copy(statusBanner = "Folder renamed to '$trimmed'")
        }
    }

    fun deleteFolder(folder: FolderEntity, moveFilesToTrash: Boolean) {
        viewModelScope.launch {
            if (params.value.folderId == folder.id) {
                params.value = params.value.copy(folderId = null, selectedIds = emptySet())
            }
            storageRepository.deleteFolder(folder.id, deleteContainedFiles = moveFilesToTrash)
            params.value = params.value.copy(
                statusBanner = if (moveFilesToTrash) {
                    "Deleted '${folder.name}' & moved files to Trash"
                } else {
                    "Deleted '${folder.name}' (files moved to Root)"
                }
            )
        }
    }

    fun renameFile(file: CloudFileEntity, newName: String) {
        viewModelScope.launch {
            storageRepository.renameFile(file.id, newName)
        }
    }

    fun moveFiles(fileIds: List<String>, targetFolderId: String?) {
        viewModelScope.launch {
            storageRepository.moveFiles(fileIds, targetFolderId)
            clearSelection()
        }
    }

    fun copyFile(file: CloudFileEntity, targetFolderId: String?) {
        viewModelScope.launch {
            storageRepository.copyFileToFolder(file, targetFolderId)
        }
    }

    fun setStarred(fileIds: List<String>, starred: Boolean) {
        viewModelScope.launch {
            storageRepository.setStarred(fileIds, starred)
            clearSelection()
        }
    }

    fun togglePinned(file: CloudFileEntity) {
        viewModelScope.launch {
            storageRepository.setPinned(file.id, !file.isPinned)
        }
    }

    fun toggleHideFromRecent(file: CloudFileEntity) {
        viewModelScope.launch {
            val next = !file.isHiddenFromRecent
            storageRepository.setHiddenFromRecent(listOf(file.id), next)
            params.value = params.value.copy(
                statusBanner = if (next) "'${file.name}' hidden from Recent" else "'${file.name}' shown in Recent"
            )
        }
    }

    fun moveToSecretFolder(file: CloudFileEntity) {
        viewModelScope.launch {
            storageRepository.setSecret(listOf(file.id), true)
            params.value = params.value.copy(
                statusBanner = "'${file.name}' moved to Settings -> Secret Folder"
            )
        }
    }

    fun deleteFiles(files: List<CloudFileEntity>) {
        viewModelScope.launch {
            storageRepository.moveToTrash(files)
            clearSelection()
            params.value = params.value.copy(
                statusBanner = "Moved ${files.size} file(s) to Trash (30-day recovery)"
            )
        }
    }

    fun shareFiles(files: List<CloudFileEntity>) {
        viewModelScope.launch {
            val ready = mutableListOf<Pair<File, String>>()
            for (file in files) {
                storageRepository.ensureLocalFileForPreview(file).onSuccess { local ->
                    ready.add(local to file.mimeType)
                }
            }
            if (ready.isNotEmpty()) {
                deviceStorageHelper.shareFiles(ready)
            }
            clearSelection()
        }
    }

    fun clearBanner() {
        params.value = params.value.copy(statusBanner = null)
    }
}
