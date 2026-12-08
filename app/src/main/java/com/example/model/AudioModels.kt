package com.example.model

import com.squareup.moshi.JsonClass

enum class AppTab(val label: String) {
    YOUTUBE("YouTube"),
    MIXER("Mixer"),
    DSP("DSP"),
    VISUALIZER("Visualizer"),
    PLAYLIST("Playlist"),
    SETTINGS("Settings")
}

val EQ_FREQUENCIES_HZ = listOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
val EQ_FREQUENCY_LABELS = listOf("31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")

enum class DspPreset(
    val displayName: String,
    val eqGainsDb: List<Float>,
    val bassBoostPercent: Float,
    val trebleGainDb: Float,
    val stereoWidthPercent: Float
) {
    FLAT(
        displayName = "Flat",
        eqGainsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
        bassBoostPercent = 0f,
        trebleGainDb = 0f,
        stereoWidthPercent = 100f
    ),
    ROCK(
        displayName = "Rock",
        eqGainsDb = listOf(4.5f, 3.5f, 1.5f, -1.5f, -2.5f, -1f, 2f, 4f, 5f, 4.5f),
        bassBoostPercent = 25f,
        trebleGainDb = 2.5f,
        stereoWidthPercent = 115f
    ),
    POP(
        displayName = "Pop",
        eqGainsDb = listOf(-1f, 1.5f, 3.5f, 4f, 2.5f, 0f, -1f, 1.5f, 3f, 3.5f),
        bassBoostPercent = 15f,
        trebleGainDb = 1.5f,
        stereoWidthPercent = 120f
    ),
    EDM(
        displayName = "EDM",
        eqGainsDb = listOf(6.5f, 5.5f, 3f, 0f, -2f, 0.5f, 2.5f, 4.5f, 6f, 5.5f),
        bassBoostPercent = 55f,
        trebleGainDb = 3.5f,
        stereoWidthPercent = 135f
    ),
    VOCAL(
        displayName = "Vocal",
        eqGainsDb = listOf(-3f, -2f, -0.5f, 2f, 4.5f, 5.5f, 4.5f, 2.5f, 0.5f, -1f),
        bassBoostPercent = 0f,
        trebleGainDb = 1f,
        stereoWidthPercent = 105f
    ),
    JAZZ(
        displayName = "Jazz",
        eqGainsDb = listOf(3f, 2f, 1f, 1.5f, -1.5f, -1f, 1f, 2.5f, 3.5f, 3f),
        bassBoostPercent = 15f,
        trebleGainDb = 1.5f,
        stereoWidthPercent = 125f
    ),
    BASS_BOOST(
        displayName = "Bass Boost",
        eqGainsDb = listOf(8f, 7f, 5.5f, 3f, 0.5f, 0f, 0f, 1f, 1.5f, 1f),
        bassBoostPercent = 80f,
        trebleGainDb = 0f,
        stereoWidthPercent = 110f
    ),
    CUSTOM(
        displayName = "Custom",
        eqGainsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
        bassBoostPercent = 0f,
        trebleGainDb = 0f,
        stereoWidthPercent = 100f
    )
}

enum class MixerChannelId(val shortLabel: String, val fullLabel: String) {
    SUB("SUB", "Subwoofer"),
    LOW("LOW", "Low Band"),
    MID("MID", "Midrange"),
    HIGH("HIGH", "High Freq"),
    LEFT("L", "Left Ch"),
    RIGHT("R", "Right Ch"),
    MASTER("MSTR", "Master Bus")
}

@JsonClass(generateAdapter = true)
data class MixerChannelState(
    val gainDb: Float = 0f,
    val isMuted: Boolean = false,
    val isSolo: Boolean = false
)

@JsonClass(generateAdapter = true)
data class CrossoverSettings(
    val subLowHz: Float = 90f,
    val lowMidHz: Float = 320f,
    val midHighHz: Float = 3200f
)

