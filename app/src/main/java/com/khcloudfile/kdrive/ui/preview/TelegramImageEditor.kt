package com.khcloudfile.kdrive.ui.preview

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khcloudfile.kdrive.data.device.DeviceStorageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class EditorTool {
    NONE,
    DRAW,
    BLUR,
    STICKER,
    TEXT,
    CROP
}

private enum class EditorCropPreset(val label: String, val ratio: Float?) {
    ORIGINAL("Original", null),
    SQUARE("1:1", 1f),
    FOUR_THREE("4:3", 4f / 3f),
    SIXTEEN_NINE("16:9", 16f / 9f)
}

private sealed interface EditorOverlayItem {
    val id: String
}

private data class EditorStroke(
    override val id: String,
    val pointsNorm: List<Offset>,
    val colorArgb: Int,
    val strokeWidthNorm: Float,
    val isBlur: Boolean
) : EditorOverlayItem

private data class EditorStickerItem(
    override val id: String,
    val emoji: String,
    val normX: Float = 0.5f,
    val normY: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f
) : EditorOverlayItem

private data class EditorTextItem(
    override val id: String,
    val text: String,
    val colorArgb: Int,
    val withBackgroundPill: Boolean,
    val normX: Float = 0.5f,
    val normY: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f
) : EditorOverlayItem

private data class BakedEditorOutputs(
    val photoFile: File,
    val stickerFile: File?
)

private val EDITOR_COLORS = listOf(
    Color.White,
    Color(0xFF141414),
    Color(0xFFFF3B30),
    Color(0xFFFF9500),
    Color(0xFFFFCC00),
    Color(0xFF34C759),
    Color(0xFF00C7BE),
    Color(0xFF32ADE6),
    Color(0xFF007AFF),
    Color(0xFFAF52DE),
    Color(0xFFFF2D55)
)

private val EDITOR_STICKERS = listOf(
    "🔥", "❤️", "😂", "😍", "👍", "🎉", "😎", "✨",
    "💯", "🚀", "🙏", "👀", "🥳", "🤩", "💡", "📌", "⚠️", "🎨"
)

