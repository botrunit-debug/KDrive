package com.khcloudfile.kdrive.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Brightness3
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.data.stream.Cs3Episode
import com.khcloudfile.kdrive.data.stream.Cs3ServerSource
import com.khcloudfile.kdrive.data.stream.DecoderMode
import com.khcloudfile.kdrive.data.stream.VideoQualityOption

val MxBlue = Color(0xFF3EA6FF)
private val MxPanelBg = Color(0xEB151821)
private val MxCircleBg = Color(0xCC242936)

enum class MxShortcutId(
    val key: String,
    val label: String,
    val icon: ImageVector
) {
    NIGHT_MODE("NIGHT_MODE", "Night mode", Icons.Rounded.NightlightRound),
    SHUFFLE("SHUFFLE", "Shuffle", Icons.Rounded.Shuffle),
    LOOP("LOOP", "Loop", Icons.Rounded.Repeat),
    MUTE("MUTE", "Mute", Icons.Rounded.VolumeOff),
    SLEEP_TIMER("SLEEP_TIMER", "Sleep timer", Icons.Rounded.Timer),
    AB_REPEAT("AB_REPEAT", "A - B repeat", Icons.Rounded.RepeatOne),
    EQUALIZER("EQUALIZER", "Equalizer", Icons.Rounded.GraphicEq),
    SPEED("SPEED", "Speed", Icons.Rounded.Speed),
    CUSTOMISE_ITEMS("CUSTOMISE_ITEMS", "Customise Items", Icons.Rounded.Edit),
    BACKGROUND_PLAY("BACKGROUND_PLAY", "Background", Icons.Rounded.Headphones),
    SCREEN_ROTATION("SCREEN_ROTATION", "Screen Rotation", Icons.Rounded.ScreenRotation),
    SERVERS("SERVERS", "Servers", Icons.Rounded.Dns),
    QUALITY("QUALITY", "Quality", Icons.Rounded.HighQuality)
}

data class MxTrackItem(
    val id: String,
    val label: String,
    val selected: Boolean
)

enum class MxThreeDotAction(val label: String, val icon: ImageVector) {
    ASPECT_RATIO("Aspect Ratio", Icons.Rounded.AspectRatio),
    DISPLAY_SETTINGS("Display Settings", Icons.Rounded.DisplaySettings),
    PLAYLISTS("Playlists", Icons.AutoMirrored.Rounded.PlaylistPlay),
    NETWORK_STREAM("Network Stream", Icons.Rounded.Link),
    INFORMATION("Information", Icons.Rounded.Info),
    SHARE("Share", Icons.Rounded.Share),
    CUT("Cut", Icons.Rounded.ContentCut),
    BOOKMARK("Bookmark", Icons.Rounded.BookmarkBorder),
    TUTORIAL("Tutorial", Icons.Rounded.HelpOutline),
    MORE("More", Icons.Rounded.MoreHoriz)
}

@Composable
fun MxThreeDotGridOverlay(
    videoDisplayEnabled: Boolean,
    shortcutsEnabled: Boolean,
    onToggleVideoDisplay: (Boolean) -> Unit,
    onToggleShortcuts: (Boolean) -> Unit,
    onAction: (MxThreeDotAction) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.50f))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        Surface(
            modifier = Modifier
                .widthIn(min = 290.dp, max = 380.dp)
                .clickable(enabled = false) { }
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
                .testTag("mx_three_dot_grid"),
            shape = RoundedCornerShape(22.dp),
            color = MxPanelBg
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.heightIn(max = 290.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(MxThreeDotAction.entries) { action ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onAction(action) }
                                .padding(vertical = 4.dp)
                                .testTag("mx_grid_${action.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(MxCircleBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = action.icon,
                                    contentDescription = action.label,
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = action.label,
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Video Display",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = videoDisplayEnabled,
                        onCheckedChange = onToggleVideoDisplay,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = MxBlue
                        ),
                        modifier = Modifier.testTag("mx_toggle_video_display")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Shortcuts",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = shortcutsEnabled,
                        onCheckedChange = onToggleShortcuts,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = MxBlue
                        ),
                        modifier = Modifier.testTag("mx_toggle_shortcuts")
                    )
                }
            }
        }
    }
}

