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
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.khcloudfile.kdrive.data.local.db.WatchlistEntity
import com.khcloudfile.kdrive.data.stream.cs3.Cs3Category
import com.khcloudfile.kdrive.data.stream.cs3.Cs3MediaItem
import com.khcloudfile.kdrive.ui.files.FilesViewModel
import com.khcloudfile.kdrive.ui.preview.MxVideoPlayerScreen
import com.khcloudfile.kdrive.ui.theme.KDriveTheme
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import com.khcloudfile.kdrive.ui.watch.WatchPlaybackLaunch
import kotlinx.coroutines.launch

class WatchlistActivity : FragmentActivity() {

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

            val watchlist by container.cs3CatalogRepository.watchlistFlow.collectAsStateWithLifecycle(emptyList())
            val filesViewModel: FilesViewModel = viewModel(factory = factory)
            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()
            var isExtracting by remember { mutableStateOf(false) }
            var activeLaunch by remember { mutableStateOf<WatchPlaybackLaunch?>(null) }

            val visibleWatchlist = remember(watchlist, showNsfw) {
                watchlist.filter { showNsfw || !it.isNsfw }
            }

            fun playWatchlistItem(entity: WatchlistEntity) {
                if (isExtracting) return
                val cat = runCatching { Cs3Category.valueOf(entity.category) }.getOrDefault(Cs3Category.MOVIES)
                val mediaItem = Cs3MediaItem(
                    id = entity.id,
                    providerId = entity.providerId,
                    providerName = entity.providerName.ifBlank { "CS3" },
                    title = entity.title,
                    posterUrl = entity.posterUrl,
                    backdropUrl = entity.backdropUrl,
                    pageUrl = entity.pageUrl,
                    directStreamUrl = entity.directStreamUrl,
                    category = cat,
                    year = entity.year,
                    rating = entity.rating,
                    plot = entity.plot,
                    isNsfw = entity.isNsfw
                )
                scope.launch {
                    isExtracting = true
                    val detailRes = container.cs3CatalogRepository.loadMediaDetail(mediaItem)
                    val detail = detailRes.getOrNull()
                    val firstEp = detail?.episodes?.firstOrNull()
                    if (detail != null && firstEp != null) {
                        container.cs3CatalogRepository.resolveEpisodePlayback(firstEp, mediaItem)
                            .onSuccess { resolved ->
                                val updatedEps = detail.episodes.mapIndexed { idx, ep ->
                                    if (idx == 0) ep.copy(networkUrl = resolved.activeUrl, servers = resolved.servers) else ep
                                }
                                activeLaunch = WatchPlaybackLaunch(
                                    fileEntity = container.cs3CatalogRepository.toPlayerEntity(mediaItem, firstEp, resolved),
                                    episodes = updatedEps,
                                    episodeIndex = 0,
                                    resolvedPlayback = resolved
                                )
                            }
                            .onFailure { err ->
                                snackbarHostState.showSnackbar(err.message ?: "Unable to extract playback stream")
                            }
                    } else {
                        snackbarHostState.showSnackbar(detailRes.exceptionOrNull()?.message ?: "No streams found")
                    }
                    isExtracting = false
                }
            }

            BackHandler {
                if (activeLaunch != null) {
                    activeLaunch = null
                } else {
                    finish()
                    ActivityTransitionHelper.applyCloseTransition(this)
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
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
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
                                        ActivityTransitionHelper.applyCloseTransition(this@WatchlistActivity)
                                    },
                                    modifier = Modifier.testTag("watchlist_back_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Watchlist",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "${visibleWatchlist.size} saved title(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (visibleWatchlist.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Movie,
                                            contentDescription = null,
                                            tint = kColors.telegramAccent,
                                            modifier = Modifier.size(44.dp)
                                        )
                                        Text("Your Watchlist is empty", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Tap Watchlist on any movie or series to save it here.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(visibleWatchlist, key = { it.id }) { item ->
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(18.dp))
                                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                                                .clickable { playWatchlistItem(item) },
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.surface
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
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
                                                    if (item.posterUrl.isNotBlank()) {
                                                        AsyncImage(
                                                            model = item.posterUrl,
                                                            contentDescription = item.title,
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
                                                        text = item.title,
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = listOfNotNull(
                                                            item.providerName.takeIf { it.isNotBlank() },
                                                            item.year.takeIf { it.isNotBlank() }
                                                        ).joinToString(" · "),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                IconButton(onClick = { playWatchlistItem(item) }) {
                                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = kColors.telegramAccent)
                                                }
                                                IconButton(onClick = {
                                                    scope.launch { container.cs3CatalogRepository.removeFromWatchlist(item.id) }
                                                }) {
                                                    Icon(Icons.Rounded.BookmarkRemove, contentDescription = "Remove")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isExtracting) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    AnimatedVisibility(visible = activeLaunch != null) {
                        activeLaunch?.let { launch ->
                            MxVideoPlayerScreen(
                                cloudFile = launch.fileEntity,
                                allFiles = listOf(launch.fileEntity),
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
                                        container.transferScheduler.enqueueWatchDownload(
                                            file = f,
                                            headers = launch.resolvedPlayback.headers
                                        )
                                        android.widget.Toast.makeText(
                                            this@WatchlistActivity,
                                            "Queued in Transfers: ${f.name}",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        filesViewModel.downloadFiles(listOf(f))
                                    }
                                },
                                onClose = { activeLaunch = null },
                                initialEpisodes = launch.episodes,
                                initialEpisodeIndex = launch.episodeIndex,
                                initialHeaders = launch.resolvedPlayback.headers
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
                Intent(context, WatchlistActivity::class.java)
            )
        }
    }
}
