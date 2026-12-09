package com.khcloudfile.kdrive.worker

import android.content.Context
import android.net.Uri
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.core.NetworkRule
import com.khcloudfile.kdrive.data.device.DeviceStorageHelper
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.local.db.TransferDao
import com.khcloudfile.kdrive.data.local.db.TransferEntity
import com.khcloudfile.kdrive.data.security.SecureSessionStore
import com.khcloudfile.kdrive.data.telegram.TelegramStorageRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.TimeUnit

class TransferScheduler(
    context: Context,
    private val transferDao: TransferDao,
    private val deviceStorageHelper: DeviceStorageHelper,
    private val storageRepository: TelegramStorageRepository,
    private val sessionStore: SecureSessionStore
) {
    private val workManager = WorkManager.getInstance(context.applicationContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun buildTransferConstraints(): Constraints {
        val batterySaver = sessionStore.batterySaverEnabled.value
        return Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(batterySaver)
            .build()
    }

    fun enqueueUploads(uris: List<Uri>, folderId: String?, isSecret: Boolean = false) {
        scope.launch {
            uris.forEach { uri ->
                val transferId = UUID.randomUUID().toString()
                val previewStaged = runCatching {
                    deviceStorageHelper.stageContentUri(uri, sessionStore.uploadPhotoQuality.value)
                }.getOrNull()
                val fileName = previewStaged?.displayName ?: "Upload_${System.currentTimeMillis()}"
                val mimeType = previewStaged?.mimeType ?: Formatters.guessMimeType(fileName)
                val sizeBytes = previewStaged?.sizeBytes ?: 0L

                val data = Data.Builder()
                    .putString(TransferWorker.KEY_TRANSFER_ID, transferId)
                    .putString(TransferWorker.KEY_DIRECTION, TransferEntity.DIR_UPLOAD)
                    .putString(TransferWorker.KEY_SOURCE_URI, uri.toString())
                    .putBoolean(TransferWorker.KEY_IS_SECRET, isSecret)
                    .apply {
                        if (folderId != null) putString(TransferWorker.KEY_FOLDER_ID, folderId)
                        if (previewStaged != null) {
                            putString(TransferWorker.KEY_STAGED_PATH, previewStaged.file.absolutePath)
                            putString(TransferWorker.KEY_STAGED_NAME, previewStaged.displayName)
                            putString(TransferWorker.KEY_STAGED_MIME, previewStaged.mimeType)
                            putLong(TransferWorker.KEY_STAGED_SIZE, previewStaged.sizeBytes)
                        }
                    }
                    .build()

                val request = OneTimeWorkRequestBuilder<TransferWorker>()
                    .setInputData(data)
                    .setConstraints(buildTransferConstraints())
                    .addTag("kdrive_transfer_$transferId")
                    .build()

                transferDao.upsert(
                    TransferEntity(
                        id = transferId,
                        fileName = fileName,
                        mimeType = mimeType,
                        totalBytes = sizeBytes,
                        direction = TransferEntity.DIR_UPLOAD,
                        status = TransferEntity.STATUS_QUEUED,
                        localPath = previewStaged?.file?.absolutePath ?: "",
                        sourceUri = uri.toString(),
                        folderId = folderId,
                        workRequestId = request.id.toString()
                    )
                )
                workManager.enqueue(request)
            }
        }
    }

    fun enqueueDownloads(files: List<CloudFileEntity>, exportToDownloads: Boolean = true) {
        scope.launch {
            files.forEach { file ->
                val transferId = UUID.randomUUID().toString()
                val data = Data.Builder()
                    .putString(TransferWorker.KEY_TRANSFER_ID, transferId)
                    .putString(TransferWorker.KEY_DIRECTION, TransferEntity.DIR_DOWNLOAD)
                    .putString(TransferWorker.KEY_CLOUD_FILE_ID, file.id)
                    .putBoolean(TransferWorker.KEY_EXPORT_TO_DOWNLOADS, exportToDownloads)
                    .build()

                val request = OneTimeWorkRequestBuilder<TransferWorker>()
                    .setInputData(data)
                    .setConstraints(buildTransferConstraints())
                    .addTag("kdrive_transfer_$transferId")
                    .build()

                transferDao.upsert(
                    TransferEntity(
                        id = transferId,
                        cloudFileId = file.id,
                        fileName = file.name,
                        mimeType = file.mimeType,
                        totalBytes = file.sizeBytes,
                        direction = TransferEntity.DIR_DOWNLOAD,
                        status = TransferEntity.STATUS_QUEUED,
                        telegramChatId = file.telegramChatId,
                        telegramFileId = file.telegramFileId,
                        folderId = file.folderId,
                        workRequestId = request.id.toString()
                    )
                )
                workManager.enqueue(request)
            }
        }
    }

    fun pauseTransfer(transfer: TransferEntity) {
        scope.launch {
            storageRepository.pauseTransfer(transfer)
            runCatching {
                if (transfer.workRequestId.isNotBlank()) {
                    workManager.cancelWorkById(UUID.fromString(transfer.workRequestId))
                }
            }
        }
    }

    fun resumeTransfer(transfer: TransferEntity) {
        scope.launch {
            if (transfer.direction == TransferEntity.DIR_DOWNLOAD && transfer.cloudFileId != null) {
                val data = Data.Builder()
                    .putString(TransferWorker.KEY_TRANSFER_ID, transfer.id)
                    .putString(TransferWorker.KEY_DIRECTION, TransferEntity.DIR_DOWNLOAD)
                    .putString(TransferWorker.KEY_CLOUD_FILE_ID, transfer.cloudFileId)
                    .putBoolean(TransferWorker.KEY_EXPORT_TO_DOWNLOADS, true)
                    .build()

                val request = OneTimeWorkRequestBuilder<TransferWorker>()
                    .setInputData(data)
                    .setConstraints(buildTransferConstraints())
                    .addTag("kdrive_transfer_${transfer.id}")
                    .build()

                transferDao.upsert(
                    transfer.copy(
                        status = TransferEntity.STATUS_QUEUED,
                        workRequestId = request.id.toString(),
                        errorMessage = null,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                workManager.enqueue(request)
            } else if (transfer.direction == TransferEntity.DIR_UPLOAD && transfer.sourceUri.isNotBlank()) {
                val data = Data.Builder()
                    .putString(TransferWorker.KEY_TRANSFER_ID, transfer.id)
                    .putString(TransferWorker.KEY_DIRECTION, TransferEntity.DIR_UPLOAD)
                    .putString(TransferWorker.KEY_SOURCE_URI, transfer.sourceUri)
                    .apply {
                        if (transfer.folderId != null) putString(TransferWorker.KEY_FOLDER_ID, transfer.folderId)
                        if (transfer.localPath.isNotBlank()) {
                            putString(TransferWorker.KEY_STAGED_PATH, transfer.localPath)
                            putString(TransferWorker.KEY_STAGED_NAME, transfer.fileName)
                            putString(TransferWorker.KEY_STAGED_MIME, transfer.mimeType)
                            putLong(TransferWorker.KEY_STAGED_SIZE, transfer.totalBytes)
                        }
                    }
                    .build()

                val request = OneTimeWorkRequestBuilder<TransferWorker>()
                    .setInputData(data)
                    .setConstraints(buildTransferConstraints())
                    .addTag("kdrive_transfer_${transfer.id}")
                    .build()

                transferDao.upsert(
                    transfer.copy(
                        status = TransferEntity.STATUS_QUEUED,
                        workRequestId = request.id.toString(),
                        errorMessage = null,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                workManager.enqueue(request)
            }
        }
    }

    fun pauseAll() {
        scope.launch {
            val active = transferDao.observeActive().first()
            active.filter { it.status == TransferEntity.STATUS_RUNNING || it.status == TransferEntity.STATUS_QUEUED }
                .forEach { t ->
                    storageRepository.pauseTransfer(t)
                    runCatching {
                        if (t.workRequestId.isNotBlank()) {
                            workManager.cancelWorkById(UUID.fromString(t.workRequestId))
                        }
                    }
                }
        }
    }

    fun resumeAll() {
        scope.launch {
            val active = transferDao.observeActive().first()
            active.filter { it.status == TransferEntity.STATUS_PAUSED }
                .forEach { resumeTransfer(it) }
        }
    }

    fun clearAllActive() {
        scope.launch {
            val active = transferDao.observeActive().first()
            active.forEach { t ->
                storageRepository.cancelTransfer(t)
                runCatching {
                    if (t.workRequestId.isNotBlank()) {
                        workManager.cancelWorkById(UUID.fromString(t.workRequestId))
                    }
                }
            }
            transferDao.clearActive()
        }
    }

    fun cancelTransfer(transfer: TransferEntity) {
        scope.launch {
            storageRepository.cancelTransfer(transfer)
            runCatching {
                if (transfer.workRequestId.isNotBlank()) {
                    workManager.cancelWorkById(UUID.fromString(transfer.workRequestId))
                }
            }
        }
    }

    fun deleteTransfers(transfers: List<TransferEntity>, deleteLocalFiles: Boolean = false) {
        if (transfers.isEmpty()) return
        scope.launch {
            val activeStatuses = setOf(
                TransferEntity.STATUS_QUEUED,
                TransferEntity.STATUS_RUNNING,
                TransferEntity.STATUS_PAUSED
            )
            transfers.forEach { t ->
                if (t.status in activeStatuses) {
                    storageRepository.pauseTransfer(t)
                    runCatching {
                        if (t.workRequestId.isNotBlank()) {
                            workManager.cancelWorkById(UUID.fromString(t.workRequestId))
                        }
                    }
                }
                if (deleteLocalFiles) {
                    deviceStorageHelper.deleteLocalTransferFile(t.localPath, t.exportedUri)
                }
            }
            transferDao.deleteByIds(transfers.map { it.id })
        }
    }

    fun clearFinished() {
        scope.launch { transferDao.clearFinished() }
    }

    fun syncCameraBackupSchedule() {
        val enabled = sessionStore.cameraBackupEnabled.value
        val rule = sessionStore.cameraBackupRule.value
        if (!enabled || rule == NetworkRule.NEVER) {
            workManager.cancelUniqueWork(CAMERA_BACKUP_WORK_NAME)
            return
        }
        val netType = if (rule == NetworkRule.WIFI_ONLY) NetworkType.UNMETERED else NetworkType.CONNECTED
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(netType)
            .setRequiresBatteryNotLow(sessionStore.batterySaverEnabled.value)
            .build()

        val periodic = PeriodicWorkRequestBuilder<CameraBackupWorker>(1, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        workManager.enqueueUniquePeriodicWork(
            CAMERA_BACKUP_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            periodic
        )
    }

    fun triggerCameraBackupNow() {
        val rule = sessionStore.cameraBackupRule.value
        val netType = if (rule == NetworkRule.WIFI_ONLY) NetworkType.UNMETERED else NetworkType.CONNECTED
        val req = OneTimeWorkRequestBuilder<CameraBackupWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(netType)
                    .setRequiresBatteryNotLow(sessionStore.batterySaverEnabled.value)
                    .build()
            )
            .build()
        workManager.enqueue(req)
    }

    companion object {
        private const val CAMERA_BACKUP_WORK_NAME = "kdrive_camera_backup"
    }
}
