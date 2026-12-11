package com.khcloudfile.kdrive.ui.preview

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.data.local.db.CloudFileEntity
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import com.khcloudfile.kdrive.ui.theme.VioletBubbleEnd
import com.khcloudfile.kdrive.ui.theme.VioletBubbleStart
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FullScreenMusicPlayerOverlay(
    state: AudioPlaybackState,
    availableCloudAudio: List<CloudFileEntity> = emptyList(),
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectQueueTrack: (Int) -> Unit,
    onDownloadTrack: (AudioTrackItem) -> Unit,
    onClose: () -> Unit,
    onStopAndClose: () -> Unit = onClose,
    onRemoveQueueTracks: (Set<Int>) -> Unit = {},
    onClearQueue: () -> Unit = onStopAndClose,
    onAddCloudAudioTracks: (List<CloudFileEntity>) -> Unit = {},
    onAddLocalAudioUris: (List<Uri>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val kColors = LocalKDriveColors.current
    val track = state.activeTrack
    val activeFile = state.activeFile
    if (track == null || activeFile == null) return

    var showQueueSheet by remember { mutableStateOf(false) }
    var showAddSongsSheet by remember { mutableStateOf(false) }
    var showLyricsPanel by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }

    val deviceAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAddLocalAudioUris(uris)
            showAddSongsSheet = false
        }
    }

    var isQueueSelectionMode by remember { mutableStateOf(false) }
    var selectedQueueIndices by remember { mutableStateOf(emptySet<Int>()) }

    LaunchedEffect(showQueueSheet, state.queue.size) {
        if (!showQueueSheet) {
            isQueueSelectionMode = false
            selectedQueueIndices = emptySet()
        } else {
            selectedQueueIndices = selectedQueueIndices.filter { it in state.queue.indices }.toSet()
        }
    }

    BackHandler {
        when {
            showQueueSheet && isQueueSelectionMode -> {
                isQueueSelectionMode = false
                selectedQueueIndices = emptySet()
            }
            showQueueSheet -> showQueueSheet = false
            showLyricsPanel -> showLyricsPanel = false
            else -> onClose()
        }
    }

    val coverFile = remember(track.coverPath) {
        track.coverPath?.takeIf { it.isNotBlank() && File(it).exists() }?.let(::File)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "album_disc_spin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "disc_rotation"
    )

    val durationMs = state.durationMs.coerceAtLeast(1L)
    val sliderFraction = if (isScrubbing) {
        scrubValue
    } else {
        (state.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF1A103D),
                        Color(0xFF0F172A),
                        Color(0xFF070A12)
                    )
                )
            )
            .testTag("full_screen_music_player")
    ) {
        if (coverFile != null) {
            AsyncImage(
                model = coverFile,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(48.dp)
                    .alpha(0.32f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0x990F172A),
                                Color(0xCC0B101D),
                                Color(0xF2070A12)
                            )
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                VioletBubbleStart.copy(alpha = 0.28f),
                                VioletBubbleEnd.copy(alpha = 0.14f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar (Minimize · Title · Queue · Turn Off)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("music_player_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Minimize player",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "NOW PLAYING",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White.copy(alpha = 0.65f)
                    )
                    Text(
                        text = if (state.queue.size > 1) "Playlist · ${state.currentIndex + 1} of ${state.queue.size}" else "KDrive Music",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { showAddSongsSheet = true },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("music_player_add_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add songs to playlist",
                        tint = Color.White
                    )
                }
                IconButton(
                    onClick = { showQueueSheet = true },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("music_player_queue_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Open playlist queue",
                        tint = Color.White
                    )
                }
                IconButton(
                    onClick = onStopAndClose,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("music_player_stop_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Stop and close player",
                        tint = Color.White.copy(alpha = 0.9f)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.55f))

            if (showLyricsPanel) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(276.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        val lyricsBody = track.lyrics.ifBlank {
                            "No lyrics embedded for this track.\n\n${track.title}\n${track.artist}"
                        }
                        Text(
                            text = lyricsBody,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.92f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(258.dp)
                        .graphicsLayer {
                            rotationZ = if (state.isPlaying) spinAngle else 0f
                        }
                        .clip(CircleShape)
                        .border(4.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .background(
                            Brush.linearGradient(listOf(VioletBubbleStart, VioletBubbleEnd))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (coverFile != null) {
                        AsyncImage(
                            model = coverFile,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = track.title,
                            tint = Color.White,
                            modifier = Modifier.size(96.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0F172A))
                            .border(2.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.55f))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = track.title.ifBlank { activeFile.name },
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = state.errorMessage ?: track.artist.ifBlank {
                        "Telegram Audio · ${Formatters.formatBytes(activeFile.sizeBytes)}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.errorMessage != null) Color(0xFFFCA5A5) else Color.White.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Slider(
                value = sliderFraction,
                onValueChange = {
                    isScrubbing = true
                    scrubValue = it
                },
                onValueChangeFinished = {
                    isScrubbing = false
                    onSeekTo((scrubValue * durationMs).toLong())
                },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = VioletBubbleStart,
                    inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                ),
                modifier = Modifier.fillMaxWidth().testTag("music_player_seek_slider")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val displayedMs = if (isScrubbing) (scrubValue * durationMs).toLong() else state.positionMs
                Text(
                    text = Formatters.formatDuration((displayedMs / 1000L).toInt()),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f)
                )
                Text(
                    text = Formatters.formatDuration((durationMs / 1000L).toInt()),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("music_player_shuffle_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (state.shuffleEnabled) VioletBubbleStart else Color.White.copy(alpha = 0.65f)
                    )
                }

                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier.size(52.dp).testTag("music_player_prev_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous track",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(VioletBubbleStart, VioletBubbleEnd)))
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("music_player_play_pause_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isBuffering && !state.isPlaying) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.size(52.dp).testTag("music_player_next_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }

                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("music_player_repeat_btn")
                ) {
                    Icon(
                        imageVector = if (state.repeatMode == AudioRepeatMode.ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        },
                        contentDescription = "Repeat mode",
                        tint = if (state.repeatMode == AudioRepeatMode.OFF) {
                            Color.White.copy(alpha = 0.65f)
                        } else {
                            VioletBubbleStart
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.White.copy(alpha = 0.08f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showQueueSheet = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("music_player_bottom_queue_btn"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = "Playlist",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Queue", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showLyricsPanel = !showLyricsPanel }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lyrics,
                            contentDescription = "Lyrics",
                            tint = if (showLyricsPanel) VioletBubbleStart else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Lyrics",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (showLyricsPanel) VioletBubbleStart else Color.White
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onDownloadTrack(track) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Download audio",
                            tint = kColors.telegramAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
            }
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = {
                isQueueSelectionMode = false
                selectedQueueIndices = emptySet()
                showQueueSheet = false
            },
            containerColor = Color(0xFF131A24)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isQueueSelectionMode) {
                            "${selectedQueueIndices.size} selected"
                        } else {
                            "Up Next (${state.queue.size})"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    if (isQueueSelectionMode) {
                        val allSelected = state.queue.isNotEmpty() && selectedQueueIndices.size == state.queue.size
                        TextButton(
                            onClick = {
                                selectedQueueIndices = if (allSelected) {
                                    emptySet()
                                } else {
                                    state.queue.indices.toSet()
                                }
                            },
                            modifier = Modifier.testTag("queue_select_all_btn")
                        ) {
                            Text(
                                text = if (allSelected) "Deselect" else "Select All",
                                color = kColors.telegramAccent
                            )
                        }
                        if (selectedQueueIndices.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    val targets = selectedQueueIndices
                                    selectedQueueIndices = emptySet()
                                    isQueueSelectionMode = false
                                    onRemoveQueueTracks(targets)
                                    if (targets.size >= state.queue.size) {
                                        showQueueSheet = false
                                    }
                                },
                                modifier = Modifier.testTag("queue_delete_selected_btn")
                            ) {
                                Text(
                                    text = "Delete (${selectedQueueIndices.size})",
                                    color = Color(0xFFF87171),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                isQueueSelectionMode = false
                                selectedQueueIndices = emptySet()
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cancel selection",
                                tint = Color.White
                            )
                        }
                    } else {
                        IconButton(
                            onClick = { showAddSongsSheet = true },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("music_queue_add_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add songs to playlist",
                                tint = kColors.telegramAccent
                            )
                        }
                        TextButton(
                            onClick = { isQueueSelectionMode = true },
                            modifier = Modifier.testTag("queue_multi_select_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Checklist,
                                contentDescription = null,
                                tint = VioletBubbleStart,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Select", color = Color.White)
                        }
                        TextButton(
                            onClick = {
                                showQueueSheet = false
                                onClearQueue()
                            },
                            modifier = Modifier.testTag("queue_clear_all_btn")
                        ) {
                            Text("Clear", color = Color(0xFFF87171))
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                    contentPadding = PaddingValues(bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(state.queue) { idx, item ->
                        val active = idx == state.currentIndex
                        val isSelected = idx in selectedQueueIndices
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = when {
                                isSelected -> kColors.telegramAccent.copy(alpha = 0.24f)
                                active -> VioletBubbleStart.copy(alpha = 0.24f)
                                else -> Color(0xFF1E293B)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (isQueueSelectionMode) {
                                            selectedQueueIndices = if (isSelected) {
                                                selectedQueueIndices - idx
                                            } else {
                                                selectedQueueIndices + idx
                                            }
                                        } else {
                                            onSelectQueueTrack(idx)
                                            showQueueSheet = false
                                        }
                                    },
                                    onLongClick = {
                                        isQueueSelectionMode = true
                                        selectedQueueIndices = selectedQueueIndices + idx
                                    }
                                )
                                .testTag("queue_track_item_$idx")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isQueueSelectionMode) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { checked ->
                                            selectedQueueIndices = if (checked) {
                                                selectedQueueIndices + idx
                                            } else {
                                                selectedQueueIndices - idx
                                            }
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = VioletBubbleStart,
                                            uncheckedColor = Color.White.copy(alpha = 0.6f)
                                        )
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                } else {
                                    Icon(
                                        imageVector = if (active && state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = if (active) VioletBubbleStart else Color.White.copy(alpha = 0.7f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.artist.ifBlank { Formatters.formatBytes(item.cloudFile.sizeBytes) },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.65f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (!isQueueSelectionMode) {
                                    IconButton(
                                        onClick = {
                                            onRemoveQueueTracks(setOf(idx))
                                            if (state.queue.size <= 1) {
                                                showQueueSheet = false
                                            }
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("queue_delete_single_$idx")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove from queue",
                                            tint = Color.White.copy(alpha = 0.7f),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSongsSheet) {
        val queuedIds = remember(state.queue) { state.queue.map { it.cloudFile.id }.toSet() }
        ModalBottomSheet(
            onDismissRequest = { showAddSongsSheet = false },
            containerColor = Color(0xFF131A24)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Add Music to Playlist",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VioletBubbleStart.copy(alpha = 0.22f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, VioletBubbleStart.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .clickable { deviceAudioPicker.launch(arrayOf("audio/*")) }
                        .testTag("add_local_audio_picker_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = "Choose audio from device",
                            tint = Color.White
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Choose from Phone Storage",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                            Text(
                                text = "Pick any MP3, M4A, FLAC or audio files on your device",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = Color.White
                        )
                    }
                }

                Text(
                    text = "KDrive Cloud Audio (${availableCloudAudio.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.78f)
                )

                if (availableCloudAudio.isEmpty()) {
                    Text(
                        text = "No cloud audio files indexed yet. Pick songs from your phone above!",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                        contentPadding = PaddingValues(bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(availableCloudAudio, key = { it.id }) { audioFile ->
                            val alreadyInQueue = audioFile.id in queuedIds
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF1E293B),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = !alreadyInQueue) {
                                        onAddCloudAudioTracks(listOf(audioFile))
                                    }
                                    .testTag("add_cloud_audio_${audioFile.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AudioFile,
                                        contentDescription = null,
                                        tint = if (alreadyInQueue) kColors.onlineGreen else kColors.telegramAccent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = audioFile.name.substringBeforeLast('.'),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = Formatters.formatBytes(audioFile.sizeBytes),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.65f)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (!alreadyInQueue) {
                                                onAddCloudAudioTracks(listOf(audioFile))
                                            }
                                        },
                                        enabled = !alreadyInQueue,
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = if (alreadyInQueue) Icons.Rounded.Check else Icons.Rounded.Add,
                                            contentDescription = if (alreadyInQueue) "Added to playlist" else "Add to playlist",
                                            tint = if (alreadyInQueue) kColors.onlineGreen else Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
