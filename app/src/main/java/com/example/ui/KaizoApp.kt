package com.example.ui

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.OndemandVideo
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppTab
import com.example.ui.components.KaizoHeaderBar
import com.example.ui.screens.DspScreen
import com.example.ui.screens.MixerScreen
import com.example.ui.screens.PlaylistScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VisualizerScreen
import com.example.ui.screens.YouTubeScreen
import com.example.ui.theme.IceCyan
import com.example.ui.theme.KaizoAbyss
import com.example.ui.theme.KaizoBezel
import com.example.ui.theme.KaizoChassis
import com.example.ui.theme.KaizoRecess
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonBlueDim
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.youtube.OfficialYouTubeIFrameWebView

private data class NavIconPair(val filled: ImageVector, val outlined: ImageVector)

private fun AppTab.icons(): NavIconPair = when (this) {
    AppTab.YOUTUBE -> NavIconPair(Icons.Filled.OndemandVideo, Icons.Outlined.OndemandVideo)
    AppTab.MIXER -> NavIconPair(Icons.Filled.Tune, Icons.Outlined.Tune)
    AppTab.DSP -> NavIconPair(Icons.Filled.Equalizer, Icons.Outlined.Equalizer)
    AppTab.VISUALIZER -> NavIconPair(Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq)
    AppTab.PLAYLIST -> NavIconPair(Icons.AutoMirrored.Filled.QueueMusic, Icons.AutoMirrored.Outlined.QueueMusic)
    AppTab.SETTINGS -> NavIconPair(Icons.Filled.Settings, Icons.Outlined.Settings)
}

