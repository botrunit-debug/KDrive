package com.khcloudfile.kdrive.ui.preview

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.khcloudfile.kdrive.data.device.DeviceStorageHelper
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PhotoViewerItem(
    val id: String,
    val messageId: Long = 0L,
    val chatId: Long = 0L,
    val senderName: String,
    val dateMillis: Long,
    val caption: String = "",
    val fileName: String = "photo.jpg",
    val mimeType: String = "image/jpeg",
    val localPath: String? = null,
    val tdFileId: Int = 0
)

@Composable
fun FullScreenMediaViewer(
    items: List<PhotoViewerItem>,
    initialIndex: Int,
    allowSendToChat: Boolean,
    deviceStorageHelper: DeviceStorageHelper,
    resolveFile: suspend (PhotoViewerItem) -> File?,
    onSaveToGallery: (File, String) -> Unit,
    onShowAllMedia: (() -> Unit)? = null,
    onShowInChat: ((PhotoViewerItem) -> Unit)? = null,
    onReply: ((PhotoViewerItem) -> Unit)? = null,
    onDelete: ((PhotoViewerItem) -> Unit)? = null,
    onSendEditedPhoto: ((File) -> Unit)? = null,
    onCreateSticker: ((File) -> Unit)? = null,
    onStatusMessage: (String) -> Unit = {},
    onClose: () -> Unit
) {
    val safeItems = remember(items) { items.ifEmpty { emptyList() } }
    if (safeItems.isEmpty()) {
        onClose()
        return
    }

    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, safeItems.lastIndex),
        pageCount = { safeItems.size }
    )
    val resolvedFiles = remember { mutableStateMapOf<String, File>() }
    var showChrome by remember { mutableStateOf(true) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var editingTarget by remember { mutableStateOf<Pair<PhotoViewerItem, File>?>(null) }

    BackHandler {
        when {
            editingTarget != null -> editingTarget = null
            showOverflowMenu -> showOverflowMenu = false
            else -> onClose()
        }
    }

    val currentItem = safeItems.getOrNull(pagerState.currentPage) ?: safeItems.first()
    val currentResolvedFile = resolvedFiles[currentItem.id]
        ?: currentItem.localPath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val item = safeItems[page]
            var localFile by remember(item.id) {
                mutableStateOf(
                    resolvedFiles[item.id]
                        ?: item.localPath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
                )
            }
            var isLoading by remember(item.id) { mutableStateOf(localFile == null) }

            LaunchedEffect(item.id) {
                val existing = resolvedFiles[item.id]
                    ?: item.localPath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
                if (existing != null) {
                    resolvedFiles[item.id] = existing
                    localFile = existing
                    isLoading = false
                } else {
                    isLoading = true
                    val fetched = resolveFile(item)
                    if (fetched != null && fetched.exists()) {
                        resolvedFiles[item.id] = fetched
                        localFile = fetched
                    }
                    isLoading = false
                }
            }

            var scale by remember(item.id) { mutableFloatStateOf(1f) }
            var offset by remember(item.id) { mutableStateOf(Offset.Zero) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .pointerInput(item.id) {
                        detectTapGestures(
                            onTap = { showChrome = !showChrome },
                            onDoubleTap = {
                                if (scale > 1.2f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.6f
                                }
                            }
                        )
                    }
                    .pointerInput(item.id) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    val pressedCount = event.changes.count { it.pressed }
                                    if (pressedCount > 1 || scale > 1.02f) {
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
                                        scale = nextScale
                                        offset = if (nextScale > 1.02f) offset + panChange else Offset.Zero
                                        if (pressedCount > 1 || (scale > 1.02f && panChange != Offset.Zero)) {
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                when {
                    isLoading -> CircularProgressIndicator(color = Color(0xFF4CA6FF))
                    localFile != null -> {
                        AsyncImage(
                            model = localFile,
                            contentDescription = item.caption.ifBlank { item.fileName },
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y
                                )
                        )
                    }
                    else -> {
                        Text(
                            text = "Unable to load photo",
                            color = Color.White.copy(alpha = 0.75f)
                        )
                    }
                }
            }
        }

        // Top Telegram Media Viewer Chrome
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.58f),
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("photo_viewer_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentItem.senderName.ifBlank { "Photo" },
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = formatViewerTimestamp(currentItem.dateMillis),
                                color = Color.White.copy(alpha = 0.75f),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "${pagerState.currentPage + 1} of ${safeItems.size}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            scope.launch {
                                val resolved = currentResolvedFile ?: resolveFile(currentItem)
                                if (resolved != null && resolved.exists()) {
                                    resolvedFiles[currentItem.id] = resolved
                                    editingTarget = currentItem to resolved
                                } else {
                                    onStatusMessage("Wait for image to finish loading")
                                }
                            }
                        },
                        modifier = Modifier.testTag("photo_viewer_edit_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Brush,
                            contentDescription = "Edit photo",
                            tint = Color.White
                        )
                    }

                    IconButton(
                        onClick = {
                            scope.launch {
                                val resolved = currentResolvedFile ?: resolveFile(currentItem)
                                if (resolved != null && resolved.exists()) {
                                    deviceStorageHelper.shareFiles(listOf(resolved to currentItem.mimeType))
                                } else {
                                    onStatusMessage("Wait for image to finish loading")
                                }
                            }
                        },
                        modifier = Modifier.testTag("photo_viewer_share_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share photo",
                            tint = Color.White
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("photo_viewer_more_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More options",
                                tint = Color.White
                            )
                        }

                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            containerColor = Color(0xFF1B1F27)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Save to Gallery", color = Color.White) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Download, contentDescription = null, tint = Color.White)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    scope.launch {
                                        val resolved = currentResolvedFile ?: resolveFile(currentItem)
                                        if (resolved != null && resolved.exists()) {
                                            onSaveToGallery(resolved, currentItem.fileName.ifBlank { "KDrive_${System.currentTimeMillis()}.jpg" })
                                        } else {
                                            onStatusMessage("Image is still loading")
                                        }
                                    }
                                }
                            )
                            if (onShowAllMedia != null) {
                                DropdownMenuItem(
                                    text = { Text("Show All Media", color = Color.White) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = Color.White)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onShowAllMedia()
                                    }
                                )
                            }
                            if (onShowInChat != null) {
                                DropdownMenuItem(
                                    text = { Text("Show in chat", color = Color.White) },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, tint = Color.White)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onShowInChat(currentItem)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Create Sticker", color = Color.White) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    scope.launch {
                                        val resolved = currentResolvedFile ?: resolveFile(currentItem)
                                        if (resolved != null && resolved.exists()) {
                                            resolvedFiles[currentItem.id] = resolved
                                            editingTarget = currentItem to resolved
                                        } else {
                                            onStatusMessage("Wait for image to finish loading")
                                        }
                                    }
                                }
                            )
                            if (onReply != null) {
                                DropdownMenuItem(
                                    text = { Text("Reply", color = Color.White) },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null, tint = Color.White)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onReply(currentItem)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Share", color = Color.White) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.White)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    scope.launch {
                                        val resolved = currentResolvedFile ?: resolveFile(currentItem)
                                        if (resolved != null && resolved.exists()) {
                                            deviceStorageHelper.shareFiles(listOf(resolved to currentItem.mimeType))
                                        }
                                    }
                                }
                            )
                            if (onDelete != null) {
                                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                                DropdownMenuItem(
                                    text = { Text("Delete", color = Color(0xFFFF5A5F), fontWeight = FontWeight.SemiBold) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color(0xFFFF5A5F))
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onDelete(currentItem)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Scrollable Caption Bar
        AnimatedVisibility(
            visible = showChrome && currentItem.caption.isNotBlank(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.58f),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 150.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = currentItem.caption,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // In-place Telegram Image Editor
        AnimatedVisibility(
            visible = editingTarget != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            editingTarget?.let { (item, file) ->
                TelegramImageEditor(
                    sourceFile = file,
                    title = item.fileName.ifBlank { item.senderName },
                    allowSendToChat = allowSendToChat,
                    deviceStorageHelper = deviceStorageHelper,
                    onSaveToGalleryDone = { msg ->
                        onStatusMessage(msg)
                        editingTarget = null
                    },
                    onSendEditedPhoto = onSendEditedPhoto?.let { cb ->
                        { outFile ->
                            cb(outFile)
                            editingTarget = null
                        }
                    },
                    onCreateSticker = onCreateSticker?.let { cb ->
                        { stickerFile ->
                            cb(stickerFile)
                            editingTarget = null
                        }
                    },
                    onClose = { editingTarget = null }
                )
            }
        }
    }
}

private fun formatViewerTimestamp(millis: Long): String {
    if (millis <= 0L) return ""
    return SimpleDateFormat("MMM d 'at' h:mm a", Locale.getDefault()).format(Date(millis))
}
