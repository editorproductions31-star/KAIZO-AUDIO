package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.LocalPlaybackState
import com.example.model.CrossoverSettings
import com.example.model.DspSettings
import com.example.model.MeterTelemetry
import com.example.model.MixerChannelId
import com.example.ui.components.HardwareSliderRow
import com.example.ui.components.KaizoRackPanel
import com.example.ui.components.LedToggleButton
import com.example.ui.components.VerticalHardwareFader
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.IceCyan
import com.example.ui.theme.KaizoAbyss
import com.example.ui.theme.KaizoBezel
import com.example.ui.theme.KaizoRecess
import com.example.ui.theme.MeterAmber
import com.example.ui.theme.MeterGreen
import com.example.ui.theme.MeterRed
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.ln
import kotlin.math.pow

@Composable
fun MixerScreen(
    dspSettings: DspSettings,
    localPlaybackState: LocalPlaybackState,
    telemetry: MeterTelemetry,
    onChannelGainChange: (MixerChannelId, Float) -> Unit,
    onToggleMute: (MixerChannelId) -> Unit,
    onToggleSolo: (MixerChannelId) -> Unit,
    onCrossoverChange: (Float?, Float?, Float?) -> Unit,
    onResetMixer: () -> Unit,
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
        // Local Audio Quick Deck
        LocalDeckControlBar(
            playbackState = localPlaybackState,
            telemetry = telemetry,
            onTogglePlayPause = onToggleLocalPlayPause,
            onNext = onNextLocalTrack
        )

        // 7-Channel Digital Mixer Console
        KaizoRackPanel(
            title = "7-Channel Digital Mixer",
            subtitle = "4-Band Crossover Bus + Stereo L/R + Master",
            trailingHeader = {
                OutlinedButton(
                    onClick = onResetMixer,
                    modifier = Modifier.testTag("reset_mixer_button"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = "Reset Mixer",
                        tint = NeonBlue
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("0 dB", style = MaterialTheme.typography.labelMedium, color = NeonBlue)
                }
            }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MixerChannelId.entries.forEach { channelId ->
                    val state = dspSettings.channelState(channelId)
                    val accent = when (channelId) {
                        MixerChannelId.SUB -> ElectricCobalt
                        MixerChannelId.LOW -> NeonBlue
                        MixerChannelId.MID -> MeterGreen
                        MixerChannelId.HIGH -> IceCyan
                        MixerChannelId.LEFT, MixerChannelId.RIGHT -> NeonBlue
                        MixerChannelId.MASTER -> MeterAmber
                    }
                    val supportsSolo = channelId in listOf(
                        MixerChannelId.SUB,
                        MixerChannelId.LOW,
                        MixerChannelId.MID,
                        MixerChannelId.HIGH
                    )

                    MixerChannelStrip(
                        channelId = channelId,
                        gainDb = state.gainDb,
                        isMuted = state.isMuted,
                        isSolo = state.isSolo,
                        supportsSolo = supportsSolo,
                        accentColor = accent,
                        onGainChange = { onChannelGainChange(channelId, it) },
                        onToggleMute = { onToggleMute(channelId) },
                        onToggleSolo = { onToggleSolo(channelId) }
                    )
                }
            }
        }

        // Adjustable Crossover Frequencies & Curve
        KaizoRackPanel(
            title = "Crossover Network",
            subtitle = "Phase-Coherent 4-Band Split Frequencies"
        ) {
            CrossoverCurveCanvas(crossover = dspSettings.crossover)
            Spacer(Modifier.height(12.dp))
            HardwareSliderRow(
                label = "Subwoofer Low-Pass Cutoff",
                value = dspSettings.crossover.subLowHz,
                valueRange = 40f..180f,
                valueText = "${dspSettings.crossover.subLowHz.toInt()} Hz",
                onValueChange = { onCrossoverChange(it, null, null) },
                testTag = "xover_sub_slider",
                accentColor = ElectricCobalt
            )
            HardwareSliderRow(
                label = "Low / Midrange Crossover",
                value = dspSettings.crossover.lowMidHz,
                valueRange = (dspSettings.crossover.subLowHz + 40f)..900f,
                valueText = "${dspSettings.crossover.lowMidHz.toInt()} Hz",
                onValueChange = { onCrossoverChange(null, it, null) },
                testTag = "xover_mid_slider",
                accentColor = MeterGreen
            )
            HardwareSliderRow(
                label = "Mid / High Frequency Crossover",
                value = dspSettings.crossover.midHighHz,
                valueRange = (dspSettings.crossover.lowMidHz + 300f)..9000f,
                valueText = "${"%.2f".format(dspSettings.crossover.midHighHz / 1000f)} kHz",
                onValueChange = { onCrossoverChange(null, null, it) },
                testTag = "xover_high_slider",
                accentColor = IceCyan
            )
        }
    }
}

