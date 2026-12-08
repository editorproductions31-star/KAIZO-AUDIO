package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppSettings
import com.example.model.DspSettings
import com.example.model.LocalTrack
import com.example.model.SynthPattern
import com.example.model.YouTubeTrack
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kaizoDataStore: DataStore<Preferences> by preferencesDataStore(name = "kaizo_audio_prefs")

class KaizoPreferencesRepository(private val context: Context) {
    private val moshi = Moshi.Builder().build()
    private val dspAdapter = moshi.adapter(DspSettings::class.java)
    private val appSettingsAdapter = moshi.adapter(AppSettings::class.java)
    private val ytListAdapter = moshi.adapter<List<YouTubeTrack>>(
        Types.newParameterizedType(List::class.java, YouTubeTrack::class.java)
    )
    private val localListAdapter = moshi.adapter<List<LocalTrack>>(
        Types.newParameterizedType(List::class.java, LocalTrack::class.java)
    )

    private object Keys {
        val DSP_SETTINGS = stringPreferencesKey("dsp_settings_json")
        val APP_SETTINGS = stringPreferencesKey("app_settings_json")
        val YOUTUBE_PLAYLIST = stringPreferencesKey("youtube_playlist_json")
        val LOCAL_PLAYLIST = stringPreferencesKey("local_playlist_json")
    }

    val dspSettingsFlow: Flow<DspSettings> = context.kaizoDataStore.data.map { prefs ->
        prefs[Keys.DSP_SETTINGS]?.let { json ->
            runCatching { dspAdapter.fromJson(json) }.getOrNull()
        } ?: DspSettings()
    }

    val appSettingsFlow: Flow<AppSettings> = context.kaizoDataStore.data.map { prefs ->
        prefs[Keys.APP_SETTINGS]?.let { json ->
            runCatching { appSettingsAdapter.fromJson(json) }.getOrNull()
        } ?: AppSettings()
    }

    val youtubePlaylistFlow: Flow<List<YouTubeTrack>> = context.kaizoDataStore.data.map { prefs ->
        prefs[Keys.YOUTUBE_PLAYLIST]?.let { json ->
            runCatching { ytListAdapter.fromJson(json) }.getOrNull()
        } ?: defaultYouTubePlaylist()
    }

    val localPlaylistFlow: Flow<List<LocalTrack>> = context.kaizoDataStore.data.map { prefs ->
        val saved = prefs[Keys.LOCAL_PLAYLIST]?.let { json ->
            runCatching { localListAdapter.fromJson(json) }.getOrNull()
        }
        if (saved.isNullOrEmpty()) defaultSynthTracks() else saved
    }

    suspend fun saveDspSettings(settings: DspSettings) {
        context.kaizoDataStore.edit { prefs ->
            prefs[Keys.DSP_SETTINGS] = dspAdapter.toJson(settings)
        }
    }

    suspend fun saveAppSettings(settings: AppSettings) {
        context.kaizoDataStore.edit { prefs ->
            prefs[Keys.APP_SETTINGS] = appSettingsAdapter.toJson(settings)
        }
    }

    suspend fun saveYouTubePlaylist(tracks: List<YouTubeTrack>) {
        context.kaizoDataStore.edit { prefs ->
            prefs[Keys.YOUTUBE_PLAYLIST] = ytListAdapter.toJson(tracks)
        }
    }

    suspend fun saveLocalPlaylist(tracks: List<LocalTrack>) {
        context.kaizoDataStore.edit { prefs ->
            prefs[Keys.LOCAL_PLAYLIST] = localListAdapter.toJson(tracks)
        }
    }

    companion object {
        fun defaultSynthTracks(): List<LocalTrack> = listOf(
            LocalTrack(
                id = "synth_neon_groove",
                title = "Neon Bassline Groove (122 BPM)",
                artist = "Kaizo Internal DSP Generator",
                uriString = "synth://neon_groove",
                formatLabel = "PCM 48k",
                durationMs = 180_000L,
                isBuiltInSynth = true,
                synthPattern = SynthPattern.NEON_GROOVE
            ),
            LocalTrack(
                id = "synth_sub_sweep",
                title = "Sub & RTA Calibration Sweep (30Hz-14kHz)",
                artist = "Kaizo Reference Signal",
                uriString = "synth://sub_sweep",
                formatLabel = "PCM 48k",
                durationMs = 120_000L,
                isBuiltInSynth = true,
                synthPattern = SynthPattern.SUB_SWEEP
            ),
            LocalTrack(
                id = "synth_chord_pad",
                title = "Ambient Stereo Chords (Wide M/S Test)",
                artist = "Kaizo Internal DSP Generator",
                uriString = "synth://chord_pad",
                formatLabel = "PCM 48k",
                durationMs = 180_000L,
                isBuiltInSynth = true,
                synthPattern = SynthPattern.CHORD_PAD
            )
        )

        fun defaultYouTubePlaylist(): List<YouTubeTrack> = listOf(
            YouTubeTrack(
                videoId = "jfKfPfyJRdk",
                title = "lofi hip hop radio - beats to relax/study to",
                channelTitle = "Lofi Girl",
                durationLabel = "LIVE"
            ),
            YouTubeTrack(
                videoId = "4xDzrJKXOOY",
                title = "synthwave radio - chill synth / retro beats",
                channelTitle = "Lofi Girl Synthwave",
                durationLabel = "LIVE"
            ),
            YouTubeTrack(
                videoId = "5qap5aO4i9A",
                title = "Chillhop Radio - jazzy & lofi hip hop beats",
                channelTitle = "Chillhop Music",
                durationLabel = "MIX"
            ),
            YouTubeTrack(
                videoId = "DWcJFNfaw9c",
                title = "Deep Focus Electronic & Ambient Session",
                channelTitle = "Kaizo Curated",
                durationLabel = "MIX"
            )
        )
    }
}
