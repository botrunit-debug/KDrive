package com.khcloudfile.kdrive.ui.messages

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.data.telegram.RecentLocalFileUi
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import com.khcloudfile.kdrive.ui.theme.VioletBubbleStart
import java.io.File

enum class AttachmentSheetTab(val label: String, val icon: ImageVector) {
    GALLERY("Gallery", Icons.Rounded.PhotoLibrary),
    FILE("File", Icons.Rounded.Description),
    LOCATION("Location", Icons.Rounded.LocationOn),
    ARTICLE("Article", Icons.Rounded.Article),
    POLL("Poll", Icons.Rounded.Poll),
    CONTACT("Contact", Icons.Rounded.PersonAdd)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatAttachmentSheet(
    recentAttachFiles: List<RecentLocalFileUi>,
    onRefreshRecentFiles: () -> Unit,
    onPickGalleryUris: (List<Uri>) -> Unit,
    onPickDocumentUris: (List<Uri>) -> Unit,
    onSendRecentLocalFile: (RecentLocalFileUi) -> Unit,
    onSendLocation: (Double, Double) -> Unit,
    onSendArticle: (String, String) -> Unit,
    onSendPoll: (String, String, List<String>, Boolean) -> Unit,
    onSendContact: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val kColors = LocalKDriveColors.current
    var selectedTab by remember { mutableStateOf(AttachmentSheetTab.GALLERY) }
    var filterKdriveOnly by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onRefreshRecentFiles()
    }

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var cameraPermissionHint by remember { mutableStateOf(false) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val captured = pendingCameraUri
        pendingCameraUri = null
        if (success && captured != null) {
            onPickGalleryUris(listOf(captured))
            onDismiss()
        }
    }