@Composable
fun MxShortcutsCustomizerDialog(
    enabledShortcuts: Set<String>,
    onToggleShortcut: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val items = MxShortcutId.entries
    val rows = items.chunked(2)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(min = 300.dp, max = 480.dp)
                .padding(16.dp)
                .clickable(enabled = false) { }
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp)),
            shape = RoundedCornerShape(18.dp),
            color = MxPanelBg
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "Select shortcuts",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    rows.forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            pair.forEach { shortcut ->
                                val checked = shortcut.key in enabledShortcuts
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onToggleShortcut(shortcut.key, !checked) }
                                        .padding(vertical = 4.dp, horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { onToggleShortcut(shortcut.key, it) },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = MxBlue,
                                            uncheckedColor = Color.White.copy(alpha = 0.6f),
                                            checkmarkColor = Color.Black
                                        )
                                    )
                                    Text(
                                        text = shortcut.label,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("OK", color = MxBlue, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun MxDecoderDialog(
    selectedMode: DecoderMode,
    onSelectMode: (DecoderMode) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(min = 270.dp, max = 360.dp)
                .clickable(enabled = false) { }
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
            shape = RoundedCornerShape(12.dp),
            color = MxPanelBg
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "Select decoder",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(modifier = Modifier.height(10.dp))
                DecoderMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                onSelectMode(mode)
                                onDismiss()
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedMode == mode,
                            onClick = {
                                onSelectMode(mode)
                                onDismiss()
                            },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = MxBlue,
                                unselectedColor = Color.White.copy(alpha = 0.7f)
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = mode.label, color = Color.White, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

@Composable
fun MxAudioTrackSheet(
    tracks: List<MxTrackItem>,
    isAudioDisabled: Boolean,
    useSwAudioDecoder: Boolean,
    audioSyncSec: Float,
    stereoMode: String,
    avSyncEnabled: Boolean,
    onSelectTrack: (String) -> Unit,
    onDisableAudio: () -> Unit,
    onToggleSwAudio: (Boolean) -> Unit,
    onOpenExternalAudio: () -> Unit,
    onCycleStereoMode: () -> Unit,
    onChangeSync: (Float) -> Unit,
    onToggleAvSync: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.50f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.CenterEnd
    ) {
        Surface(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(min = 270.dp, max = 330.dp)
                .clickable(enabled = false) { },
            color = Color(0xF00B0D12)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 22.dp)
            ) {
                Text(
                    text = "Audio Track",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (tracks.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = !isAudioDisabled,
                            onClick = { onSelectTrack("default") },
                            colors = RadioButtonDefaults.colors(selectedColor = MxBlue)
                        )
                        Text("Audio track #1", color = Color.White)
                    }
                } else {
                    tracks.forEach { t ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectTrack(t.id) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = t.selected && !isAudioDisabled,
                                onClick = { onSelectTrack(t.id) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = MxBlue,
                                    unselectedColor = Color.White.copy(alpha = 0.65f)
                                )
                            )
                            Text(t.label, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onDisableAudio),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = isAudioDisabled,
                        onClick = onDisableAudio,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = MxBlue,
                            unselectedColor = Color.White.copy(alpha = 0.65f)
                        )
                    )
                    Text("Disable", color = Color.White)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleSwAudio(!useSwAudioDecoder) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = useSwAudioDecoder,
                        onCheckedChange = onToggleSwAudio,
                        colors = CheckboxDefaults.colors(checkedColor = MxBlue, checkmarkColor = Color.Black)
                    )
                    Text("Use SW audio decoder", color = Color.White, fontSize = 14.sp)
                }

                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.padding(vertical = 10.dp)
                )

                Text(
                    text = "Open",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenExternalAudio)
                        .padding(vertical = 10.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onCycleStereoMode)
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Stereo mode", color = Color.White, style = MaterialTheme.typography.bodyLarge)
                    Text(stereoMode, color = MxBlue, style = MaterialTheme.typography.labelLarge)
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Synchronization", color = Color.White, fontSize = 14.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MxCircleBg,
                            modifier = Modifier
                                .size(30.dp)
                                .clickable { onChangeSync((audioSyncSec - 0.1f).coerceIn(-10f, 10f)) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("−", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(shape = RoundedCornerShape(6.dp), color = MxCircleBg) {
                            Text(
                                text = String.format(java.util.Locale.US, "%.2fs", audioSyncSec),
                                color = Color.White,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = MxCircleBg,
                            modifier = Modifier
                                .size(30.dp)
                                .clickable { onChangeSync((audioSyncSec + 0.1f).coerceIn(-10f, 10f)) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("+", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleAvSync(!avSyncEnabled) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("AV sync", color = Color.White, style = MaterialTheme.typography.bodyLarge)
                    Checkbox(
                        checked = avSyncEnabled,
                        onCheckedChange = onToggleAvSync,
                        colors = CheckboxDefaults.colors(checkedColor = MxBlue, checkmarkColor = Color.Black)
                    )
                }
            }
        }
    }
}

@Composable
fun MxSubtitleSheet(
    tracks: List<MxTrackItem>,
    externalSubLabel: String?,
    subtitlesEnabled: Boolean,
    subtitleScaleSp: Float,
    subSyncSec: Float,
    aiTranslateEnabled: Boolean,
    onSelectTrack: (String) -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onOpenLocalSubtitle: () -> Unit,
    onClearExternalSubtitle: () -> Unit,
    onToggleAiTranslate: () -> Unit,
    onChangeSync: (Float) -> Unit,
    onChangeFontSize: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.50f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.CenterEnd
    ) {
        Surface(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(min = 270.dp, max = 330.dp)
                .clickable(enabled = false) { },
            color = Color(0xF00B0D12)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 22.dp)
            ) {
                Text(
                    text = "Subtitle",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (externalSubLabel != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = subtitlesEnabled,
                            onClick = { onToggleEnabled(true) },
                            colors = RadioButtonDefaults.colors(selectedColor = MxBlue)
                        )
                        Text(
                            text = externalSubLabel,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onClearExternalSubtitle) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove subtitle", tint = Color.White)
                        }
                    }
                }

                tracks.forEach { t ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTrack(t.id) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = t.selected && subtitlesEnabled,
                            onClick = { onSelectTrack(t.id) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = MxBlue,
                                unselectedColor = Color.White.copy(alpha = 0.65f)
                            )
                        )
                        Text(t.label, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Text(
                    text = "Open",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenLocalSubtitle)
                        .padding(vertical = 10.dp)
                )

                Text(
                    text = "Online subtitles",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenLocalSubtitle)
                        .padding(vertical = 10.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onToggleAiTranslate)
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("AI Subtitles Translation", color = Color.White, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = if (aiTranslateEnabled) "ON" else "OFF",
                        color = if (aiTranslateEnabled) MxBlue else Color.White.copy(alpha = 0.5f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Synchronization", color = Color.White, style = MaterialTheme.typography.bodyLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "−",
                            color = MxBlue,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clickable { onChangeSync(subSyncSec - 0.1f) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        Text(
                            String.format(java.util.Locale.US, "%.2fs", subSyncSec),
                            color = Color.White,
                            fontSize = 13.sp
                        )
                        Text(
                            "+",
                            color = MxBlue,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clickable { onChangeSync(subSyncSec + 0.1f) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleEnabled(!subtitlesEnabled) }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Panel", color = Color.White, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (subtitlesEnabled) "Shown" else "Hidden",
                        color = MxBlue,
                        fontSize = 13.sp
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text("Customization (${subtitleScaleSp.toInt()}sp)", color = Color.White, fontSize = 14.sp)
                Slider(
                    value = subtitleScaleSp,
                    onValueChange = onChangeFontSize,
                    valueRange = 14f..28f,
                    colors = SliderDefaults.colors(thumbColor = MxBlue, activeTrackColor = MxBlue)
                )
            }
        }
    }
}

