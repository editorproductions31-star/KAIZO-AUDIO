package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.LocalPlaybackState
import com.example.model.LocalTrack
import com.example.model.YouTubePlayerState
import com.example.model.YouTubeTrack
import com.example.ui.components.KaizoRackPanel
import com.example.ui.components.PresetChipButton
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.IceCyan
import com.example.ui.theme.KaizoAbyss
import com.example.ui.theme.KaizoBezel
import com.example.ui.theme.KaizoRecess
import com.example.ui.theme.MeterGreen
import com.example.ui.theme.MeterRed
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PlaylistScreen(
    localPlaylist: List<LocalTrack>,
    localPlaybackState: LocalPlaybackState,
    youtubePlaylist: List<YouTubeTrack>,
    youtubeState: YouTubePlayerState,
    onAddLocalUris: (List<Uri>) -> Unit,
    onPlayLocalTrack: (LocalTrack) -> Unit,
    onToggleLocalPlayPause: () -> Unit,
    onSeekLocal: (Long) -> Unit,
    onNextLocal: () -> Unit,
    onPreviousLocal: () -> Unit,
    onRemoveLocalTrack: (String) -> Unit,
    onPlayYouTubeTrack: (YouTubeTrack) -> Unit,
    onRemoveYouTubeTrack: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSection by remember { mutableIntStateOf(0) } // 0 = Local DSP Audio, 1 = YouTube Playlist

    // Zero-permission Android Storage Access Framework document picker for MP3, WAV, FLAC, AAC, OGG
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAddLocalUris(uris)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PresetChipButton(
                label = "Local Audio (${localPlaylist.size})",
                selected = selectedSection == 0,
                onClick = { selectedSection = 0 },
                testTag = "playlist_tab_local"
            )
            PresetChipButton(
                label = "YouTube Queue (${youtubePlaylist.size})",
                selected = selectedSection == 1,
                onClick = { selectedSection = 1 },
                testTag = "playlist_tab_youtube"
            )
        }

        if (selectedSection == 0) {
            // Local Audio Player Deck
            KaizoRackPanel(
                title = localPlaybackState.currentTrack?.title ?: "Local DSP Audio Player",
                subtitle = "Supports MP3, WAV, FLAC, AAC, OGG + Studio Test Signals",
                trailingHeader = {
                    Button(
                        onClick = {
                            audioPickerLauncher.launch(
                                arrayOf(
                                    "audio/mpeg",
                                    "audio/wav",
                                    "audio/x-wav",
                                    "audio/flac",
                                    "audio/aac",
                                    "audio/mp4",
                                    "audio/ogg",
                                    "audio/*"
                                )
                            )
                        },
                        modifier = Modifier.testTag("import_local_audio_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonBlue,
                            contentColor = KaizoAbyss
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = "Import Local Audio")
                        Spacer(Modifier.width(6.dp))
                        Text("ADD FILES", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            ) {
                if (!localPlaybackState.errorMessage.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MeterRed.copy(alpha = 0.16f))
                            .border(1.dp, MeterRed, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        Text(
                            text = localPlaybackState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MeterRed
                        )
                    }
                }

                val durMs = localPlaybackState.durationMs.coerceAtLeast(1L)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatDurationMs(localPlaybackState.positionMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Slider(
                        value = localPlaybackState.positionMs.coerceIn(0L, durMs).toFloat(),
                        onValueChange = { onSeekLocal(it.toLong()) },
                        valueRange = 0f..durMs.toFloat(),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                            .testTag("local_seek_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = IceCyan,
                            activeTrackColor = NeonBlue,
                            inactiveTrackColor = KaizoRecess
                        )
                    )
                    Text(
                        text = formatDurationMs(localPlaybackState.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPreviousLocal, modifier = Modifier.testTag("local_prev_button")) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous Local Track", tint = TextPrimary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Button(
                        onClick = onToggleLocalPlayPause,
                        modifier = Modifier.testTag("local_play_pause_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (localPlaybackState.isPlaying) MeterGreen else NeonBlue,
                            contentColor = KaizoAbyss
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = if (localPlaybackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (localPlaybackState.isPlaying) "Pause" else "Play"
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (localPlaybackState.isPlaying) "PAUSE" else "PLAY",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    IconButton(onClick = onNextLocal, modifier = Modifier.testTag("local_next_button")) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "Next Local Track", tint = TextPrimary)
                    }
                }
            }

            KaizoRackPanel(
                title = "Local Audio & Reference Tracks",
                subtitle = "Processed in real time by 10-band EQ, Crossover, and Dynamics DSP"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    localPlaylist.forEach { track ->
                        val isCurrent = localPlaybackState.currentTrack?.id == track.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(KaizoRecess)
                                .border(
                                    1.dp,
                                    if (isCurrent) NeonBlue else KaizoBezel,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { onPlayLocalTrack(track) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (track.isBuiltInSynth) Icons.Filled.GraphicEq else Icons.Filled.AudioFile,
                                contentDescription = track.formatLabel,
                                tint = if (isCurrent) NeonBlue else TextSecondary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isCurrent) IceCyan else TextPrimary,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${track.artist} • ${track.formatLabel} • ${formatDurationMs(track.durationMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!track.isBuiltInSynth) {
                                IconButton(onClick = { onRemoveLocalTrack(track.id) }) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "Remove Track",
                                        tint = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            KaizoRackPanel(
                title = "Saved YouTube Playlist",
                subtitle = "Tap any item to play in the official YouTube IFrame Player"
            ) {
                if (youtubePlaylist.isEmpty()) {
                    Text(
                        text = "Your YouTube queue is empty. Search or paste a YouTube URL in the YouTube tab.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        youtubePlaylist.forEach { track ->
                            YouTubeTrackRow(
                                track = track,
                                isCurrent = youtubeState.currentVideoId == track.videoId,
                                isInPlaylist = true,
                                onPlay = { onPlayYouTubeTrack(track) },
                                onQueueOrRemove = { onRemoveYouTubeTrack(track.videoId) }
                            )
                        }
                    }
                }
            }
        }
    }
}
