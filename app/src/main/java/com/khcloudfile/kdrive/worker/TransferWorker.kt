package com.khcloudfile.kdrive.worker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.khcloudfile.kdrive.KDriveApplication
import com.khcloudfile.kdrive.R
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.core.TelegramConfig
import com.khcloudfile.kdrive.data.device.StagedFile
import com.khcloudfile.kdrive.data.local.db.TransferEntity
import kotlinx.coroutines.CancellationException
import java.io.File
import java.util.UUID

class TransferWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as KDriveApplication
        val container = app.container
        val transferId = inputData.getString(KEY_TRANSFER_ID) ?: return Result.failure()
        val direction = inputData.getString(KEY_DIRECTION) ?: return Result.failure()

        ensureNotificationChannel()

        // Battery Saver check (<15% and not charging -> pause smoothly)
        if (container.deviceStorageHelper.isLowBatteryPaused(container.sessionStore.batterySaverEnabled.value)) {
            container.database.transferDao().updateStatus(
                transferId,
                TransferEntity.STATUS_PAUSED,
                "Paused by Battery Saver (<15%)"
            )
            return Result.success()
        }

        return if (direction == TransferEntity.DIR_UPLOAD) {
            handleUpload(container, transferId)
        } else {
            handleDownload(container, transferId)
        }
    }

    private suspend fun handleUpload(
        container: com.khcloudfile.kdrive.di.KDriveContainer,
        transferId: String
    ): Result {
        val uriStr = inputData.getString(KEY_SOURCE_URI) ?: return Result.failure()
        val folderId = inputData.getString(KEY_FOLDER_ID)
        val isSecret = inputData.getBoolean(KEY_IS_SECRET, false)
        val uri = Uri.parse(uriStr)

        return try {
            val photoQuality = container.sessionStore.uploadPhotoQuality.value
            val preStagedPath = inputData.getString(KEY_STAGED_PATH)
            val preStagedFile = preStagedPath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
            val staged = if (preStagedFile != null) {
                StagedFile(
                    file = preStagedFile,
                    displayName = inputData.getString(KEY_STAGED_NAME) ?: preStagedFile.name,
                    mimeType = inputData.getString(KEY_STAGED_MIME) ?: Formatters.guessMimeType(preStagedFile.name),
                    sizeBytes = inputData.getLong(KEY_STAGED_SIZE, preStagedFile.length()).takeIf { it > 0L }
                        ?: preStagedFile.length()
                )
            } else {
                container.deviceStorageHelper.stageContentUri(uri, photoQuality)
            }
            val parts = container.deviceStorageHelper.splitLargeFileIfNeeded(
                staged,
                TelegramConfig.SPLIT_CHUNK_BYTES
            )
            if (parts.size == 1) {
                val transfer = container.database.transferDao().getById(transferId)
                if (transfer != null) {
                    container.database.transferDao().upsert(
                        transfer.copy(
                            fileName = staged.displayName,
                            mimeType = staged.mimeType,
                            totalBytes = staged.sizeBytes,
                            localPath = staged.file.absolutePath,
                            status = TransferEntity.STATUS_RUNNING
                        )
                    )
                }
                setForegroundAsyncSafe(
                    createForegroundInfo(
                        transferId.hashCode(),
                        "Uploading ${staged.displayName}",
                        Formatters.formatBytes(staged.sizeBytes),
                        indeterminate = true
                    )
                )
                val res = container.storageRepository.uploadLocalStagedFile(
                    transferId = transferId,
                    staged = staged,
                    folderId = folderId,
                    isSecret = isSecret
                )
                if (res.isSuccess) {
                    postCompletionNotificationIfEnabled(
                        container,
                        transferId.hashCode() + 1,
                        "Upload complete",
                        staged.displayName
                    )
                    Result.success()
                } else {
                    val existing = container.database.transferDao().getById(transferId)
                    if (existing?.status == TransferEntity.STATUS_PAUSED ||
                        existing?.status == TransferEntity.STATUS_CANCELLED
                    ) {
                        Result.success()
                    } else {
                        Result.failure()
                    }
                }
            } else {
                parts.forEachIndexed { idx, part ->
                    val partTransferId = if (idx == 0) transferId else UUID.randomUUID().toString()
                    container.database.transferDao().upsert(
                        TransferEntity(
                            id = partTransferId,
                            fileName = part.displayName,
                            mimeType = part.mimeType,
                            totalBytes = part.sizeBytes,
                            direction = TransferEntity.DIR_UPLOAD,
                            status = TransferEntity.STATUS_RUNNING,
                            localPath = part.file.absolutePath,
                            sourceUri = uriStr,
                            folderId = folderId
                        )
                    )
                    setForegroundAsyncSafe(
                        createForegroundInfo(
                            transferId.hashCode(),
                            "Uploading ${staged.displayName} (Part ${idx + 1}/${parts.size})",
                            Formatters.formatBytes(part.sizeBytes),
                            indeterminate = true
                        )
                    )
                    container.storageRepository.uploadLocalStagedFile(
                        transferId = partTransferId,
                        staged = part,
                        folderId = folderId,
                        partIndex = idx + 1,
                        totalParts = parts.size,
                        isSecret = isSecret
                    ).getOrThrow()
                }
                postCompletionNotificationIfEnabled(
                    container,
                    transferId.hashCode() + 1,
                    "Multi-part upload complete",
                    staged.displayName
                )
                Result.success()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val existing = container.database.transferDao().getById(transferId)
            if (existing?.status != TransferEntity.STATUS_PAUSED &&
                existing?.status != TransferEntity.STATUS_CANCELLED
            ) {
                container.database.transferDao().updateStatus(
                    transferId,
                    TransferEntity.STATUS_FAILED,
                    t.message ?: "Upload failed"
                )
            }
            Result.failure()
        }
    }

    private suspend fun handleDownload(
        container: com.khcloudfile.kdrive.di.KDriveContainer,
        transferId: String
    ): Result {
        val cloudFileId = inputData.getString(KEY_CLOUD_FILE_ID) ?: return Result.failure()
        val exportToDownloads = inputData.getBoolean(KEY_EXPORT_TO_DOWNLOADS, true)
        val cloudFile = container.database.cloudFileDao().getById(cloudFileId)
            ?: return Result.failure()

        setForegroundAsyncSafe(
            createForegroundInfo(
                transferId.hashCode(),
                "Downloading ${cloudFile.name}",
                Formatters.formatBytes(cloudFile.sizeBytes),
                indeterminate = true
            )
        )

        val result = container.storageRepository.downloadCloudFile(
            transferId = transferId,
            cloudFile = cloudFile,
            exportToDownloads = exportToDownloads
        )
        return if (result.isSuccess) {
            postCompletionNotificationIfEnabled(
                container,
                transferId.hashCode() + 1,
                "Download complete",
                cloudFile.name
            )
            Result.success()
        } else {
            val existing = container.database.transferDao().getById(transferId)
            if (existing?.status == TransferEntity.STATUS_PAUSED ||
                existing?.status == TransferEntity.STATUS_CANCELLED
            ) {
                Result.success()
            } else {
                Result.failure()
            }
        }
    }

    private fun postCompletionNotificationIfEnabled(
        container: com.khcloudfile.kdrive.di.KDriveContainer,
        notificationId: Int,
        title: String,
        body: String
    ) {
        if (!container.sessionStore.notificationsEnabled.value) return
        runCatching {
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val n = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .build()
            nm.notify(notificationId, n)
        }
    }

    private suspend fun setForegroundAsyncSafe(info: ForegroundInfo) {
        runCatching { setForeground(info) }
    }

    private fun createForegroundInfo(
        notificationId: Int,
        title: String,
        subtitle: String,
        indeterminate: Boolean
    ): ForegroundInfo {
        val notification: Notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, 0, indeterminate)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "KDrive Transfers",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Background cloud upload and download progress"
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "kdrive_transfers"
        const val KEY_TRANSFER_ID = "transfer_id"
        const val KEY_DIRECTION = "direction"
        const val KEY_SOURCE_URI = "source_uri"
        const val KEY_FOLDER_ID = "folder_id"
        const val KEY_CLOUD_FILE_ID = "cloud_file_id"
        const val KEY_EXPORT_TO_DOWNLOADS = "export_to_downloads"
        const val KEY_IS_SECRET = "is_secret"
        const val KEY_STAGED_PATH = "staged_path"
        const val KEY_STAGED_NAME = "staged_name"
        const val KEY_STAGED_MIME = "staged_mime"
        const val KEY_STAGED_SIZE = "staged_size"
    }
}
