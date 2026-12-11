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
 * Custom Media3 DataSource backed directly by TDLib partial chunk streaming:
 * Resolves fresh TDLib file handles (including remoteFileId & GetMessage fallback),
 * requests aligned 4 MB sliding download windows via TdApi.DownloadFile,
 * and reads directly from TDLib's local sparse file as bytes arrive.
 */
@OptIn(UnstableApi::class)
class TdLibVideoDataSource(
    private val tdLibManager: TdLibManager,
    private val cloudFile: CloudFileEntity,
    private val onStreamStats: (streamedEndBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
) : BaseDataSource(/* isNetwork = */ true) {

    private var activeUri: Uri? = null
    private var resolvedFileId: Int = cloudFile.telegramFileId
    private var totalLength: Long = cloudFile.sizeBytes
    private var bytesRemaining: Long = C.LENGTH_UNSET.toLong()
    private var currentPosition: Long = 0L
    private var lastRequestedStart: Long = -1L
    private var lastRequestedEnd: Long = -1L
    private var lastRequestedAtMs: Long = 0L
    private var randomAccessFile: RandomAccessFile? = null
    private var randomAccessPath: String? = null
    private var openedPath: String? = null
    private var isLocalComplete: Boolean = false

    @Volatile
    private var closed: Boolean = false

    override fun open(dataSpec: DataSpec): Long {
        closed = false
        activeUri = dataSpec.uri
        runCatching { randomAccessFile?.close() }
        randomAccessFile = null
        randomAccessPath = null
        openedPath = null
        isLocalComplete = false
        transferInitializing(dataSpec)

        currentPosition = dataSpec.position.coerceAtLeast(0L)
        lastRequestedStart = -1L
        lastRequestedEnd = -1L
        lastRequestedAtMs = 0L

        // Fast check if file already exists completely on disk
        val localPreComplete = cloudFile.localPath?.let(::File)?.takeIf {
            it.exists() && it.length() > 0L && (cloudFile.sizeBytes <= 0L || it.length() >= cloudFile.sizeBytes)
        }
        val tdFile = if (localPreComplete != null) null else resolveTdFile()
        if (tdFile != null && tdFile.id > 0) {
            resolvedFileId = tdFile.id
        }

        if (localPreComplete != null) {
            openedPath = localPreComplete.absolutePath
            isLocalComplete = true
        } else {
            val localPath = tdFile?.local?.path.orEmpty()
            if (localPath.isNotBlank() && File(localPath).exists()) {
                openedPath = localPath
                if (tdFile?.local?.isDownloadingCompleted == true) {
                    isLocalComplete = true
                }
            }
        }

        val knownSize = when {
            isLocalComplete && openedPath != null -> File(openedPath!!).length()
            tdFile != null && tdFile.size > 0L -> tdFile.size
            tdFile != null && tdFile.expectedSize > 0L -> tdFile.expectedSize
            else -> cloudFile.sizeBytes
        }

        if (!isLocalComplete && resolvedFileId <= 0) {
            throw IOException("Telegram stream handle unavailable for ${cloudFile.name}")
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
        var actuallyRead = raf.read(buffer, offset, cappedRead)
        if (actuallyRead <= 0 && !isLocalComplete) {
            try {
                Thread.sleep(60L)
            } catch (_: InterruptedException) {
                return C.RESULT_END_OF_INPUT
            }
            val refreshedAvail = waitForAvailablePrefix(currentPosition)
            if (refreshedAvail > 0L) {
                val refreshedRaf = ensureRandomAccessFile() ?: return C.RESULT_END_OF_INPUT
                refreshedRaf.seek(currentPosition)
                val retryCap = min(toRead.toLong(), refreshedAvail).toInt()
                actuallyRead = refreshedRaf.read(buffer, offset, retryCap)
            }
        }
        if (actuallyRead <= 0) return C.RESULT_END_OF_INPUT

        currentPosition += actuallyRead
        if (bytesRemaining != C.LENGTH_UNSET.toLong()) {
            bytesRemaining -= actuallyRead
        }
        bytesTransferred(actuallyRead)

        // Prefetch next chunk proactively when approaching buffered edge
        val nextCursor = currentPosition + (availableBytes - actuallyRead).coerceAtLeast(0L)
        if (!isLocalComplete &&
            (availableBytes - actuallyRead) < PREFETCH_THRESHOLD_BYTES &&
            (totalLength <= 0L || nextCursor < totalLength)
        ) {
            requestStreamChunk(nextCursor, force = false)
        }
        onStreamStats(currentPosition + availableBytes - actuallyRead, totalLength)
        return actuallyRead
    }

    private fun resolveTdFile(): TdApi.File? = runBlocking {
        var file = if (resolvedFileId > 0) {
            runCatching { tdLibManager.send(TdApi.GetFile(resolvedFileId)) }.getOrNull()
        } else {
            null
        }
        val needsRemoteFallback = file == null ||
            (!file.local.isDownloadingCompleted && !file.local.canBeDownloaded)
        if (needsRemoteFallback && cloudFile.remoteFileId.isNotBlank()) {
            val remoteResolved = runCatching {
                tdLibManager.send(TdApi.GetRemoteFile(cloudFile.remoteFileId, null))
            }.getOrNull()
            if (remoteResolved != null) {
                file = remoteResolved
            }
        }
        val needsMessageRefresh = file == null ||
            file.id <= 0 ||
            (!file.local.isDownloadingCompleted && !file.local.canBeDownloaded)
        if (needsMessageRefresh &&
            cloudFile.telegramChatId != 0L &&
            cloudFile.telegramMessageId > 0L
        ) {
            val msg = runCatching {
                tdLibManager.send(TdApi.GetMessage(cloudFile.telegramChatId, cloudFile.telegramMessageId))
            }.getOrNull()
            val refreshed = when (val content = msg?.content) {
                is TdApi.MessageVideo -> content.video.video
                is TdApi.MessageAnimation -> content.animation.animation
                is TdApi.MessageAudio -> content.audio.audio
                is TdApi.MessageVoiceNote -> content.voiceNote.voice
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
        val alignedStart = (offset / CHUNK_ALIGN_BYTES) * CHUNK_ALIGN_BYTES
        val windowLimit = when {
            totalLength <= 0L -> 0L // Unknown length: let TDLib download sequentially without failing bounds
            totalLength <= FULL_FILE_DIRECT_THRESHOLD_BYTES && alignedStart == 0L -> 0L
            else -> min(CHUNK_WINDOW_BYTES, (totalLength - alignedStart).coerceAtLeast(1L))
        }
        val targetEnd = if (windowLimit <= 0L) Long.MAX_VALUE else alignedStart + windowLimit

        val now = System.currentTimeMillis()
        val alreadyCovered = lastRequestedStart >= 0L &&
            offset >= lastRequestedStart &&
            offset < (lastRequestedEnd - PREFETCH_THRESHOLD_BYTES).coerceAtLeast(lastRequestedStart)
        if (!force && alreadyCovered && (now - lastRequestedAtMs) < 1_000L) {
            return
        }

        lastRequestedStart = alignedStart
        lastRequestedEnd = targetEnd
        lastRequestedAtMs = now
        runBlocking {
            runCatching {
                tdLibManager.send(
                    TdApi.DownloadFile(
                        resolvedFileId,
                        STREAM_PRIORITY,
                        alignedStart,
                        windowLimit,
                        false
                    )
                )
            }
        }
    }

    private fun waitForAvailablePrefix(position: Long): Long {
        val startedAt = System.currentTimeMillis()
        val deadlineMs = startedAt + STREAM_WAIT_TIMEOUT_MS
        var lastReRequestAt = startedAt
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
                val fileObj = openedPath?.let(::File)?.takeIf { it.exists() }
                if (prefix > 0L && fileObj != null) {
                    val physicalAvail = (fileObj.length() - position).coerceAtLeast(0L)
                    if (physicalAvail > 0L) {
                        return min(prefix, physicalAvail)
                    }
                }
                if (!file.local.isDownloadingCompleted && !file.local.canBeDownloaded) {
                    resolveTdFile()?.let { refreshed ->
                        if (refreshed.id > 0) resolvedFileId = refreshed.id
                    }
                }
                val now = System.currentTimeMillis()
                val stalled = (now - lastReRequestAt) >= 3_000L
                val outsideWindow = position < lastRequestedStart || position >= lastRequestedEnd
                if ((!file.local.isDownloadingActive && !file.local.isDownloadingCompleted) ||
                    outsideWindow ||
                    stalled
                ) {
                    lastReRequestAt = now
                    requestStreamChunk(position, force = true)
                }
            } else {
                val now = System.currentTimeMillis()
                if ((now - lastReRequestAt) >= 3_500L) {
                    lastReRequestAt = now
                    requestStreamChunk(position, force = true)
                }
            }
            try {
                Thread.sleep(45L)
            } catch (_: InterruptedException) {
                break
            }
        }
        return 0L
    }

    private fun ensureRandomAccessFile(): RandomAccessFile? {
        val currentPath = openedPath ?: runBlocking {
            runCatching { tdLibManager.send(TdApi.GetFile(resolvedFileId)).local.path }.getOrNull()
        }
        if (currentPath.isNullOrBlank()) return null
        if (randomAccessFile != null && randomAccessPath == currentPath) {
            return randomAccessFile
        }
        runCatching { randomAccessFile?.close() }
        val fileObj = File(currentPath)
        if (!fileObj.exists()) return null
        return RandomAccessFile(fileObj, "r").also {
            randomAccessFile = it
            randomAccessPath = currentPath
        }
    }

    override fun getUri(): Uri? = activeUri

    override fun close() {
        closed = true
        activeUri = null
        runCatching { randomAccessFile?.close() }
        randomAccessFile = null
        randomAccessPath = null
        transferEnded()
    }

    class Factory(
        private val tdLibManager: TdLibManager,
        private val cloudFile: CloudFileEntity,
        private val onStreamStats: (Long, Long) -> Unit = { _, _ -> }
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            TdLibVideoDataSource(tdLibManager, cloudFile, onStreamStats)
    }

    /**
     * Scheme-dispatching DataSource.Factory: routes `tdlib://` URIs directly to TdLibVideoDataSource
     * while forwarding `file://`, `content://`, and `http(s)://` URIs to DefaultDataSource.
     */
    class RoutingFactory(
        private val fallbackFactory: DataSource.Factory,
        private val tdLibManagerProvider: () -> TdLibManager?,
        private val cloudFileForUri: (Uri) -> CloudFileEntity?,
        private val onStreamStats: (Long, Long) -> Unit = { _, _ -> }
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = object : DataSource {
            private var delegate: DataSource? = null
            private val transferListeners = mutableListOf<androidx.media3.datasource.TransferListener>()

            override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) {
                transferListeners.add(transferListener)
                delegate?.addTransferListener(transferListener)
            }

            override fun open(dataSpec: DataSpec): Long {
                val uri = dataSpec.uri
                val active: DataSource = if (uri.scheme == "tdlib") {
                    val manager = tdLibManagerProvider()
                        ?: throw IOException("TDLib not initialized for stream")
                    val target = cloudFileForUri(uri)
                        ?: throw IOException("Stream metadata missing for $uri")
                    TdLibVideoDataSource(manager, target, onStreamStats)
                } else {
                    fallbackFactory.createDataSource()
                }
                transferListeners.forEach { active.addTransferListener(it) }
                delegate = active
                return active.open(dataSpec)
            }

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                return delegate?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT
            }

            override fun getUri(): Uri? = delegate?.uri

            override fun getResponseHeaders(): MutableMap<String, MutableList<String>> =
                delegate?.responseHeaders ?: mutableMapOf()

            override fun close() {
                try {
                    delegate?.close()
                } finally {
                    delegate = null
                }
            }
        }
    }

    companion object {
        private const val STREAM_PRIORITY = 32
        private const val CHUNK_ALIGN_BYTES = 262_144L // 256 KB
        private const val CHUNK_WINDOW_BYTES = 4_194_304L // 4 MB sliding window
        private const val FULL_FILE_DIRECT_THRESHOLD_BYTES = 25_165_824L // 24 MB sequential download
        private const val PREFETCH_THRESHOLD_BYTES = 1_048_576L
        private const val STREAM_WAIT_TIMEOUT_MS = 60_000L
    }
}
