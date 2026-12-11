package com.khcloudfile.kdrive.ui.activities

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.khcloudfile.kdrive.KDriveApplication
import com.khcloudfile.kdrive.KDriveViewModelFactory
import com.khcloudfile.kdrive.core.FileCategory
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.local.db.WatchHistoryEntity
import com.khcloudfile.kdrive.data.stream.Cs3Episode
import com.khcloudfile.kdrive.data.stream.Cs3ServerSource
import com.khcloudfile.kdrive.ui.files.FilesViewModel
import com.khcloudfile.kdrive.ui.preview.MxVideoPlayerScreen
import com.khcloudfile.kdrive.ui.preview.PreviewHostScreen
import com.khcloudfile.kdrive.ui.theme.KDriveTheme
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import kotlinx.coroutines.launch

class WatchLibraryActivity : FragmentActivity() {

    private val container by lazy { (application as KDriveApplication).container }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val factory = KDriveViewModelFactory(container)

        setContent {
            val themeMode by container.sessionStore.themeMode.collectAsStateWithLifecycle()
            val amoledBlack by container.sessionStore.amoledBlack.collectAsStateWithLifecycle()
            val appLanguage by container.sessionStore.appLanguage.collectAsStateWithLifecycle()
            val fontSizeOption by container.sessionStore.fontSizeOption.collectAsStateWithLifecycle()
            val showNsfw by container.sessionStore.showNsfwContent.collectAsStateWithLifecycle()

            val history by container.cs3CatalogRepository.watchHistoryFlow.collectAsStateWithLifecycle(emptyList())
            val allCloudFiles by container.storageRepository.allFiles.collectAsStateWithLifecycle(emptyList())
            val cloudMediaFiles = remember(allCloudFiles) {
                allCloudFiles.filter {
                    it.category == FileCategory.VIDEO.name || it.category == FileCategory.AUDIO.name
                }
            }
            val visibleHistory = remember(history, showNsfw) {
                history.filter { showNsfw || !it.isNsfw }
            }

            val filesViewModel: FilesViewModel = viewModel(factory = factory)
            val scope = rememberCoroutineScope()

            var playingHistoryItem by remember { mutableStateOf<WatchHistoryEntity?>(null) }
            var previewCloudFile by remember { mutableStateOf<CloudFileEntity?>(null) }

            BackHandler {
                when {
                    playingHistoryItem != null -> playingHistoryItem = null
                    previewCloudFile != null -> previewCloudFile = null
                    else -> {
                        finish()
                        ActivityTransitionHelper.applyCloseTransition(this)
                    }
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
                        contentWindowInsets = WindowInsets(0, 0, 0, 0)
                    ) { innerPadding ->
                        val kColors = LocalKDriveColors.current
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .padding(innerPadding)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        finish()
                                        ActivityTransitionHelper.applyCloseTransition(this@WatchLibraryActivity)
                                    },
                                    modifier = Modifier.testTag("watch_library_back_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Media Library",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "Recently watched & Telegram cloud media",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (visibleHistory.isNotEmpty()) {
                                    IconButton(onClick = {
                                        scope.launch { container.cs3CatalogRepository.clearWatchHistory() }
                                    }) {
                                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear history")
                                    }
                                }
                            }

                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.History, contentDescription = null, tint = kColors.telegramAccent, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Continue Watching (${visibleHistory.size})",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }

                                if (visibleHistory.isEmpty()) {
                                    item {
                                        Text(
                                            text = "No watch history yet. Stream a video in Watch to see it here.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    items(visibleHistory, key = { it.id }) { h ->
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .animateItem()
                                                .clip(RoundedCornerShape(18.dp))
                                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                                                .clickable { playingHistoryItem = h },
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.surface
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(56.dp)
                                                        .aspectRatio(0.68f)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (h.posterUrl.isNotBlank()) {
                                                        AsyncImage(
                                                            model = h.posterUrl,
                                                            contentDescription = h.title,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    } else {
                                                        Icon(Icons.Rounded.Movie, contentDescription = null)
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = h.title,
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${h.episodeTitle} · ${h.providerName}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayArrow,
                                                    contentDescription = "Resume",
                                                    tint = kColors.telegramAccent,
                                                    modifier = Modifier.padding(end = 2.dp)
                                                )
                                                IconButton(
                                                    onClick = {
                                                        scope.launch {
                                                            container.cs3CatalogRepository.deleteHistoryItem(h.id)
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("delete_history_${h.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DeleteOutline,
                                                        contentDescription = "Delete ${h.title} from history",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                item {
                                    Text(
                                        text = "Cloud Videos & Audio (${cloudMediaFiles.size})",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                }

                                items(cloudMediaFiles, key = { it.id }) { file ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                                            .clickable { previewCloudFile = file },
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surface
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.Movie, contentDescription = null, tint = kColors.telegramAccent)
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = file.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${Formatters.formatBytes(file.sizeBytes)} · ${file.category}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = kColors.telegramAccent)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = playingHistoryItem != null) {
                        playingHistoryItem?.let { h ->
                            val isAudio = h.category.contains("AUDIO", true) ||
                                h.category.contains("MUSIC", true) ||
                                h.category.contains("PODCAST", true) ||
                                h.streamUrl.substringBefore('?').endsWith(".mp3", true) ||
                                h.streamUrl.substringBefore('?').endsWith(".m4a", true)
                            val ext = h.streamUrl.substringBefore('?').substringBefore('#')
                                .substringAfterLast('.', "")
                                .lowercase()
                                .takeIf {
                                    it in setOf("mp4", "mkv", "webm", "mp3", "m4a", "ogg", "m3u8", "pdf")
                                } ?: if (isAudio) "mp3" else if (h.streamUrl.contains(".m3u8", true)) "m3u8" else "mp4"
                            val safeName = "${h.title.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()}.$ext"
                            val mime = if (ext == "m3u8") "application/x-mpegURL" else Formatters.guessMimeType(safeName, if (isAudio) "audio/mpeg" else "video/mp4")
                            val entity = CloudFileEntity(
                                id = "hist_${h.id}",
                                telegramChatId = 0L,
                                telegramMessageId = 0L,
                                telegramFileId = 0,
                                remoteFileId = h.streamUrl,
                                name = safeName,
                                mimeType = mime,
                                sizeBytes = 0L,
                                category = if (isAudio) FileCategory.AUDIO.name else FileCategory.VIDEO.name,
                                createdAt = h.watchedAt,
                                updatedAt = h.watchedAt,
                                thumbnailPath = h.posterUrl.takeIf { it.isNotBlank() }
                            )
                            val ep = Cs3Episode(
                                id = h.id,
                                title = h.episodeTitle.ifBlank { h.title },
                                episodeNumber = 1,
                                networkUrl = h.streamUrl,
                                servers = listOf(
                                    Cs3ServerSource(
                                        id = "hist_srv",
                                        name = h.providerName.ifBlank { "CS3 Stream" },
                                        streamUrl = h.streamUrl,
                                        quality = "Auto",
                                        isHls = h.streamUrl.contains(".m3u8", true)
                                    )
                                )
                            )
                            MxVideoPlayerScreen(
                                cloudFile = entity,
                                allFiles = listOf(entity),
                                tdLibManager = container.tdLibManager,
                                storageRepository = container.storageRepository,
                                deviceStorageHelper = container.deviceStorageHelper,
                                sessionStore = container.sessionStore,
                                localProxyServer = container.localProxyServer,
                                cs3Engine = container.cs3Engine,
                                audioPlayerManager = container.audioPlayerManager,
                                onExplicitDownload = { f ->
                                    if (f.remoteFileId.startsWith("http://", true) ||
                                        f.remoteFileId.startsWith("https://", true)
                                    ) {
                                        container.transferScheduler.enqueueWatchDownload(f)
                                        android.widget.Toast.makeText(
                                            this@WatchLibraryActivity,
                                            "Queued in Transfers: ${f.name}",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        filesViewModel.downloadFiles(listOf(f))
                                    }
                                },
                                onClose = { playingHistoryItem = null },
                                initialEpisodes = listOf(ep),
                                initialEpisodeIndex = 0
                            )
                        }
                    }

                    AnimatedVisibility(visible = previewCloudFile != null) {
                        previewCloudFile?.let { file ->
                            PreviewHostScreen(
                                targetFile = file,
                                allFiles = cloudMediaFiles.ifEmpty { listOf(file) },
                                tdLibManager = container.tdLibManager,
                                storageRepository = container.storageRepository,
                                deviceStorageHelper = container.deviceStorageHelper,
                                sessionStore = container.sessionStore,
                                localProxyServer = container.localProxyServer,
                                cs3Engine = container.cs3Engine,
                                audioPlayerManager = container.audioPlayerManager,
                                onDownloadToDevice = { target -> filesViewModel.downloadFiles(listOf(target)) },
                                onClose = { previewCloudFile = null }
                            )
                        }
                    }
                }
            }
        }
    }

    companion object {
        fun launch(context: Context) {
            ActivityTransitionHelper.startWithSlideTransition(
                context,
                Intent(context, WatchLibraryActivity::class.java)
            )
        }
    }
}
