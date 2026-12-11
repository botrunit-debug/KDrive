package com.khcloudfile.kdrive.ui.settings

import android.net.Uri
import com.khcloudfile.kdrive.BuildConfig
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.local.db.FolderEntity
import com.khcloudfile.kdrive.data.telegram.TelegramSessionInfo
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashBinSheet(
    trashFiles: List<CloudFileEntity>,
    onRestore: (List<CloudFileEntity>) -> Unit,
    onDeletePermanently: (List<CloudFileEntity>) -> Unit,
    onDismiss: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Trash / Recycle Bin", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Deleted files stay here for 30 days before permanent removal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (trashFiles.isNotEmpty()) {
                    TextButton(onClick = { onDeletePermanently(trashFiles) }) {
                        Text("Empty Trash", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (trashFiles.isEmpty()) {
                Text(
                    "Trash is empty.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(trashFiles, key = { it.id }) { file ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val daysLeft = file.deletedAt?.let {
                                        val elapsedDays = ((System.currentTimeMillis() - it) / (24L * 3600L * 1000L)).toInt()
                                        (30 - elapsedDays).coerceIn(0, 30)
                                    } ?: 30
                                    Text(
                                        "${Formatters.formatBytes(file.sizeBytes)} · $daysLeft days left",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onRestore(listOf(file)) }) {
                                    Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "Restore", tint = kColors.telegramAccent)
                                }
                                IconButton(onClick = { onDeletePermanently(listOf(file)) }) {
                                    Icon(Icons.Rounded.DeleteForever, contentDescription = "Delete permanently", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecretFolderSheet(
    hasPinConfigured: Boolean,
    secretFiles: List<CloudFileEntity>,
    onVerifyOrCreatePin: (String) -> Boolean,
    onPreviewFile: (CloudFileEntity) -> Unit,
    onUnhideFile: (CloudFileEntity) -> Unit,
    onUploadSecretUris: (List<Uri>) -> Unit,
    onDismiss: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    var unlocked by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onUploadSecretUris(uris)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = kColors.telegramAccent)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Secret Folder", style = MaterialTheme.typography.titleLarge)
            }

            if (!unlocked) {
                Text(
                    if (hasPinConfigured) "Enter your 4-digit PIN to unlock Secret Folder."
                    else "Create a 4-digit PIN to protect your hidden Secret Folder.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = {
                        pinInput = it.filter { c -> c.isDigit() }.take(4)
                        pinError = null
                    },
                    label = { Text("4-Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (pinError != null) {
                    Text(pinError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    onClick = {
                        if (pinInput.length == 4 && onVerifyOrCreatePin(pinInput)) {
                            unlocked = true
                        } else {
                            pinError = "Incorrect PIN. Please try again."
                        }
                    },
                    enabled = pinInput.length == 4,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(if (hasPinConfigured) "Unlock Vault" else "Set PIN & Open Vault")
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${secretFiles.size} hidden file(s)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { picker.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add File")
                    }
                }
                if (secretFiles.isEmpty()) {
                    Text(
                        "No files in Secret Folder yet. Move sensitive files here from Files or upload directly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(secretFiles, key = { it.id }) { file ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.clickable {
                                    onDismiss()
                                    onPreviewFile(file)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(Formatters.formatBytes(file.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick = { onUnhideFile(file) }) {
                                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Unhide")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelegramSessionsSheet(
    sessions: List<TelegramSessionInfo>,
    isLoading: Boolean,
    onTerminate: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val kColors = LocalKDriveColors.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Active Telegram Sessions", style = MaterialTheme.typography.titleLarge)
            Text(
                "Devices currently signed in to this Telegram account.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = kColors.telegramAccent)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sessions, key = { it.id }) { s ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Devices,
                                    contentDescription = null,
                                    tint = if (s.isCurrent) kColors.onlineGreen else kColors.telegramAccent
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${s.applicationName} ${s.applicationVersion}".trim(),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "${s.deviceModel} · ${s.platform} ${s.systemVersion}".trim(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${s.location.ifBlank { "Unknown" }} · ${s.ipAddress}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (s.isCurrent) {
                                    Text("Current", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = kColors.onlineGreen)
                                } else {
                                    TextButton(onClick = { onTerminate(s.id) }) {
                                        Text("Terminate", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HideFromRecentSheet(
    folders: List<FolderEntity>,
    onToggleFolder: (FolderEntity) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.FolderOff, contentDescription = null, tint = LocalKDriveColors.current.telegramAccent)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Hide Folders from Recent", style = MaterialTheme.typography.titleLarge)
            }
            Text(
                "Files inside toggled folders will stay hidden from the Home 'Recent in cloud' list.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (folders.isEmpty()) {
                Text("Create a folder first to hide it from Recent.", style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(
                    modifier = Modifier.height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(folders, key = { it.id }) { folder ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(folder.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Switch(
                                checked = folder.hideFromRecent,
                                onCheckedChange = { onToggleFolder(folder) }
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
fun PrivacyPolicyTermsDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Privacy Policy & Terms") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("KDrive v${BuildConfig.VERSION_NAME} · Developed by TG : @KHCloudFile", style = MaterialTheme.typography.titleSmall)
                Text(
                    "• Your files are stored directly in your private Telegram account via official MTProto (TDLib). KDrive operates zero intermediate cloud servers.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "• Session encryption keys, PIN hashes (PBKDF2), and app preferences are protected with Android Keystore EncryptedSharedPreferences.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "• Enabling 'Index Files Locally' omits KDrive folder/filename caption tags from uploaded Telegram messages.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
