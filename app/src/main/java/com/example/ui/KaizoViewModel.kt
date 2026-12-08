package com.example.ui

import android.app.Application
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.view.View
import android.webkit.WebChromeClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.LocalAudioEngine
import com.example.audio.LocalPlaybackState
import com.example.data.KaizoPreferencesRepository
import com.example.model.AppSettings
import com.example.model.AppTab
import com.example.model.AudioSourceMode
import com.example.model.CrossoverSettings
import com.example.model.DspPreset
import com.example.model.DspSettings
import com.example.model.LocalTrack
import com.example.model.MeterTelemetry
import com.example.model.MixerChannelId
import com.example.model.YouTubePlayerState
import com.example.model.YouTubeTrack
import com.example.network.YouTubeRepository
import com.example.youtube.YouTubeIFrameController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class KaizoViewModel(application: Application) : AndroidViewModel(application) {
    private val prefsRepo = KaizoPreferencesRepository(application)

    private val _currentTab = MutableStateFlow(AppTab.MIXER)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _audioSourceMode = MutableStateFlow(AudioSourceMode.INTERNAL_SYNTH)
    val audioSourceMode: StateFlow<AudioSourceMode> = _audioSourceMode.asStateFlow()

    private val _dspSettings = MutableStateFlow(DspSettings())
    val dspSettings: StateFlow<DspSettings> = _dspSettings.asStateFlow()

    private val _appSettings = MutableStateFlow(AppSettings())
    val appSettings: StateFlow<AppSettings> = _appSettings.asStateFlow()

    private val _localPlaylist = MutableStateFlow<List<LocalTrack>>(KaizoPreferencesRepository.defaultSynthTracks())
    val localPlaylist: StateFlow<List<LocalTrack>> = _localPlaylist.asStateFlow()

    private val _youtubePlaylist = MutableStateFlow<List<YouTubeTrack>>(KaizoPreferencesRepository.defaultYouTubePlaylist())
    val youtubePlaylist: StateFlow<List<YouTubeTrack>> = _youtubePlaylist.asStateFlow()

    private val _youtubeSearchResults = MutableStateFlow<List<YouTubeTrack>>(KaizoPreferencesRepository.defaultYouTubePlaylist())
    val youtubeSearchResults: StateFlow<List<YouTubeTrack>> = _youtubeSearchResults.asStateFlow()

    private val _youtubeSearchQuery = MutableStateFlow("")
    val youtubeSearchQuery: StateFlow<String> = _youtubeSearchQuery.asStateFlow()

    private val _isSearchingYouTube = MutableStateFlow(false)
    val isSearchingYouTube: StateFlow<Boolean> = _isSearchingYouTube.asStateFlow()

    private val _youtubeSearchNotice = MutableStateFlow<String?>(null)
    val youtubeSearchNotice: StateFlow<String?> = _youtubeSearchNotice.asStateFlow()

    private val _youtubeState = MutableStateFlow(
        YouTubePlayerState(
            currentVideoId = KaizoPreferencesRepository.defaultYouTubePlaylist().first().videoId,
            currentTitle = KaizoPreferencesRepository.defaultYouTubePlaylist().first().title,
            currentChannel = KaizoPreferencesRepository.defaultYouTubePlaylist().first().channelTitle
        )
    )
    val youtubeState: StateFlow<YouTubePlayerState> = _youtubeState.asStateFlow()

    private val _customFullscreenView = MutableStateFlow<View?>(null)
    val customFullscreenView: StateFlow<View?> = _customFullscreenView.asStateFlow()
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

    val localAudioEngine: LocalAudioEngine = LocalAudioEngine(application) {
        viewModelScope.launch {
            playNextLocalTrack()
        }
    }

    val localPlaybackState: StateFlow<LocalPlaybackState> = localAudioEngine.playbackState
    val meterTelemetry: StateFlow<MeterTelemetry> = localAudioEngine.telemetry

    val youtubeController: YouTubeIFrameController = YouTubeIFrameController(
        onStateUpdate = { isReady, isPlaying, isMuted, volume, rate, curSec, durSec, err ->
            _youtubeState.update { cur ->
                val becamePlaying = isPlaying == true && !cur.isPlaying
                if (becamePlaying) {
                    localAudioEngine.pause()
                    _audioSourceMode.value = AudioSourceMode.YOUTUBE
                }
                cur.copy(
                    isReady = isReady ?: cur.isReady,
                    isPlaying = isPlaying ?: cur.isPlaying,
                    isMuted = isMuted ?: cur.isMuted,
                    volume = volume ?: cur.volume,
                    playbackRate = rate ?: cur.playbackRate,
                    currentTimeSec = curSec ?: cur.currentTimeSec,
                    durationSec = durSec ?: cur.durationSec,
                    errorMessage = err
                )
            }
        },
        onVideoEnded = {
            viewModelScope.launch { playNextYouTubeTrack() }
        },
        onCustomFullscreenChanged = { view, callback ->
            _customFullscreenView.value = view
            fullscreenCallback = callback
            _youtubeState.update { it.copy(isFullscreen = view != null) }
        }
    )

    init {
        viewModelScope.launch {
            prefsRepo.dspSettingsFlow.collectLatest { saved ->
                _dspSettings.value = saved
                localAudioEngine.updateDsp(saved)
            }
        }
        viewModelScope.launch {
            prefsRepo.appSettingsFlow.collectLatest { saved ->
                _appSettings.value = saved
                localAudioEngine.updatePeakHoldSeconds(saved.meterPeakHoldSeconds)
            }
        }
        viewModelScope.launch {
            prefsRepo.youtubePlaylistFlow.collectLatest { saved ->
                _youtubePlaylist.value = saved
                if (_youtubeSearchQuery.value.isBlank()) {
                    _youtubeSearchResults.value = saved
                }
            }
        }
        viewModelScope.launch {
            prefsRepo.localPlaylistFlow.collectLatest { saved ->
                _localPlaylist.value = saved
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
    }

    // --- DSP & Mixer Mutations ---

    private fun updateAndPersistDsp(transform: (DspSettings) -> DspSettings) {
        val updated = transform(_dspSettings.value)
        _dspSettings.value = updated
        localAudioEngine.updateDsp(updated)
        viewModelScope.launch { prefsRepo.saveDspSettings(updated) }
    }

    fun applyPreset(preset: DspPreset) {
        updateAndPersistDsp { cur ->
            cur.copy(
                eqEnabled = true,
                activePreset = preset,
                eqBandsDb = preset.eqGainsDb,
                bassBoostPercent = preset.bassBoostPercent,
                trebleGainDb = preset.trebleGainDb,
                stereoWidthPercent = preset.stereoWidthPercent
            )
        }
    }

    fun setEqEnabled(enabled: Boolean) {
        updateAndPersistDsp { it.copy(eqEnabled = enabled) }
    }

    fun setEqBandGain(index: Int, gainDb: Float) {
        updateAndPersistDsp { cur ->
            val updatedBands = cur.eqBandsDb.toMutableList()
            if (index in updatedBands.indices) {
                updatedBands[index] = gainDb.coerceIn(-12f, 12f)
            }
            cur.copy(eqBandsDb = updatedBands, activePreset = DspPreset.CUSTOM)
        }
    }

    fun resetEqFlat() = applyPreset(DspPreset.FLAT)

    fun setBassBoost(percent: Float) {
        updateAndPersistDsp { it.copy(bassBoostPercent = percent.coerceIn(0f, 100f), activePreset = DspPreset.CUSTOM) }
    }

    fun setTrebleGain(gainDb: Float) {
        updateAndPersistDsp { it.copy(trebleGainDb = gainDb.coerceIn(-12f, 12f), activePreset = DspPreset.CUSTOM) }
    }

    fun setCompressorEnabled(enabled: Boolean) {
        updateAndPersistDsp { it.copy(compressorEnabled = enabled) }
    }

    fun setCompressorThreshold(thresholdDb: Float) {
        updateAndPersistDsp { it.copy(compressorThresholdDb = thresholdDb.coerceIn(-40f, 0f)) }
    }

    fun setCompressorRatio(ratio: Float) {
        updateAndPersistDsp { it.copy(compressorRatio = ratio.coerceIn(1f, 12f)) }
    }

    fun setLimiterEnabled(enabled: Boolean) {
        updateAndPersistDsp { it.copy(limiterEnabled = enabled) }
    }

    fun setLimiterCeiling(ceilingDb: Float) {
        updateAndPersistDsp { it.copy(limiterCeilingDb = ceilingDb.coerceIn(-6f, 0f)) }
    }

    fun setReverbEnabled(enabled: Boolean) {
        updateAndPersistDsp { it.copy(reverbEnabled = enabled) }
    }

    fun setReverbMix(mixPercent: Float) {
        updateAndPersistDsp { it.copy(reverbMixPercent = mixPercent.coerceIn(0f, 100f)) }
    }

    fun setReverbRoomSize(roomSize: Float) {
        updateAndPersistDsp { it.copy(reverbRoomSize = roomSize.coerceIn(0.1f, 0.95f)) }
    }

    fun setStereoEnhancerEnabled(enabled: Boolean) {
        updateAndPersistDsp { it.copy(stereoEnhancerEnabled = enabled) }
    }

    fun setStereoWidth(widthPercent: Float) {
        updateAndPersistDsp { it.copy(stereoWidthPercent = widthPercent.coerceIn(0f, 200f)) }
    }

    fun updateCrossover(subLowHz: Float? = null, lowMidHz: Float? = null, midHighHz: Float? = null) {
        updateAndPersistDsp { cur ->
            val x = cur.crossover
            val newSub = (subLowHz ?: x.subLowHz).coerceIn(40f, 180f)
            val newLowMid = (lowMidHz ?: x.lowMidHz).coerceIn(newSub + 40f, 900f)
            val newMidHigh = (midHighHz ?: x.midHighHz).coerceIn(newLowMid + 300f, 9000f)
            cur.copy(crossover = CrossoverSettings(newSub, newLowMid, newMidHigh))
        }
    }

    fun setChannelGain(channelId: MixerChannelId, gainDb: Float) {
        updateAndPersistDsp { cur ->
            val st = cur.channelState(channelId)
            cur.withChannel(channelId, st.copy(gainDb = gainDb.coerceIn(-60f, 6f)))
        }
    }

    fun toggleChannelMute(channelId: MixerChannelId) {
        updateAndPersistDsp { cur ->
            val st = cur.channelState(channelId)
            cur.withChannel(channelId, st.copy(isMuted = !st.isMuted))
        }
    }

    fun toggleChannelSolo(channelId: MixerChannelId) {
        updateAndPersistDsp { cur ->
            val st = cur.channelState(channelId)
            cur.withChannel(channelId, st.copy(isSolo = !st.isSolo))
        }
    }

    fun resetMixer() {
        updateAndPersistDsp { cur ->
            cur.copy(
                subGainDb = 0f, subMuted = false, subSolo = false,
                lowGainDb = 0f, lowMuted = false, lowSolo = false,
                midGainDb = 0f, midMuted = false, midSolo = false,
                highGainDb = 0f, highMuted = false, highSolo = false,
                leftGainDb = 0f, leftMuted = false,
                rightGainDb = 0f, rightMuted = false,
                masterGainDb = 0f, masterMuted = false
            )
        }
    }

    // --- Local Audio Player Actions ---

    fun playLocalTrack(track: LocalTrack) {
        youtubeController.pause()
        _audioSourceMode.value = if (track.isBuiltInSynth) AudioSourceMode.INTERNAL_SYNTH else AudioSourceMode.LOCAL_FILE
        localAudioEngine.playTrack(track)
    }

    fun toggleLocalPlayPause() {
        val current = localPlaybackState.value.currentTrack
        if (current == null) {
            _localPlaylist.value.firstOrNull()?.let { playLocalTrack(it) }
            return
        }
        if (!localPlaybackState.value.isPlaying) {
            youtubeController.pause()
            _audioSourceMode.value = if (current.isBuiltInSynth) AudioSourceMode.INTERNAL_SYNTH else AudioSourceMode.LOCAL_FILE
        }
        localAudioEngine.togglePlayPause()
    }

    fun seekLocal(ms: Long) = localAudioEngine.seekTo(ms)

    fun playNextLocalTrack() {
        val list = _localPlaylist.value
        if (list.isEmpty()) return
        val curId = localPlaybackState.value.currentTrack?.id
        val idx = list.indexOfFirst { it.id == curId }
        val next = list[(idx + 1) % list.size]
        playLocalTrack(next)
    }

    fun playPreviousLocalTrack() {
        val list = _localPlaylist.value
        if (list.isEmpty()) return
        val curId = localPlaybackState.value.currentTrack?.id
        val idx = list.indexOfFirst { it.id == curId }
        val prevIdx = if (idx <= 0) list.lastIndex else idx - 1
        playLocalTrack(list[prevIdx])
    }

    fun addLocalAudioUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val added = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    runCatching {
                        ctx.contentResolver.takePersistableUriPermission(
                            uri,
                            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    extractLocalTrack(ctx, uri)
                }
            }
            if (added.isNotEmpty()) {
                val updated = _localPlaylist.value + added
                _localPlaylist.value = updated
                prefsRepo.saveLocalPlaylist(updated)
                playLocalTrack(added.first())
            }
        }
    }

    fun removeLocalTrack(trackId: String) {
        val updated = _localPlaylist.value.filterNot { it.id == trackId }
        _localPlaylist.value = updated
        viewModelScope.launch { prefsRepo.saveLocalPlaylist(updated) }
        if (localPlaybackState.value.currentTrack?.id == trackId) {
            localAudioEngine.stop()
        }
    }

    private fun extractLocalTrack(ctx: Application, uri: Uri): LocalTrack {
        var displayName = "Local Audio"
        ctx.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIdx >= 0 && cursor.moveToFirst()) {
                displayName = cursor.getString(nameIdx) ?: displayName
            }
        }
        val ext = displayName.substringAfterLast('.', "").uppercase()
        val formatLabel = when (ext) {
            "MP3", "WAV", "FLAC", "AAC", "M4A", "OGG" -> if (ext == "M4A") "AAC" else ext
            else -> "AUDIO"
        }

        var title = displayName.substringBeforeLast('.')
        var artist = "Local Device Audio"
        var durationMs = 0L

        val mmr = MediaMetadataRetriever()
        runCatching {
            mmr.setDataSource(ctx, uri)
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let { title = it }
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let { artist = it }
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { durationMs = it }
        }
        runCatching { mmr.release() }

        return LocalTrack(
            id = UUID.randomUUID().toString(),
            title = title,
            artist = artist,
            uriString = uri.toString(),
            formatLabel = formatLabel,
            durationMs = durationMs,
            isBuiltInSynth = false
        )
    }

    // --- YouTube Search, Player & Playlist Actions ---

    fun updateYouTubeSearchQuery(query: String) {
        _youtubeSearchQuery.value = query
        if (query.isBlank()) {
            _youtubeSearchResults.value = _youtubePlaylist.value
            _youtubeSearchNotice.value = null
        }
    }

    fun submitYouTubeSearchOrUrl() {
        val raw = _youtubeSearchQuery.value.trim()
        if (raw.isEmpty()) {
            _youtubeSearchResults.value = _youtubePlaylist.value
            _youtubeSearchNotice.value = null
            return
        }

        val extractedId = YouTubeRepository.extractYouTubeVideoId(raw)
        if (extractedId != null) {
            viewModelScope.launch {
                _isSearchingYouTube.value = true
                _youtubeSearchNotice.value = null
                val track = YouTubeRepository.fetchTrackMetadata(extractedId)
                addTrackToYouTubePlaylist(track)
                playYouTubeTrack(track)
                _youtubeSearchResults.value = listOf(track) + _youtubePlaylist.value.filterNot { it.videoId == track.videoId }
                _isSearchingYouTube.value = false
            }
            return
        }

        val apiKey = _appSettings.value.youtubeApiKey.trim()
        if (apiKey.isNotEmpty()) {
            viewModelScope.launch {
                _isSearchingYouTube.value = true
                _youtubeSearchNotice.value = null
                val result = YouTubeRepository.searchWithApiKey(raw, apiKey)
                result.onSuccess { list ->
                    _youtubeSearchResults.value = list
                    if (list.isEmpty()) {
                        _youtubeSearchNotice.value = "No embeddable YouTube results found for \"$raw\"."
                    }
                }.onFailure { err ->
                    _youtubeSearchNotice.value = "YouTube API search failed: ${err.localizedMessage ?: "Check API key in Settings"}."
                }
                _isSearchingYouTube.value = false
            }
        } else {
            val filtered = _youtubePlaylist.value.filter {
                it.title.contains(raw, ignoreCase = true) || it.channelTitle.contains(raw, ignoreCase = true)
            }
            _youtubeSearchResults.value = filtered
            _youtubeSearchNotice.value = "Filtered saved YouTube library. Paste any YouTube URL/ID above to load directly, or add a YouTube Data API v3 key in Settings for live global search."
        }
    }

    fun playYouTubeTrack(track: YouTubeTrack) {
        localAudioEngine.pause()
        _audioSourceMode.value = AudioSourceMode.YOUTUBE
        _youtubeState.update {
            it.copy(
                currentVideoId = track.videoId,
                currentTitle = track.title,
                currentChannel = track.channelTitle,
                errorMessage = null
            )
        }
        youtubeController.loadVideo(track.videoId)
    }

    fun addTrackToYouTubePlaylist(track: YouTubeTrack) {
        if (_youtubePlaylist.value.any { it.videoId == track.videoId }) return
        val updated = listOf(track) + _youtubePlaylist.value
        _youtubePlaylist.value = updated
        viewModelScope.launch { prefsRepo.saveYouTubePlaylist(updated) }
    }

    fun removeYouTubeTrack(videoId: String) {
        val updated = _youtubePlaylist.value.filterNot { it.videoId == videoId }
        _youtubePlaylist.value = updated
        if (_youtubeSearchQuery.value.isBlank()) {
            _youtubeSearchResults.value = updated
        }
        viewModelScope.launch { prefsRepo.saveYouTubePlaylist(updated) }
    }

    fun playNextYouTubeTrack() {
        val list = _youtubePlaylist.value
        if (list.isEmpty()) return
        val curId = _youtubeState.value.currentVideoId
        val idx = list.indexOfFirst { it.videoId == curId }
        val next = list[(idx + 1) % list.size]
        playYouTubeTrack(next)
    }

    fun playPreviousYouTubeTrack() {
        val list = _youtubePlaylist.value
        if (list.isEmpty()) return
        val curId = _youtubeState.value.currentVideoId
        val idx = list.indexOfFirst { it.videoId == curId }
        val prevIdx = if (idx <= 0) list.lastIndex else idx - 1
        playYouTubeTrack(list[prevIdx])
    }

    fun toggleYouTubePlayPause() {
        if (_youtubeState.value.isPlaying) {
            youtubeController.pause()
        } else {
            localAudioEngine.pause()
            _audioSourceMode.value = AudioSourceMode.YOUTUBE
            youtubeController.play()
        }
    }

    fun toggleYouTubeMute() {
        if (_youtubeState.value.isMuted) {
            youtubeController.unMute()
            _youtubeState.update { it.copy(isMuted = false) }
        } else {
            youtubeController.mute()
            _youtubeState.update { it.copy(isMuted = true) }
        }
    }

    fun setYouTubeVolume(vol: Int) {
        val clamped = vol.coerceIn(0, 100)
        youtubeController.setVolume(clamped)
        _youtubeState.update { it.copy(volume = clamped) }
    }

    fun setYouTubePlaybackRate(rate: Float) {
        youtubeController.setPlaybackRate(rate)
        _youtubeState.update { it.copy(playbackRate = rate) }
    }

    fun seekYouTube(seconds: Float) {
        youtubeController.seekTo(seconds)
    }

    fun toggleInAppYouTubeFullscreen() {
        _youtubeState.update { it.copy(isFullscreen = !it.isFullscreen) }
    }

    fun exitYouTubeFullscreen() {
        if (_customFullscreenView.value != null) {
            fullscreenCallback?.onCustomViewHidden()
            fullscreenCallback = null
            _customFullscreenView.value = null
        }
        _youtubeState.update { it.copy(isFullscreen = false) }
    }

    // --- App Settings ---

    fun updateAppSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_appSettings.value)
        _appSettings.value = updated
        localAudioEngine.updatePeakHoldSeconds(updated.meterPeakHoldSeconds)
        viewModelScope.launch { prefsRepo.saveAppSettings(updated) }
    }

    override fun onCleared() {
        super.onCleared()
        localAudioEngine.release()
        youtubeController.release()
    }
}