@Composable
fun MxServersAndQualitySheet(
    servers: List<Cs3ServerSource>,
    activeServerId: String,
    selectedQuality: VideoQualityOption,
    onSelectServer: (Cs3ServerSource) -> Unit,
    onSelectQuality: (VideoQualityOption) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(min = 300.dp, max = 440.dp)
                .padding(16.dp)
                .clickable(enabled = false) { }
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp)),
            shape = RoundedCornerShape(20.dp),
            color = MxPanelBg
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "CS3 Servers & Quality",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("Quality (Adaptive Bitrate)", color = MxBlue, style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VideoQualityOption.entries.forEach { q ->
                        val active = q == selectedQuality
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) MxBlue else MxCircleBg,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectQuality(q) }
                        ) {
                            Text(
                                text = q.label,
                                color = if (active) Color.Black else Color.White,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text("Available Servers", color = MxBlue, style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                servers.forEach { srv ->
                    val selected = srv.id == activeServerId
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MxBlue.copy(alpha = 0.18f) else MxCircleBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectServer(srv)
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = {
                                    onSelectServer(srv)
                                    onDismiss()
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = MxBlue)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(srv.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(
                                    text = if (srv.isHls) "HLS / M3U8" else "Direct Stream · ${srv.quality}",
                                    color = Color.White.copy(alpha = 0.68f),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = MxBlue)
                    }
                }
            }
        }
    }
}

@Composable
fun MxPlaylistSheet(
    episodes: List<Cs3Episode>,
    activeIndex: Int,
    onSelectEpisode: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(min = 300.dp, max = 440.dp)
                .padding(16.dp)
                .clickable(enabled = false) { }
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp)),
            shape = RoundedCornerShape(20.dp),
            color = MxPanelBg
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "Playlists & Episodes (${episodes.size})",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(episodes, key = { idx, ep -> "${ep.id}_$idx" }) { idx, ep ->
                        val isActive = idx == activeIndex
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isActive) MxBlue.copy(alpha = 0.22f) else MxCircleBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectEpisode(idx)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = if (isActive) MxBlue else Color.White.copy(alpha = 0.6f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Ep ${ep.episodeNumber} · ${ep.title}",
                                        color = Color.White,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close", color = MxBlue) }
                }
            }
        }
    }
}

