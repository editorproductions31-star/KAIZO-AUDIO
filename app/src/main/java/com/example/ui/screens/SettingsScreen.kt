package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.AppSettings
import com.example.ui.components.HardwareSliderRow
import com.example.ui.components.HardwareSwitch
import com.example.ui.components.KaizoRackPanel
import com.example.ui.theme.KaizoBezelBright
import com.example.ui.theme.MeterAmber
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    appSettings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        KaizoRackPanel(
            title = "Metering & Display Calibration",
            subtitle = "Customize Peak-Hold, Scale Ticks & Screen Behavior"
        ) {
            HardwareSliderRow(
                label = "Peak Hold Decay Time",
                value = appSettings.meterPeakHoldSeconds,
                valueRange = 0.4f..4.0f,
                valueText = "${"%.1f".format(appSettings.meterPeakHoldSeconds)} s",
                onValueChange = { sec ->
                    onUpdateSettings { it.copy(meterPeakHoldSeconds = sec) }
                },
                testTag = "settings_peak_hold_slider",
                accentColor = NeonBlue
            )

            SettingsToggleRow(
                label = "Show Calibrated dB Scale Markers",
                checked = appSettings.showDbScaleMarkers,
                onCheckedChange = { v -> onUpdateSettings { it.copy(showDbScaleMarkers = v) } },
                testTag = "settings_db_markers_switch"
            )

            SettingsToggleRow(
                label = "Keep Screen Awake During Playback",
                checked = appSettings.keepScreenAwakeDuringPlayback,
                onCheckedChange = { v -> onUpdateSettings { it.copy(keepScreenAwakeDuringPlayback = v) } },
                testTag = "settings_keep_awake_switch"
            )
        }

        KaizoRackPanel(
            title = "YouTube Data API v3 (Optional)",
            subtitle = "Enables live keyword search in addition to URL/ID loading"
        ) {
            OutlinedTextField(
                value = appSettings.youtubeApiKey,
                onValueChange = { key -> onUpdateSettings { it.copy(youtubeApiKey = key) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_yt_api_key_input"),
                label = { Text("YouTube Data API v3 Key", color = TextSecondary) },
                placeholder = { Text("AIza... (optional)", color = TextMuted) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonBlue,
                    unfocusedBorderColor = KaizoBezelBright,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = NeonBlue
                )
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Stored locally on device via DataStore. Without an API key, you can still paste any YouTube URL/ID (metadata fetched via official oEmbed) or browse your saved YouTube playlist.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        KaizoRackPanel(
            title = "Audio Engine & YouTube Policy Disclosure",
            subtitle = "Kaizo Audio Visual Meter Mixer v1.0"
        ) {
            Text(
                text = "• Local Audio & Studio Synth Engine: Decodes MP3, WAV, FLAC, AAC, and OGG to stereo PCM and runs real-time 10-band EQ (31 Hz–16 kHz), 4-band phase-coherent crossovers, compressor, limiter, Schroeder reverb, M/S stereo enhancer, and 32-band FFT/VU/Peak/RMS metering.",
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "• Official YouTube IFrame Player API: Plays embedded YouTube videos cleanly with Play, Pause, Mute, Volume, Playback Speed, and Fullscreen controls. Per YouTube policy, YouTube audio streams directly to device output and is never claimed to be processed by the local PCM DSP.",
                style = MaterialTheme.typography.bodySmall,
                color = MeterAmber
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        HardwareSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            testTag = testTag
        )
    }
}
