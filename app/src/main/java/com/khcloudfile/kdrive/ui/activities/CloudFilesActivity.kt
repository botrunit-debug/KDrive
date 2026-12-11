package com.khcloudfile.kdrive.ui.activities

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.khcloudfile.kdrive.KDriveApplication
import com.khcloudfile.kdrive.KDriveViewModelFactory
import com.khcloudfile.kdrive.core.FileCategory
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.ui.files.FilesScreen
import com.khcloudfile.kdrive.ui.files.FilesViewModel
import com.khcloudfile.kdrive.ui.preview.AudioTrackItem
import com.khcloudfile.kdrive.ui.preview.FullScreenMusicPlayerOverlay
import com.khcloudfile.kdrive.ui.preview.MiniAudioPlayerBar
import com.khcloudfile.kdrive.ui.preview.PreviewHostScreen
import com.khcloudfile.kdrive.ui.theme.KDriveTheme
import java.io.File

class CloudFilesActivity : FragmentActivity() {

    private val container by lazy { (application as KDriveApplication).container }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val folderId = intent.getStringExtra(EXTRA_FOLDER_ID)
        val initialFilter = intent.getStringExtra(EXTRA_INITIAL_FILTER)
        val factory = KDriveViewModelFactory(container)

        setContent {
            val themeMode by container.sessionStore.themeMode.collectAsStateWithLifecycle()
            val amoledBlack by container.sessionStore.amoledBlack.collectAsStateWithLifecycle()
            val appLanguage by container.sessionStore.appLanguage.collectAsStateWithLifecycle()
            val fontSizeOption by container.sessionStore.fontSizeOption.collectAsStateWithLifecycle()

            val filesViewModel: FilesViewModel = viewModel(factory = factory)
            val filesState by filesViewModel.uiState.collectAsStateWithLifecycle()
            val audioState by container.audioPlayerManager.state.collectAsStateWithLifecycle()
            val allCloudFiles by container.storageRepository.allFiles.collectAsStateWithLifecycle(emptyList())
            val availableCloudAudio = remember(allCloudFiles) {
                allCloudFiles.filter {
                    it.category == FileCategory.AUDIO.name || it.mimeType.startsWith("audio/", ignoreCase = true)
                }
            }

            var previewFile by remember { mutableStateOf<CloudFileEntity?>(null) }
            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(folderId, initialFilter) {
                filesViewModel.applyRouteArgs(folderId, initialFilter)
            }

            LaunchedEffect(filesState.statusBanner) {
                filesState.statusBanner?.let { msg ->
                    snackbarHostState.showSnackbar(msg)
                    filesViewModel.clearBanner()
                }
            }

            BackHandler {
                if (previewFile != null) {
                    previewFile = null
                } else if (audioState.isFullScreenOpen) {
                    container.audioPlayerManager.closeFullScreen()
                } else {
                    finishWithTransition()
                }
            }

            KDriveTheme(
                themeMode = themeMode,
                amoledBlack = amoledBlack,
                appLanguage = appLanguage,
                fontSizeOption = fontSizeOption
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        bottomBar = {
                            MiniAudioPlayerBar(
                                state = audioState,
                                onOpenFullScreen = { container.audioPlayerManager.openFullScreen() },
                                onTogglePlayPause = { container.audioPlayerManager.togglePlayPause() },
                                onSeekBack = { container.audioPlayerManager.seekBy(-15_000L) },
                                onSeekForward = { container.audioPlayerManager.seekBy(15_000L) },
                                onClose = { container.audioPlayerManager.stopAndClose() }
                            )
                        }
                    ) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .padding(innerPadding)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { finishWithTransition() },
                                    modifier = Modifier.testTag("cloud_files_back_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = filesState.currentFolderName ?: "Cloud Files",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }

                            FilesScreen(
                                uiState = filesState,
                                onOpenFolder = filesViewModel::openFolder,
                                onSearchQueryChange = filesViewModel::setSearchQuery,
                                onTypeFilterChange = filesViewModel::setTypeFilter,
                                onDateFilterChange = filesViewModel::setDateFilter,
                                onSortChange = filesViewModel::setSort,
                                onToggleViewMode = filesViewModel::toggleViewMode,
                                onToggleSelection = filesViewModel::toggleSelection,
                                onSelectAll = { filesViewModel.selectAll(filesState.files) },
                                onClearSelection = filesViewModel::clearSelection,
                                onSyncNow = filesViewModel::syncNow,
                                onUploadUris = filesViewModel::uploadFiles,
                                onDownloadFiles = filesViewModel::downloadFiles,
                                onCreateFolder = filesViewModel::createFolder,
                                onRenameFolder = filesViewModel::renameFolder,
                                onDeleteFolder = filesViewModel::deleteFolder,
                                onRenameFile = filesViewModel::renameFile,
                                onMoveFiles = filesViewModel::moveFiles,
                                onCopyFile = filesViewModel::copyFile,
                                onSetStarred = filesViewModel::setStarred,
                                onTogglePinned = filesViewModel::togglePinned,
                                onToggleHideFromRecent = filesViewModel::toggleHideFromRecent,
                                onMoveToSecret = filesViewModel::moveToSecretFolder,
                                onDeleteFiles = filesViewModel::deleteFiles,
                                onShareFiles = filesViewModel::shareFiles,
                                onPreviewFile = { file -> previewFile = file },
                                onAddToMusicQueue = { file ->
                                    val localUri = file.localPath?.takeIf { it.isNotBlank() }
                                        ?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
                                        ?.let(Uri::fromFile)
                                    container.audioPlayerManager.addTracksToQueue(
                                        newTracks = listOf(
                                            AudioTrackItem(
                                                cloudFile = file,
                                                title = file.name.substringBeforeLast('.'),
                                                artist = "KDrive Audio",
                                                coverPath = file.thumbnailPath,
                                                localUri = localUri,
                                                tdFileId = file.telegramFileId
                                            )
                                        ),
                                        playAddedIfEmpty = true
                                    )
                                    container.audioPlayerManager.openFullScreen()
                                }
                            )
                        }
                    }