@Composable
fun KaizoApp(viewModel: KaizoViewModel) {
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val sourceMode by viewModel.audioSourceMode.collectAsStateWithLifecycle()
    val dspSettings by viewModel.dspSettings.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val localPlayback by viewModel.localPlaybackState.collectAsStateWithLifecycle()
    val telemetry by viewModel.meterTelemetry.collectAsStateWithLifecycle()
    val localPlaylist by viewModel.localPlaylist.collectAsStateWithLifecycle()
    val ytPlaylist by viewModel.youtubePlaylist.collectAsStateWithLifecycle()
    val ytSearchResults by viewModel.youtubeSearchResults.collectAsStateWithLifecycle()
    val ytSearchQuery by viewModel.youtubeSearchQuery.collectAsStateWithLifecycle()
    val isSearchingYt by viewModel.isSearchingYouTube.collectAsStateWithLifecycle()
    val ytSearchNotice by viewModel.youtubeSearchNotice.collectAsStateWithLifecycle()
    val ytState by viewModel.youtubeState.collectAsStateWithLifecycle()
    val customFullscreenView by viewModel.customFullscreenView.collectAsStateWithLifecycle()

    var hasInitializedYouTube by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(currentTab, ytState.isPlaying) {
        if (currentTab == AppTab.YOUTUBE || ytState.isPlaying) {
            hasInitializedYouTube = true
        }
    }

    val rootView = LocalView.current
    val keepAwake = appSettings.keepScreenAwakeDuringPlayback && (localPlayback.isPlaying || ytState.isPlaying)
    DisposableEffect(rootView, keepAwake) {
        rootView.keepScreenOn = keepAwake
        onDispose { rootView.keepScreenOn = false }
    }

    BackHandler(enabled = ytState.isFullscreen || currentTab != AppTab.MIXER) {
        when {
            ytState.isFullscreen -> viewModel.exitYouTubeFullscreen()
            currentTab != AppTab.MIXER -> viewModel.selectTab(AppTab.MIXER)
        }
    }

    // Native WebView HTML5 Fullscreen View Overlay
    if (customFullscreenView != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(KaizoAbyss)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        customFullscreenView?.let { v ->
                            (v.parent as? ViewGroup)?.removeView(v)
                            addView(v)
                        }
                    }
                }
            )
            IconButton(
                onClick = { viewModel.exitYouTubeFullscreen() },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            ) {
                Icon(Icons.Filled.FullscreenExit, contentDescription = "Exit Fullscreen", tint = IceCyan)
            }
        }
        return
    }

    val isInAppFullscreen = ytState.isFullscreen && currentTab == AppTab.YOUTUBE

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(KaizoAbyss)
    ) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = KaizoAbyss,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail && !isInAppFullscreen) {
                    NavigationBar(
                        containerColor = KaizoChassis,
                        contentColor = TextPrimary,
                        tonalElevation = 0.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val iconPair = tab.icons()
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) iconPair.filled else iconPair.outlined,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = IceCyan,
                                    selectedTextColor = NeonBlue,
                                    indicatorColor = NeonBlueDim,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !isInAppFullscreen) {
                    NavigationRail(
                        containerColor = KaizoChassis,
                        contentColor = TextPrimary
                    ) {
                        Spacer(Modifier.height(12.dp))
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val iconPair = tab.icons()
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) iconPair.filled else iconPair.outlined,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, fontSize = 11.sp) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = IceCyan,
                                    selectedTextColor = NeonBlue,
                                    indicatorColor = NeonBlueDim,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                )
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!isInAppFullscreen) {
                        KaizoHeaderBar(
                            sourceMode = sourceMode,
                            telemetry = telemetry
                        )
                    }

                    // Persistent Official YouTube IFrame WebView Slot (lazy-mounted on first YouTube use, never recreated on fullscreen)
                    val showFullYouTubeSlot = currentTab == AppTab.YOUTUBE
                    val showMiniYouTubeDock = !showFullYouTubeSlot && ytState.isPlaying

                    if (hasInitializedYouTube) {
                        val playerContainerModifier = when {
                            isInAppFullscreen -> Modifier.fillMaxSize()
                            showFullYouTubeSlot -> Modifier
                                .widthIn(max = 860.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, KaizoBezel, RoundedCornerShape(12.dp))
                            showMiniYouTubeDock -> Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .height(112.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(KaizoRecess)
                                .border(1.dp, NeonBlue.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            else -> Modifier
                                .fillMaxWidth()
                                .height(0.dp)
                        }

                        Row(
                            modifier = playerContainerModifier,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = if (showMiniYouTubeDock) {
                                    Modifier
                                        .width(200.dp)
                                        .fillMaxHeight()
                                } else {
                                    Modifier.fillMaxSize()
                                }
                            ) {
                                OfficialYouTubeIFrameWebView(
                                    controller = viewModel.youtubeController,
                                    initialVideoId = ytState.currentVideoId ?: "jfKfPfyJRdk",
                                    isVisible = isInAppFullscreen || showFullYouTubeSlot || showMiniYouTubeDock,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (isInAppFullscreen) {
                                    IconButton(
                                        onClick = { viewModel.exitYouTubeFullscreen() },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(12.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(KaizoAbyss.copy(alpha = 0.75f))
                                            .testTag("yt_exit_fullscreen_button")
                                    ) {
                                        Icon(
                                            Icons.Filled.FullscreenExit,
                                            contentDescription = "Exit Fullscreen",
                                            tint = IceCyan
                                        )
                                    }
                                }
                            }

                            if (showMiniYouTubeDock) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable { viewModel.selectTab(AppTab.YOUTUBE) }
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "YOUTUBE PLAYING",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonBlue
                                        )
                                        Text(
                                            text = ytState.currentTitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Tap to return",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    IconButton(onClick = { viewModel.toggleYouTubePlayPause() }) {
                                        Icon(
                                            imageVector = if (ytState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = "Pause YouTube",
                                            tint = IceCyan
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!isInAppFullscreen) {
                        // Active Tab Content (centered max-width 960.dp for clean tablet ergonomics)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = 960.dp)
                                .fillMaxWidth()
                        ) {
                            when (currentTab) {
                                AppTab.YOUTUBE -> YouTubeScreen(
                                    youtubeState = ytState,
                                    searchQuery = ytSearchQuery,
                                    searchResults = ytSearchResults,
                                    playlist = ytPlaylist,
                                    isSearching = isSearchingYt,
                                    searchNotice = ytSearchNotice,
                                    onSearchQueryChange = viewModel::updateYouTubeSearchQuery,
                                    onSubmitSearchOrUrl = viewModel::submitYouTubeSearchOrUrl,
                                    onPlayTrack = viewModel::playYouTubeTrack,
                                    onAddToPlaylist = viewModel::addTrackToYouTubePlaylist,
                                    onRemoveFromPlaylist = viewModel::removeYouTubeTrack,
                                    onTogglePlayPause = viewModel::toggleYouTubePlayPause,
                                    onNext = viewModel::playNextYouTubeTrack,
                                    onPrevious = viewModel::playPreviousYouTubeTrack,
                                    onToggleMute = viewModel::toggleYouTubeMute,
                                    onVolumeChange = viewModel::setYouTubeVolume,
                                    onPlaybackRateChange = viewModel::setYouTubePlaybackRate,
                                    onSeekSeconds = viewModel::seekYouTube,
                                    onToggleFullscreen = viewModel::toggleInAppYouTubeFullscreen
                                )

                                AppTab.MIXER -> MixerScreen(
                                    dspSettings = dspSettings,
                                    localPlaybackState = localPlayback,
                                    telemetry = telemetry,
                                    onChannelGainChange = viewModel::setChannelGain,
                                    onToggleMute = viewModel::toggleChannelMute,
                                    onToggleSolo = viewModel::toggleChannelSolo,
                                    onCrossoverChange = viewModel::updateCrossover,
                                    onResetMixer = viewModel::resetMixer,
                                    onToggleLocalPlayPause = viewModel::toggleLocalPlayPause,
                                    onNextLocalTrack = viewModel::playNextLocalTrack
                                )

                                AppTab.DSP -> DspScreen(
                                    dspSettings = dspSettings,
                                    telemetry = telemetry,
                                    onApplyPreset = viewModel::applyPreset,
                                    onSetEqEnabled = viewModel::setEqEnabled,
                                    onSetEqBandGain = viewModel::setEqBandGain,
                                    onResetEqFlat = viewModel::resetEqFlat,
                                    onSetBassBoost = viewModel::setBassBoost,
                                    onSetTrebleGain = viewModel::setTrebleGain,
                                    onSetCompressorEnabled = viewModel::setCompressorEnabled,
                                    onSetCompressorThreshold = viewModel::setCompressorThreshold,
                                    onSetCompressorRatio = viewModel::setCompressorRatio,
                                    onSetLimiterEnabled = viewModel::setLimiterEnabled,
                                    onSetLimiterCeiling = viewModel::setLimiterCeiling,
                                    onSetReverbEnabled = viewModel::setReverbEnabled,
                                    onSetReverbMix = viewModel::setReverbMix,
                                    onSetReverbRoomSize = viewModel::setReverbRoomSize,
                                    onSetStereoEnhancerEnabled = viewModel::setStereoEnhancerEnabled,
                                    onSetStereoWidth = viewModel::setStereoWidth
                                )

                                AppTab.VISUALIZER -> VisualizerScreen(
                                    sourceMode = sourceMode,
                                    localPlaybackState = localPlayback,
                                    telemetry = telemetry,
                                    showScaleMarkers = appSettings.showDbScaleMarkers,
                                    onToggleLocalPlayPause = viewModel::toggleLocalPlayPause,
                                    onNextLocalTrack = viewModel::playNextLocalTrack
                                )

                                AppTab.PLAYLIST -> PlaylistScreen(
                                    localPlaylist = localPlaylist,
                                    localPlaybackState = localPlayback,
                                    youtubePlaylist = ytPlaylist,
                                    youtubeState = ytState,
                                    onAddLocalUris = viewModel::addLocalAudioUris,
                                    onPlayLocalTrack = viewModel::playLocalTrack,
                                    onToggleLocalPlayPause = viewModel::toggleLocalPlayPause,
                                    onSeekLocal = viewModel::seekLocal,
                                    onNextLocal = viewModel::playNextLocalTrack,
                                    onPreviousLocal = viewModel::playPreviousLocalTrack,
                                    onRemoveLocalTrack = viewModel::removeLocalTrack,
                                    onPlayYouTubeTrack = viewModel::playYouTubeTrack,
                                    onRemoveYouTubeTrack = viewModel::removeYouTubeTrack
                                )

                                AppTab.SETTINGS -> SettingsScreen(
                                    appSettings = appSettings,
                                    onUpdateSettings = viewModel::updateAppSettings
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
