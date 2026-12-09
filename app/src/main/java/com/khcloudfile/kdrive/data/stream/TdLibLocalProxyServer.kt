package com.khcloudfile.kdrive.data.stream

import android.net.Uri
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.telegram.TdLibManager
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.runBlocking
import org.drinkless.tdlib.TdApi
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.min

/**
 * Lightweight local HTTP Range Proxy Server (NanoHTTPD) for ExoPlayer.
 * Translates ExoPlayer HTTP Range requests (including EOF moov-atom seeks) into
 * dynamic 512KB TDLib chunk downloads with Priority 32 for the immediate 2MB playback window
 * and Priority 16 for background lookahead on slow/weak 2G/3G networks.
 */
class TdLibLocalProxyServer(
    private val tdLibManager: TdLibManager
) {
    private data class StreamSession(
        val token: String,
        val cloudFile: CloudFileEntity,
        val bytesServed: AtomicLong = AtomicLong(0L),
        val activeGeneration: AtomicLong = AtomicLong(0L),
        @Volatile var resolvedFileId: Int = cloudFile.telegramFileId,
        @Volatile var knownSize: Long = cloudFile.sizeBytes,
        @Volatile var knownPath: String? = cloudFile.localPath,
        @Volatile var activeDownloadStart: Long = -1L,
        @Volatile var activeDownloadEnd: Long = -1L,
        @Volatile var lastDownloadCmdAtMs: Long = 0L
    )

    private val sessions = ConcurrentHashMap<String, StreamSession>()

    @Volatile
    private var httpd: ProxyNanoServer? = null

    @Volatile
    var listeningPort: Int = 0
        private set

    @Synchronized
    fun ensureStarted(): Int {
        val current = httpd
        if (current != null && current.isAlive && listeningPort > 0) {
            return listeningPort
        }
        val candidatePorts = listOf(8080, 0)
        var lastError: Throwable? = null
        for (port in candidatePorts) {
            try {
                val server = ProxyNanoServer("127.0.0.1", port)
                server.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false)
                httpd = server
                listeningPort = server.listeningPort
                return listeningPort
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw IOException("Unable to start local proxy server", lastError)
    }

    fun registerStream(cloudFile: CloudFileEntity): String {
        val port = ensureStarted()
        val token = UUID.randomUUID().toString().replace("-", "")
        sessions[token] = StreamSession(token = token, cloudFile = cloudFile)
        val encodedName = Uri.encode(cloudFile.name.ifBlank { "media.bin" })
        return "http://127.0.0.1:$port/stream/$token/$encodedName"
    }

    fun unregisterStream(proxyUrl: String?) {
        val token = extractToken(proxyUrl) ?: return
        sessions.remove(token)
    }

    fun getBytesServed(proxyUrl: String?): Long {
        val token = extractToken(proxyUrl) ?: return 0L
        return sessions[token]?.bytesServed?.get() ?: 0L
    }

    private fun extractToken(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val path = runCatching { Uri.parse(url).path }.getOrNull() ?: return null
        val parts = path.split('/').filter { it.isNotBlank() }
        return if (parts.size >= 2 && parts[0] == "stream") parts[1] else null
    }

    private inner class ProxyNanoServer(hostname: String, port: Int) : NanoHTTPD(hostname, port) {
        override fun serve(session: IHTTPSession): Response {
            val pathParts = session.uri.orEmpty().split('/').filter { it.isNotBlank() }
            if (pathParts.size < 2 || pathParts[0] != "stream") {
                return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not Found")
            }
            val streamSession = sessions[pathParts[1]]
                ?: return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Stream expired")

            val tdFile = resolveTdFile(streamSession)
            val resolvedFileId = tdFile?.id?.takeIf { it > 0 } ?: streamSession.resolvedFileId
            if (resolvedFileId > 0) streamSession.resolvedFileId = resolvedFileId

            val localCompletePath = tdFile?.local?.path?.takeIf {
                tdFile.local.isDownloadingCompleted && it.isNotBlank() && File(it).exists()
            } ?: streamSession.knownPath?.takeIf {
                File(it).exists() && streamSession.knownSize > 0L && File(it).length() >= streamSession.knownSize
            }
            if (!tdFile?.local?.path.isNullOrBlank()) {
                streamSession.knownPath = tdFile?.local?.path
            }

            val totalLength = when {
                localCompletePath != null -> File(localCompletePath).length()
                tdFile != null && tdFile.size > 0L -> tdFile.size
                tdFile != null && tdFile.expectedSize > 0L -> tdFile.expectedSize
                streamSession.knownSize > 0L -> streamSession.knownSize
                else -> -1L
            }
            if (totalLength > 0L) streamSession.knownSize = totalLength

            val mimeType = resolveMimeType(streamSession.cloudFile)
            if (totalLength <= 0L) {
                return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, "Unknown stream length")
            }

            if (session.method == Method.HEAD) {
                return newFixedLengthResponse(Response.Status.OK, mimeType, "").apply {
                    addHeader("Accept-Ranges", "bytes")
                    addHeader("Content-Length", totalLength.toString())
                }
            }

            val rangeHeader = session.headers["range"] ?: session.headers["Range"]
            val range = parseRangeHeader(rangeHeader, totalLength)
            if (rangeHeader != null && range == null) {
                return newFixedLengthResponse(
                    Response.Status.RANGE_NOT_SATISFIABLE,
                    MIME_PLAINTEXT,
                    "Requested Range Not Satisfiable"
                ).apply {
                    addHeader("Content-Range", "bytes */$totalLength")
                }
            }

            val start = range?.first ?: 0L
            val end = range?.last ?: (totalLength - 1L)
            val contentLength = (end - start + 1L).coerceAtLeast(0L)

            val inputStream: InputStream = if (localCompletePath != null) {
                RangeLocalFileInputStream(File(localCompletePath), start, contentLength, streamSession.bytesServed)
            } else {
                val requestGen = streamSession.activeGeneration.incrementAndGet()
                TdLibDynamicChunkInputStream(
                    tdLibManager = tdLibManager,
                    fileId = streamSession.resolvedFileId,
                    initialPath = streamSession.knownPath,
                    startOffset = start,
                    contentLength = contentLength,
                    totalFileSize = totalLength,
                    bytesServed = streamSession.bytesServed,
                    myGeneration = requestGen,
                    activeGeneration = streamSession.activeGeneration,
                    getActiveWindow = { streamSession.activeDownloadStart to streamSession.activeDownloadEnd },
                    updateActiveWindow = { wStart, wEnd, nowMs ->
                        streamSession.activeDownloadStart = wStart
                        streamSession.activeDownloadEnd = wEnd
                        streamSession.lastDownloadCmdAtMs = nowMs
                    }
                )
            }

            val status = if (range != null) Response.Status.PARTIAL_CONTENT else Response.Status.OK
            return newFixedLengthResponse(status, mimeType, inputStream, contentLength).apply {
                addHeader("Accept-Ranges", "bytes")
                addHeader("Content-Length", contentLength.toString())
                if (range != null) {
                    addHeader("Content-Range", "bytes $start-$end/$totalLength")
                }
                addHeader("Cache-Control", "no-store")
            }
        }
    }

    private fun resolveTdFile(streamSession: StreamSession): TdApi.File? = runBlocking {
        val cf = streamSession.cloudFile
        var file = if (streamSession.resolvedFileId > 0) {
            runCatching { tdLibManager.send(TdApi.GetFile(streamSession.resolvedFileId)) }.getOrNull()
        } else {
            null
        }
        val needsFallback = file == null || (!file.local.isDownloadingCompleted && !file.local.canBeDownloaded)
        if (needsFallback && cf.remoteFileId.isNotBlank()) {
            val remote = runCatching { tdLibManager.send(TdApi.GetRemoteFile(cf.remoteFileId, null)) }.getOrNull()
            if (remote != null) file = remote
        }
        if ((file == null || file.id <= 0) && cf.telegramChatId != 0L && cf.telegramMessageId > 0L) {
            val msg = runCatching {
                tdLibManager.send(TdApi.GetMessage(cf.telegramChatId, cf.telegramMessageId))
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

    private fun parseRangeHeader(header: String?, totalLength: Long): LongRange? {
        if (header.isNullOrBlank()) return null
        val cleaned = header.trim()
        if (!cleaned.startsWith("bytes=", ignoreCase = true)) return null
        val spec = cleaned.substringAfter("bytes=").substringBefore(',').trim()
        val parts = spec.split('-', limit = 2)
        if (parts.size != 2) return null

        val startStr = parts[0].trim()
        val endStr = parts[1].trim()

        return if (startStr.isEmpty()) {
            val suffix = endStr.toLongOrNull() ?: return null
            if (suffix <= 0L) return null
            val start = (totalLength - suffix).coerceAtLeast(0L)
            start..(totalLength - 1L)
        } else {
            val start = startStr.toLongOrNull() ?: return null
            val end = if (endStr.isEmpty()) {
                totalLength - 1L
            } else {
                (endStr.toLongOrNull() ?: return null).coerceAtMost(totalLength - 1L)
            }
            if (start < 0L || start > end || start >= totalLength) null else start..end
        }
    }

    private fun resolveMimeType(file: CloudFileEntity): String {
        val rawMime = file.mimeType.trim()
        if (rawMime.startsWith("video/") || rawMime.startsWith("audio/")) {
            return rawMime
        }
        val lower = file.name.lowercase()
        return when {
            lower.endsWith(".mp3") -> "audio/mpeg"
            lower.endsWith(".m4a") -> "audio/mp4"
            lower.endsWith(".aac") -> "audio/aac"
            lower.endsWith(".ogg") || lower.endsWith(".oga") || lower.endsWith(".opus") -> "audio/ogg"
            lower.endsWith(".flac") -> "audio/flac"
            lower.endsWith(".wav") -> "audio/wav"
            lower.endsWith(".mkv") -> "video/x-matroska"
            lower.endsWith(".ts") -> "video/mp2t"
            lower.endsWith(".m3u8") -> "application/x-mpegURL"
            lower.endsWith(".webm") -> "video/webm"
            file.category.equals("AUDIO", ignoreCase = true) -> "audio/mpeg"
            else -> "video/mp4"
        }
    }
}

private class RangeLocalFileInputStream(
    private val file: File,
    startOffset: Long,
    private var remaining: Long,
    private val bytesServed: AtomicLong
) : InputStream() {
    private val raf = RandomAccessFile(file, "r").apply { seek(startOffset) }
    private val single = ByteArray(1)

    override fun read(): Int {
        val n = read(single, 0, 1)
        return if (n == -1) -1 else single[0].toInt() and 0xFF
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (remaining <= 0L) return -1
        val toRead = min(len.toLong(), remaining).toInt()
        val readCount = raf.read(b, off, toRead)
        if (readCount <= 0) return -1
        remaining -= readCount
        bytesServed.addAndGet(readCount.toLong())
        return readCount
    }

    override fun close() {
        runCatching { raf.close() }
    }
}

/**
 * Streaming-optimized TDLib InputStream:
 * - Requests immediate playback chunks with Priority = 32 using a 4 MB window.
 * - Never interrupts an active TDLib download unless the playback cursor exits the window
 *   or stalls with zero progress for 4.5s, and prevents stale superseded sockets from hijacking TDLib.
 */
private class TdLibDynamicChunkInputStream(
    private val tdLibManager: TdLibManager,
    private val fileId: Int,
    initialPath: String?,
    startOffset: Long,
    contentLength: Long,
    private val totalFileSize: Long,
    private val bytesServed: AtomicLong,
    private val myGeneration: Long,
    private val activeGeneration: AtomicLong,
    private val getActiveWindow: () -> Pair<Long, Long>,
    private val updateActiveWindow: (Long, Long, Long) -> Unit
) : InputStream() {

    private var position = startOffset
    private var remaining = contentLength
    private var openedPath: String? = initialPath
    private var raf: RandomAccessFile? = null
    private var lastRequestedWindowEnd = -1L
    private var lastRequestAtMs = 0L
    private val oneByte = ByteArray(1)

    @Volatile
    private var closed = false

    init {
        if (fileId > 0 && remaining > 0L) {
            requestPriorityWindow(position, force = true)
        }
    }

    override fun read(): Int {
        val n = read(oneByte, 0, 1)
        return if (n == -1) -1 else oneByte[0].toInt() and 0xFF
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (closed || remaining <= 0L || len == 0) return -1
        val toRead = min(len.toLong(), remaining).toInt()
        val available = waitForPrefixBytes(position)
        if (available <= 0L) {
            if (closed || remaining <= 0L) return -1
            throw IOException("Timed out waiting for Telegram stream chunk at offset $position")
        }

        val access = ensureRaf() ?: throw IOException("TDLib partial file path unavailable")
        access.seek(position)
        val capped = min(toRead.toLong(), available).toInt()
        val actual = access.read(b, off, capped)
        if (actual <= 0) return -1

        position += actual
        remaining -= actual
        bytesServed.addAndGet(actual.toLong())

        // Proactively advance the 4MB priority window as playback nears the downloaded edge
        if (!closed && remaining > 0L && (available - actual) < PREFETCH_TRIGGER_BYTES) {
            val edgeOffset = position + available - actual
            val (_, windowEnd) = getActiveWindow()
            if (edgeOffset >= windowEnd - PREFETCH_TRIGGER_BYTES) {
                requestPriorityWindow(position + available, force = false)
            }
        }
        return actual
    }

    private fun requestPriorityWindow(cursorOffset: Long, force: Boolean) {
        if (closed || fileId <= 0 || cursorOffset >= totalFileSize) return
        if (myGeneration != activeGeneration.get()) return
        val now = System.currentTimeMillis()
        val (activeStart, activeEnd) = getActiveWindow()
        val insideActiveWindow = cursorOffset in activeStart until activeEnd
        if (!force && insideActiveWindow && cursorOffset < activeEnd - PREFETCH_TRIGGER_BYTES && (now - lastRequestAtMs) < 900L) {
            return
        }
        lastRequestAtMs = now
        val alignedStart = (cursorOffset / CHUNK_SIZE_BYTES) * CHUNK_SIZE_BYTES
        val windowLimit = min(IMMEDIATE_WINDOW_BYTES, totalFileSize - alignedStart).coerceAtLeast(1L)
        val windowEnd = alignedStart + windowLimit
        lastRequestedWindowEnd = windowEnd
        updateActiveWindow(alignedStart, windowEnd, now)

        runBlocking {
            if (!closed && myGeneration == activeGeneration.get()) {
                runCatching {
                    tdLibManager.send(TdApi.DownloadFile(fileId, PRIORITY_URGENT, alignedStart, windowLimit, false))
                }
            }
        }
    }

    private fun waitForPrefixBytes(offset: Long): Long {
        val startedAt = System.currentTimeMillis()
        val deadline = startedAt + CHUNK_WAIT_TIMEOUT_MS
        var lastReRequestAt = startedAt
        while (!closed && System.currentTimeMillis() < deadline) {
            if (offset >= totalFileSize) return -1L

            val file = runBlocking {
                runCatching { tdLibManager.send(TdApi.GetFile(fileId)) }.getOrNull()
            }
            if (file != null) {
                val path = file.local.path
                if (path.isNotBlank()) openedPath = path

                if (file.local.isDownloadingCompleted && path.isNotBlank() && File(path).exists()) {
                    return (File(path).length() - offset).coerceAtLeast(0L)
                }

                val prefix = runBlocking {
                    runCatching {
                        tdLibManager.send(TdApi.GetFileDownloadedPrefixSize(fileId, offset)).size
                    }.getOrDefault(0L)
                }
                if (prefix > 0L && !openedPath.isNullOrBlank() && File(openedPath!!).exists()) {
                    return prefix
                }
                val now = System.currentTimeMillis()
                val (activeStart, activeEnd) = getActiveWindow()
                val isCurrentStream = myGeneration == activeGeneration.get()
                val isOutsideWindow = offset < activeStart || offset >= activeEnd
                val stalledNoProgress = (now - lastReRequestAt > 4_500L)
                if (isCurrentStream && ((!file.local.isDownloadingActive && !file.local.isDownloadingCompleted) ||
                        isOutsideWindow ||
                        stalledNoProgress)
                ) {
                    lastReRequestAt = now
                    requestPriorityWindow(offset, force = true)
                }
            }
            try {
                Thread.sleep(50L)
            } catch (_: InterruptedException) {
                break
            }
        }
        return 0L
    }

    private fun ensureRaf(): RandomAccessFile? {
        raf?.let { return it }
        val p = openedPath ?: runBlocking {
            runCatching { tdLibManager.send(TdApi.GetFile(fileId)).local.path }.getOrNull()
        }
        if (p.isNullOrBlank()) return null
        val f = File(p)
        if (!f.exists()) return null
        return RandomAccessFile(f, "r").also { raf = it }
    }

    override fun close() {
        closed = true
        runCatching { raf?.close() }
        raf = null
    }

    companion object {
        private const val CHUNK_SIZE_BYTES = 524_288L // 512 KB chunks
        private const val IMMEDIATE_WINDOW_BYTES = 4_194_304L // 4 MB immediate window
        private const val PREFETCH_TRIGGER_BYTES = 1_572_864L // 1.5 MB prefetch threshold
        private const val PRIORITY_URGENT = 32
        private const val CHUNK_WAIT_TIMEOUT_MS = 45_000L
    }
}
