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
import com.khcloudfile.kdrive.core.FileCategory
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.core.TelegramConfig
import com.khcloudfile.kdrive.data.device.StagedFile
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.local.db.TransferEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.UUID
import java.util.concurrent.TimeUnit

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
        val cloudFileId = inputData.getString(KEY_CLOUD_FILE_ID) ?: "watch_$transferId"
        val exportToDownloads = inputData.getBoolean(KEY_EXPORT_TO_DOWNLOADS, true)
        val transferRow = container.database.transferDao().getById(transferId)

        val httpWatchUrl = inputData.getString(KEY_SOURCE_URI)
            ?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
            ?: inputData.getString(KEY_REMOTE_FILE_ID)
                ?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
            ?: transferRow?.sourceUri
                ?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }

        if (httpWatchUrl != null) {
            return handleHttpWatchDownload(
                container = container,
                transferId = transferId,
                sourceUrl = httpWatchUrl,
                transferRow = transferRow,
                exportToDownloads = exportToDownloads
            )
        }

        val cloudFile = container.database.cloudFileDao().getById(cloudFileId) ?: run {
            val chatParts = if (cloudFileId.startsWith("chat_")) {
                cloudFileId.removePrefix("chat_").split('_')
            } else {
                emptyList()
            }
            val parsedChatId = chatParts.getOrNull(0)?.toLongOrNull() ?: 0L
            val parsedMsgId = chatParts.getOrNull(1)?.toLongOrNull() ?: 0L
            val chatId = inputData.getLong(KEY_TELEGRAM_CHAT_ID, 0L)
                .takeIf { it != 0L } ?: transferRow?.telegramChatId?.takeIf { it != 0L } ?: parsedChatId
            val messageId = inputData.getLong(KEY_TELEGRAM_MESSAGE_ID, 0L)
                .takeIf { it > 0L } ?: parsedMsgId
            val fileId = inputData.getInt(KEY_TELEGRAM_FILE_ID, 0)
                .takeIf { it > 0 } ?: transferRow?.telegramFileId ?: 0
            val remoteFileId = inputData.getString(KEY_REMOTE_FILE_ID).orEmpty()
            val fileName = inputData.getString(KEY_FILE_NAME)
                ?.takeIf { it.isNotBlank() }
                ?: transferRow?.fileName
                ?: "telegram_file_${System.currentTimeMillis()}"
            val mimeType = inputData.getString(KEY_MIME_TYPE)
                ?.takeIf { it.isNotBlank() }
                ?: transferRow?.mimeType
                ?: Formatters.guessMimeType(fileName)
            val sizeBytes = inputData.getLong(KEY_FILE_SIZE, 0L)
                .takeIf { it > 0L } ?: transferRow?.totalBytes ?: 0L
            val localPath = inputData.getString(KEY_LOCAL_PATH)
                ?.takeIf { it.isNotBlank() } ?: transferRow?.localPath

            if (fileId <= 0 && remoteFileId.isBlank() && (chatId == 0L || messageId <= 0L) && localPath.isNullOrBlank()) {
                container.database.transferDao().updateStatus(
                    transferId,
                    TransferEntity.STATUS_FAILED,
                    "File metadata unavailable for download"
                )
                return Result.failure()
            }
            val category = Formatters.categorizeFile(fileName, mimeType)
            CloudFileEntity(
                id = cloudFileId,
                telegramChatId = chatId,
                telegramMessageId = messageId,
                telegramFileId = fileId,
                remoteFileId = remoteFileId,
                folderId = transferRow?.folderId,
                name = fileName,
                mimeType = mimeType,
                category = category.name,
                sizeBytes = sizeBytes,
                createdAt = transferRow?.createdAt ?: System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                localPath = localPath
            )
        }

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

    private suspend fun handleHttpWatchDownload(
        container: com.khcloudfile.kdrive.di.KDriveContainer,
        transferId: String,
        sourceUrl: String,
        transferRow: TransferEntity?,
        exportToDownloads: Boolean
    ): Result {
        val transferDao = container.database.transferDao()
        val rawName = inputData.getString(KEY_FILE_NAME)
            ?.takeIf { it.isNotBlank() }
            ?: transferRow?.fileName?.takeIf { it.isNotBlank() }
            ?: sourceUrl.substringBefore('?').substringAfterLast('/').takeIf { it.isNotBlank() }
            ?: "Watch_${System.currentTimeMillis()}.mp4"
        var finalFileName = rawName.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
        var finalMimeType = inputData.getString(KEY_MIME_TYPE)
            ?.takeIf { it.isNotBlank() }
            ?: transferRow?.mimeType?.takeIf { it.isNotBlank() }
            ?: Formatters.guessMimeType(finalFileName, "video/mp4")
        val knownSize = inputData.getLong(KEY_FILE_SIZE, 0L)
            .takeIf { it > 0L } ?: transferRow?.totalBytes ?: 0L

        val headers = buildMap {
            val jsonStr = inputData.getString(KEY_HTTP_HEADERS_JSON).orEmpty()
            if (jsonStr.isNotBlank()) {
                runCatching {
                    val obj = JSONObject(jsonStr)
                    obj.keys().forEach { key ->
                        val v = obj.optString(key)
                        if (v.isNotBlank()) put(key, v)
                    }
                }
            }
            if (!containsKey("User-Agent")) {
                put("User-Agent", "KDrive-CS3/1.4 (Android)")
            }
        }

        val watchDownloadsDir = File(applicationContext.filesDir, "watch_downloads").apply { mkdirs() }
        var destFile = transferRow?.localPath
            ?.takeIf { it.isNotBlank() }
            ?.let(::File)
            ?: File(watchDownloadsDir, "${transferId}_${finalFileName.take(80)}")
        destFile.parentFile?.mkdirs()

        transferDao.upsert(
            (transferRow ?: TransferEntity(
                id = transferId,
                cloudFileId = inputData.getString(KEY_CLOUD_FILE_ID),
                fileName = finalFileName,
                mimeType = finalMimeType,
                totalBytes = knownSize,
                direction = TransferEntity.DIR_DOWNLOAD,
                status = TransferEntity.STATUS_RUNNING,
                sourceUri = sourceUrl
            )).copy(
                fileName = finalFileName,
                mimeType = finalMimeType,
                localPath = destFile.absolutePath,
                sourceUri = sourceUrl,
                status = TransferEntity.STATUS_RUNNING,
                errorMessage = null,
                updatedAt = System.currentTimeMillis()
            )
        )

        setForegroundAsyncSafe(
            createForegroundInfo(
                transferId.hashCode(),
                "Downloading $finalFileName",
                if (knownSize > 0L) Formatters.formatBytes(knownSize) else "Connecting...",
                indeterminate = knownSize <= 0L
            )
        )

        return try {
            val outcome = withContext(Dispatchers.IO) {
                if (sourceUrl.contains(".m3u8", ignoreCase = true)) {
                    val hlsResult = downloadHlsPlaylistToFile(
                        transferId = transferId,
                        playlistUrl = sourceUrl,
                        headers = headers,
                        currentFileName = finalFileName,
                        destFile = destFile,
                        container = container
                    )
                    finalFileName = hlsResult.fileName
                    finalMimeType = hlsResult.mimeType
                    destFile = hlsResult.outputFile
                    hlsResult.completed
                } else {
                    var completed = false
                    var attemptedFallback = false
                    while (!completed) {
                        val existingBytes = if (destFile.exists() && destFile.length() > 0L && !attemptedFallback) {
                            destFile.length()
                        } else {
                            0L
                        }
                        val reqBuilder = Request.Builder().url(sourceUrl)
                        headers.forEach { (k, v) -> reqBuilder.header(k, v) }
                        if (existingBytes > 0L) {
                            reqBuilder.header("Range", "bytes=$existingBytes-")
                        }

                        watchHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                            if (resp.code == 416 && existingBytes > 0L) {
                                if (knownSize > 0L && existingBytes >= knownSize) {
                                    completed = true
                                    return@use
                                }
                                destFile.delete()
                                attemptedFallback = true
                                return@use
                            }
                            if (!resp.isSuccessful) {
                                error("HTTP ${resp.code}: ${resp.message.ifBlank { "Download failed" }}")
                            }

                            val contentType = resp.header("Content-Type").orEmpty()
                            if (contentType.contains("mpegurl", ignoreCase = true)) {
                                resp.close()
                                val hlsResult = downloadHlsPlaylistToFile(
                                    transferId = transferId,
                                    playlistUrl = sourceUrl,
                                    headers = headers,
                                    currentFileName = finalFileName,
                                    destFile = destFile,
                                    container = container
                                )
                                finalFileName = hlsResult.fileName
                                finalMimeType = hlsResult.mimeType
                                destFile = hlsResult.outputFile
                                completed = hlsResult.completed
                                return@use
                            }

                            val body = resp.body ?: error("Empty download response body")
                            val bodyLen = body.contentLength()
                            val isAppend = resp.code == 206 && existingBytes > 0L
                            val contentRangeTotal = resp.header("Content-Range")
                                ?.substringAfterLast('/')
                                ?.toLongOrNull()
                            val totalBytes = when {
                                contentRangeTotal != null && contentRangeTotal > 0L -> contentRangeTotal
                                isAppend && bodyLen > 0L -> existingBytes + bodyLen
                                bodyLen > 0L -> bodyLen
                                else -> knownSize
                            }

                            if (!finalFileName.contains('.') && contentType.isNotBlank()) {
                                val mimeClean = contentType.substringBefore(';').trim()
                                val ext = when (mimeClean.lowercase()) {
                                    "video/mp4" -> "mp4"
                                    "video/x-matroska" -> "mkv"
                                    "video/webm" -> "webm"
                                    "audio/mpeg" -> "mp3"
                                    "audio/mp4" -> "m4a"
                                    "application/pdf" -> "pdf"
                                    else -> ""
                                }
                                if (ext.isNotBlank()) {
                                    finalFileName = "$finalFileName.$ext"
                                    finalMimeType = mimeClean
                                }
                            } else if (finalMimeType == "application/octet-stream" && contentType.isNotBlank()) {
                                finalMimeType = contentType.substringBefore(';').trim()
                            }

                            var transferred = if (isAppend) existingBytes else 0L
                            var lastReportMs = System.currentTimeMillis()
                            var windowStartMs = lastReportMs
                            var windowBytes = 0L

                            body.byteStream().use { input ->
                                FileOutputStream(destFile, isAppend).use { output ->
                                    val buffer = ByteArray(64 * 1024)
                                    while (true) {
                                        if (isStopped) {
                                            output.flush()
                                            return@use
                                        }
                                        val read = input.read(buffer)
                                        if (read == -1) {
                                            output.flush()
                                            completed = true
                                            break
                                        }
                                        output.write(buffer, 0, read)
                                        transferred += read
                                        windowBytes += read

                                        val now = System.currentTimeMillis()
                                        if (now - lastReportMs >= 350L) {
                                            val rowNow = transferDao.getById(transferId)
                                            if (rowNow?.status == TransferEntity.STATUS_PAUSED ||
                                                rowNow?.status == TransferEntity.STATUS_CANCELLED
                                            ) {
                                                output.flush()
                                                return@use
                                            }
                                            val elapsedMs = (now - windowStartMs).coerceAtLeast(1L)
                                            val speedBps = (windowBytes * 1000L) / elapsedMs
                                            val etaSec = if (totalBytes > transferred && speedBps > 0L) {
                                                (totalBytes - transferred) / speedBps
                                            } else -1L
                                            transferDao.updateProgress(
                                                id = transferId,
                                                transferred = transferred,
                                                total = totalBytes,
                                                status = TransferEntity.STATUS_RUNNING,
                                                speedBytesPerSec = speedBps,
                                                etaSeconds = etaSec,
                                                updatedAt = now
                                            )
                                            lastReportMs = now
                                            if (now - windowStartMs >= 2000L) {
                                                windowStartMs = now
                                                windowBytes = 0L
                                            }
                                        }
                                    }
                                }
                            }
                            if (!completed) {
                                return@use
                            }
                        }
                        if (!completed && !attemptedFallback) {
                            break
                        }
                    }
                    completed
                }
            }

            if (!outcome) {
                val existing = transferDao.getById(transferId)
                if (isStopped && existing?.status != TransferEntity.STATUS_CANCELLED) {
                    transferDao.updateStatus(transferId, TransferEntity.STATUS_PAUSED)
                }
                return Result.success()
            }

            if (!destFile.exists() || destFile.length() <= 0L) {
                error("Downloaded Watch file is empty")
            }

            val finalBytes = destFile.length()
            val exportedUri = if (exportToDownloads) {
                container.deviceStorageHelper.exportToDeviceDownloads(
                    sourceFile = destFile,
                    fileName = finalFileName,
                    mimeType = finalMimeType,
                    customTreeUriString = container.sessionStore.customDownloadTreeUri.value
                )
            } else {
                destFile.absolutePath
            }

            val latestRow = transferDao.getById(transferId)
            if (latestRow != null) {
                transferDao.upsert(
                    latestRow.copy(
                        fileName = finalFileName,
                        mimeType = finalMimeType,
                        totalBytes = finalBytes,
                        transferredBytes = finalBytes,
                        status = TransferEntity.STATUS_COMPLETED,
                        localPath = destFile.absolutePath,
                        exportedUri = exportedUri,
                        speedBytesPerSec = 0L,
                        etaSeconds = -1L,
                        errorMessage = null,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            } else {
                transferDao.updateExportLocation(transferId, exportedUri, destFile.absolutePath)
                transferDao.updateProgress(
                    id = transferId,
                    transferred = finalBytes,
                    total = finalBytes,
                    status = TransferEntity.STATUS_COMPLETED,
                    speedBytesPerSec = 0L,
                    etaSeconds = -1L
                )
            }

            postCompletionNotificationIfEnabled(
                container = container,
                notificationId = transferId.hashCode() + 1,
                title = "Download complete",
                body = finalFileName
            )
            Result.success()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val existing = transferDao.getById(transferId)
            if (existing?.status != TransferEntity.STATUS_PAUSED &&
                existing?.status != TransferEntity.STATUS_CANCELLED
            ) {
                transferDao.updateStatus(
                    transferId,
                    TransferEntity.STATUS_FAILED,
                    t.message ?: "Watch download failed"
                )
            }
            Result.failure()
        }
    }

    private data class HlsDownloadResult(
        val completed: Boolean,
        val fileName: String,
        val mimeType: String,
        val outputFile: File
    )

    private suspend fun downloadHlsPlaylistToFile(
        transferId: String,
        playlistUrl: String,
        headers: Map<String, String>,
        currentFileName: String,
        destFile: File,
        container: com.khcloudfile.kdrive.di.KDriveContainer
    ): HlsDownloadResult {
        val transferDao = container.database.transferDao()
        var activePlaylistUrl = playlistUrl
        var playlistText = fetchTextWithHeaders(activePlaylistUrl, headers)
        if (playlistText.isBlank()) {
            error("Unable to fetch HLS playlist")
        }

        // Resolve master playlist to highest-bandwidth variant
        if (playlistText.contains("#EXT-X-STREAM-INF", ignoreCase = true)) {
            val variantUrl = pickBestHlsVariant(activePlaylistUrl, playlistText)
            if (variantUrl != null) {
                activePlaylistUrl = variantUrl
                playlistText = fetchTextWithHeaders(activePlaylistUrl, headers)
            }
        }

        val segmentUrls = mutableListOf<String>()
        var isFmp4 = false
        for (rawLine in playlistText.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#EXT-X-MAP", ignoreCase = true)) {
                val mapUri = Regex("""URI=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(line)?.groupValues?.getOrNull(1)
                if (!mapUri.isNullOrBlank()) {
                    segmentUrls.add(resolveRelativeHttpUrl(activePlaylistUrl, mapUri))
                    isFmp4 = true
                }
            } else if (!line.startsWith("#")) {
                val resolved = resolveRelativeHttpUrl(activePlaylistUrl, line)
                if (resolved.contains(".m4s", true) || resolved.contains(".mp4", true)) {
                    isFmp4 = true
                }
                segmentUrls.add(resolved)
            }
        }

        if (segmentUrls.isEmpty()) {
            error("No downloadable media segments in HLS stream")
        }

        val targetExt = if (isFmp4) "mp4" else "ts"
        val targetMime = if (isFmp4) "video/mp4" else "video/mp2t"
        val baseName = currentFileName.substringBeforeLast('.')
        val adjustedFileName = "$baseName.$targetExt"
        val adjustedFile = if (destFile.name.endsWith(".m3u8", ignoreCase = true) ||
            !destFile.name.endsWith(".$targetExt", ignoreCase = true)
        ) {
            File(destFile.parentFile, "${destFile.nameWithoutExtension}.$targetExt").also {
                if (destFile.exists() && destFile != it) destFile.delete()
            }
        } else {
            destFile
        }

        var writtenTotal = 0L
        var windowStartMs = System.currentTimeMillis()
        var windowBytes = 0L
        var lastReportMs = windowStartMs

        FileOutputStream(adjustedFile, false).use { output ->
            segmentUrls.forEachIndexed { idx, segUrl ->
                if (isStopped) {
                    output.flush()
                    return HlsDownloadResult(false, adjustedFileName, targetMime, adjustedFile)
                }
                val rowNow = transferDao.getById(transferId)
                if (rowNow?.status == TransferEntity.STATUS_PAUSED ||
                    rowNow?.status == TransferEntity.STATUS_CANCELLED
                ) {
                    output.flush()
                    return HlsDownloadResult(false, adjustedFileName, targetMime, adjustedFile)
                }

                val reqBuilder = Request.Builder().url(segUrl)
                headers.forEach { (k, v) -> reqBuilder.header(k, v) }
                watchHttpClient.newCall(reqBuilder.build()).execute().use { segResp ->
                    if (!segResp.isSuccessful) {
                        error("HLS segment ${idx + 1} failed (${segResp.code})")
                    }
                    val bytes = segResp.body?.bytes() ?: ByteArray(0)
                    output.write(bytes)
                    writtenTotal += bytes.size
                    windowBytes += bytes.size
                }

                val now = System.currentTimeMillis()
                if (now - lastReportMs >= 350L || idx == segmentUrls.lastIndex) {
                    val estTotal = ((writtenTotal.toDouble() / (idx + 1).toDouble()) * segmentUrls.size)
                        .toLong()
                        .coerceAtLeast(writtenTotal)
                    val elapsedMs = (now - windowStartMs).coerceAtLeast(1L)
                    val speedBps = (windowBytes * 1000L) / elapsedMs
                    val etaSec = if (estTotal > writtenTotal && speedBps > 0L) {
                        (estTotal - writtenTotal) / speedBps
                    } else -1L
                    transferDao.updateProgress(
                        id = transferId,
                        transferred = writtenTotal,
                        total = estTotal,
                        status = TransferEntity.STATUS_RUNNING,
                        speedBytesPerSec = speedBps,
                        etaSeconds = etaSec,
                        updatedAt = now
                    )
                    lastReportMs = now
                    if (now - windowStartMs >= 2000L) {
                        windowStartMs = now
                        windowBytes = 0L
                    }
                }
            }
            output.flush()
        }

        return HlsDownloadResult(true, adjustedFileName, targetMime, adjustedFile)
    }

    private fun fetchTextWithHeaders(url: String, headers: Map<String, String>): String {
        val reqBuilder = Request.Builder().url(url)
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }
        return runCatching {
            watchHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
            }
        }.getOrDefault("")
    }

    private fun pickBestHlsVariant(masterUrl: String, masterText: String): String? {
        val lines = masterText.lines()
        var bestBandwidth = -1L
        var bestUrl: String? = null
        var pendingBandwidth = 0L
        for (raw in lines) {
            val line = raw.trim()
            if (line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true)) {
                pendingBandwidth = Regex("""BANDWIDTH=(\d+)""", RegexOption.IGNORE_CASE)
                    .find(line)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
            } else if (line.isNotEmpty() && !line.startsWith("#")) {
                val resolved = resolveRelativeHttpUrl(masterUrl, line)
                if (pendingBandwidth >= bestBandwidth) {
                    bestBandwidth = pendingBandwidth
                    bestUrl = resolved
                }
                pendingBandwidth = 0L
            }
        }
        return bestUrl
    }

    private fun resolveRelativeHttpUrl(baseUrl: String, relative: String): String {
        if (relative.startsWith("http://", true) || relative.startsWith("https://", true)) {
            return relative
        }
        return runCatching {
            URI(baseUrl).resolve(relative).toString()
        }.getOrElse {
            val cleanBase = baseUrl.substringBeforeLast('/')
            "$cleanBase/${relative.trimStart('/')}"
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
        private val watchHttpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(45, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
        }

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
        const val KEY_TELEGRAM_CHAT_ID = "telegram_chat_id"
        const val KEY_TELEGRAM_MESSAGE_ID = "telegram_message_id"
        const val KEY_TELEGRAM_FILE_ID = "telegram_file_id"
        const val KEY_REMOTE_FILE_ID = "remote_file_id"
        const val KEY_FILE_NAME = "file_name"
        const val KEY_MIME_TYPE = "mime_type"
        const val KEY_FILE_SIZE = "file_size"
        const val KEY_LOCAL_PATH = "local_path"
        const val KEY_HTTP_HEADERS_JSON = "http_headers_json"
    }
}