@Composable
fun TelegramImageEditor(
    sourceFile: File,
    title: String,
    allowSendToChat: Boolean,
    deviceStorageHelper: DeviceStorageHelper,
    onSaveToGalleryDone: (String) -> Unit,
    onSendEditedPhoto: ((File) -> Unit)? = null,
    onCreateSticker: ((File) -> Unit)? = null,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var rawBitmap by remember(sourceFile.absolutePath) { mutableStateOf<Bitmap?>(null) }
    var loadError by remember(sourceFile.absolutePath) { mutableStateOf<String?>(null) }
    var rotationDegrees by remember(sourceFile.absolutePath) { mutableIntStateOf(0) }
    var cropPreset by remember(sourceFile.absolutePath) { mutableStateOf(EditorCropPreset.ORIGINAL) }

    var activeTool by remember { mutableStateOf(EditorTool.DRAW) }
    var brushSizePx by remember { mutableFloatStateOf(16f) }
    var selectedColor by remember { mutableStateOf(Color(0xFFFF3B30)) }

    val activeItems = remember { mutableStateListOf<EditorOverlayItem>() }
    val redoItems = remember { mutableStateListOf<EditorOverlayItem>() }
    var selectedItemId by remember { mutableStateOf<String?>(null) }

    // Live stroke points normalized to [0..1] inside canvas
    var liveStrokePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }

    // Text creation modal state
    var showTextDialog by remember { mutableStateOf(false) }
    var pendingTextInput by remember { mutableStateOf("") }
    var pendingTextPill by remember { mutableStateOf(true) }
    var editingTextId by remember { mutableStateOf<String?>(null) }

    // Export confirm modal state
    var isExporting by remember { mutableStateOf(false) }
    var bakedOutputs by remember { mutableStateOf<BakedEditorOutputs?>(null) }

    BackHandler {
        when {
            bakedOutputs != null -> bakedOutputs = null
            showTextDialog -> showTextDialog = false
            else -> onClose()
        }
    }

    LaunchedEffect(sourceFile.absolutePath) {
        withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
                val maxDim = max(bounds.outWidth, bounds.outHeight)
                var sample = 1
                while (maxDim / sample > 1600) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = BitmapFactory.decodeFile(sourceFile.absolutePath, opts)
                    ?: error("Could not decode image")
                rawBitmap = bmp
            }.onFailure { err ->
                loadError = err.message ?: "Unable to open image"
            }
        }
    }

    val transformedBitmap = remember(rawBitmap, rotationDegrees, cropPreset) {
        rawBitmap?.let { applyRotationAndCrop(it, rotationDegrees, cropPreset.ratio) }
    }

    val displayImageBitmap = remember(transformedBitmap) {
        transformedBitmap?.asImageBitmap()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar: Undo | Redo | Rotate | Clear All
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (activeItems.isNotEmpty()) {
                                val removed = activeItems.removeAt(activeItems.lastIndex)
                                redoItems.add(removed)
                                if (selectedItemId == removed.id) selectedItemId = null
                            }
                        },
                        enabled = activeItems.isNotEmpty(),
                        modifier = Modifier.testTag("editor_undo_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Undo",
                            tint = if (activeItems.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.35f)
                        )
                    }
                    IconButton(
                        onClick = {
                            if (redoItems.isNotEmpty()) {
                                val restored = redoItems.removeAt(redoItems.lastIndex)
                                activeItems.add(restored)
                            }
                        },
                        enabled = redoItems.isNotEmpty(),
                        modifier = Modifier.testTag("editor_redo_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Redo,
                            contentDescription = "Redo",
                            tint = if (redoItems.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.35f)
                        )
                    }
                    IconButton(
                        onClick = { rotationDegrees = (rotationDegrees + 90) % 360 },
                        modifier = Modifier.testTag("editor_rotate_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RotateRight,
                            contentDescription = "Rotate 90 degrees",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = title.ifBlank { "Edit Photo" },
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = {
                            activeItems.clear()
                            redoItems.clear()
                            selectedItemId = null
                            rotationDegrees = 0
                            cropPreset = EditorCropPreset.ORIGINAL
                        },
                        modifier = Modifier.testTag("editor_clear_all_btn")
                    ) {
                        Text(
                            text = "Clear All",
                            color = if (activeItems.isNotEmpty() || rotationDegrees != 0 || cropPreset != EditorCropPreset.ORIGINAL) {
                                Color(0xFF4CA6FF)
                            } else {
                                Color.White.copy(alpha = 0.4f)
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Interactive Photo & Canvas Workspace
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                when {
                    loadError != null -> {
                        Text(
                            text = loadError.orEmpty(),
                            color = Color(0xFFFF6B6B),
                            textAlign = TextAlign.Center
                        )
                    }
                    displayImageBitmap == null -> {
                        CircularProgressIndicator(color = Color(0xFF4CA6FF))
                    }
                    else -> {
                        val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                        val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                        val bmpRatio = displayImageBitmap.width.toFloat() / displayImageBitmap.height.toFloat().coerceAtLeast(1f)
                        val boxRatio = maxW / maxH
                        val fitW: Float
                        val fitH: Float
                        if (bmpRatio > boxRatio) {
                            fitW = maxW
                            fitH = maxW / bmpRatio
                        } else {
                            fitH = maxH
                            fitW = maxH * bmpRatio
                        }
                        val fitWDp = with(density) { fitW.toDp() }
                        val fitHDp = with(density) { fitH.toDp() }

                        Box(
                            modifier = Modifier
                                .size(fitWDp, fitHDp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black)
                        ) {
                            Image(
                                bitmap = displayImageBitmap,
                                contentDescription = "Editable photo canvas",
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize()
                            )

                            // Strokes Layer (Draw + Blur live rendering)
                            val drawMode = activeTool == EditorTool.DRAW || activeTool == EditorTool.BLUR
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (drawMode) {
                                            Modifier.pointerInput(activeTool, selectedColor, brushSizePx, fitW, fitH) {
                                                detectDragGestures(
                                                    onDragStart = { startOffset ->
                                                        selectedItemId = null
                                                        val nx = (startOffset.x / fitW).coerceIn(0f, 1f)
                                                        val ny = (startOffset.y / fitH).coerceIn(0f, 1f)
                                                        liveStrokePoints = listOf(Offset(nx, ny))
                                                    },
                                                    onDrag = { change, _ ->
                                                        change.consume()
                                                        val nx = (change.position.x / fitW).coerceIn(0f, 1f)
                                                        val ny = (change.position.y / fitH).coerceIn(0f, 1f)
                                                        liveStrokePoints = liveStrokePoints + Offset(nx, ny)
                                                    },
                                                    onDragEnd = {
                                                        if (liveStrokePoints.isNotEmpty()) {
                                                            val minDim = min(fitW, fitH).coerceAtLeast(1f)
                                                            val strokeFrac = ((if (activeTool == EditorTool.BLUR) brushSizePx * 1.6f else brushSizePx) / minDim)
                                                            activeItems.add(
                                                                EditorStroke(
                                                                    id = "stroke_${System.nanoTime()}",
                                                                    pointsNorm = liveStrokePoints,
                                                                    colorArgb = selectedColor.toArgb(),
                                                                    strokeWidthNorm = strokeFrac,
                                                                    isBlur = activeTool == EditorTool.BLUR
                                                                )
                                                            )
                                                            redoItems.clear()
                                                        }
                                                        liveStrokePoints = emptyList()
                                                    },
                                                    onDragCancel = {
                                                        liveStrokePoints = emptyList()
                                                    }
                                                )
                                            }
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                val minDim = min(size.width, size.height).coerceAtLeast(1f)
                                fun drawStrokePoints(
                                    pts: List<Offset>,
                                    color: Color,
                                    widthPx: Float,
                                    isBlur: Boolean
                                ) {
                                    if (pts.isEmpty()) return
                                    val path = androidx.compose.ui.graphics.Path()
                                    path.moveTo(pts.first().x * size.width, pts.first().y * size.height)
                                    for (i in 1 until pts.size) {
                                        path.lineTo(pts[i].x * size.width, pts[i].y * size.height)
                                    }
                                    if (pts.size == 1) {
                                        path.lineTo(pts.first().x * size.width + 0.5f, pts.first().y * size.height + 0.5f)
                                    }
                                    drawPath(
                                        path = path,
                                        color = if (isBlur) Color(0xAAECEFF4) else color,
                                        style = Stroke(
                                            width = widthPx,
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }

                                activeItems.filterIsInstance<EditorStroke>().forEach { stroke ->
                                    drawStrokePoints(
                                        pts = stroke.pointsNorm,
                                        color = Color(stroke.colorArgb),
                                        widthPx = stroke.strokeWidthNorm * minDim,
                                        isBlur = stroke.isBlur
                                    )
                                }
                                if (liveStrokePoints.isNotEmpty()) {
                                    val isBlurNow = activeTool == EditorTool.BLUR
                                    drawStrokePoints(
                                        pts = liveStrokePoints,
                                        color = selectedColor,
                                        widthPx = if (isBlurNow) brushSizePx * 1.6f else brushSizePx,
                                        isBlur = isBlurNow
                                    )
                                }
                            }

                            // Movable, Scalable, Rotatable Stickers & Text Overlays
                            activeItems.forEachIndexed { idx, item ->
                                when (item) {
                                    is EditorStickerItem -> {
                                        val isSelected = selectedItemId == item.id
                                        Box(
                                            modifier = Modifier
                                                .offset {
                                                    IntOffset(
                                                        x = (item.normX * fitW).roundToInt() - (32.dp.toPx()).roundToInt(),
                                                        y = (item.normY * fitH).roundToInt() - (32.dp.toPx()).roundToInt()
                                                    )
                                                }
                                                .graphicsLayer {
                                                    scaleX = item.scale
                                                    scaleY = item.scale
                                                    rotationZ = item.rotationDeg
                                                }
                                                .pointerInput(item.id) {
                                                    detectTransformGestures { _, pan, zoom, rotation ->
                                                        val current = activeItems.getOrNull(idx) as? EditorStickerItem ?: return@detectTransformGestures
                                                        selectedItemId = current.id
                                                        activeItems[idx] = current.copy(
                                                            normX = (current.normX + pan.x / fitW).coerceIn(0.05f, 0.95f),
                                                            normY = (current.normY + pan.y / fitH).coerceIn(0.05f, 0.95f),
                                                            scale = (current.scale * zoom).coerceIn(0.4f, 4.0f),
                                                            rotationDeg = current.rotationDeg + rotation
                                                        )
                                                    }
                                                }
                                                .clickable { selectedItemId = item.id }
                                                .then(
                                                    if (isSelected) {
                                                        Modifier
                                                            .border(1.dp, Color.White, RoundedCornerShape(12.dp))
                                                            .padding(4.dp)
                                                    } else {
                                                        Modifier.padding(4.dp)
                                                    }
                                                )
                                        ) {
                                            Text(text = item.emoji, fontSize = 44.sp)
                                            if (isSelected) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = Color(0xFFFF3B30),
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .align(Alignment.TopEnd)
                                                        .clickable {
                                                            activeItems.remove(item)
                                                            redoItems.add(item)
                                                            selectedItemId = null
                                                        }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Remove sticker",
                                                        tint = Color.White,
                                                        modifier = Modifier.padding(3.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    is EditorTextItem -> {
                                        val isSelected = selectedItemId == item.id
                                        Box(
                                            modifier = Modifier
                                                .offset {
                                                    IntOffset(
                                                        x = (item.normX * fitW).roundToInt() - (72.dp.toPx()).roundToInt(),
                                                        y = (item.normY * fitH).roundToInt() - (22.dp.toPx()).roundToInt()
                                                    )
                                                }
                                                .graphicsLayer {
                                                    scaleX = item.scale
                                                    scaleY = item.scale
                                                    rotationZ = item.rotationDeg
                                                }
                                                .pointerInput(item.id) {
                                                    detectTransformGestures { _, pan, zoom, rotation ->
                                                        val current = activeItems.getOrNull(idx) as? EditorTextItem ?: return@detectTransformGestures
                                                        selectedItemId = current.id
                                                        activeItems[idx] = current.copy(
                                                            normX = (current.normX + pan.x / fitW).coerceIn(0.05f, 0.95f),
                                                            normY = (current.normY + pan.y / fitH).coerceIn(0.05f, 0.95f),
                                                            scale = (current.scale * zoom).coerceIn(0.5f, 4.0f),
                                                            rotationDeg = current.rotationDeg + rotation
                                                        )
                                                    }
                                                }
                                                .clickable {
                                                    if (selectedItemId == item.id) {
                                                        editingTextId = item.id
                                                        pendingTextInput = item.text
                                                        pendingTextPill = item.withBackgroundPill
                                                        selectedColor = Color(item.colorArgb)
                                                        showTextDialog = true
                                                    } else {
                                                        selectedItemId = item.id
                                                    }
                                                }
                                                .then(
                                                    if (isSelected) {
                                                        Modifier.border(1.dp, Color(0xFF4CA6FF), RoundedCornerShape(10.dp))
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(
                                                        if (item.withBackgroundPill) Color.Black.copy(alpha = 0.65f)
                                                        else Color.Transparent
                                                    )
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    text = item.text,
                                                    color = Color(item.colorArgb),
                                                    fontSize = 22.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                            if (isSelected) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = Color(0xFFFF3B30),
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .align(Alignment.TopEnd)
                                                        .clickable {
                                                            activeItems.remove(item)
                                                            redoItems.add(item)
                                                            selectedItemId = null
                                                        }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Remove text",
                                                        tint = Color.White,
                                                        modifier = Modifier.padding(3.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    is EditorStroke -> Unit
                                }
                            }
                        }
                    }
                }
            }

            // Contextual Tool Strip (Color & Brush Slider | Sticker Tray | Crop Presets)
            Surface(
                color = Color.Black.copy(alpha = 0.8f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    when (activeTool) {
                        EditorTool.DRAW, EditorTool.BLUR -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (activeTool == EditorTool.BLUR) "Blur Size" else "Size",
                                    color = Color.White.copy(alpha = 0.8f),
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Slider(
                                    value = brushSizePx,
                                    onValueChange = { brushSizePx = it },
                                    valueRange = 6f..54f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = if (activeTool == EditorTool.BLUR) Color.White else selectedColor,
                                        activeTrackColor = if (activeTool == EditorTool.BLUR) Color(0xFF4CA6FF) else selectedColor
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (activeTool == EditorTool.DRAW) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Rainbow accent indicator
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.sweepGradient(
                                                    listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                                                )
                                            )
                                    )
                                    EDITOR_COLORS.forEach { color ->
                                        val isPicked = selectedColor == color
                                        Box(
                                            modifier = Modifier
                                                .size(if (isPicked) 32.dp else 26.dp)
                                                .clip(CircleShape)
                                                .background(color)
                                                .border(
                                                    width = if (isPicked) 2.5.dp else 1.dp,
                                                    color = if (isPicked) Color.White else Color.White.copy(alpha = 0.35f),
                                                    shape = CircleShape
                                                )
                                                .clickable { selectedColor = color }
                                        )
                                    }
                                }
                            }
                        }

                        EditorTool.STICKER -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                EDITOR_STICKERS.forEach { emoji ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White.copy(alpha = 0.1f),
                                        modifier = Modifier.clickable {
                                            val newItem = EditorStickerItem(
                                                id = "sticker_${System.nanoTime()}",
                                                emoji = emoji
                                            )
                                            activeItems.add(newItem)
                                            redoItems.clear()
                                            selectedItemId = newItem.id
                                        }
                                    ) {
                                        Text(
                                            text = emoji,
                                            fontSize = 26.sp,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        EditorTool.CROP -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EditorCropPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = cropPreset == preset,
                                        onClick = { cropPreset = preset },
                                        label = { Text(preset.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFF4CA6FF),
                                            selectedLabelColor = Color.White,
                                            labelColor = Color.White.copy(alpha = 0.85f)
                                        )
                                    )
                                }
                            }
                        }

                        EditorTool.TEXT, EditorTool.NONE -> Unit
                    }

                    // Bottom Pill Bar: X | DRAW | BLUR | STICKER | TEXT | CROP | ✓
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = Color(0xFF191C22),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier.testTag("editor_close_btn")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Cancel editing", tint = Color.White)
                            }

                            EditorToolChip(
                                label = "DRAW",
                                icon = Icons.Rounded.Brush,
                                selected = activeTool == EditorTool.DRAW,
                                tag = "editor_draw_tab",
                                onClick = { activeTool = EditorTool.DRAW }
                            )
                            EditorToolChip(
                                label = "BLUR",
                                icon = Icons.Rounded.BlurOn,
                                selected = activeTool == EditorTool.BLUR,
                                tag = "editor_blur_tab",
                                onClick = { activeTool = EditorTool.BLUR }
                            )
                            EditorToolChip(
                                label = "STICKER",
                                icon = Icons.Rounded.EmojiEmotions,
                                selected = activeTool == EditorTool.STICKER,
                                tag = "editor_sticker_tab",
                                onClick = { activeTool = EditorTool.STICKER }
                            )
                            EditorToolChip(
                                label = "TEXT",
                                icon = Icons.Rounded.Title,
                                selected = activeTool == EditorTool.TEXT,
                                tag = "editor_text_tab",
                                onClick = {
                                    activeTool = EditorTool.TEXT
                                    editingTextId = null
                                    pendingTextInput = ""
                                    showTextDialog = true
                                }
                            )
                            EditorToolChip(
                                label = "CROP",
                                icon = Icons.Rounded.Crop,
                                selected = activeTool == EditorTool.CROP,
                                tag = "editor_crop_tab",
                                onClick = { activeTool = EditorTool.CROP }
                            )

                            IconButton(
                                onClick = {
                                    val base = transformedBitmap ?: return@IconButton
                                    isExporting = true
                                    scope.launch {
                                        val outputs = withContext(Dispatchers.IO) {
                                            bakeEditedOutputs(
                                                cacheDir = context.cacheDir,
                                                baseBitmap = base,
                                                items = activeItems.toList(),
                                                createStickerToo = allowSendToChat && onCreateSticker != null
                                            )
                                        }
                                        isExporting = false
                                        bakedOutputs = outputs
                                    }
                                },
                                enabled = transformedBitmap != null && !isExporting,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF4CA6FF))
                                    .testTag("editor_done_btn")
                            ) {
                                if (isExporting) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(Icons.Rounded.Check, contentDescription = "Done editing", tint = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Add / Edit Text Overlay Dialog
        if (showTextDialog) {
            AlertDialog(
                onDismissRequest = { showTextDialog = false },
                title = { Text(if (editingTextId != null) "Edit Text" else "Add Text") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = pendingTextInput,
                            onValueChange = { pendingTextInput = it },
                            placeholder = { Text("Type caption or label...") },
                            singleLine = false,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EDITOR_COLORS.forEach { c ->
                                val picked = selectedColor == c
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(c)
                                        .border(if (picked) 2.5.dp else 1.dp, Color.White, CircleShape)
                                        .clickable { selectedColor = c }
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(
                                selected = pendingTextPill,
                                onClick = { pendingTextPill = !pendingTextPill },
                                label = { Text(if (pendingTextPill) "Background Pill: ON" else "Background Pill: OFF") }
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val trimmed = pendingTextInput.trim()
                            if (trimmed.isNotEmpty()) {
                                val targetId = editingTextId
                                if (targetId != null) {
                                    val idx = activeItems.indexOfFirst { it.id == targetId }
                                    if (idx >= 0) {
                                        val existing = activeItems[idx] as? EditorTextItem
                                        if (existing != null) {
                                            activeItems[idx] = existing.copy(
                                                text = trimmed,
                                                colorArgb = selectedColor.toArgb(),
                                                withBackgroundPill = pendingTextPill
                                            )
                                        }
                                    }
                                } else {
                                    val newItem = EditorTextItem(
                                        id = "text_${System.nanoTime()}",
                                        text = trimmed,
                                        colorArgb = selectedColor.toArgb(),
                                        withBackgroundPill = pendingTextPill
                                    )
                                    activeItems.add(newItem)
                                    redoItems.clear()
                                    selectedItemId = newItem.id
                                }
                            }
                            showTextDialog = false
                        }
                    ) {
                        Text("Apply")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showTextDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Export / Confirm Action Dialog
        bakedOutputs?.let { outputs ->
            AlertDialog(
                onDismissRequest = { bakedOutputs = null },
                title = { Text("Export Edited Photo") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Choose how you want to save or share your edited image.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        deviceStorageHelper.exportImageFileToGallery(
                                            sourceFile = outputs.photoFile,
                                            displayName = "KDrive_Edit_${System.currentTimeMillis()}.png",
                                            mimeType = "image/png"
                                        )
                                    }.onSuccess {
                                        bakedOutputs = null
                                        onSaveToGalleryDone("Saved edited photo to Gallery")
                                        onClose()
                                    }.onFailure { err ->
                                        bakedOutputs = null
                                        onSaveToGalleryDone(err.message ?: "Failed to save to Gallery")
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_export_gallery_btn")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save to Gallery")
                        }

                        if (allowSendToChat && onSendEditedPhoto != null) {
                            Button(
                                onClick = {
                                    bakedOutputs = null
                                    onSendEditedPhoto(outputs.photoFile)
                                    onClose()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF007AFF)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_export_send_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Send to Chat")
                            }
                        }

                        if (allowSendToChat && onCreateSticker != null && outputs.stickerFile != null) {
                            Button(
                                onClick = {
                                    bakedOutputs = null
                                    onCreateSticker(outputs.stickerFile)
                                    onClose()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8E44AD)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_export_sticker_btn")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Send as Sticker (512x512)")
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { bakedOutputs = null }) {
                        Text("Back to Editor")
                    }
                }
            )
        }
    }
}

@Composable
private fun EditorToolChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Color(0xFF4CA6FF).copy(alpha = 0.22f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) Color(0xFF4CA6FF) else Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            color = if (selected) Color(0xFF4CA6FF) else Color.White.copy(alpha = 0.7f),
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

private fun applyRotationAndCrop(raw: Bitmap, rotationDegrees: Int, ratio: Float?): Bitmap {
    val rotated = if (rotationDegrees % 360 != 0) {
        val m = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
    } else {
        raw
    }
    if (ratio == null) return rotated

    val curW = rotated.width
    val curH = rotated.height
    val curRatio = curW.toFloat() / curH.toFloat().coerceAtLeast(1f)
    val targetW: Int
    val targetH: Int
    if (curRatio > ratio) {
        targetH = curH
        targetW = (curH * ratio).roundToInt().coerceIn(1, curW)
    } else {
        targetW = curW
        targetH = (curW / ratio).roundToInt().coerceIn(1, curH)
    }
    val x = ((curW - targetW) / 2).coerceAtLeast(0)
    val y = ((curH - targetH) / 2).coerceAtLeast(0)
    return Bitmap.createBitmap(rotated, x, y, targetW, targetH)
}

private fun bakeEditedOutputs(
    cacheDir: File,
    baseBitmap: Bitmap,
    items: List<EditorOverlayItem>,
    createStickerToo: Boolean
): BakedEditorOutputs {
    val out = baseBitmap.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(out)
    val w = out.width.toFloat()
    val h = out.height.toFloat()
    val minDim = min(w, h).coerceAtLeast(1f)

    // Precompute blurred version only if at least one blur stroke exists
    val hasBlur = items.any { it is EditorStroke && it.isBlur }
    val blurredShader = if (hasBlur) {
        val smallW = (out.width / 14).coerceAtLeast(16)
        val smallH = (out.height / 14).coerceAtLeast(16)
        val tiny = Bitmap.createScaledBitmap(out, smallW, smallH, true)
        val upscaled = Bitmap.createScaledBitmap(tiny, out.width, out.height, true)
        BitmapShader(upscaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    } else {
        null
    }

    items.forEach { item ->
        when (item) {
            is EditorStroke -> {
                if (item.pointsNorm.isEmpty()) return@forEach
                val path = android.graphics.Path()
                path.moveTo(item.pointsNorm.first().x * w, item.pointsNorm.first().y * h)
                for (i in 1 until item.pointsNorm.size) {
                    path.lineTo(item.pointsNorm[i].x * w, item.pointsNorm[i].y * h)
                }
                if (item.pointsNorm.size == 1) {
                    path.lineTo(item.pointsNorm.first().x * w + 1f, item.pointsNorm.first().y * h + 1f)
                }
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    strokeWidth = item.strokeWidthNorm * minDim
                    if (item.isBlur && blurredShader != null) {
                        shader = blurredShader
                    } else {
                        color = item.colorArgb
                    }
                }
                canvas.drawPath(path, paint)
            }

            is EditorStickerItem -> {
                canvas.save()
                val cx = item.normX * w
                val cy = item.normY * h
                canvas.translate(cx, cy)
                canvas.rotate(item.rotationDeg)
                canvas.scale(item.scale, item.scale)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = minDim * 0.14f
                    textAlign = Paint.Align.CENTER
                }
                val fm = paint.fontMetrics
                val baseline = -(fm.ascent + fm.descent) / 2f
                canvas.drawText(item.emoji, 0f, baseline, paint)
                canvas.restore()
            }

            is EditorTextItem -> {
                canvas.save()
                val cx = item.normX * w
                val cy = item.normY * h
                canvas.translate(cx, cy)
                canvas.rotate(item.rotationDeg)
                canvas.scale(item.scale, item.scale)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = item.colorArgb
                    textSize = minDim * 0.065f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val textW = paint.measureText(item.text)
                val fm = paint.fontMetrics
                val textH = fm.descent - fm.ascent
                if (item.withBackgroundPill) {
                    val padX = textH * 0.45f
                    val padY = textH * 0.28f
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.argb(175, 0, 0, 0)
                    }
                    val rect = RectF(
                        -textW / 2f - padX,
                        -textH / 2f - padY,
                        textW / 2f + padX,
                        textH / 2f + padY
                    )
                    canvas.drawRoundRect(rect, 18f, 18f, bgPaint)
                }
                val baseline = -(fm.ascent + fm.descent) / 2f
                canvas.drawText(item.text, 0f, baseline, paint)
                canvas.restore()
            }
        }
    }

    val stagingDir = File(cacheDir, "kdrive_staging").apply { mkdirs() }
    val stamp = System.currentTimeMillis()
    val photoFile = File(stagingDir, "kdrive_edited_$stamp.png")
    FileOutputStream(photoFile).use { fos ->
        out.compress(Bitmap.CompressFormat.PNG, 95, fos)
    }

    val stickerFile = if (createStickerToo) {
        val stickerBmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val sCanvas = Canvas(stickerBmp)
        val scale = min(512f / w, 512f / h)
        val drawW = w * scale
        val drawH = h * scale
        val left = (512f - drawW) / 2f
        val top = (512f - drawH) / 2f
        sCanvas.drawBitmap(out, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
        val sFile = File(stagingDir, "kdrive_sticker_$stamp.webp")
        FileOutputStream(sFile).use { fos ->
            @Suppress("DEPRECATION")
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                Bitmap.CompressFormat.WEBP
            }
            stickerBmp.compress(format, 92, fos)
        }
        stickerBmp.recycle()
        sFile
    } else {
        null
    }

    out.recycle()
    return BakedEditorOutputs(photoFile = photoFile, stickerFile = stickerFile)
}
