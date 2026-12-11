package com.khcloudfile.kdrive.ui.preview

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.khcloudfile.kdrive.core.FileCategory
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.data.device.DeviceStorageHelper
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.security.SecureSessionStore
import com.khcloudfile.kdrive.data.stream.Cs3StreamEngine
import com.khcloudfile.kdrive.data.stream.TdLibLocalProxyServer
import com.khcloudfile.kdrive.data.telegram.TdLibManager
import com.khcloudfile.kdrive.data.telegram.TelegramStorageRepository
import com.khcloudfile.kdrive.ui.theme.AmberWarm
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun PreviewHostScreen(
    targetFile: CloudFileEntity,
    allFiles: List<CloudFileEntity>,
    tdLibManager: TdLibManager,
    storageRepository: TelegramStorageRepository,
    deviceStorageHelper: DeviceStorageHelper,
    sessionStore: SecureSessionStore,
    localProxyServer: TdLibLocalProxyServer,
    cs3Engine: Cs3StreamEngine,
    audioPlayerManager: AudioPlayerManager,
    onDownloadToDevice: (CloudFileEntity) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val category = runCatching { FileCategory.valueOf(targetFile.category) }.getOrDefault(FileCategory.OTHER)
    val lowerName = targetFile.name.lowercase()
    val isVideoFile = category == FileCategory.VIDEO ||
        targetFile.mimeType.startsWith("video/", ignoreCase = true) ||
        lowerName.endsWith(".mp4") || lowerName.endsWith(".mkv") || lowerName.endsWith(".mov") ||
        lowerName.endsWith(".webm") || lowerName.endsWith(".avi") || lowerName.endsWith(".m4v") ||
        lowerName.endsWith(".3gp") || lowerName.endsWith(".flv") || lowerName.endsWith(".m2ts") ||
        lowerName.endsWith(".mts") || lowerName.endsWith(".ts") || lowerName.endsWith(".vob") ||
        lowerName.endsWith(".wmv") || lowerName.endsWith(".mpg") || lowerName.endsWith(".mpeg") ||
        lowerName.endsWith(".m3u8")

    val isAudioFile = category == FileCategory.AUDIO ||
        targetFile.mimeType.startsWith("audio/", ignoreCase = true) ||
        lowerName.endsWith(".mp3") || lowerName.endsWith(".m4a") || lowerName.endsWith(".aac") ||
        lowerName.endsWith(".flac") || lowerName.endsWith(".ogg") || lowerName.endsWith(".opus") ||
        lowerName.endsWith(".wav") || lowerName.endsWith(".wma")

    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    // Videos launch immediately into immersive MX Player Pro UI + direct TDLib DataSource streaming
    if (isVideoFile) {
        MxVideoPlayerScreen(
            cloudFile = targetFile,
            allFiles = allFiles,
            tdLibManager = tdLibManager,
            storageRepository = storageRepository,
            deviceStorageHelper = deviceStorageHelper,
            sessionStore = sessionStore,
            localProxyServer = localProxyServer,
            cs3Engine = cs3Engine,
            audioPlayerManager = audioPlayerManager,
            onExplicitDownload = onDownloadToDevice,
            onClose = onClose
        )
        return
    }

    if (category == FileCategory.IMAGE) {
        val imageList = remember(allFiles, targetFile) {
            val imgs = allFiles.filter { it.category == FileCategory.IMAGE.name }
            if (imgs.any { it.id == targetFile.id }) imgs else listOf(targetFile)
        }
        val viewerItems = remember(imageList) {
            imageList.map { file ->
                PhotoViewerItem(
                    id = file.id,
                    senderName = file.name,
                    dateMillis = file.createdAt,
                    caption = "",
                    fileName = file.name,
                    mimeType = file.mimeType,
                    localPath = file.localPath,
                    tdFileId = file.telegramFileId
                )
            }
        }
        val startIdx = imageList.indexOfFirst { it.id == targetFile.id }.coerceAtLeast(0)
        FullScreenMediaViewer(
            items = viewerItems,
            initialIndex = startIdx,
            allowSendToChat = false,
            deviceStorageHelper = deviceStorageHelper,
            resolveFile = { item ->
                val target = imageList.firstOrNull { it.id == item.id }
                if (target != null) storageRepository.ensureLocalFileForPreview(target).getOrNull() else null
            },
            onSaveToGallery = { file, displayName ->
                scope.launch {
                    runCatching {
                        deviceStorageHelper.exportImageFileToGallery(file, displayName)
                    }.onSuccess {
                        android.widget.Toast.makeText(context, "Saved to Gallery (Pictures/KDrive)", android.widget.Toast.LENGTH_SHORT).show()
                    }.onFailure { err ->
                        android.widget.Toast.makeText(context, err.message ?: "Failed to save to Gallery", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onStatusMessage = { msg ->
                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
            },
            onClose = onClose
        )
        return
    }
    if (isAudioFile) {
        LaunchedEffect(targetFile.id) {
            val audioFiles = allFiles.filter {
                val n = it.name.lowercase()
                it.category == FileCategory.AUDIO.name ||
                    it.mimeType.startsWith("audio/", ignoreCase = true) ||
                    n.endsWith(".mp3") || n.endsWith(".m4a") || n.endsWith(".aac") ||
                    n.endsWith(".flac") || n.endsWith(".ogg") || n.endsWith(".opus") ||
                    n.endsWith(".wav") || n.endsWith(".wma")
            }.let { list -> if (list.any { it.id == targetFile.id }) list else listOf(targetFile) }
            val tracks = audioFiles.map { cf ->
                val localUri = cf.localPath?.takeIf { it.isNotBlank() }?.let { path ->
                    if (path.startsWith("content://", ignoreCase = true)) {
                        android.net.Uri.parse(path)
                    } else {
                        File(path).takeIf { it.exists() && it.length() > 0L }?.let(android.net.Uri::fromFile)
                    }
                } ?: cf.remoteFileId.takeIf {
                    it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
                }?.let(android.net.Uri::parse)
                AudioTrackItem(
                    cloudFile = cf,
                    title = cf.name.substringBeforeLast("."),
                    artist = "KDrive Audio",
                    coverPath = cf.thumbnailPath,
                    localUri = localUri,
                    tdFileId = cf.telegramFileId
                )
            }
            val startIdx = audioFiles.indexOfFirst { it.id == targetFile.id }.coerceAtLeast(0)
            audioPlayerManager.playTrackQueue(tracks, startIdx, openFullScreen = true)
            onClose()
        }
        return
    }

    var resolvedLocalFile by remember(targetFile.id) {
        mutableStateOf(targetFile.localPath?.let(::File)?.takeIf { it.exists() && it.length() > 0L })
    }
    var isFetching by remember(targetFile.id) { mutableStateOf(resolvedLocalFile == null) }
    var errorText by remember(targetFile.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(targetFile.id) {
        if (resolvedLocalFile == null && category != FileCategory.IMAGE) {
            isFetching = true
            errorText = null
            storageRepository.ensureLocalFileForPreview(targetFile)
                .onSuccess { local ->
                    resolvedLocalFile = local
                }
                .onFailure { err ->
                    errorText = err.message ?: "Failed to stream file from Telegram"
                }
            isFetching = false
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Preview Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close preview")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = targetFile.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = Formatters.formatBytes(targetFile.sizeBytes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { onDownloadToDevice(targetFile) }) {
                    Icon(Icons.Rounded.Download, contentDescription = "Save to Downloads")
                }
                IconButton(
                    onClick = {
                        scope.launch {
                            val local = resolvedLocalFile ?: storageRepository.ensureLocalFileForPreview(targetFile).getOrNull()
                            if (local != null) {
                                deviceStorageHelper.shareFiles(listOf(local to targetFile.mimeType))
                            }
                        }
                    }
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share")
                }
                IconButton(
                    onClick = {
                        scope.launch {
                            val local = resolvedLocalFile ?: storageRepository.ensureLocalFileForPreview(targetFile).getOrNull()
                            if (local != null) {
                                deviceStorageHelper.openWithExternalApp(local, targetFile.mimeType)
                            }
                        }
                    }
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open with external app")
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (category == FileCategory.IMAGE) {
                    val imageList = remember(allFiles, targetFile) {
                        val imgs = allFiles.filter { it.category == FileCategory.IMAGE.name }
                        if (imgs.any { it.id == targetFile.id }) imgs else listOf(targetFile)
                    }
                    val startIdx = imageList.indexOfFirst { it.id == targetFile.id }.coerceAtLeast(0)
                    ZoomableImagePager(
                        imageFiles = imageList,
                        initialIndex = startIdx,
                        resolveFile = { file -> storageRepository.ensureLocalFileForPreview(file).getOrNull() }
                    )
                } else if (isFetching) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = LocalKDriveColors.current.telegramAccent)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Streaming from Telegram Cloud...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    )
                } else if (resolvedLocalFile != null) {
                    val local = resolvedLocalFile!!
                    when {
                        category == FileCategory.PDF -> PdfViewerContent(localFile = local)
                        category == FileCategory.AUDIO -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AudioFile,
                                    contentDescription = null,
                                    tint = AmberWarm,
                                    modifier = Modifier.size(72.dp)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(text = targetFile.name, style = MaterialTheme.typography.titleLarge)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Playing via KDrive Audio Mini-Player",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(20.dp))
                                Button(onClick = onClose) {
                                    Text("Keep Listening in Background")
                                }
                            }
                        }
                        Formatters.isTextReadable(targetFile.name, targetFile.mimeType) -> {
                            TextDocumentContent(
                                localFile = local,
                                onOpenWithExternal = { deviceStorageHelper.openWithExternalApp(local, targetFile.mimeType) }
                            )
                        }
                        else -> {
                            UnsupportedFilePreview(
                                cloudFile = targetFile,
                                onOpenWithExternal = { deviceStorageHelper.openWithExternalApp(local, targetFile.mimeType) },
                                onDownloadToDevice = { onDownloadToDevice(targetFile) }
                            )
                        }
                    }
                }
            }
        }
    }
}
