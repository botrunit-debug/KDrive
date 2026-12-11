package com.khcloudfile.kdrive.ui.preview

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import com.khcloudfile.kdrive.core.FileCategory
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.telegram.TdLibManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap

enum class AudioRepeatMode {
    OFF,
    ALL,
    ONE
}

data class AudioTrackItem(
    val cloudFile: CloudFileEntity,
    val title: String,
    val artist: String = "",
    val coverPath: String? = null,
    val lyrics: String = "",
    val localUri: Uri? = null,
    val tdFileId: Int = cloudFile.telegramFileId
)

data class AudioPlaybackState(
    val activeFile: CloudFileEntity? = null,
    val activeTrack: AudioTrackItem? = null,
    val queue: List<AudioTrackItem> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isBuffering: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: AudioRepeatMode = AudioRepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val isFullScreenOpen: Boolean = false,
    val errorMessage: String? = null
)

data class QueueRemovalResult<T>(
    val remaining: List<T>,
    val newCurrentIndex: Int,
    val activeRemoved: Boolean
)

internal fun <T> computeQueueAfterRemoval(
    queue: List<T>,
    currentIndex: Int,
    indicesToRemove: Set<Int>
): QueueRemovalResult<T> {
    if (queue.isEmpty() || indicesToRemove.isEmpty()) {
        return QueueRemovalResult(queue, currentIndex, activeRemoved = false)
    }
    val validRemove = indicesToRemove.filter { it in queue.indices }.toSet()
    if (validRemove.isEmpty()) {
        return QueueRemovalResult(queue, currentIndex, activeRemoved = false)
    }
    val remaining = queue.filterIndexed { index, _ -> index !in validRemove }
    if (remaining.isEmpty()) {
        return QueueRemovalResult(emptyList(), -1, activeRemoved = true)
    }
    val activeRemoved = currentIndex in validRemove
    val newIndex = if (activeRemoved) {
        currentIndex.coerceIn(0, remaining.lastIndex)
    } else if (currentIndex in queue.indices) {
        (0 until currentIndex).count { it !in validRemove }
    } else {
        0
    }
    return QueueRemovalResult(remaining, newIndex, activeRemoved)
}