@Composable
fun LocalDeckControlBar(
    playbackState: LocalPlaybackState,
    telemetry: MeterTelemetry,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = playbackState.currentTrack
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(KaizoRecess)
            .border(1.dp, KaizoBezel, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track?.title ?: "Kaizo Local Audio & Synth Engine",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            val statusLine = if (track != null) {
                "${track.formatLabel} • ${formatDurationMs(playbackState.positionMs)} / ${formatDurationMs(playbackState.durationMs)}"
            } else {
                "Tap Play to audition DSP with built-in Neon Groove or pick a file in Playlist"
            }
            Text(
                text = statusLine,
                style = MaterialTheme.typography.labelSmall,
                color = if (telemetry.isSignalActive) NeonBlue else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = onTogglePlayPause,
                modifier = Modifier.testTag("local_deck_play_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (playbackState.isPlaying) MeterGreen else NeonBlue,
                    contentColor = KaizoAbyss
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (playbackState.isPlaying) "Pause Local Audio" else "Play Local Audio"
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (playbackState.isPlaying) "PAUSE" else "PLAY DSP",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(
                onClick = onNext,
                modifier = Modifier.testTag("local_deck_next_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.SkipNext,
                    contentDescription = "Next Local Track",
                    tint = TextPrimary
                )
            }
        }
    }
}

@Composable
private fun MixerChannelStrip(
    channelId: MixerChannelId,
    gainDb: Float,
    isMuted: Boolean,
    isSolo: Boolean,
    supportsSolo: Boolean,
    accentColor: Color,
    onGainChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(72.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(KaizoRecess)
            .border(
                width = 1.dp,
                color = if (channelId == MixerChannelId.MASTER) MeterAmber.copy(alpha = 0.6f) else KaizoBezel,
                shape = RoundedCornerShape(10.dp)
            )
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = channelId.shortLabel,
            style = MaterialTheme.typography.labelLarge,
            color = accentColor,
            fontWeight = FontWeight.Bold
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF030508))
                .padding(vertical = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            val dbStr = if (gainDb <= -59f) "-∞" else "%+.1f".format(gainDb)
            Text(
                text = "$dbStr dB",
                style = MaterialTheme.typography.labelSmall,
                color = if (isMuted) TextMuted else IceCyan,
                fontSize = 10.sp
            )
        }

        VerticalHardwareFader(
            value = gainDb,
            valueRange = -60f..6f,
            onValueChange = onGainChange,
            testTag = "fader_${channelId.name.lowercase()}",
            height = 164.dp,
            accentColor = accentColor,
            muted = isMuted
        )

        LedToggleButton(
            label = "M",
            active = isMuted,
            activeColor = MeterRed,
            onClick = onToggleMute,
            testTag = "mute_${channelId.name.lowercase()}",
            modifier = Modifier.fillMaxWidth()
        )

        if (supportsSolo) {
            LedToggleButton(
                label = "S",
                active = isSolo,
                activeColor = MeterAmber,
                onClick = onToggleSolo,
                testTag = "solo_${channelId.name.lowercase()}",
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Spacer(Modifier.height(48.dp))
        }
    }
}

@Composable
private fun CrossoverCurveCanvas(crossover: CrossoverSettings) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(KaizoRecess)
            .border(1.dp, KaizoBezel, RoundedCornerShape(10.dp))
            .padding(10.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minFreq = 20.0
            val maxFreq = 20000.0
            val logSpan = ln(maxFreq / minFreq)

            fun freqToX(hz: Float): Float {
                val clamped = hz.toDouble().coerceIn(minFreq, maxFreq)
                return ((ln(clamped / minFreq) / logSpan) * size.width).toFloat()
            }

            fun xToFreq(x: Float): Double {
                val frac = (x / size.width).coerceIn(0f, 1f).toDouble()
                return minFreq * (maxFreq / minFreq).pow(frac)
            }

            val topY = size.height * 0.2f
            val baseY = size.height * 0.92f
            val rangeY = baseY - topY

            fun lpMag(f: Double, fc: Float): Double = 1.0 / (1.0 + (f / fc).pow(4))
            fun hpMag(f: Double, fc: Float): Double = 1.0 / (1.0 + (fc / f).pow(4))

            val subPath = Path()
            val lowPath = Path()
            val midPath = Path()
            val highPath = Path()

            val steps = 80
            for (i in 0..steps) {
                val x = (i / steps.toFloat()) * size.width
                val f = xToFreq(x)

                val subM = lpMag(f, crossover.subLowHz).toFloat()
                val lowM = (hpMag(f, crossover.subLowHz) * lpMag(f, crossover.lowMidHz)).toFloat()
                val midM = (hpMag(f, crossover.lowMidHz) * lpMag(f, crossover.midHighHz)).toFloat()
                val highM = hpMag(f, crossover.midHighHz).toFloat()

                val ySub = baseY - subM * rangeY
                val yLow = baseY - lowM * rangeY
                val yMid = baseY - midM * rangeY
                val yHigh = baseY - highM * rangeY

                if (i == 0) {
                    subPath.moveTo(x, ySub)
                    lowPath.moveTo(x, yLow)
                    midPath.moveTo(x, yMid)
                    highPath.moveTo(x, yHigh)
                } else {
                    subPath.lineTo(x, ySub)
                    lowPath.lineTo(x, yLow)
                    midPath.lineTo(x, yMid)
                    highPath.lineTo(x, yHigh)
                }
            }

            drawPath(subPath, ElectricCobalt, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
            drawPath(lowPath, NeonBlue, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
            drawPath(midPath, MeterGreen, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
            drawPath(highPath, IceCyan, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))

            // Draw crossover markers
            listOf(
                crossover.subLowHz to ElectricCobalt,
                crossover.lowMidHz to MeterGreen,
                crossover.midHighHz to IceCyan
            ).forEach { (hz, col) ->
                val cx = freqToX(hz)
                drawLine(
                    color = col.copy(alpha = 0.5f),
                    start = Offset(cx, 0f),
                    end = Offset(cx, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
    }
}
