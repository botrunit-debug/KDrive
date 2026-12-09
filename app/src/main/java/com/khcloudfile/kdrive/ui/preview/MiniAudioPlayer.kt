package com.khcloudfile.kdrive.ui.preview

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.khcloudfile.kdrive.core.Formatters
import com.khcloudfile.kdrive.ui.theme.AmberWarm
import com.khcloudfile.kdrive.ui.theme.LocalKDriveColors
import java.io.File

@Composable
fun MiniAudioPlayerBar(
    state: AudioPlaybackState,
    onOpenFullScreen: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = state.activeFile
    val track = state.activeTrack
    val kColors = LocalKDriveColors.current

    AnimatedVisibility(visible = active != null, modifier = modifier) {
        if (active != null) {
            val progress = if (state.durationMs > 0L) {
                (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenFullScreen)
                    .testTag("mini_audio_player"),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val cover = track?.coverPath?.takeIf { File(it).exists() }
                        if (cover != null) {
                            AsyncImage(
                                model = File(cover),
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AudioFile,
                                contentDescription = null,
                                tint = AmberWarm,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AmberWarm.copy(alpha = 0.14f))
                                    .padding(6.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track?.title?.ifBlank { active.name } ?: active.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val timeStr = "${Formatters.formatDuration((state.positionMs / 1000).toInt())} / ${Formatters.formatDuration((state.durationMs / 1000).toInt())}"
                            val sub = if (!track?.artist.isNullOrBlank()) "${track?.artist} · $timeStr" else timeStr
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onSeekBack,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("mini_audio_back_btn")
                        ) {
                            Icon(Icons.Rounded.Replay10, contentDescription = "Back 10s", modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("mini_audio_play_pause_btn")
                        ) {
                            if (state.isBuffering && !state.isPlaying) {
                                androidx.compose.material3.CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = kColors.telegramAccent
                                )
                            } else {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                                    tint = kColors.telegramAccent
                                )
                            }
                        }
                        IconButton(
                            onClick = onSeekForward,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("mini_audio_forward_btn")
                        ) {
                            Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10s", modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("mini_audio_close_btn")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close player", modifier = Modifier.size(20.dp))
                        }
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = kColors.telegramAccent,
                        trackColor = MaterialTheme.colorScheme.surface
                    )
                }
            }
        }
    }
}