                    AnimatedVisibility(visible = previewFile != null) {
                        previewFile?.let { file ->
                            PreviewHostScreen(
                                targetFile = file,
                                allFiles = filesState.files.ifEmpty { listOf(file) },
                                tdLibManager = container.tdLibManager,
                                storageRepository = container.storageRepository,
                                deviceStorageHelper = container.deviceStorageHelper,
                                sessionStore = container.sessionStore,
                                localProxyServer = container.localProxyServer,
                                cs3Engine = container.cs3Engine,
                                audioPlayerManager = container.audioPlayerManager,
                                onDownloadToDevice = { target ->
                                    filesViewModel.downloadFiles(listOf(target))
                                },
                                onClose = { previewFile = null }
                            )
                        }
                    }

                    AnimatedVisibility(visible = audioState.isFullScreenOpen && audioState.activeFile != null) {
                        FullScreenMusicPlayerOverlay(
                            state = audioState,
                            availableCloudAudio = availableCloudAudio,
                            onTogglePlayPause = { container.audioPlayerManager.togglePlayPause() },
                            onSeekTo = { pos -> container.audioPlayerManager.seekTo(pos) },
                            onSkipNext = { container.audioPlayerManager.skipNext() },
                            onSkipPrevious = { container.audioPlayerManager.skipPrevious() },
                            onToggleShuffle = { container.audioPlayerManager.toggleShuffle() },
                            onCycleRepeat = { container.audioPlayerManager.cycleRepeatMode() },
                            onSelectQueueTrack = { idx ->
                                container.audioPlayerManager.playTrackQueue(audioState.queue, idx, openFullScreen = true)
                            },
                            onDownloadTrack = { track ->
                                filesViewModel.downloadFiles(listOf(track.cloudFile))
                            },
                            onClose = { container.audioPlayerManager.closeFullScreen() },
                            onStopAndClose = { container.audioPlayerManager.stopAndClose() },
                            onRemoveQueueTracks = { indices -> container.audioPlayerManager.removeTracksAtIndices(indices) },
                            onClearQueue = { container.audioPlayerManager.clearQueue() },
                            onAddCloudAudioTracks = { selected ->
                                val mapped = selected.map { file ->
                                    val localUri = file.localPath?.takeIf { it.isNotBlank() }
                                        ?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
                                        ?.let(Uri::fromFile)
                                    AudioTrackItem(
                                        cloudFile = file,
                                        title = file.name.substringBeforeLast('.'),
                                        artist = "KDrive Audio",
                                        coverPath = file.thumbnailPath,
                                        localUri = localUri,
                                        tdFileId = file.telegramFileId
                                    )
                                }
                                container.audioPlayerManager.addTracksToQueue(mapped, playAddedIfEmpty = true)
                            },
                            onAddLocalAudioUris = { uris ->
                                container.audioPlayerManager.addLocalUrisToQueue(
                                    uris = uris,
                                    metadataResolver = { uri -> container.deviceStorageHelper.readUriMetadata(uri) },
                                    openFullScreen = true
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    private fun finishWithTransition() {
        finish()
        ActivityTransitionHelper.applyCloseTransition(this)
    }

    companion object {
        const val EXTRA_FOLDER_ID = "extra_folder_id"
        const val EXTRA_INITIAL_FILTER = "extra_initial_filter"
        const val EXTRA_FOCUS_SEARCH = "extra_focus_search"

        fun launch(
            context: Context,
            folderId: String? = null,
            initialFilter: String? = null,
            focusSearch: Boolean = false
        ) {
            val intent = Intent(context, CloudFilesActivity::class.java).apply {
                if (folderId != null) putExtra(EXTRA_FOLDER_ID, folderId)
                if (initialFilter != null) putExtra(EXTRA_INITIAL_FILTER, initialFilter)
                putExtra(EXTRA_FOCUS_SEARCH, focusSearch)
            }
            ActivityTransitionHelper.startWithSlideTransition(context, intent)
        }
    }
}