@OptIn(UnstableApi::class)
class AudioPlayerManager(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val streamCloudFiles = ConcurrentHashMap<String, CloudFileEntity>()

    @Volatile
    private var tdLibManagerRef: TdLibManager? = null

    private val routingDataSourceFactory = TdLibVideoDataSource.RoutingFactory(
        fallbackFactory = DefaultDataSource.Factory(
            appContext,
            DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15_000)
                .setReadTimeoutMs(25_000)
        ),
        tdLibManagerProvider = { tdLibManagerRef },
        cloudFileForUri = { uri ->
            val key = uri.lastPathSegment ?: uri.toString()
            streamCloudFiles[key] ?: _state.value.activeFile
        }
    )

    private val player: ExoPlayer = ExoPlayer.Builder(appContext)
        .setMediaSourceFactory(
            DefaultMediaSourceFactory(
                routingDataSourceFactory,
                DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
            )
        )
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    private var tickerJob: Job? = null
    private var loadJob: Job? = null
    private var playbackToken: Long = 0L
    private var activeProxyUrl: String? = null
    private var triedDirectFallbackForCurrentLoad: Boolean = false

    private var resolveTrackUriCallback: (suspend (AudioTrackItem, Boolean) -> Uri?)? = null
    private var releaseProxyUrlCallback: ((String?) -> Unit)? = null

    fun attachTdLibManager(manager: TdLibManager) {
        tdLibManagerRef = manager
    }

    fun registerStreamCloudFile(file: CloudFileEntity) {
        streamCloudFiles[file.id] = file
    }

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (_state.value.activeFile == null) return
                _state.value = _state.value.copy(
                    isPlaying = isPlaying,
                    durationMs = player.duration.coerceAtLeast(0L).takeIf { it > 0L } ?: _state.value.durationMs
                )
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (_state.value.activeFile == null) return
                val curDur = player.duration.coerceAtLeast(0L)
                _state.value = _state.value.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    durationMs = if (curDur > 0L) curDur else _state.value.durationMs,
                    errorMessage = if (playbackState == Player.STATE_READY) null else _state.value.errorMessage
                )
                if (playbackState == Player.STATE_ENDED) {
                    handleTrackEnded()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val cur = _state.value
                if (cur.activeFile == null) return
                val activeTrack = cur.activeTrack
                // Automatic direct-download fallback once if TDLib/proxy stream errored
                if (!triedDirectFallbackForCurrentLoad &&
                    activeTrack != null &&
                    (activeTrack.localUri?.scheme == "http" || activeTrack.localUri?.scheme == "tdlib") &&
                    activeTrack.tdFileId > 0
                ) {
                    triedDirectFallbackForCurrentLoad = true
                    retryCurrentWithDirectDownload(cur, activeTrack)
                    return
                }
                player.playWhenReady = false
                _state.value = cur.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = error.localizedMessage ?: "Audio playback failed"
                )
            }
        })
    }

    fun setTrackUriResolver(
        resolver: suspend (track: AudioTrackItem, forceDirectDownload: Boolean) -> Uri?,
        onReleaseProxyUrl: (String?) -> Unit = {}
    ) {
        resolveTrackUriCallback = resolver
        releaseProxyUrlCallback = onReleaseProxyUrl
    }

    private fun retryCurrentWithDirectDownload(cur: AudioPlaybackState, track: AudioTrackItem) {
        val myToken = ++playbackToken
        loadJob?.cancel()
        releaseActiveProxy()
        _state.value = cur.copy(isPlaying = true, isBuffering = true, errorMessage = null)
        loadJob = scope.launch {
            val directUri = runCatching { resolveTrackUriCallback?.invoke(track, true) }.getOrNull()
            if (!isActive || myToken != playbackToken) return@launch
            if (directUri != null) {
                val updatedTrack = track.copy(localUri = directUri)
                val updatedQueue = _state.value.queue.toMutableList()
                if (cur.currentIndex in updatedQueue.indices) {
                    updatedQueue[cur.currentIndex] = updatedTrack
                }
                _state.value = _state.value.copy(activeTrack = updatedTrack, queue = updatedQueue, errorMessage = null)
                startPlaybackUri(directUri, 0L)
            } else {
                _state.value = _state.value.copy(isPlaying = false, isBuffering = false, errorMessage = "Unable to stream audio")
            }
        }
    }

    fun playFile(cloudFile: CloudFileEntity, localFile: File, openFullScreen: Boolean = false) {
        val track = AudioTrackItem(
            cloudFile = cloudFile,
            title = cloudFile.name.substringBeforeLast("."),
            artist = "KDrive Audio",
            coverPath = cloudFile.thumbnailPath,
            localUri = Uri.fromFile(localFile),
            tdFileId = cloudFile.telegramFileId
        )
        playTrackQueue(listOf(track), 0, openFullScreen = openFullScreen)
    }

    fun playUri(cloudFile: CloudFileEntity, uri: Uri, startPositionMs: Long = 0L, openFullScreen: Boolean = false) {
        val track = AudioTrackItem(
            cloudFile = cloudFile,
            title = cloudFile.name.substringBeforeLast("."),
            artist = "KDrive Audio",
            coverPath = cloudFile.thumbnailPath,
            localUri = uri,
            tdFileId = cloudFile.telegramFileId
        )
        val myToken = ++playbackToken
        loadJob?.cancel()
        releaseActiveProxy()
        triedDirectFallbackForCurrentLoad = false
        _state.value = _state.value.copy(
            activeFile = cloudFile,
            activeTrack = track,
            queue = listOf(track),
            currentIndex = 0,
            isPlaying = true,
            positionMs = startPositionMs,
            durationMs = cloudFile.durationSec * 1000L,
            isBuffering = true,
            isFullScreenOpen = openFullScreen || _state.value.isFullScreenOpen,
            errorMessage = null
        )
        if (myToken == playbackToken) {
            if (uri.scheme == "http") activeProxyUrl = uri.toString()
            startPlaybackUri(uri, startPositionMs)
        }
    }

    fun playTrackQueue(
        tracks: List<AudioTrackItem>,
        startIndex: Int,
        openFullScreen: Boolean = false
    ) {
        if (tracks.isEmpty()) return
        val myToken = ++playbackToken
        loadJob?.cancel()
        releaseActiveProxy()
        triedDirectFallbackForCurrentLoad = false

        tracks.forEach { streamCloudFiles[it.cloudFile.id] = it.cloudFile }

        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        val target = tracks[safeIdx]
        streamCloudFiles[target.cloudFile.id] = target.cloudFile
        _state.value = _state.value.copy(
            activeFile = target.cloudFile,
            activeTrack = target,
            queue = tracks,
            currentIndex = safeIdx,
            isPlaying = true,
            positionMs = 0L,
            durationMs = target.cloudFile.durationSec * 1000L,
            isBuffering = true,
            isFullScreenOpen = openFullScreen || _state.value.isFullScreenOpen,
            errorMessage = null
        )
        player.playWhenReady = false
        player.pause()

        loadJob = scope.launch {
            val cachedUri = target.localUri?.takeIf { uri ->
                when (uri.scheme) {
                    "file" -> uri.path?.let { File(it).exists() && File(it).length() > 0L } == true
                    "content", "http", "https" -> true
                    else -> false // re-resolve Telegram/proxy streams cleanly
                }
            }
            val resolvedUri = cachedUri ?: runCatching {
                resolveTrackUriCallback?.invoke(target, false)
            }.getOrNull()
            if (!isActive || myToken != playbackToken) return@launch

            if (resolvedUri != null) {
                if (resolvedUri.scheme == "http") {
                    activeProxyUrl = resolvedUri.toString()
                }
                val updatedQueue = _state.value.queue.toMutableList()
                val updatedTrack = target.copy(localUri = resolvedUri)
                if (safeIdx in updatedQueue.indices) {
                    updatedQueue[safeIdx] = updatedTrack
                }
                _state.value = _state.value.copy(
                    activeTrack = updatedTrack,
                    queue = updatedQueue,
                    errorMessage = null
                )
                startPlaybackUri(resolvedUri, 0L)
            } else {
                _state.value = _state.value.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "Audio file unavailable"
                )
            }
        }
    }

    fun addTracksToQueue(
        newTracks: List<AudioTrackItem>,
        playAddedIfEmpty: Boolean = true
    ) {
        if (newTracks.isEmpty()) return
        newTracks.forEach { streamCloudFiles[it.cloudFile.id] = it.cloudFile }
        val current = _state.value
        val existingIds = current.queue.map { it.cloudFile.id to it.localUri?.toString() }.toHashSet()
        val uniqueNew = newTracks.filter { (it.cloudFile.id to it.localUri?.toString()) !in existingIds }
        val toAppend = if (uniqueNew.isNotEmpty()) uniqueNew else newTracks
        if (current.queue.isEmpty()) {
            if (playAddedIfEmpty) {
                playTrackQueue(toAppend, 0, openFullScreen = current.isFullScreenOpen)
            } else {
                val first = toAppend.first()
                _state.value = current.copy(
                    queue = toAppend,
                    currentIndex = 0,
                    activeTrack = first,
                    activeFile = first.cloudFile
                )
            }
            return
        }
        val merged = current.queue + toAppend
        _state.value = current.copy(queue = merged)
    }

    fun addLocalUrisToQueue(
        uris: List<Uri>,
        metadataResolver: (Uri) -> Triple<String, Long, String>,
        openFullScreen: Boolean = false
    ) {
        if (uris.isEmpty()) return
        val newTracks = uris.mapIndexed { idx, uri ->
            val (displayName, sizeBytes, mime) = metadataResolver(uri)
            val safeName = displayName.ifBlank { "Track ${idx + 1}.mp3" }
            val syntheticId = "local_${uri.toString().hashCode()}"
            val nowMs = System.currentTimeMillis()
            val entity = CloudFileEntity(
                id = syntheticId,
                telegramChatId = 0L,
                telegramMessageId = 0L,
                telegramFileId = 0,
                name = safeName,
                mimeType = mime.ifBlank { "audio/mpeg" },
                category = FileCategory.AUDIO.name,
                sizeBytes = sizeBytes,
                createdAt = nowMs,
                updatedAt = nowMs,
                localPath = uri.toString()
            )
            AudioTrackItem(
                cloudFile = entity,
                title = safeName.substringBeforeLast('.'),
                artist = "Device Music",
                localUri = uri,
                tdFileId = 0
            )
        }
        if (_state.value.queue.isEmpty()) {
            playTrackQueue(newTracks, 0, openFullScreen = openFullScreen)
        } else {
            addTracksToQueue(newTracks, playAddedIfEmpty = false)
        }
    }

    private fun startPlaybackUri(uri: Uri, startPositionMs: Long) {
        val activeMime = _state.value.activeFile?.mimeType?.takeIf {
            it.startsWith("audio/") || it.startsWith("video/")
        }
        val mediaItem = MediaItem.Builder()
            .setUri(uri)
            .apply {
                if (activeMime != null && uri.scheme != "tdlib") setMimeType(activeMime)
            }
            .build()
        player.setMediaItem(mediaItem)
        player.prepare()
        if (startPositionMs > 0L) {
            player.seekTo(startPositionMs)
        }
        player.playWhenReady = true
        player.play()
        startTicker()
    }

    private fun handleTrackEnded() {
        val current = _state.value
        when (current.repeatMode) {
            AudioRepeatMode.ONE -> {
                player.seekTo(0L)
                player.playWhenReady = true
                player.play()
            }
            AudioRepeatMode.ALL -> {
                if (current.queue.size > 1) {
                    skipNext()
                } else {
                    player.seekTo(0L)
                    player.playWhenReady = true
                    player.play()
                }
            }
            AudioRepeatMode.OFF -> {
                if (current.currentIndex in 0 until current.queue.lastIndex) {
                    skipNext()
                } else {
                    player.playWhenReady = false
                    _state.value = current.copy(isPlaying = false, positionMs = 0L)
                }
            }
        }
    }

    fun skipNext() {
        val current = _state.value
        if (current.queue.isEmpty()) return
        val nextIndex = if (current.shuffleEnabled && current.queue.size > 1) {
            val candidates = current.queue.indices.filter { it != current.currentIndex }
            candidates.random()
        } else {
            val next = current.currentIndex + 1
            if (next < current.queue.size) next else 0
        }
        playTrackQueue(current.queue, nextIndex, openFullScreen = current.isFullScreenOpen)
    }

    fun skipPrevious() {
        val current = _state.value
        if (current.queue.isEmpty()) return
        if (player.currentPosition > 4_000L) {
            seekTo(0L)
            return
        }
        val prevIndex = if (current.currentIndex > 0) current.currentIndex - 1 else current.queue.lastIndex
        playTrackQueue(current.queue, prevIndex, openFullScreen = current.isFullScreenOpen)
    }

    fun removeTracksAtIndices(indicesToRemove: Set<Int>) {
        val current = _state.value
        val result = computeQueueAfterRemoval(current.queue, current.currentIndex, indicesToRemove)
        if (result.remaining.isEmpty()) {
            stopAndClose()
            return
        }
        if (result.activeRemoved) {
            if (current.isPlaying || current.isBuffering) {
                playTrackQueue(result.remaining, result.newCurrentIndex, openFullScreen = current.isFullScreenOpen)
            } else {
                playbackToken++
                loadJob?.cancel()
                loadJob = null
                releaseActiveProxy()
                player.playWhenReady = false
                player.pause()
                player.stop()
                player.clearMediaItems()
                val nextTrack = result.remaining[result.newCurrentIndex]
                _state.value = current.copy(
                    queue = result.remaining,
                    currentIndex = result.newCurrentIndex,
                    activeTrack = nextTrack,
                    activeFile = nextTrack.cloudFile,
                    isPlaying = false,
                    isBuffering = false,
                    positionMs = 0L,
                    durationMs = nextTrack.cloudFile.durationSec * 1000L,
                    errorMessage = null
                )
            }
        } else {
            _state.value = current.copy(
                queue = result.remaining,
                currentIndex = result.newCurrentIndex
            )
        }
    }

    fun clearQueue() {
        stopAndClose()
    }

    fun toggleShuffle() {
        _state.value = _state.value.copy(shuffleEnabled = !_state.value.shuffleEnabled)
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            AudioRepeatMode.OFF -> AudioRepeatMode.ALL
            AudioRepeatMode.ALL -> AudioRepeatMode.ONE
            AudioRepeatMode.ONE -> AudioRepeatMode.OFF
        }
        _state.value = _state.value.copy(repeatMode = next)
    }

    fun cyclePlaybackSpeed() {
        val next = when (_state.value.playbackSpeed) {
            in 0.9f..1.1f -> 1.5f
            in 1.4f..1.6f -> 2.0f
            else -> 1.0f
        }
        player.setPlaybackSpeed(next)
        _state.value = _state.value.copy(playbackSpeed = next)
    }

    fun openFullScreen() {
        if (_state.value.activeFile != null) {
            _state.value = _state.value.copy(isFullScreenOpen = true)
        }
    }

    fun closeFullScreen() {
        _state.value = _state.value.copy(isFullScreenOpen = false)
    }

    fun togglePlayPause() {
        val cur = _state.value
        if (player.isPlaying) {
            player.playWhenReady = false
            player.pause()
            _state.value = cur.copy(isPlaying = false, isBuffering = false)
            return
        }
        when {
            player.playbackState == Player.STATE_ENDED -> {
                player.seekTo(0L)
                player.playWhenReady = true
                player.play()
                _state.value = cur.copy(isPlaying = true, errorMessage = null)
            }
            player.mediaItemCount == 0 || player.playbackState == Player.STATE_IDLE -> {
                if (cur.queue.isNotEmpty() && cur.currentIndex in cur.queue.indices) {
                    val refreshedQueue = cur.queue.mapIndexed { index, item ->
                        if (index == cur.currentIndex && item.localUri?.scheme != "file") {
                            item.copy(localUri = null)
                        } else item
                    }
                    playTrackQueue(refreshedQueue, cur.currentIndex, openFullScreen = cur.isFullScreenOpen)
                } else if (cur.activeTrack != null) {
                    val refreshed = if (cur.activeTrack.localUri?.scheme != "file") {
                        cur.activeTrack.copy(localUri = null)
                    } else cur.activeTrack
                    playTrackQueue(listOf(refreshed), 0, openFullScreen = cur.isFullScreenOpen)
                }
            }
            else -> {
                player.playWhenReady = true
                player.play()
                _state.value = cur.copy(isPlaying = true, errorMessage = null)
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val maxDur = player.duration.coerceAtLeast(_state.value.durationMs).coerceAtLeast(0L)
        player.seekTo(positionMs.coerceIn(0L, maxDur))
        _state.value = _state.value.copy(positionMs = player.currentPosition.coerceAtLeast(0L))
    }

    fun seekBy(deltaMs: Long) {
        seekTo(player.currentPosition + deltaMs)
    }

    fun stopAndClose() {
        playbackToken++
        loadJob?.cancel()
        loadJob = null
        tickerJob?.cancel()
        tickerJob = null
        releaseActiveProxy()
        player.playWhenReady = false
        player.pause()
        player.stop()
        player.clearMediaItems()
        player.setPlaybackSpeed(1.0f)
        _state.value = AudioPlaybackState()
    }

    private fun releaseActiveProxy() {
        val prev = activeProxyUrl
        activeProxyUrl = null
        if (prev != null) {
            runCatching { releaseProxyUrlCallback?.invoke(prev) }
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                val cur = _state.value
                if (cur.activeFile != null) {
                    val dur = player.duration.coerceAtLeast(0L)
                    _state.value = cur.copy(
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        durationMs = if (dur > 0L) dur else cur.durationMs
                    )
                }
                delay(350L)
            }
        }
    }
}