    fun launchCamera() {
        val photoFile = File(context.cacheDir, "cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraPermissionHint = false
            launchCamera()
        } else {
            cameraPermissionHint = true
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onPickGalleryUris(uris)
            onDismiss()
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onPickDocumentUris(uris)
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF131A24)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            // Active Tab Workspace
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 320.dp, max = 470.dp)
                    .padding(horizontal = 16.dp)
            ) {
                when (selectedTab) {
                    AttachmentSheetTab.GALLERY -> {
                        val visualRecent = remember(recentAttachFiles) {
                            recentAttachFiles.filter {
                                it.extension in setOf("JPG", "JPEG", "PNG", "WEBP", "MP4", "MKV")
                            }
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Gallery & Camera",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                                TextButton(onClick = {
                                    mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                                }) {
                                    Text("System Picker", color = kColors.telegramAccent)
                                }
                            }

                            if (cameraPermissionHint) {
                                Text(
                                    text = "Camera permission is required to capture photos.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 12.dp)
                            ) {
                                // Tile 1: Camera
                                item {
                                    Box(
                                        modifier = Modifier
                                            .height(104.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF1E293B))
                                            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(14.dp))
                                            .clickable {
                                                val granted = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.CAMERA
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (granted) launchCamera() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                            }
                                            .testTag("attach_camera_tile"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                imageVector = Icons.Rounded.CameraAlt,
                                                contentDescription = "Camera",
                                                tint = Color.White,
                                                modifier = Modifier.size(30.dp)
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text("Camera", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                        }
                                    }
                                }

                                // Tile 2: Multi-select system photo picker
                                item {
                                    Box(
                                        modifier = Modifier
                                            .height(104.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(VioletBubbleStart.copy(alpha = 0.22f))
                                            .border(1.dp, VioletBubbleStart.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                            .clickable {
                                                mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                                            }
                                            .testTag("attach_pick_media_tile"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                imageVector = Icons.Rounded.PhotoLibrary,
                                                contentDescription = "Select Photos or Videos",
                                                tint = VioletBubbleStart,
                                                modifier = Modifier.size(30.dp)
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text("Pick Media", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                        }
                                    }
                                }

                                // Recent local visual previews
                                items(visualRecent) { item ->
                                    Box(
                                        modifier = Modifier
                                            .height(104.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF1E293B))
                                            .clickable {
                                                onSendRecentLocalFile(item)
                                                onDismiss()
                                            }
                                    ) {
                                        val localImg = item.path?.takeIf { File(it).exists() }
                                        if (localImg != null) {
                                            AsyncImage(
                                                model = File(localImg),
                                                contentDescription = item.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Column(
                                                modifier = Modifier.fillMaxSize().padding(8.dp),
                                                verticalArrangement = Arrangement.Center,
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(item.extension, color = kColors.telegramAccent, fontWeight = FontWeight.Bold)
                                                Text(
                                                    item.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AttachmentSheetTab.FILE -> {
                        val visibleFiles = remember(recentAttachFiles, filterKdriveOnly) {
                            if (filterKdriveOnly) recentAttachFiles.filter { it.cloudFile != null } else recentAttachFiles
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Top Storage Source Rows: Internal Storage, Kdrive, Gallery
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFF1B2432),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    FileSourceRow(
                                        icon = Icons.Rounded.SdStorage,
                                        iconBg = Color(0xFF2563EB),
                                        title = "Internal Storage",
                                        subtitle = "Browse device documents, APKs & ZIPs",
                                        onClick = { docPicker.launch(arrayOf("*/*")) }
                                    )
                                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                                    FileSourceRow(
                                        icon = Icons.Rounded.CloudQueue,
                                        iconBg = VioletBubbleStart,
                                        title = "Kdrive",
                                        subtitle = if (filterKdriveOnly) "Showing KDrive cloud files (tap for all)" else "Filter recent cloud files from KDrive",
                                        onClick = { filterKdriveOnly = !filterKdriveOnly }
                                    )
                                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                                    FileSourceRow(
                                        icon = Icons.Rounded.PhotoLibrary,
                                        iconBg = Color(0xFF16A34A),
                                        title = "Gallery",
                                        subtitle = "Send uncompressed image or video",
                                        onClick = { docPicker.launch(arrayOf("image/*", "video/*")) }
                                    )
                                }
                            }

                            Text(
                                text = if (filterKdriveOnly) "Kdrive Files" else "Recent files",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White.copy(alpha = 0.72f)
                            )

                            if (visibleFiles.isEmpty()) {
                                Text(
                                    text = "No recent files cached yet. Pick from Internal Storage above.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.55f),
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxWidth().heightIn(max = 210.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 10.dp)
                                ) {
                                    items(visibleFiles, key = { "${it.name}_${it.path}_${it.sizeBytes}" }) { item ->
                                        val badgeColor = when (item.extension) {
                                            "APK", "KAPK" -> Color(0xFF22C55E)
                                            "ZIP", "RAR", "7Z" -> Color(0xFFF59E0B)
                                            "PDF" -> Color(0xFFEF4444)
                                            else -> kColors.telegramAccent
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = Color(0xFF1B2432),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable {
                                                    onSendRecentLocalFile(item)
                                                    onDismiss()
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(badgeColor.copy(alpha = 0.18f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = item.extension.take(4),
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = badgeColor
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = item.name,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = Color.White,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = Formatters.formatBytes(item.sizeBytes),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White.copy(alpha = 0.6f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AttachmentSheetTab.LOCATION -> {
                        var latText by remember { mutableStateOf("23.8103") }
                        var lonText by remember { mutableStateOf("90.4125") }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Share Location", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    "Dhaka" to Pair("23.8103", "90.4125"),
                                    "London" to Pair("51.5074", "-0.1278"),
                                    "Tokyo" to Pair("35.6762", "139.6503")
                                ).forEach { (label, coords) ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF1E293B),
                                        modifier = Modifier.clickable {
                                            latText = coords.first
                                            lonText = coords.second
                                        }
                                    ) {
                                        Text(label, style = MaterialTheme.typography.labelMedium, color = kColors.telegramAccent, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                                    }
                                }
                            }
                            DarkSheetTextField(value = latText, onValueChange = { latText = it }, label = "Latitude")
                            DarkSheetTextField(value = lonText, onValueChange = { lonText = it }, label = "Longitude")
                            val lat = latText.toDoubleOrNull()
                            val lon = lonText.toDoubleOrNull()
                            Button(
                                onClick = {
                                    if (lat != null && lon != null) {
                                        onSendLocation(lat, lon)
                                        onDismiss()
                                    }
                                },
                                enabled = lat != null && lon != null,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = VioletBubbleStart),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Send Location", color = Color.White)
                            }
                        }
                    }

                    AttachmentSheetTab.ARTICLE -> {
                        ArticleEditorContent(
                            onAttachDocument = { docPicker.launch(arrayOf("*/*")) },
                            onSendArticle = { title, body ->
                                onSendArticle(title, body)
                                onDismiss()
                            }
                        )
                    }

                    AttachmentSheetTab.POLL -> {
                        PollCreatorContent(
                            onCreatePoll = { question, desc, options, showVoters ->
                                onSendPoll(question, desc, options, showVoters)
                                onDismiss()
                            }
                        )
                    }

                    AttachmentSheetTab.CONTACT -> {
                        var first by remember { mutableStateOf("") }
                        var last by remember { mutableStateOf("") }
                        var phone by remember { mutableStateOf("") }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Share Contact", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            DarkSheetTextField(value = first, onValueChange = { first = it }, label = "First Name")
                            DarkSheetTextField(value = last, onValueChange = { last = it }, label = "Last Name (Optional)")
                            DarkSheetTextField(value = phone, onValueChange = { phone = it }, label = "Phone Number")
                            Button(
                                onClick = {
                                    onSendContact(phone, first, last)
                                    onDismiss()
                                },
                                enabled = phone.isNotBlank() && first.isNotBlank(),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = VioletBubbleStart),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Send Contact", color = Color.White)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Persistent Glassmorphism Bottom Attachment Toolbar: Gallery · File · Location · Article · Poll · Contact
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xE61B2533),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(24.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AttachmentSheetTab.entries.forEach { tab ->
                        val active = tab == selectedTab
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) VioletBubbleStart.copy(alpha = 0.22f) else Color.Transparent)
                                .clickable { selectedTab = tab }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                                .testTag("attach_tab_${tab.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (active) VioletBubbleStart else Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(21.dp)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) Color.White else Color.White.copy(alpha = 0.68f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArticleEditorContent(
    onAttachDocument: () -> Unit,
    onSendArticle: (String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    val undoStack = remember { mutableStateListOf<String>() }
    val redoStack = remember { mutableStateListOf<String>() }
    var showFormattingRow by remember { mutableStateOf(false) }
    var showEmojiRow by remember { mutableStateOf(false) }

    fun updateBody(next: String) {
        if (next != body) {
            undoStack.add(body)
            if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear()
            body = next
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Article Compose",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            // Floating top-right Undo / Redo pill
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF1E293B)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            if (undoStack.isNotEmpty()) {
                                redoStack.add(body)
                                body = undoStack.removeAt(undoStack.lastIndex)
                            }
                        },
                        enabled = undoStack.isNotEmpty(),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Undo",
                            tint = if (undoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.3f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            if (redoStack.isNotEmpty()) {
                                undoStack.add(body)
                                body = redoStack.removeAt(redoStack.lastIndex)
                            }
                        },
                        enabled = redoStack.isNotEmpty(),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Redo,
                            contentDescription = "Redo",
                            tint = if (redoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.3f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        DarkSheetTextField(value = title, onValueChange = { title = it }, label = "Article Title")
        DarkSheetTextField(
            value = body,
            onValueChange = ::updateBody,
            label = "Write formatted article (**bold**, _italic_, `code`, > quote)",
            singleLine = false,
            minLines = 4
        )

        if (showFormattingRow) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Bold **x**" to "**text**",
                    "Italic _x_" to "_text_",
                    "Code `x`" to "`code`"
                ).forEach { (label, snippet) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF1E293B),
                        modifier = Modifier.clickable {
                            updateBody(if (body.isBlank()) snippet else "$body $snippet")
                        }
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
            }
        }

        if (showEmojiRow) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("😀", "🔥", "❤️", "👍", "🎵", "⚡", "📌", "🎉", "✅").forEach { em ->
                    Text(
                        text = em,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { updateBody("$body$em") }
                            .padding(6.dp)
                    )
                }
            }
        }

        // Rich Text Editor Bottom Toolbar (Emoji · Aa · Bullet · Table · Quote · Attach · Send)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF1B2432),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { showEmojiRow = !showEmojiRow }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.EmojiEmotions, contentDescription = "Emoji", tint = if (showEmojiRow) VioletBubbleStart else Color.White.copy(alpha = 0.78f), modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { showFormattingRow = !showFormattingRow }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.FormatBold, contentDescription = "Formatting", tint = if (showFormattingRow) VioletBubbleStart else Color.White.copy(alpha = 0.78f), modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { updateBody(if (body.isBlank()) "• " else "$body\n• ") },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, contentDescription = "Bullet list", tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { updateBody(if (body.isBlank()) "| Col 1 | Col 2 |\n|-------|-------|\n| A     | B     |" else "$body\n| Col 1 | Col 2 |\n| A     | B     |") },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Rounded.GridOn, contentDescription = "Insert table", tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { updateBody(if (body.isBlank()) "> " else "$body\n> ") },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Rounded.FormatQuote, contentDescription = "Quote block", tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onAttachDocument, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = "Attach file", tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(20.dp))
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (title.isNotBlank() || body.isNotBlank()) VioletBubbleStart else Color.White.copy(alpha = 0.16f))
                        .clickable(enabled = title.isNotBlank() || body.isNotBlank()) {
                            onSendArticle(title, body)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send article", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun PollCreatorContent(
    onCreatePoll: (String, String, List<String>, Boolean) -> Unit
) {
    var question by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    var showWhoVoted by remember { mutableStateOf(false) }

    val validOptions = options.map { it.trim() }.filter { it.isNotEmpty() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("New Poll", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
        DarkSheetTextField(value = question, onValueChange = { question = it }, label = "Question")
        DarkSheetTextField(value = description, onValueChange = { description = it }, label = "Add Description (Optional)")

        Text("Poll Options", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
        options.forEachIndexed { idx, optVal ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = optVal,
                    onValueChange = { options[idx] = it },
                    placeholder = { Text("Option ${idx + 1}", color = Color.White.copy(alpha = 0.45f)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = darkFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                if (options.size > 2) {
                    IconButton(onClick = { options.removeAt(idx) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove option", tint = Color.White.copy(alpha = 0.65f))
                    }
                }
            }
        }

        if (options.size < 10) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1E293B))
                    .clickable { options.add("") }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = VioletBubbleStart)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Add an Option...", style = MaterialTheme.typography.labelLarge, color = VioletBubbleStart)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Show Who Voted", style = MaterialTheme.typography.titleSmall, color = Color.White)
                Text("Disable for an anonymous poll", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.6f))
            }
            Switch(checked = showWhoVoted, onCheckedChange = { showWhoVoted = it })
        }

        Button(
            onClick = { onCreatePoll(question, description, validOptions, showWhoVoted) },
            enabled = question.isNotBlank() && validOptions.size >= 2,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = VioletBubbleStart),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text("Create Poll", color = Color.White)
        }
    }
}

@Composable
private fun FileSourceRow(
    icon: ImageVector,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(21.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.62f))
        }
    }
}

@Composable
private fun DarkSheetTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    singleLine: Boolean = true,
    minLines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = Color.White.copy(alpha = 0.65f)) },
        singleLine = singleLine,
        minLines = minLines,
        shape = RoundedCornerShape(14.dp),
        colors = darkFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun darkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = VioletBubbleStart,
    unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
    focusedContainerColor = Color(0xFF1B2432),
    unfocusedContainerColor = Color(0xFF1B2432),
    cursorColor = VioletBubbleStart
)
