package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.YouTubePlayerState
import com.example.model.YouTubeTrack
import com.example.ui.components.KaizoRackPanel
import com.example.ui.components.PresetChipButton
import com.example.ui.components.formatSeconds
import com.example.ui.theme.IceCyan
import com.example.ui.theme.KaizoAbyss
import com.example.ui.theme.KaizoBezel
import com.example.ui.theme.KaizoBezelBright
import com.example.ui.theme.KaizoRecess
import com.example.ui.theme.MeterAmber
import com.example.ui.theme.MeterRed
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun YouTubeScreen(
    youtubeState: YouTubePlayerState,
    searchQuery: String,
    searchResults: List<YouTubeTrack>,
    playlist: List<YouTubeTrack>,
    isSearching: Boolean,
    searchNotice: String?,
    onSearchQueryChange: (String) -> Unit,
    onSubmitSearchOrUrl: () -> Unit,
    onPlayTrack: (YouTubeTrack) -> Unit,
    onAddToPlaylist: (YouTubeTrack) -> Unit,
    onRemoveFromPlaylist: (String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleMute: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onPlaybackRateChange: (Float) -> Unit,
    onSeekSeconds: (Float) -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Player Controls & Policy Status
        KaizoRackPanel(
            title = youtubeState.currentTitle,
            subtitle = "${youtubeState.currentChannel} • Official YouTube IFrame API",
            trailingHeader = {
                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier.testTag("yt_fullscreen_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Fullscreen,
                        contentDescription = "Fullscreen YouTube Player",
                        tint = NeonBlue
                    )
                }
            }
        ) {
            if (!youtubeState.errorMessage.isNullOrBlank()) {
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
                        text = youtubeState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MeterRed
                    )
                }
            }

            // Seek slider
            val dur = youtubeState.durationSec.coerceAtLeast(1f)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatSeconds(youtubeState.currentTimeSec),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Slider(
                    value = youtubeState.currentTimeSec.coerceIn(0f, dur),
                    onValueChange = onSeekSeconds,
                    valueRange = 0f..dur,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .testTag("yt_seek_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = IceCyan,
                        activeTrackColor = NeonBlue,
                        inactiveTrackColor = KaizoRecess
                    )
                )
                Text(
                    text = formatSeconds(youtubeState.durationSec),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            // Transport row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPrevious,
                        modifier = Modifier.testTag("yt_prev_button")
                    ) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous Video", tint = TextPrimary)
                    }
                    Button(
                        onClick = onTogglePlayPause,
                        modifier = Modifier.testTag("yt_play_pause_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonBlue,
                            contentColor = KaizoAbyss
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = if (youtubeState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (youtubeState.isPlaying) "Pause" else "Play"
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (youtubeState.isPlaying) "PAUSE" else "PLAY",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onNext,
                        modifier = Modifier.testTag("yt_next_button")
                    ) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "Next Video", tint = TextPrimary)
                    }
                }

                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("yt_mute_button")
                ) {
                    Icon(
                        imageVector = if (youtubeState.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (youtubeState.isMuted) "Unmute" else "Mute",
                        tint = if (youtubeState.isMuted) MeterRed else NeonBlue
                    )
                }
            }

            // Volume slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("VOL", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Slider(
                    value = youtubeState.volume.toFloat(),
                    onValueChange = { onVolumeChange(it.toInt()) },
                    valueRange = 0f..100f,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .testTag("yt_volume_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = IceCyan,
                        activeTrackColor = NeonBlue,
                        inactiveTrackColor = KaizoRecess
                    )
                )
                Text(
                    text = "${youtubeState.volume}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = IceCyan
                )
            }

            // Playback Speed chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("SPEED", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                    PresetChipButton(
                        label = "${speed}x",
                        selected = kotlin.math.abs(youtubeState.playbackRate - speed) < 0.05f,
                        onClick = { onPlaybackRateChange(speed) },
                        testTag = "yt_speed_${speed}"
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = "Policy Note: Official YouTube IFrame audio outputs directly and is not routed through the local PCM DSP or RTA meters.",
                style = MaterialTheme.typography.bodySmall,
                color = MeterAmber
            )
        }

        // YouTube Search & Direct URL Loader
        KaizoRackPanel(
            title = "YouTube Search & URL Loader",
            subtitle = "Paste any YouTube URL / Video ID or search catalog"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("yt_search_input"),
                    placeholder = {
                        Text(
                            "Search or paste YouTube URL / ID",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmitSearchOrUrl() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonBlue,
                        unfocusedBorderColor = KaizoBezelBright,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = NeonBlue
                    )
                )
                Button(
                    onClick = onSubmitSearchOrUrl,
                    modifier = Modifier.testTag("yt_search_submit_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonBlue,
                        contentColor = KaizoAbyss
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (isSearching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = KaizoAbyss,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Filled.Search, contentDescription = "Search YouTube")
                    }
                }
            }

            if (!searchNotice.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = searchNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                searchResults.forEach { track ->
                    val isCurrent = youtubeState.currentVideoId == track.videoId
                    val isInPlaylist = playlist.any { it.videoId == track.videoId }
                    YouTubeTrackRow(
                        track = track,
                        isCurrent = isCurrent,
                        isInPlaylist = isInPlaylist,
                        onPlay = { onPlayTrack(track) },
                        onQueueOrRemove = {
                            if (isInPlaylist) onRemoveFromPlaylist(track.videoId)
                            else onAddToPlaylist(track)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun YouTubeTrackRow(
    track: YouTubeTrack,
    isCurrent: Boolean,
    isInPlaylist: Boolean,
    onPlay: () -> Unit,
    onQueueOrRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(KaizoRecess)
            .border(
                width = 1.dp,
                color = if (isCurrent) NeonBlue else KaizoBezel,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onPlay)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = track.thumbnailUrl,
            contentDescription = track.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(72.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(KaizoAbyss)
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
                text = track.channelTitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onQueueOrRemove) {
            Icon(
                imageVector = if (isInPlaylist) Icons.Filled.DeleteOutline else Icons.AutoMirrored.Filled.PlaylistAdd,
                contentDescription = if (isInPlaylist) "Remove from YouTube Playlist" else "Add to YouTube Playlist",
                tint = if (isInPlaylist) TextSecondary else NeonBlue
            )
        }
    }
}
