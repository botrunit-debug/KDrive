package com.khcloudfile.kdrive.ui.preview

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.view.LayoutInflater
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.khcloudfile.kdrive.R
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.data.device.DeviceStorageHelper
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.security.SecureSessionStore
import com.khcloudfile.kdrive.data.stream.Cs3Episode
import com.khcloudfile.kdrive.data.stream.Cs3ServerSource
import com.khcloudfile.kdrive.data.stream.Cs3StreamEngine
import com.khcloudfile.kdrive.data.stream.DecoderMode
import com.khcloudfile.kdrive.data.stream.TdLibLocalProxyServer
import com.khcloudfile.kdrive.data.stream.VideoQualityOption
import com.khcloudfile.kdrive.data.telegram.TdLibManager
import com.khcloudfile.kdrive.data.telegram.TelegramStorageRepository
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.min

private enum class AspectMode(val label: String, val resizeMode: Int) {
    FIT("Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    STRETCH("Stretch", AspectRatioFrameLayout.RESIZE_MODE_FILL),
    CROP("Crop", AspectRatioFrameLayout.RESIZE_MODE_ZOOM)
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun MxVideoPlayerScreen(
    cloudFile: CloudFileEntity,
    allFiles: List<CloudFileEntity>,
    tdLibManager: TdLibManager,
    storageRepository: TelegramStorageRepository,
    deviceStorageHelper: DeviceStorageHelper,
    sessionStore: SecureSessionStore,
    localProxyServer: TdLibLocalProxyServer,
    cs3Engine: Cs3StreamEngine,
    audioPlayerManager: AudioPlayerManager,
    onExplicitDownload: (CloudFileEntity) -> Unit,
    onClose: () -> Unit,
    initialEpisodes: List<Cs3Episode> = emptyList(),
    initialEpisodeIndex: Int = 0,
    initialHeaders: Map<String, String> = emptyMap()
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val kColors = LocalKDriveColors.current

    val shortcutsVisible by sessionStore.playerShortcutsVisible.collectAsStateWithLifecycle()
    val enabledShortcuts by sessionStore.enabledPlayerShortcuts.collectAsStateWithLifecycle()

    // Playlist & Episode state (Telegram video folder or CS3 episodes)
    val initialPlaylist = remember(cloudFile.id, allFiles, initialEpisodes) {
        if (initialEpisodes.isNotEmpty()) {
            initialEpisodes
        } else {
            cs3Engine.buildPlaylistFromFiles(cloudFile, allFiles)
        }
    }
    var episodes by remember(initialPlaylist) { mutableStateOf(initialPlaylist) }
    var activeEpisodeIndex by remember(initialPlaylist, cloudFile.id, initialEpisodeIndex) {
        mutableIntStateOf(
            if (initialEpisodes.isNotEmpty()) {
                initialEpisodeIndex.coerceIn(0, (initialPlaylist.size - 1).coerceAtLeast(0))
            } else {
                initialPlaylist.indexOfFirst { it.cloudFile?.id == cloudFile.id }.coerceAtLeast(0)
            }
        )
    }
    val activeEpisode = episodes.getOrNull(activeEpisodeIndex)
    val activeCloudFile = activeEpisode?.cloudFile ?: cloudFile

    // Network/CS3 override state (when playing CS3 or switching servers without losing playback time)
    var networkStreamUrl by remember(activeEpisode?.id) {
        mutableStateOf(activeEpisode?.networkUrl ?: activeEpisode?.servers?.firstOrNull()?.streamUrl?.takeIf { it.isNotBlank() })
    }
    var networkStreamHeaders by remember(activeEpisode?.id, initialHeaders) {
        mutableStateOf(activeEpisode?.servers?.firstOrNull()?.headers?.ifEmpty { initialHeaders } ?: initialHeaders)
    }
    var networkServers by remember(activeEpisode?.id) {
        mutableStateOf(activeEpisode?.servers.orEmpty())
    }
    var activeServerId by remember(activeEpisode?.id) {
        mutableStateOf(activeEpisode?.servers?.firstOrNull()?.id ?: "tdlib_primary")
    }
    var selectedQuality by remember { mutableStateOf(VideoQualityOption.AUTO) }
    var hasMultipleVideoVariants by remember(activeCloudFile.id) { mutableStateOf(false) }
    var decoderMode by remember { mutableStateOf(DecoderMode.HW) }
    var forceSoftwareFallback by remember(activeCloudFile.id) { mutableStateOf(false) }
    var forceLocalDownloadFallback by remember(activeCloudFile.id) { mutableStateOf(false) }
    val effectiveDecoderMode = if (forceSoftwareFallback) DecoderMode.SW else decoderMode

    // Player HUD & Control state
    var controlsVisible by remember { mutableStateOf(true) }
    var isScreenLocked by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(activeCloudFile.durationSec * 1000L) }
    var bufferedPosMs by remember { mutableLongStateOf(0L) }
    var activeProxyUrl by remember { mutableStateOf<String?>(null) }
    var streamBytesLoaded by remember { mutableLongStateOf(0L) }
    val directStreamBytesAtomic = remember { AtomicLong(0L) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var aspectMode by remember { mutableStateOf(AspectMode.FIT) }
    var isLandscape by remember { mutableStateOf(false) }
    var videoZoomScale by remember { mutableFloatStateOf(1f) }
    var downloadTriggered by remember(activeCloudFile.id) { mutableStateOf(false) }
    var playbackError by remember(activeCloudFile.id) { mutableStateOf<String?>(null) }
    var retryNonce by remember(activeCloudFile.id) { mutableIntStateOf(0) }
    var activeFileIdForCleanup by remember(activeCloudFile.id) { mutableIntStateOf(activeCloudFile.telegramFileId) }
    var preservePositionOnReload by remember { mutableLongStateOf(0L) }

    // Feature toggles
    var nightMode by remember { mutableStateOf(false) }
    var videoDisplayBoost by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var loopEnabled by remember { mutableStateOf(false) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var abPointAMs by remember { mutableStateOf<Long?>(null) }
    var abPointBMs by remember { mutableStateOf<Long?>(null) }
    var eqBoostMb by remember { mutableIntStateOf(0) }
    var sleepTimerMinutesLeft by remember { mutableIntStateOf(0) }
    var bookmarkedPositions by remember(activeCloudFile.id) { mutableStateOf<List<Long>>(emptyList()) }

    // Audio & Subtitle track state
    var audioTracks by remember { mutableStateOf<List<MxTrackItem>>(emptyList()) }
    var audioDisabled by remember { mutableStateOf(false) }
    var useSwAudioDecoder by remember { mutableStateOf(false) }
    var audioSyncSec by remember { mutableFloatStateOf(0f) }
    var stereoMode by remember { mutableStateOf("Stereo") }
    var avSyncEnabled by remember { mutableStateOf(true) }

    var subtitleTracks by remember { mutableStateOf<List<MxTrackItem>>(emptyList()) }
    var subtitleUri by remember { mutableStateOf<Uri?>(null) }
    var subtitleLabel by remember { mutableStateOf<String?>(null) }
    var subtitlesEnabled by remember { mutableStateOf(true) }
    var subtitleScaleSp by remember { mutableFloatStateOf(18f) }
    var subSyncSec by remember { mutableFloatStateOf(0f) }
    var aiTranslateEnabled by remember { mutableStateOf(false) }

    // Dialog / Menu Overlays
    var showThreeDotGrid by remember { mutableStateOf(false) }
    var showShortcutsCustomizer by remember { mutableStateOf(false) }
    var showDecoderDialog by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showServersQualitySheet by remember { mutableStateOf(false) }
    var showPlaylistSheet by remember { mutableStateOf(false) }
    var showNetworkStreamDialog by remember { mutableStateOf(false) }
    var showEqualizerDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showDisplayDialog by remember { mutableStateOf(false) }
    var showMediaInfoDialog by remember { mutableStateOf(false) }
    var showTutorialDialog by remember { mutableStateOf(false) }

    // Gesture HUD state
    var hudText by remember { mutableStateOf<String?>(null) }
    var hudFraction by remember { mutableFloatStateOf(-1f) }
    var hudType by remember { mutableStateOf("") } // BRIGHTNESS, VOLUME, REWIND, FORWARD, SEEK, ASPECT
    var containerSize by remember { mutableStateOf(IntSize(1080, 1920)) }
    var dragSeekPreviewMs by remember { mutableStateOf<Long?>(null) }

    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var currentBrightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it in 0f..1f } ?: 0.55f
        )
    }
    var currentVolumeRatio by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume)
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            subtitleUri = uri
            subtitleLabel = uri.lastPathSegment ?: "External Subtitle"
            subtitlesEnabled = true
        }
    }

    fun showQuickHud(type: String, text: String, fraction: Float = -1f) {
        hudType = type
        hudText = text
        hudFraction = fraction
    }

    fun loadNextEpisode() {
        if (episodes.size <= 1) {
            showQuickHud("ASPECT", "No next episode in playlist")
            return
        }
        val nextIdx = if (shuffleEnabled) {
            ((episodes.indices).filter { it != activeEpisodeIndex }.randomOrNull() ?: 0)
        } else {
            (activeEpisodeIndex + 1) % episodes.size
        }
        preservePositionOnReload = 0L
        activeEpisodeIndex = nextIdx
        val ep = episodes[nextIdx]
        networkStreamUrl = ep.networkUrl
        networkServers = ep.servers
        activeServerId = ep.servers.firstOrNull()?.id ?: "tdlib_primary"
        showQuickHud("FORWARD", "Playing Ep ${ep.episodeNumber}: ${ep.title}")
    }

    BackHandler {
        when {
            showThreeDotGrid -> showThreeDotGrid = false
            showShortcutsCustomizer -> showShortcutsCustomizer = false
            showDecoderDialog -> showDecoderDialog = false
            showAudioSheet -> showAudioSheet = false
            showSubtitleSheet -> showSubtitleSheet = false
            showServersQualitySheet -> showServersQualitySheet = false
            showPlaylistSheet -> showPlaylistSheet = false
            isScreenLocked -> {
                isScreenLocked = false
                controlsVisible = true
            }
            else -> onClose()
        }
    }

    // TrackSelector + Aggressive Retry Policy + Optimized Weak-Network LoadControl
    val trackSelector = remember {
        DefaultTrackSelector(context).apply {
            setParameters(
                buildUponParameters()
                    .setAllowVideoMixedMimeTypeAdaptiveness(true)
                    .setAllowAudioMixedMimeTypeAdaptiveness(true)
                    .setAllowMultipleAdaptiveSelections(true)
                    .setExceedVideoConstraintsIfNecessary(true)
                    .setExceedRendererCapabilitiesIfNecessary(true)
            )
        }
    }

    val exoPlayer = remember(effectiveDecoderMode) {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                10_000, // minBufferMs — smoother continuous buffering
                45_000, // maxBufferMs
                800,    // bufferForPlaybackMs — fast start for low & high quality streams
                1_500   // bufferForPlaybackAfterRebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val extMode = when (effectiveDecoderMode) {
            DecoderMode.HW -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
            DecoderMode.HW_PLUS -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
            DecoderMode.SW -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
        }
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(extMode)

        ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .build()
    }

    // LoudnessEnhancer equalizer audio boost
    var loudnessEnhancer by remember { mutableStateOf<LoudnessEnhancer?>(null) }
    LaunchedEffect(exoPlayer, eqBoostMb) {
        if (eqBoostMb > 0) {
            runCatching {
                val sid = exoPlayer.audioSessionId
                if (sid != C.AUDIO_SESSION_ID_UNSET && sid != 0) {
                    val enhancer = loudnessEnhancer ?: LoudnessEnhancer(sid).also { loudnessEnhancer = it }
                    enhancer.setTargetGain(eqBoostMb)
                    enhancer.enabled = true
                }
            }
        } else {
            runCatching { loudnessEnhancer?.enabled = false }
        }
    }

    // Apply ABR Quality Caps + Audio/Subtitle preferences (always keep original video if single stream)
    LaunchedEffect(selectedQuality, hasMultipleVideoVariants, audioDisabled, subtitlesEnabled) {
        val builder = trackSelector.buildUponParameters()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, audioDisabled)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesEnabled)
            .setExceedVideoConstraintsIfNecessary(true)
            .setExceedRendererCapabilitiesIfNecessary(true)

        if (selectedQuality == VideoQualityOption.AUTO || !hasMultipleVideoVariants) {
            builder.clearVideoSizeConstraints()
            builder.setMaxVideoBitrate(Int.MAX_VALUE)
        } else {
            builder.setMaxVideoSize(Int.MAX_VALUE, selectedQuality.maxHeight)
            builder.setMaxVideoBitrate(selectedQuality.maxBitrate)
        }
        trackSelector.setParameters(builder)
    }

    LaunchedEffect(exoPlayer, loopEnabled) {
        exoPlayer.repeatMode = if (loopEnabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    LaunchedEffect(exoPlayer, isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(exoPlayer, playbackSpeed) {
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
    }

    // Sleep timer countdown
    LaunchedEffect(sleepTimerMinutesLeft) {
        if (sleepTimerMinutesLeft > 0) {
            delay(60_000L)
            sleepTimerMinutesLeft = (sleepTimerMinutesLeft - 1).coerceAtLeast(0)
            if (sleepTimerMinutesLeft == 0) {
                exoPlayer.pause()
                Toast.makeText(context, "Sleep timer finished · Playback paused", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Immersive full-screen bars
    DisposableEffect(isLandscape, controlsVisible) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isLandscape || !controlsVisible) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose { }
    }

    // Load or Reload active stream into ExoPlayer (Local complete file -> TdLibVideoDataSource -> Local Fallback -> Network/CS3 URL)
    LaunchedEffect(
        exoPlayer,
        activeCloudFile.id,
        networkStreamUrl,
        activeServerId,
        subtitleUri,
        retryNonce,
        forceLocalDownloadFallback
    ) {
        playbackError = null
        isBuffering = true
        val resumeAt = preservePositionOnReload.takeIf { it > 0L }
            ?: exoPlayer.currentPosition.takeIf { it > 1_000L }
            ?: 0L
        preservePositionOnReload = 0L

        val retryPolicy: LoadErrorHandlingPolicy = object : DefaultLoadErrorHandlingPolicy(5) {
            override fun getMinimumLoadableRetryCount(dataType: Int): Int = 5
            override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
                val exp = (loadErrorInfo.errorCount - 1).coerceIn(0, 4)
                return min(10_000L, 1_000L shl exp)
            }
        }

        var targetUri: Uri
        var resolvedMime: String?
        var resolvedEntityForStream: CloudFileEntity = activeCloudFile
        val headers = networkStreamHeaders
        directStreamBytesAtomic.set(0L)

        val directNetUrl = networkStreamUrl
        if (!directNetUrl.isNullOrBlank()) {
            targetUri = Uri.parse(directNetUrl)
            resolvedMime = cs3Engine.inferStreamMimeType(directNetUrl)
        } else if (activeCloudFile.localPath?.startsWith("content://", ignoreCase = true) == true) {
            activeProxyUrl?.let { localProxyServer.unregisterStream(it) }
            activeProxyUrl = null
            targetUri = Uri.parse(activeCloudFile.localPath)
            resolvedMime = null
        } else {
            var resolvedEntity = activeCloudFile
            var localComplete: File? = activeCloudFile.localPath?.let(::File)?.takeIf {
                it.exists() && it.length() > 0L &&
                    (activeCloudFile.telegramFileId <= 0 ||
                        activeCloudFile.id.startsWith("transfer_") ||
                        activeCloudFile.sizeBytes <= 0L ||
                        it.length() >= activeCloudFile.sizeBytes)
            }

            if (localComplete == null) {
                val tdFile = runCatching {
                    var f = if (activeCloudFile.telegramFileId > 0) {
                        runCatching { tdLibManager.send(TdApi.GetFile(activeCloudFile.telegramFileId)) }.getOrNull()
                    } else {
                        null
                    }
                    if ((f == null || (!f.local.isDownloadingCompleted && !f.local.canBeDownloaded)) &&
                        activeCloudFile.remoteFileId.isNotBlank() &&
                        !activeCloudFile.remoteFileId.startsWith("http", ignoreCase = true)
                    ) {
                        f = runCatching { tdLibManager.send(TdApi.GetRemoteFile(activeCloudFile.remoteFileId, null)) }
                            .getOrNull() ?: f
                    }
                    if ((f == null || f.id <= 0 || (!f.local.isDownloadingCompleted && !f.local.canBeDownloaded)) &&
                        activeCloudFile.telegramChatId != 0L &&
                        activeCloudFile.telegramMessageId > 0L
                    ) {
                        val msg = runCatching {
                            tdLibManager.send(TdApi.GetMessage(activeCloudFile.telegramChatId, activeCloudFile.telegramMessageId))
                        }.getOrNull()
                        val refreshed = when (val content = msg?.content) {
                            is TdApi.MessageVideo -> content.video.video
                            is TdApi.MessageVideoNote -> content.videoNote.video
                            is TdApi.MessageAnimation -> content.animation.animation
                            is TdApi.MessageDocument -> content.document.document
                            else -> null
                        }
                        if (refreshed != null && refreshed.id > 0) {
                            f = refreshed
                        }
                    }
                    f
                }.getOrNull()

                if (tdFile != null && tdFile.id > 0) {
                    resolvedEntity = activeCloudFile.copy(
                        telegramFileId = tdFile.id,
                        sizeBytes = tdFile.size.takeIf { it > 0L }
                            ?: tdFile.expectedSize.takeIf { it > 0L }
                            ?: activeCloudFile.sizeBytes,
                        localPath = tdFile.local.path.takeIf {
                            tdFile.local.isDownloadingCompleted && it.isNotBlank()
                        } ?: activeCloudFile.localPath
                    )
                    activeFileIdForCleanup = tdFile.id
                    if (tdFile.local.isDownloadingCompleted && tdFile.local.path.isNotBlank()) {
                        val f = File(tdFile.local.path)
                        if (f.exists() && f.length() > 0L) localComplete = f
                    }
                }
            }
            if (localComplete == null && forceLocalDownloadFallback &&
                !activeCloudFile.remoteFileId.startsWith("http", ignoreCase = true)
            ) {
                localComplete = storageRepository.ensureLocalFileForPreview(resolvedEntity).getOrNull()
            }
            resolvedEntityForStream = resolvedEntity

            activeProxyUrl?.let { localProxyServer.unregisterStream(it) }
            activeProxyUrl = null
            if (localComplete != null) {
                targetUri = Uri.fromFile(localComplete)
                resolvedMime = null // Let DefaultExtractorsFactory auto-sniff container header reliably
            } else if (activeCloudFile.remoteFileId.startsWith("http://", ignoreCase = true) ||
                activeCloudFile.remoteFileId.startsWith("https://", ignoreCase = true)
            ) {
                targetUri = Uri.parse(activeCloudFile.remoteFileId)
                resolvedMime = cs3Engine.inferStreamMimeType(activeCloudFile.remoteFileId)
            } else {
                targetUri = Uri.parse("tdlib://stream/${resolvedEntity.id}")
                resolvedMime = null // Let DefaultExtractorsFactory auto-sniff container header reliably
            }
        }

        val itemBuilder = MediaItem.Builder().setUri(targetUri)
        if (resolvedMime == MimeTypes.APPLICATION_M3U8) {
            itemBuilder.setMimeType(resolvedMime)
        }
        if (subtitleUri != null) {
            val subExt = subtitleLabel.orEmpty().lowercase()
            val subMime = when {
                subExt.endsWith(".vtt") -> MimeTypes.TEXT_VTT
                subExt.endsWith(".ass") || subExt.endsWith(".ssa") -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            itemBuilder.setSubtitleConfigurations(
                listOf(
                    MediaItem.SubtitleConfiguration.Builder(subtitleUri!!)
                        .setMimeType(subMime)
                        .setLanguage("en")
                        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                        .build()
                )
            )
        }
        val mediaItem = itemBuilder.build()

        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(25_000)
            .apply {
                if (headers.isNotEmpty()) setDefaultRequestProperties(headers)
            }
        val baseFactory = DefaultDataSource.Factory(context, httpFactory)
        val dataSourceFactory = TdLibVideoDataSource.RoutingFactory(
            fallbackFactory = baseFactory,
            tdLibManagerProvider = { tdLibManager },
            cloudFileForUri = { resolvedEntityForStream },
            onStreamStats = { streamedEnd, _ ->
                directStreamBytesAtomic.updateAndGet { prev -> maxOf(prev, streamedEnd) }
            }
        )

        val mediaSource = if (resolvedMime == MimeTypes.APPLICATION_M3U8 ||
            targetUri.toString().contains(".m3u8", ignoreCase = true)
        ) {
            HlsMediaSource.Factory(dataSourceFactory)
                .setLoadErrorHandlingPolicy(retryPolicy)
                .createMediaSource(mediaItem)
        } else {
            val extractors = DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
            DefaultMediaSourceFactory(dataSourceFactory, extractors)
                .setLoadErrorHandlingPolicy(retryPolicy)
                .createMediaSource(mediaItem)
        }

        exoPlayer.setMediaSource(mediaSource)
        exoPlayer.prepare()
        if (resumeAt > 0L) exoPlayer.seekTo(resumeAt)
        exoPlayer.playWhenReady = true
    }

    // Track extraction & Lifecycle cleanup
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) {
                    playbackError = null
                    isBuffering = false
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING && playbackError == null
                if (exoPlayer.duration > 0L) durationMs = exoPlayer.duration
                if (playbackState == Player.STATE_ENDED && episodes.size > 1 && !loopEnabled) {
                    loadNextEpisode()
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val aTracks = mutableListOf<MxTrackItem>()
                val sTracks = mutableListOf<MxTrackItem>()
                var videoTrackCount = 0
                val videoHeights = mutableSetOf<Int>()
                tracks.groups.forEachIndexed { gIdx, group ->
                    if (group.type == C.TRACK_TYPE_VIDEO) {
                        videoTrackCount += group.length
                        for (i in 0 until group.length) {
                            val h = group.getTrackFormat(i).height
                            if (h > 0) videoHeights.add(h)
                        }
                    } else if (group.type == C.TRACK_TYPE_AUDIO) {
                        for (i in 0 until group.length) {
                            val fmt = group.getTrackFormat(i)
                            val label = buildString {
                                append(fmt.label ?: "Audio track #${aTracks.size + 1}")
                                fmt.language?.let { append(" ($it)") }
                            }
                            aTracks += MxTrackItem(
                                id = "${gIdx}_$i",
                                label = label,
                                selected = group.isTrackSelected(i)
                            )
                        }
                    } else if (group.type == C.TRACK_TYPE_TEXT) {
                        for (i in 0 until group.length) {
                            val fmt = group.getTrackFormat(i)
                            val label = fmt.label ?: fmt.language?.uppercase() ?: "Subtitle #${sTracks.size + 1}"
                            sTracks += MxTrackItem(
                                id = "${gIdx}_$i",
                                label = label,
                                selected = group.isTrackSelected(i)
                            )
                        }
                    }
                }
                hasMultipleVideoVariants = videoHeights.size > 1 || videoTrackCount > 1
                audioTracks = aTracks
                subtitleTracks = sTracks
            }

            override fun onPlayerError(error: PlaybackException) {
                preservePositionOnReload = exoPlayer.currentPosition.coerceAtLeast(0L)
                if (selectedQuality != VideoQualityOption.AUTO) {
                    selectedQuality = VideoQualityOption.AUTO
                    playbackError = null
                    isBuffering = true
                    showQuickHud("ASPECT", "Switching to Auto quality")
                    retryNonce++
                    return
                }
                if (effectiveDecoderMode != DecoderMode.SW && !forceSoftwareFallback) {
                    forceSoftwareFallback = true
                    decoderMode = DecoderMode.SW
                    playbackError = null
                    isBuffering = true
                    showQuickHud("ASPECT", "Switching to SW Decoder")
                    return
                }
                if (networkStreamUrl.isNullOrBlank() && !forceLocalDownloadFallback) {
                    forceLocalDownloadFallback = true
                    playbackError = null
                    isBuffering = true
                    showQuickHud("ASPECT", "Buffering full video locally...")
                    return
                }
                isBuffering = false
                isPlaying = false
                controlsVisible = true
                playbackError = error.localizedMessage ?: "Streaming error (${error.errorCodeName})"
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            exoPlayer.removeListener(listener)
            runCatching { loudnessEnhancer?.release() }
            loudnessEnhancer = null
            exoPlayer.release()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeProxyUrl?.let { localProxyServer.unregisterStream(it) }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { win ->
                val attrs = win.attributes
                attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                win.attributes = attrs
                WindowCompat.getInsetsController(win, view).show(WindowInsetsCompat.Type.systemBars())
            }
            scope.launch {
                storageRepository.cancelStreamIfNoActiveTransfer(activeFileIdForCleanup)
            }
        }
    }

    DisposableEffect(activeFileIdForCleanup) {
        val idToCancel = activeFileIdForCleanup
        onDispose {
            scope.launch {
                storageRepository.cancelStreamIfNoActiveTransfer(idToCancel)
            }
        }
    }

    // Position ticker, A-B Repeat enforcement, and proxy stats
    LaunchedEffect(exoPlayer) {
        while (true) {
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (exoPlayer.duration > 0L) durationMs = exoPlayer.duration
            bufferedPosMs = exoPlayer.bufferedPosition.coerceAtLeast(currentPosMs)
            val directLoaded = directStreamBytesAtomic.get()
            if (directLoaded > 0L) {
                streamBytesLoaded = directLoaded
            } else {
                activeProxyUrl?.let { url ->
                    val served = localProxyServer.getBytesServed(url)
                    if (served > 0L) streamBytesLoaded = served
                }
            }
            val a = abPointAMs
            val b = abPointBMs
            if (a != null && b != null && b > a + 500L && currentPosMs >= b) {
                exoPlayer.seekTo(a)
            }
            delay(300L)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, showThreeDotGrid, showAudioSheet, showSubtitleSheet) {
        val anyMenuOpen = showThreeDotGrid || showAudioSheet || showSubtitleSheet ||
            showDecoderDialog || showShortcutsCustomizer || showServersQualitySheet || showPlaylistSheet
        if (controlsVisible && isPlaying && !isScreenLocked && !anyMenuOpen) {
            delay(4_200L)
            controlsVisible = false
        }
    }

    LaunchedEffect(hudText) {
        if (hudText != null) {
            delay(950L)
            hudText = null
            hudFraction = -1f
            hudType = ""
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { containerSize = it }
            .pointerInput(isScreenLocked) {
                detectTapGestures(
                    onTap = {
                        if (showThreeDotGrid) {
                            showThreeDotGrid = false
                        } else {
                            controlsVisible = !controlsVisible
                        }
                    },
                    onDoubleTap = { offset ->
                        if (isScreenLocked) return@detectTapGestures
                        if (offset.x < containerSize.width / 2f) {
                            val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                            exoPlayer.seekTo(target)
                            showQuickHud("REWIND", "-10s")
                        } else {
                            val cap = if (exoPlayer.duration > 0L) exoPlayer.duration else Long.MAX_VALUE
                            val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(cap)
                            exoPlayer.seekTo(target)
                            showQuickHud("FORWARD", "+10s")
                        }
                    }
                )
            }
            .pointerInput(isScreenLocked) {
                if (isScreenLocked) return@pointerInput
                detectTransformGestures { _, _, zoom, _ ->
                    if (zoom != 1f) {
                        videoZoomScale = (videoZoomScale * zoom).coerceIn(1f, 3f)
                    }
                }
            }
            .pointerInput(isScreenLocked, containerSize) {
                if (isScreenLocked) return@pointerInput
                var horizontalDeltaMs = 0L
                var basePosMs = 0L
                detectHorizontalDragGestures(
                    onDragStart = {
                        horizontalDeltaMs = 0L
                        basePosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    },
                    onDragEnd = {
                        dragSeekPreviewMs?.let { target -> exoPlayer.seekTo(target) }
                        dragSeekPreviewMs = null
                    },
                    onDragCancel = { dragSeekPreviewMs = null },
                    onHorizontalDrag = { _, dragAmount ->
                        val w = containerSize.width.coerceAtLeast(1).toFloat()
                        val total = durationMs.coerceAtLeast(60_000L)
                        val span = min(total, 180_000L)
                        horizontalDeltaMs += ((dragAmount / w) * span).toLong()
                        val target = (basePosMs + horizontalDeltaMs).coerceIn(0L, total)
                        dragSeekPreviewMs = target
                        val secDelta = (target - basePosMs) / 1000L
                        val prefix = if (secDelta >= 0) "+${secDelta}s" else "${secDelta}s"
                        showQuickHud(
                            if (secDelta >= 0) "FORWARD" else "REWIND",
                            "$prefix  (${Formatters.formatVideoTime(target)})"
                        )
                    }
                )
            }
            .pointerInput(isScreenLocked, containerSize, episodes.size) {
                if (isScreenLocked) return@pointerInput
                var bottomSwipeAccum = 0f
                var bottomSwipeStartY = 0f
                detectVerticalDragGestures(
                    onDragStart = { startOffset ->
                        bottomSwipeStartY = startOffset.y
                        bottomSwipeAccum = 0f
                    },
                    onDragEnd = {
                        if (bottomSwipeStartY > containerSize.height * 0.72f && bottomSwipeAccum < -140f && episodes.size > 1) {
                            loadNextEpisode()
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        if (bottomSwipeStartY > containerSize.height * 0.72f) {
                            bottomSwipeAccum += dragAmount
                            return@detectVerticalDragGestures
                        }
                        val h = containerSize.height.coerceAtLeast(1).toFloat()
                        val delta = -dragAmount / (h * 0.65f)
                        if (change.position.x < containerSize.width / 2f) {
                            currentBrightness = (currentBrightness + delta).coerceIn(0.05f, 1f)
                            activity?.window?.let { win ->
                                val attrs = win.attributes
                                attrs.screenBrightness = currentBrightness
                                win.attributes = attrs
                            }
                            showQuickHud("BRIGHTNESS", "Brightness ${(currentBrightness * 100).toInt()}%", currentBrightness)
                        } else {
                            currentVolumeRatio = (currentVolumeRatio + delta).coerceIn(0f, 1f)
                            val newVol = (currentVolumeRatio * maxVolume).toInt().coerceIn(0, maxVolume)
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVol, 0)
                            showQuickHud("VOLUME", "Volume ${(currentVolumeRatio * 100).toInt()}%", currentVolumeRatio)
                        }
                    }
                )
            }
    ) {
        // Video Surface (TextureView inflated from XML)
        AndroidView(
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.kdrive_player_view, null, false) as PlayerView).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = aspectMode.resizeMode
                    subtitleView?.apply {
                        setStyle(
                            CaptionStyleCompat(
                                android.graphics.Color.WHITE,
                                android.graphics.Color.argb(145, 0, 0, 0),
                                android.graphics.Color.TRANSPARENT,
                                CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                                android.graphics.Color.BLACK,
                                null
                            )
                        )
                        setFixedTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, subtitleScaleSp)
                    }
                }
            },
            update = { pv ->
                if (pv.player !== exoPlayer) pv.player = exoPlayer
                pv.resizeMode = aspectMode.resizeMode
                pv.subtitleView?.setFixedTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, subtitleScaleSp)
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = videoZoomScale,
                    scaleY = videoZoomScale
                )
        )

        // Night Mode / Video Display warm dimming tint
        if (nightMode || !videoDisplayBoost) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (nightMode) Color(0x45FF9E3D) else Color(0x28000000)
                    )
            )
        }

        if (isBuffering) {
            CircularProgressIndicator(
                color = MxBlue,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(46.dp)
            )
        }

        if (playbackError != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                shape = RoundedCornerShape(20.dp),
                color = Color(0xEE141820)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Unable to play video",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = playbackError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(
                            onClick = {
                                playbackError = null
                                retryNonce++
                            }
                        ) {
                            Text("Retry", color = MxBlue)
                        }
                        TextButton(
                            onClick = {
                                scope.launch {
                                    storageRepository.ensureLocalFileForPreview(activeCloudFile).onSuccess { f ->
                                        deviceStorageHelper.openWithExternalApp(f, activeCloudFile.mimeType)
                                    }
                                }
                            }
                        ) {
                            Text("External Player", color = Color.White)
                        }
                    }
                }
            }
        }

        // Gesture HUD
        AnimatedVisibility(
            visible = hudText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xCC101116),
                modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = when (hudType) {
                            "BRIGHTNESS" -> Icons.Rounded.BrightnessHigh
                            "VOLUME" -> Icons.Rounded.VolumeUp
                            "REWIND" -> Icons.Rounded.FastRewind
                            "ASPECT" -> Icons.Rounded.AspectRatio
                            else -> Icons.Rounded.FastForward
                        },
                        contentDescription = null,
                        tint = MxBlue,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = hudText.orEmpty(), color = Color.White, style = MaterialTheme.typography.titleSmall)
                    if (hudFraction in 0f..1f) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { hudFraction },
                            modifier = Modifier
                                .width(110.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = MxBlue,
                            trackColor = Color.White.copy(alpha = 0.25f)
                        )
                    }
                }
            }
        }

        // Screen Lock Floating Button
        AnimatedVisibility(
            visible = isScreenLocked && controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 20.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xBB101116),
                modifier = Modifier
                    .size(52.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                    .clickable {
                        isScreenLocked = false
                        controlsVisible = true
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Unlock player", tint = MxBlue)
                }
            }
        }

        // MX Player Pro Controls Overlay
        AnimatedVisibility(
            visible = controlsVisible && !isScreenLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Bar + Floating Shortcuts Row
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(listOf(Color(0xDD000000), Color.Transparent))
                        )
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onClose, modifier = Modifier.testTag("mx_player_back")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeEpisode?.title ?: activeCloudFile.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.basicMarquee()
                            )
                            val subInfo = buildString {
                                if (episodes.size > 1) append("Ep ${activeEpisode?.episodeNumber ?: 1}/${episodes.size} · ")
                                if (streamBytesLoaded > 0L) {
                                    append("${Formatters.formatBytes(streamBytesLoaded)} streamed")
                                } else {
                                    append(Formatters.formatBytes(activeCloudFile.sizeBytes))
                                }
                                if (selectedQuality != VideoQualityOption.AUTO) append(" · ${selectedQuality.label}")
                            }
                            Text(
                                text = subInfo,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Audio Track Icon (♪)
                        IconButton(
                            onClick = { showAudioSheet = true },
                            modifier = Modifier.testTag("mx_top_audio_btn")
                        ) {
                            Icon(
                                Icons.Rounded.MusicNote,
                                contentDescription = "Audio track",
                                tint = if (audioDisabled) Color.White.copy(alpha = 0.45f) else Color.White
                            )
                        }

                        // Subtitle Icon (CC)
                        IconButton(
                            onClick = { showSubtitleSheet = true },
                            modifier = Modifier.testTag("mx_top_subtitle_btn")
                        ) {
                            Icon(
                                Icons.Rounded.ClosedCaption,
                                contentDescription = "Subtitles",
                                tint = if (subtitleUri != null || subtitlesEnabled) MxBlue else Color.White
                            )
                        }

                        // Decoder Mode Badge (HW / HW+ / SW)
                        TextButton(
                            onClick = { showDecoderDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.testTag("mx_top_decoder_btn")
                        ) {
                            Text(
                                text = decoderMode.badge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }

                        // Download Video / Audio Icon
                        IconButton(
                            onClick = {
                                val activeUrl = networkStreamUrl?.takeIf { it.isNotBlank() }
                                    ?: activeEpisode?.networkUrl?.takeIf { it.isNotBlank() }
                                    ?: activeCloudFile.remoteFileId
                                val targetFile = if (activeUrl.startsWith("http://", ignoreCase = true) ||
                                    activeUrl.startsWith("https://", ignoreCase = true)
                                ) {
                                    val baseTitle = activeEpisode?.title?.takeIf { it.isNotBlank() }
                                        ?: activeCloudFile.name
                                    val cleanTitle = baseTitle
                                        .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                                        .replace(Regex("\\s+"), " ")
                                        .trim()
                                        .take(120)
                                        .ifBlank { "watch_media" }
                                    val urlExt = activeUrl
                                        .substringBefore('?')
                                        .substringBefore('#')
                                        .substringAfterLast('.', "")
                                        .lowercase()
                                    val knownExts = setOf(
                                        "mp4", "mkv", "webm", "mov", "avi", "m4v", "ts",
                                        "mp3", "m4a", "ogg", "flac", "aac", "wav", "opus",
                                        "m3u8", "pdf", "zip"
                                    )
                                    val existingExt = activeCloudFile.name.substringAfterLast('.', "").lowercase()
                                    val finalExt = when {
                                        urlExt in knownExts -> urlExt
                                        existingExt in knownExts -> existingExt
                                        else -> "mp4"
                                    }
                                    val resolvedName = if (cleanTitle.endsWith(".$finalExt", ignoreCase = true)) {
                                        cleanTitle
                                    } else {
                                        "$cleanTitle.$finalExt"
                                    }
                                    val inferredMime = if (finalExt == "m3u8") {
                                        "application/x-mpegURL"
                                    } else {
                                        Formatters.guessMimeType(resolvedName, activeCloudFile.mimeType)
                                    }
                                    activeCloudFile.copy(
                                        name = resolvedName,
                                        mimeType = inferredMime,
                                        remoteFileId = activeUrl
                                    )
                                } else {
                                    activeCloudFile
                                }
                                downloadTriggered = true
                                onExplicitDownload(targetFile)
                            },
                            modifier = Modifier.testTag("mx_player_download_top")
                        ) {
                            Icon(
                                imageVector = if (downloadTriggered) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                contentDescription = "Save video",
                                tint = if (downloadTriggered) kColors.onlineGreen else Color.White
                            )
                        }

                        // 3-Dot Grid Menu
                        IconButton(
                            onClick = { showThreeDotGrid = true },
                            modifier = Modifier.testTag("mx_top_more_btn")
                        ) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Player menu", tint = Color.White)
                        }
                    }

                    // Top Floating Shortcuts Bar (Scrollable Circular MX Pro Shortcuts)
                    if (shortcutsVisible) {
                        val activeShortcutItems = remember(enabledShortcuts) {
                            MxShortcutId.entries.filter { it.key in enabledShortcuts }
                        }
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Sliders Settings icon
                            item(key = "shortcut_settings") {
                                MxCircularShortcutButton(
                                    icon = Icons.Rounded.Tune,
                                    label = "Settings",
                                    isActive = false,
                                    onClick = { showDisplayDialog = true },
                                    tag = "mx_sc_settings"
                                )
                            }

                            items(activeShortcutItems, key = { it.key }) { item ->
                                val isActive = when (item) {
                                    MxShortcutId.NIGHT_MODE -> nightMode
                                    MxShortcutId.SHUFFLE -> shuffleEnabled
                                    MxShortcutId.LOOP -> loopEnabled
                                    MxShortcutId.MUTE -> isMuted
                                    MxShortcutId.SLEEP_TIMER -> sleepTimerMinutesLeft > 0
                                    MxShortcutId.AB_REPEAT -> abPointAMs != null
                                    MxShortcutId.EQUALIZER -> eqBoostMb > 0
                                    MxShortcutId.SPEED -> playbackSpeed != 1.0f
                                    MxShortcutId.SERVERS -> networkServers.size > 1
                                    MxShortcutId.QUALITY -> selectedQuality != VideoQualityOption.AUTO
                                    else -> false
                                }
                                val displayLabel = if (item == MxShortcutId.SPEED) {
                                    "${playbackSpeed}X"
                                } else if (item == MxShortcutId.AB_REPEAT && abPointAMs != null) {
                                    if (abPointBMs == null) "Set B" else "A-B On"
                                } else {
                                    item.label
                                }

                                MxCircularShortcutButton(
                                    icon = item.icon,
                                    label = displayLabel,
                                    isActive = isActive,
                                    onClick = {
                                        when (item) {
                                            MxShortcutId.NIGHT_MODE -> nightMode = !nightMode
                                            MxShortcutId.SHUFFLE -> shuffleEnabled = !shuffleEnabled
                                            MxShortcutId.LOOP -> loopEnabled = !loopEnabled
                                            MxShortcutId.MUTE -> isMuted = !isMuted
                                            MxShortcutId.SLEEP_TIMER -> showSleepTimerDialog = true
                                            MxShortcutId.AB_REPEAT -> {
                                                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                                                when {
                                                    abPointAMs == null -> {
                                                        abPointAMs = pos
                                                        showQuickHud("FORWARD", "Point A set: ${Formatters.formatVideoTime(pos)}")
                                                    }
                                                    abPointBMs == null && pos > abPointAMs!! -> {
                                                        abPointBMs = pos
                                                        showQuickHud("FORWARD", "A-B Repeat Active")
                                                    }
                                                    else -> {
                                                        abPointAMs = null
                                                        abPointBMs = null
                                                        showQuickHud("REWIND", "A-B Repeat Cleared")
                                                    }
                                                }
                                            }
                                            MxShortcutId.EQUALIZER -> showEqualizerDialog = true
                                            MxShortcutId.SPEED -> {
                                                val steps = listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f)
                                                val next = steps[(steps.indexOf(playbackSpeed) + 1) % steps.size]
                                                playbackSpeed = next
                                                exoPlayer.playbackParameters = PlaybackParameters(next)
                                            }
                                            MxShortcutId.CUSTOMISE_ITEMS -> showShortcutsCustomizer = true
                                            MxShortcutId.BACKGROUND_PLAY -> {
                                                val bgUri = when {
                                                    !networkStreamUrl.isNullOrBlank() -> Uri.parse(networkStreamUrl)
                                                    !activeProxyUrl.isNullOrBlank() -> Uri.parse(activeProxyUrl)
                                                    !activeCloudFile.localPath.isNullOrBlank() ->
                                                        Uri.fromFile(File(activeCloudFile.localPath))
                                                    else -> null
                                                }
                                                if (bgUri != null) {
                                                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                                                    activeProxyUrl = null // Keep proxy alive for AudioPlayerManager
                                                    audioPlayerManager.playUri(activeCloudFile, bgUri, pos)
                                                    onClose()
                                                } else {
                                                    Toast.makeText(context, "Buffering audio for background...", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            MxShortcutId.SCREEN_ROTATION -> {
                                                isLandscape = !isLandscape
                                                activity?.requestedOrientation = if (isLandscape) {
                                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                                } else {
                                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                                }
                                            }
                                            MxShortcutId.SERVERS, MxShortcutId.QUALITY -> showServersQualitySheet = true
                                        }
                                    },
                                    tag = "mx_sc_${item.key.lowercase()}"
                                )
                            }

                            if (episodes.size > 1) {
                                item(key = "shortcut_next_ep") {
                                    MxCircularShortcutButton(
                                        icon = Icons.Rounded.SkipNext,
                                        label = "Next Ep",
                                        isActive = false,
                                        onClick = { loadNextEpisode() },
                                        tag = "mx_sc_next_ep"
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Controls (MX Blue Seekbar + Action Row)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color(0xE0000000)))
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    val effectivePosMs = dragSeekPreviewMs ?: currentPosMs
                    val safeDuration = durationMs.coerceAtLeast(1L).toFloat()
                    val bufferFraction = (bufferedPosMs.toFloat() / safeDuration).coerceIn(0f, 1f)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = Formatters.formatVideoTime(effectivePosMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.24f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(bufferFraction)
                                        .fillMaxHeight()
                                        .background(Color.White.copy(alpha = 0.55f))
                                )
                            }
                            Slider(
                                value = (effectivePosMs.toFloat() / safeDuration).coerceIn(0f, 1f),
                                onValueChange = { frac ->
                                    exoPlayer.seekTo((frac * safeDuration).toLong())
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = MxBlue,
                                    activeTrackColor = MxBlue,
                                    inactiveTrackColor = Color.Transparent
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = Formatters.formatVideoTime(durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }

                    // Bottom Action Row: Lock, Rewind 10s, Play/Pause, Forward 10s, Aspect Ratio, PiP
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { isScreenLocked = true },
                            modifier = Modifier.testTag("mx_lock_btn")
                        ) {
                            Icon(Icons.Rounded.LockOpen, contentDescription = "Lock screen", tint = Color.White)
                        }

                        IconButton(
                            onClick = {
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            },
                            modifier = Modifier.testTag("mx_rewind_10_btn")
                        ) {
                            Icon(Icons.Rounded.Replay10, contentDescription = "Rewind 10 seconds", tint = Color.White)
                        }

                        IconButton(
                            onClick = {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            },
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("mx_play_pause_btn")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                val cap = if (exoPlayer.duration > 0L) exoPlayer.duration else Long.MAX_VALUE
                                exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(cap))
                            },
                            modifier = Modifier.testTag("mx_forward_10_btn")
                        ) {
                            Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10 seconds", tint = Color.White)
                        }

                        IconButton(
                            onClick = {
                                val entries = AspectMode.entries
                                aspectMode = entries[(aspectMode.ordinal + 1) % entries.size]
                                videoZoomScale = 1f
                                showQuickHud("ASPECT", "Aspect: ${aspectMode.label}")
                            },
                            modifier = Modifier.testTag("mx_aspect_btn")
                        ) {
                            Icon(Icons.Rounded.AspectRatio, contentDescription = "Screen aspect ratio", tint = Color.White)
                        }

                        IconButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                                    runCatching {
                                        val params = PictureInPictureParams.Builder()
                                            .setAspectRatio(Rational(16, 9))
                                            .build()
                                        activity.enterPictureInPictureMode(params)
                                    }.onFailure {
                                        Toast.makeText(context, "PiP unavailable on this device", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.testTag("mx_pip_btn")
                        ) {
                            Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "Picture in picture", tint = Color.White)
                        }
                    }
                }
            }
        }

        // Menus & Dialogs
        if (showThreeDotGrid) {
            MxThreeDotGridOverlay(
                videoDisplayEnabled = videoDisplayBoost,
                shortcutsEnabled = shortcutsVisible,
                onToggleVideoDisplay = { videoDisplayBoost = it },
                onToggleShortcuts = { sessionStore.setPlayerShortcutsVisible(it) },
                onAction = { action ->
                    showThreeDotGrid = false
                    when (action) {
                        MxThreeDotAction.ASPECT_RATIO -> {
                            val entries = AspectMode.entries
                            aspectMode = entries[(aspectMode.ordinal + 1) % entries.size]
                            showQuickHud("ASPECT", "Aspect: ${aspectMode.label}")
                        }
                        MxThreeDotAction.DISPLAY_SETTINGS -> showDisplayDialog = true
                        MxThreeDotAction.PLAYLISTS -> showPlaylistSheet = true
                        MxThreeDotAction.NETWORK_STREAM -> showNetworkStreamDialog = true
                        MxThreeDotAction.INFORMATION -> showMediaInfoDialog = true
                        MxThreeDotAction.SHARE -> {
                            scope.launch {
                                val cached = activeCloudFile.localPath?.let(::File)?.takeIf { it.exists() }
                                if (cached != null) {
                                    deviceStorageHelper.shareFiles(listOf(cached to activeCloudFile.mimeType))
                                } else {
                                    storageRepository.ensureLocalFileForPreview(activeCloudFile).onSuccess { f ->
                                        deviceStorageHelper.shareFiles(listOf(f to activeCloudFile.mimeType))
                                    }
                                }
                            }
                        }
                        MxThreeDotAction.CUT -> {
                            Toast.makeText(context, "Clip bookmark marked at ${Formatters.formatVideoTime(currentPosMs)}", Toast.LENGTH_SHORT).show()
                        }
                        MxThreeDotAction.BOOKMARK -> {
                            bookmarkedPositions = (bookmarkedPositions + currentPosMs).distinct()
                            Toast.makeText(context, "Bookmarked ${Formatters.formatVideoTime(currentPosMs)}", Toast.LENGTH_SHORT).show()
                        }
                        MxThreeDotAction.TUTORIAL -> showTutorialDialog = true
                        MxThreeDotAction.MORE -> showShortcutsCustomizer = true
                    }
                },
                onDismiss = { showThreeDotGrid = false }
            )
        }

        if (showShortcutsCustomizer) {
            MxShortcutsCustomizerDialog(
                enabledShortcuts = enabledShortcuts,
                onToggleShortcut = { key, enabled -> sessionStore.setPlayerShortcutEnabled(key, enabled) },
                onDismiss = { showShortcutsCustomizer = false }
            )
        }

        if (showDecoderDialog) {
            MxDecoderDialog(
                selectedMode = decoderMode,
                onSelectMode = {
                    decoderMode = it
                    showQuickHud("ASPECT", "Using ${it.label}")
                },
                onDismiss = { showDecoderDialog = false }
            )
        }

        if (showAudioSheet) {
            MxAudioTrackSheet(
                tracks = audioTracks,
                isAudioDisabled = audioDisabled,
                useSwAudioDecoder = useSwAudioDecoder,
                audioSyncSec = audioSyncSec,
                stereoMode = stereoMode,
                avSyncEnabled = avSyncEnabled,
                onSelectTrack = { tid ->
                    audioDisabled = false
                    val parts = tid.split('_')
                    val gIdx = parts.getOrNull(0)?.toIntOrNull()
                    val tIdx = parts.getOrNull(1)?.toIntOrNull()
                    if (gIdx != null && tIdx != null) {
                        val group = exoPlayer.currentTracks.groups.getOrNull(gIdx)
                        if (group != null) {
                            trackSelector.setParameters(
                                trackSelector.buildUponParameters()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, tIdx))
                            )
                        }
                    }
                    showAudioSheet = false
                },
                onDisableAudio = {
                    audioDisabled = true
                    showAudioSheet = false
                },
                onToggleSwAudio = {
                    useSwAudioDecoder = it
                    if (it && eqBoostMb == 0) eqBoostMb = 450
                },
                onOpenExternalAudio = {
                    Toast.makeText(context, "Select an external audio track or play with subtitle file", Toast.LENGTH_SHORT).show()
                },
                onCycleStereoMode = {
                    val modes = listOf("Stereo", "Mono", "Left", "Right")
                    stereoMode = modes[(modes.indexOf(stereoMode) + 1) % modes.size]
                },
                onChangeSync = { audioSyncSec = it },
                onToggleAvSync = { avSyncEnabled = it },
                onDismiss = { showAudioSheet = false }
            )
        }

        if (showSubtitleSheet) {
            MxSubtitleSheet(
                tracks = subtitleTracks,
                externalSubLabel = subtitleLabel,
                subtitlesEnabled = subtitlesEnabled,
                subtitleScaleSp = subtitleScaleSp,
                subSyncSec = subSyncSec,
                aiTranslateEnabled = aiTranslateEnabled,
                onSelectTrack = { tid ->
                    subtitlesEnabled = true
                    val parts = tid.split('_')
                    val gIdx = parts.getOrNull(0)?.toIntOrNull()
                    val tIdx = parts.getOrNull(1)?.toIntOrNull()
                    if (gIdx != null && tIdx != null) {
                        val group = exoPlayer.currentTracks.groups.getOrNull(gIdx)
                        if (group != null) {
                            trackSelector.setParameters(
                                trackSelector.buildUponParameters()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, tIdx))
                            )
                        }
                    }
                    showSubtitleSheet = false
                },
                onToggleEnabled = { subtitlesEnabled = it },
                onOpenLocalSubtitle = {
                    showSubtitleSheet = false
                    subtitlePicker.launch(arrayOf("*/*"))
                },
                onClearExternalSubtitle = {
                    subtitleUri = null
                    subtitleLabel = null
                },
                onToggleAiTranslate = { aiTranslateEnabled = !aiTranslateEnabled },
                onChangeSync = { subSyncSec = it },
                onChangeFontSize = { subtitleScaleSp = it },
                onDismiss = { showSubtitleSheet = false }
            )
        }

        if (showServersQualitySheet) {
            val serverChoices = networkServers.ifEmpty {
                listOf(
                    Cs3ServerSource(
                        id = "tdlib_primary",
                        name = "Telegram Cloud Proxy (512KB)",
                        streamUrl = activeProxyUrl.orEmpty(),
                        quality = "Original"
                    )
                )
            }
            MxServersAndQualitySheet(
                servers = serverChoices,
                activeServerId = activeServerId,
                selectedQuality = selectedQuality,
                onSelectServer = { srv ->
                    preservePositionOnReload = exoPlayer.currentPosition.coerceAtLeast(0L)
                    activeServerId = srv.id
                    if (srv.streamUrl.isNotBlank() && srv.id != "tdlib_primary") {
                        networkStreamUrl = srv.streamUrl
                        networkStreamHeaders = srv.headers
                    }
                    showQuickHud("FORWARD", "Switched to ${srv.name}")
                },
                onSelectQuality = { q ->
                    selectedQuality = q
                    showQuickHud("ASPECT", "Quality: ${q.label}")
                },
                onDismiss = { showServersQualitySheet = false }
            )
        }

        if (showPlaylistSheet) {
            MxPlaylistSheet(
                episodes = episodes,
                activeIndex = activeEpisodeIndex,
                onSelectEpisode = { idx ->
                    preservePositionOnReload = 0L
                    activeEpisodeIndex = idx
                    val ep = episodes[idx]
                    networkStreamUrl = ep.networkUrl
                    networkServers = ep.servers
                    activeServerId = ep.servers.firstOrNull()?.id ?: "tdlib_primary"
                },
                onDismiss = { showPlaylistSheet = false }
            )
        }

        if (showNetworkStreamDialog) {
            MxNetworkStreamDialog(
                initialUrl = networkStreamUrl.orEmpty(),
                onDismiss = { showNetworkStreamDialog = false },
                onPlayStream = { rawUrl ->
                    showNetworkStreamDialog = false
                    scope.launch {
                        showQuickHud("FORWARD", "Resolving CS3 / stream...")
                        cs3Engine.resolveNetworkOrCs3Url(rawUrl)
                            .onSuccess { resolved ->
                                val ep = Cs3Episode(
                                    id = "net_${System.currentTimeMillis()}",
                                    title = resolved.episodeTitle,
                                    episodeNumber = episodes.size + 1,
                                    networkUrl = resolved.activeUrl,
                                    servers = resolved.servers
                                )
                                episodes = episodes + ep
                                activeEpisodeIndex = episodes.lastIndex
                                networkServers = resolved.servers
                                activeServerId = resolved.servers.firstOrNull()?.id ?: "direct_1"
                                networkStreamHeaders = resolved.headers
                                preservePositionOnReload = 0L
                                networkStreamUrl = resolved.activeUrl
                            }
                            .onFailure { err ->
                                Toast.makeText(context, err.message ?: "Stream failed", Toast.LENGTH_SHORT).show()
                            }
                    }
                }
            )
        }

        if (showEqualizerDialog) {
            MxEqualizerSheet(
                boostMb = eqBoostMb,
                onBoostChange = { eqBoostMb = it },
                onDismiss = { showEqualizerDialog = false }
            )
        }

        if (showSleepTimerDialog) {
            MxSleepTimerDialog(
                activeMinutesLeft = sleepTimerMinutesLeft,
                onSelectMinutes = { sleepTimerMinutesLeft = it },
                onDismiss = { showSleepTimerDialog = false }
            )
        }

        if (showDisplayDialog) {
            MxDisplaySettingsDialog(
                brightness = currentBrightness,
                nightMode = nightMode,
                playbackSpeed = playbackSpeed,
                onBrightnessChange = { b ->
                    currentBrightness = b
                    activity?.window?.let { win ->
                        val attrs = win.attributes
                        attrs.screenBrightness = b
                        win.attributes = attrs
                    }
                },
                onToggleNightMode = { nightMode = it },
                onSpeedChange = { spd ->
                    playbackSpeed = spd
                    exoPlayer.playbackParameters = PlaybackParameters(spd)
                },
                onDismiss = { showDisplayDialog = false }
            )
        }

        if (showMediaInfoDialog) {
            MxMediaInfoDialog(
                cloudFile = activeCloudFile,
                decoderMode = decoderMode,
                quality = selectedQuality,
                streamedBytes = streamBytesLoaded,
                proxyUrl = activeProxyUrl,
                onDismiss = { showMediaInfoDialog = false }
            )
        }

        if (showTutorialDialog) {
            MxTutorialDialog(onDismiss = { showTutorialDialog = false })
        }
    }
}

@Composable
private fun MxCircularShortcutButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .testTag(tag)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (isActive) MxBlue.copy(alpha = 0.28f) else Color(0xAA242936))
                .border(
                    width = 1.dp,
                    color = if (isActive) MxBlue else Color.White.copy(alpha = 0.16f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) MxBlue else Color.White,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = if (isActive) MxBlue else Color.White.copy(alpha = 0.85f),
            fontSize = 10.sp,
            maxLines = 1
        )
    }
}
