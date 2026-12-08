package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.LocalPlaybackState
import com.example.model.AudioSourceMode
import com.example.model.MeterTelemetry
import com.example.ui.components.PeakAndRmsMeterPanel
import com.example.ui.components.RtaSpectrumPanel
import com.example.ui.components.StereoVuMeterPanel
import com.example.ui.components.WaveformVisualizerPanel
import com.example.ui.theme.KaizoAbyss
import com.example.ui.theme.KaizoRecess
import com.example.ui.theme.MeterAmber
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.TextPrimary

@Composable
fun VisualizerScreen(
    sourceMode: AudioSourceMode,
    localPlaybackState: LocalPlaybackState,
    telemetry: MeterTelemetry,
    showScaleMarkers: Boolean,
    onToggleLocalPlayPause: () -> Unit,
    onNextLocalTrack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LocalDeckControlBar(
            playbackState = localPlaybackState,
            telemetry = telemetry,
            onTogglePlayPause = onToggleLocalPlayPause,
            onNext = onNextLocalTrack
        )

        if (sourceMode == AudioSourceMode.YOUTUBE) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(KaizoRecess)
                    .border(1.dp, MeterAmber.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = "YouTube Audio Routing Info",
                        tint = MeterAmber
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "YouTube plays via the official YouTube IFrame Player and is not intercepted by the local PCM DSP/RTA analyzer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onToggleLocalPlayPause,
                    modifier = Modifier.testTag("visualizer_switch_local_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonBlue,
                        contentColor = KaizoAbyss
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("RUN DSP", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
        }

        StereoVuMeterPanel(
            telemetry = telemetry,
            showScaleMarkers = showScaleMarkers
        )

        PeakAndRmsMeterPanel(
            telemetry = telemetry,
            showScaleMarkers = showScaleMarkers
        )

        RtaSpectrumPanel(telemetry = telemetry)

        WaveformVisualizerPanel(telemetry = telemetry)
    }
}
