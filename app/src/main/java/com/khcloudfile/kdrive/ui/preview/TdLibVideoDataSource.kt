package com.khcloudfile.kdrive.ui.preview

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.telegram.TdLibManager
import kotlinx.coroutines.runBlocking
import org.drinkless.tdlib.TdApi
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import kotlin.math.min

/**
 * Custom Media3 DataSource backed by TDLib partial chunk streaming:
 * Resolves fresh TDLib file handles (including remoteFileId / message fallback),
 * calls TdApi.DownloadFile(fileId, priority = 32, offset = currentPos, limit = 4 MB),
 * and reads directly from TDLib's local sparse file as bytes arrive.
 */
@OptIn(UnstableApi::class)
class TdLibVideoDataSource(
    private val tdLibManager: TdLibManager,
    private val cloudFile: CloudFileEntity,
    private val onStreamStats: (streamedEndBytes: Long, totalBytes: Long) -> Unit
) : BaseDataSource(/* isNetwork = */ true) {

    private var activeUri: Uri? = null
    private var resolvedFileId: Int = cloudFile.telegramFileId
    private var totalLength: Long = cloudFile.sizeBytes
    private var bytesRemaining: Long = C.LENGTH_UNSET.toLong()
    private var currentPosition: Long = 0L
    private var lastRequestedOffset: Long = -1L
    private var lastRequestedAtMs: Long = 0L
    private var randomAccessFile: RandomAccessFile? = null
    private var openedPath: String? = null
    private var isLocalComplete: Boolean = false

    @Volatile
    private var closed: Boolean = false

    override fun open(dataSpec: DataSpec): Long {
        closed = false
        activeUri = dataSpec.uri
        randomAccessFile = null
        openedPath = null
        isLocalComplete = false
        transferInitializing(dataSpec)

        currentPosition = dataSpec.position.coerceAtLeast(0L)
        lastRequestedOffset = -1L
        lastRequestedAtMs = 0L

        val tdFile = resolveTdFile()
        if (tdFile != null && tdFile.id > 0) {
            resolvedFileId = tdFile.id
        }
        val localPath = tdFile?.local?.path.orEmpty()
        if (localPath.isNotBlank() && File(localPath).exists()) {
            openedPath = localPath
            if (tdFile?.local?.isDownloadingCompleted == true) {
                isLocalComplete = true
            }
        }

        val knownSize = when {
            isLocalComplete && openedPath != null -> File(openedPath!!).length()
            tdFile != null && tdFile.size > 0L -> tdFile.size
            tdFile != null && tdFile.expectedSize > 0L -> tdFile.expectedSize
            else -> cloudFile.sizeBytes
        }

        totalLength = knownSize
        bytesRemaining = when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
            knownSize > 0L -> (knownSize - currentPosition).coerceAtLeast(0L)
            else -> C.LENGTH_UNSET.toLong()
        }

        if (!isLocalComplete && (totalLength <= 0L || currentPosition < totalLength)) {
            requestStreamChunk(currentPosition, force = true)
        }
        transferStarted(dataSpec)
        return bytesRemaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L || closed) return C.RESULT_END_OF_INPUT
        if (totalLength > 0L && currentPosition >= totalLength) return C.RESULT_END_OF_INPUT

        val toRead = if (bytesRemaining == C.LENGTH_UNSET.toLong()) {
            length
        } else {
            min(bytesRemaining, length.toLong()).toInt()
        }
        if (toRead <= 0) return C.RESULT_END_OF_INPUT

        val availableBytes = if (isLocalComplete && openedPath != null) {
            (File(openedPath!!).length() - currentPosition).coerceAtLeast(0L)
        } else {
            waitForAvailablePrefix(currentPosition)
        }

        if (availableBytes < 0L) {
            return C.RESULT_END_OF_INPUT
        }
        if (availableBytes == 0L) {
            if (closed) return C.RESULT_END_OF_INPUT
            return if (totalLength > 0L && currentPosition >= totalLength) {
                C.RESULT_END_OF_INPUT
            } else {
                throw IOException("Timed out waiting for Telegram stream chunk at $currentPosition")
            }
        }

        val raf = ensureRandomAccessFile() ?: throw IOException("TDLib stream path unavailable")
        raf.seek(currentPosition)
        val cappedRead = min(toRead.toLong(), availableBytes).toInt()
        val actuallyRead = raf.read(buffer, offset, cappedRead)
        if (actuallyRead <= 0) return C.RESULT_END_OF_INPUT

        currentPosition += actuallyRead
        if (bytesRemaining != C.LENGTH_UNSET.toLong()) {
            bytesRemaining -= actuallyRead
        }
        bytesTransferred(actuallyRead)

        // Prefetch next chunk proactively when approaching buffer edge
        if (!isLocalComplete &&
            availableBytes - actuallyRead < PREFETCH_THRESHOLD_BYTES &&
            (totalLength <= 0L || currentPosition + availableBytes < totalLength)
        ) {
            requestStreamChunk(currentPosition + availableBytes, force = false)
        }
        onStreamStats(currentPosition + availableBytes, totalLength)
        return actuallyRead
    }

    private fun resolveTdFile(): TdApi.File? = runBlocking {
        var file = if (resolvedFileId > 0) {
            runCatching { tdLibManager.send(TdApi.GetFile(resolvedFileId)) }.getOrNull()
        } else {
            null
        }
        val needsFallback = file == null ||
            (!file.local.isDownloadingCompleted && !file.local.canBeDownloaded)
        if (needsFallback && cloudFile.remoteFileId.isNotBlank()) {
            val remoteResolved = runCatching {
                tdLibManager.send(TdApi.GetRemoteFile(cloudFile.remoteFileId, null))
            }.getOrNull()
            if (remoteResolved != null) {
                file = remoteResolved
            }
        }
        if ((file == null || file.id <= 0) &&
            cloudFile.telegramChatId != 0L &&
            cloudFile.telegramMessageId > 0L
        ) {
            val msg = runCatching {
                tdLibManager.send(TdApi.GetMessage(cloudFile.telegramChatId, cloudFile.telegramMessageId))
            }.getOrNull()
            val refreshed = when (val content = msg?.content) {
                is TdApi.MessageVideo -> content.video.video
                is TdApi.MessageAnimation -> content.animation.animation
                is TdApi.MessageDocument -> content.document.document
                else -> null
            }
            if (refreshed != null && refreshed.id > 0) {
                file = refreshed
            }
        }
        file
    }

    private fun requestStreamChunk(offset: Long, force: Boolean) {
        if (resolvedFileId <= 0 || closed) return
        val now = System.currentTimeMillis()
        if (!force &&
            lastRequestedOffset >= 0L &&
            offset in lastRequestedOffset..(lastRequestedOffset + CHUNK_WINDOW_BYTES / 3) &&
            (now - lastRequestedAtMs) < 900L
        ) {
            return
        }
        lastRequestedOffset = offset
        lastRequestedAtMs = now
        runBlocking {
            runCatching {
                tdLibManager.send(
                    TdApi.DownloadFile(
                        resolvedFileId,
                        STREAM_PRIORITY,
                        offset,
                        CHUNK_WINDOW_BYTES,
                        false
                    )
                )
            }
        }
    }

    private fun waitForAvailablePrefix(position: Long): Long {
        val deadlineMs = System.currentTimeMillis() + STREAM_WAIT_TIMEOUT_MS
        while (!closed && System.currentTimeMillis() < deadlineMs) {
            if (totalLength > 0L && position >= totalLength) {
                return -1L
            }
            val file = runBlocking {
                runCatching { tdLibManager.send(TdApi.GetFile(resolvedFileId)) }.getOrNull()
            }
            if (file != null) {
                if (file.size > 0L) {
                    totalLength = file.size
                } else if (totalLength <= 0L && file.expectedSize > 0L) {
                    totalLength = file.expectedSize
                }

                val path = file.local.path
                if (path.isNotBlank()) {
                    openedPath = path
                }
                if (file.local.isDownloadingCompleted && path.isNotBlank() && File(path).exists()) {
                    isLocalComplete = true
                    val actualSize = File(path).length().takeIf { it > 0L } ?: totalLength
                    val rem = actualSize - position
                    return if (rem > 0L) rem else -1L
                }
                val prefix = runBlocking {
                    runCatching {
                        tdLibManager.send(TdApi.GetFileDownloadedPrefixSize(resolvedFileId, position)).size
                    }.getOrDefault(0L)
                }
                if (prefix > 0L && !openedPath.isNullOrBlank() && File(openedPath!!).exists()) {
                    return prefix
                }
                if (!file.local.isDownloadingActive && !file.local.isDownloadingCompleted) {
                    requestStreamChunk(position, force = true)
                }
            }
            try {
                Thread.sleep(40L)
            } catch (_: InterruptedException) {
                break
            }
        }
        return 0L
    }

    private fun ensureRandomAccessFile(): RandomAccessFile? {
        randomAccessFile?.let { return it }
        val path = openedPath ?: runBlocking {
            runCatching { tdLibManager.send(TdApi.GetFile(resolvedFileId)).local.path }.getOrNull()
        }
        if (path.isNullOrBlank()) return null
        val fileObj = File(path)
        if (!fileObj.exists()) return null
        return RandomAccessFile(fileObj, "r").also { randomAccessFile = it }
    }

    override fun getUri(): Uri? = activeUri

    override fun close() {
        closed = true
        activeUri = null
        runCatching { randomAccessFile?.close() }
        randomAccessFile = null
        transferEnded()
    }

    class Factory(
        private val tdLibManager: TdLibManager,
        private val cloudFile: CloudFileEntity,
        private val onStreamStats: (Long, Long) -> Unit
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            TdLibVideoDataSource(tdLibManager, cloudFile, onStreamStats)
    }

    companion object {
        private const val STREAM_PRIORITY = 32
        private const val CHUNK_WINDOW_BYTES = 4_194_304L // 4 MB smooth streaming window
        private const val PREFETCH_THRESHOLD_BYTES = 1_048_576L
        private const val STREAM_WAIT_TIMEOUT_MS = 30_000L
    }
}