@JsonClass(generateAdapter = true)
data class DspSettings(
    val eqEnabled: Boolean = true,
    val eqBandsDb: List<Float> = List(10) { 0f },
    val activePreset: DspPreset = DspPreset.FLAT,
    val bassBoostPercent: Float = 0f,
    val trebleGainDb: Float = 0f,
    val compressorEnabled: Boolean = true,
    val compressorThresholdDb: Float = -14f,
    val compressorRatio: Float = 3.5f,
    val limiterEnabled: Boolean = true,
    val limiterCeilingDb: Float = -0.8f,
    val reverbEnabled: Boolean = false,
    val reverbMixPercent: Float = 22f,
    val reverbRoomSize: Float = 0.45f,
    val stereoEnhancerEnabled: Boolean = true,
    val stereoWidthPercent: Float = 110f,
    val crossover: CrossoverSettings = CrossoverSettings(),
    val subGainDb: Float = 0f,
    val subMuted: Boolean = false,
    val subSolo: Boolean = false,
    val lowGainDb: Float = 0f,
    val lowMuted: Boolean = false,
    val lowSolo: Boolean = false,
    val midGainDb: Float = 0f,
    val midMuted: Boolean = false,
    val midSolo: Boolean = false,
    val highGainDb: Float = 0f,
    val highMuted: Boolean = false,
    val highSolo: Boolean = false,
    val leftGainDb: Float = 0f,
    val leftMuted: Boolean = false,
    val rightGainDb: Float = 0f,
    val rightMuted: Boolean = false,
    val masterGainDb: Float = 0f,
    val masterMuted: Boolean = false
) {
    fun channelState(id: MixerChannelId): MixerChannelState = when (id) {
        MixerChannelId.SUB -> MixerChannelState(subGainDb, subMuted, subSolo)
        MixerChannelId.LOW -> MixerChannelState(lowGainDb, lowMuted, lowSolo)
        MixerChannelId.MID -> MixerChannelState(midGainDb, midMuted, midSolo)
        MixerChannelId.HIGH -> MixerChannelState(highGainDb, highMuted, highSolo)
        MixerChannelId.LEFT -> MixerChannelState(leftGainDb, leftMuted, false)
        MixerChannelId.RIGHT -> MixerChannelState(rightGainDb, rightMuted, false)
        MixerChannelId.MASTER -> MixerChannelState(masterGainDb, masterMuted, false)
    }

    fun withChannel(id: MixerChannelId, state: MixerChannelState): DspSettings = when (id) {
        MixerChannelId.SUB -> copy(subGainDb = state.gainDb, subMuted = state.isMuted, subSolo = state.isSolo)
        MixerChannelId.LOW -> copy(lowGainDb = state.gainDb, lowMuted = state.isMuted, lowSolo = state.isSolo)
        MixerChannelId.MID -> copy(midGainDb = state.gainDb, midMuted = state.isMuted, midSolo = state.isSolo)
        MixerChannelId.HIGH -> copy(highGainDb = state.gainDb, highMuted = state.isMuted, highSolo = state.isSolo)
        MixerChannelId.LEFT -> copy(leftGainDb = state.gainDb, leftMuted = state.isMuted)
        MixerChannelId.RIGHT -> copy(rightGainDb = state.gainDb, rightMuted = state.isMuted)
        MixerChannelId.MASTER -> copy(masterGainDb = state.gainDb, masterMuted = state.isMuted)
    }
}

enum class AudioSourceMode {
    LOCAL_FILE,
    INTERNAL_SYNTH,
    YOUTUBE
}

enum class SynthPattern(val label: String, val bpm: Int) {
    NEON_GROOVE("Neon Bassline Groove", 122),
    SUB_SWEEP("Sub & RTA Calibration Sweep", 110),
    CHORD_PAD("Ambient Stereo Chords", 92)
}

@JsonClass(generateAdapter = true)
data class LocalTrack(
    val id: String,
    val title: String,
    val artist: String,
    val uriString: String,
    val formatLabel: String,
    val durationMs: Long,
    val isBuiltInSynth: Boolean = false,
    val synthPattern: SynthPattern? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeTrack(
    val videoId: String,
    val title: String,
    val channelTitle: String,
    val thumbnailUrl: String = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
    val durationLabel: String = ""
)

data class MeterTelemetry(
    val vuLeftDb: Float = -60f,
    val vuRightDb: Float = -60f,
    val peakLeftDb: Float = -60f,
    val peakRightDb: Float = -60f,
    val peakHoldLeftDb: Float = -60f,
    val peakHoldRightDb: Float = -60f,
    val rmsLeftDb: Float = -60f,
    val rmsRightDb: Float = -60f,
    val gainReductionDb: Float = 0f,
    val isClipping: Boolean = false,
    val rtaBands: List<Float> = List(32) { 0f },
    val rtaPeaks: List<Float> = List(32) { 0f },
    val waveformLeft: List<Float> = List(128) { 0f },
    val waveformRight: List<Float> = List(128) { 0f },
    val sampleRateHz: Int = 48000,
    val isSignalActive: Boolean = false
)

data class YouTubePlayerState(
    val currentVideoId: String? = null,
    val currentTitle: String = "Select a track or paste YouTube URL",
    val currentChannel: String = "Official YouTube IFrame Player",
    val isPlaying: Boolean = false,
    val isMuted: Boolean = false,
    val volume: Int = 85,
    val playbackRate: Float = 1.0f,
    val currentTimeSec: Float = 0f,
    val durationSec: Float = 0f,
    val isFullscreen: Boolean = false,
    val isReady: Boolean = false,
    val errorMessage: String? = null
)

@JsonClass(generateAdapter = true)
data class AppSettings(
    val youtubeApiKey: String = "",
    val meterPeakHoldSeconds: Float = 1.8f,
    val meterRefreshHighFps: Boolean = true,
    val showDbScaleMarkers: Boolean = true,
    val autoApplyLimiter: Boolean = true,
    val keepScreenAwakeDuringPlayback: Boolean = true
)