@Composable
fun MxNetworkStreamDialog(
    initialUrl: String = "",
    onDismiss: () -> Unit,
    onPlayStream: (String) -> Unit
) {
    var url by remember { mutableStateOf(initialUrl) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Network Stream / CS3 URL") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Paste an .m3u8, .mp4, .mkv, .ts, or CloudStream3 link to stream:",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    placeholder = { Text("https://example.com/stream.m3u8") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = url.isNotBlank(),
                onClick = { onPlayStream(url.trim()) }
            ) {
                Text("Play", color = MxBlue, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun MxEqualizerSheet(
    boostMb: Int,
    onBoostChange: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Equalizer & Audio Boost") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Loudness Gain: ${boostMb / 100}%", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = boostMb.toFloat(),
                    onValueChange = { onBoostChange(it.toInt()) },
                    valueRange = 0f..1500f,
                    colors = SliderDefaults.colors(thumbColor = MxBlue, activeTrackColor = MxBlue)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Flat" to 0, "Vocal" to 450, "Cinema" to 900, "Max" to 1400).forEach { (label, valMb) ->
                        TextButton(onClick = { onBoostChange(valMb) }) {
                            Text(label, color = MxBlue)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = MxBlue) }
        }
    )
}

@Composable
fun MxSleepTimerDialog(
    activeMinutesLeft: Int,
    onSelectMinutes: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(0 to "Off", 15 to "15 min", 30 to "30 min", 45 to "45 min", 60 to "60 min")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sleep Timer") },
        text = {
            Column {
                if (activeMinutesLeft > 0) {
                    Text(
                        text = "$activeMinutesLeft min remaining",
                        color = MxBlue,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                options.forEach { (mins, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectMinutes(mins)
                                onDismiss()
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = (mins == 0 && activeMinutesLeft == 0) || (mins > 0 && activeMinutesLeft in (mins - 5)..mins),
                            onClick = {
                                onSelectMinutes(mins)
                                onDismiss()
                            }
                        )
                        Text(label)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun MxDisplaySettingsDialog(
    brightness: Float,
    nightMode: Boolean,
    playbackSpeed: Float,
    onBrightnessChange: (Float) -> Unit,
    onToggleNightMode: (Boolean) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Display Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Screen Brightness (${(brightness * 100).toInt()}%)")
                Slider(
                    value = brightness,
                    onValueChange = onBrightnessChange,
                    valueRange = 0.05f..1f
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Brightness3, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Night Mode Filter")
                    }
                    Switch(checked = nightMode, onCheckedChange = onToggleNightMode)
                }
                Text("Playback Speed (${String.format(java.util.Locale.US, "%.2fx", playbackSpeed)})")
                Slider(
                    value = playbackSpeed,
                    onValueChange = onSpeedChange,
                    valueRange = 0.25f..3.0f
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun MxMediaInfoDialog(
    cloudFile: CloudFileEntity,
    decoderMode: DecoderMode,
    quality: VideoQualityOption,
    streamedBytes: Long,
    proxyUrl: String?,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Media Information") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("File: ${cloudFile.name}", style = MaterialTheme.typography.bodySmall)
                Text("Size: ${Formatters.formatBytes(cloudFile.sizeBytes)}", style = MaterialTheme.typography.bodySmall)
                Text("Format: ${cloudFile.mimeType}", style = MaterialTheme.typography.bodySmall)
                Text("Decoder: ${decoderMode.label}", style = MaterialTheme.typography.bodySmall)
                Text("Quality Target: ${quality.label}", style = MaterialTheme.typography.bodySmall)
                Text("Streamed Now: ${Formatters.formatBytes(streamedBytes)}", style = MaterialTheme.typography.bodySmall)
                if (!proxyUrl.isNullOrBlank()) {
                    Text("Engine: Local HTTP Range Proxy (512KB / Priority 32)", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("OK") }
        }
    )
}

@Composable
fun MxTutorialDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Player Gestures & Controls") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("• Swipe vertically (Left side): Screen Brightness")
                Text("• Swipe vertically (Right side): Media Volume")
                Text("• Swipe horizontally anywhere: Seek forward / backward")
                Text("• Pinch in/out: Zoom & crop video")
                Text("• Double-tap Left / Right: Skip −10s / +10s")
                Text("• Swipe up near bottom / tap Next: Load next episode")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Got it") }
        }
    )
}
