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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DspPreset
import com.example.model.DspSettings
import com.example.model.EQ_FREQUENCY_LABELS
import com.example.model.MeterTelemetry
import com.example.ui.components.HardwareSliderRow
import com.example.ui.components.HardwareSwitch
import com.example.ui.components.KaizoRackPanel
import com.example.ui.components.PresetChipButton
import com.example.ui.components.VerticalHardwareFader
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.IceCyan
import com.example.ui.theme.KaizoBezel
import com.example.ui.theme.KaizoBezelBright
import com.example.ui.theme.KaizoRecess
import com.example.ui.theme.MeterAmber
import com.example.ui.theme.MeterGreen
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

@Composable
fun DspScreen(
    dspSettings: DspSettings,
    telemetry: MeterTelemetry,
    onApplyPreset: (DspPreset) -> Unit,
    onSetEqEnabled: (Boolean) -> Unit,
    onSetEqBandGain: (Int, Float) -> Unit,
    onResetEqFlat: () -> Unit,
    onSetBassBoost: (Float) -> Unit,
    onSetTrebleGain: (Float) -> Unit,
    onSetCompressorEnabled: (Boolean) -> Unit,
    onSetCompressorThreshold: (Float) -> Unit,
    onSetCompressorRatio: (Float) -> Unit,
    onSetLimiterEnabled: (Boolean) -> Unit,
    onSetLimiterCeiling: (Float) -> Unit,
    onSetReverbEnabled: (Boolean) -> Unit,
    onSetReverbMix: (Float) -> Unit,
    onSetReverbRoomSize: (Float) -> Unit,
    onSetStereoEnhancerEnabled: (Boolean) -> Unit,
    onSetStereoWidth: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // DSP Presets Strip
        KaizoRackPanel(
            title = "DSP Presets",
            subtitle = "Active Profile: ${dspSettings.activePreset.displayName}"
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val selectablePresets = listOf(
                    DspPreset.FLAT,
                    DspPreset.ROCK,
                    DspPreset.POP,
                    DspPreset.EDM,
                    DspPreset.VOCAL,
                    DspPreset.JAZZ,
                    DspPreset.BASS_BOOST
                )
                selectablePresets.forEach { preset ->
                    PresetChipButton(
                        label = preset.displayName,
                        selected = dspSettings.activePreset == preset,
                        onClick = { onApplyPreset(preset) },
                        testTag = "preset_${preset.name.lowercase()}"
                    )
                }
            }
        }

        // 10-Band Graphic Equalizer (31 Hz - 16 kHz)
        KaizoRackPanel(
            title = "10-Band Graphic Equalizer",
            subtitle = "31 Hz – 16 kHz • ±12 dB Peaking Filters",
            trailingHeader = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onResetEqFlat,
                        modifier = Modifier.testTag("eq_flat_reset_button"),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("FLAT", style = MaterialTheme.typography.labelSmall, color = NeonBlue)
                    }
                    HardwareSwitch(
                        checked = dspSettings.eqEnabled,
                        onCheckedChange = onSetEqEnabled,
                        testTag = "eq_enable_switch"
                    )
                }
            }
        ) {
            EqResponseCurveCanvas(
                bandsDb = dspSettings.eqBandsDb,
                eqEnabled = dspSettings.eqEnabled
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EQ_FREQUENCY_LABELS.forEachIndexed { idx, freqLabel ->
                    val gainDb = dspSettings.eqBandsDb.getOrElse(idx) { 0f }
                    Column(
                        modifier = Modifier
                            .width(54.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(KaizoRecess)
                            .border(1.dp, KaizoBezel, RoundedCornerShape(8.dp))
                            .padding(vertical = 6.dp, horizontal = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "%+.1f".format(gainDb),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (dspSettings.eqEnabled) IceCyan else TextMuted,
                            fontSize = 10.sp
                        )
                        VerticalHardwareFader(
                            value = gainDb,
                            valueRange = -12f..12f,
                            onValueChange = { onSetEqBandGain(idx, it) },
                            testTag = "eq_band_$idx",
                            height = 136.dp,
                            accentColor = NeonBlue,
                            muted = !dspSettings.eqEnabled
                        )
                        Text(
                            text = freqLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        // Tone Sculpting: Bass Boost & Treble
        KaizoRackPanel(
            title = "Bass Boost & Treble",
            subtitle = "Low-Shelf 85 Hz • High-Shelf 8 kHz"
        ) {
            HardwareSliderRow(
                label = "Sub-Bass Boost",
                value = dspSettings.bassBoostPercent,
                valueRange = 0f..100f,
                valueText = "${dspSettings.bassBoostPercent.toInt()}%",
                onValueChange = onSetBassBoost,
                testTag = "dsp_bass_boost_slider",
                accentColor = ElectricCobalt
            )
            Spacer(Modifier.height(4.dp))
            HardwareSliderRow(
                label = "Treble Brilliance",
                value = dspSettings.trebleGainDb,
                valueRange = -12f..12f,
                valueText = "%+.1f dB".format(dspSettings.trebleGainDb),
                onValueChange = onSetTrebleGain,
                testTag = "dsp_treble_slider",
                accentColor = IceCyan
            )
        }

        // Dynamics: Compressor & Limiter
        KaizoRackPanel(
            title = "Dynamics: Compressor & Limiter",
            subtitle = "Envelope Compression + Brickwall Output Guard • GR ${"%.1f".format(telemetry.gainReductionDb)} dB"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Dynamics Compressor", style = MaterialTheme.typography.titleSmall, color = MeterAmber)
                HardwareSwitch(
                    checked = dspSettings.compressorEnabled,
                    onCheckedChange = onSetCompressorEnabled,
                    testTag = "dsp_compressor_switch"
                )
            }
            HardwareSliderRow(
                label = "Threshold",
                value = dspSettings.compressorThresholdDb,
                valueRange = -40f..0f,
                valueText = "${"%.1f".format(dspSettings.compressorThresholdDb)} dB",
                onValueChange = onSetCompressorThreshold,
                testTag = "dsp_comp_threshold_slider",
                accentColor = MeterAmber
            )
            HardwareSliderRow(
                label = "Ratio",
                value = dspSettings.compressorRatio,
                valueRange = 1f..12f,
                valueText = "${"%.1f".format(dspSettings.compressorRatio)}:1",
                onValueChange = onSetCompressorRatio,
                testTag = "dsp_comp_ratio_slider",
                accentColor = MeterAmber
            )

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Peak Limiter", style = MaterialTheme.typography.titleSmall, color = MeterGreen)
                HardwareSwitch(
                    checked = dspSettings.limiterEnabled,
                    onCheckedChange = onSetLimiterEnabled,
                    testTag = "dsp_limiter_switch"
                )
            }
            HardwareSliderRow(
                label = "Ceiling",
                value = dspSettings.limiterCeilingDb,
                valueRange = -6f..0f,
                valueText = "${"%.1f".format(dspSettings.limiterCeilingDb)} dBFS",
                onValueChange = onSetLimiterCeiling,
                testTag = "dsp_limiter_ceiling_slider",
                accentColor = MeterGreen
            )
        }

        // Spatial FX: Reverb & Stereo Enhancer
        KaizoRackPanel(
            title = "Spatial FX: Reverb & Stereo Enhancer",
            subtitle = "Schroeder Stereo Reverb • Mid/Side Width Matrix"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Stereo Reverb", style = MaterialTheme.typography.titleSmall, color = NeonBlue)
                HardwareSwitch(
                    checked = dspSettings.reverbEnabled,
                    onCheckedChange = onSetReverbEnabled,
                    testTag = "dsp_reverb_switch"
                )
            }
            HardwareSliderRow(
                label = "Wet / Dry Mix",
                value = dspSettings.reverbMixPercent,
                valueRange = 0f..100f,
                valueText = "${dspSettings.reverbMixPercent.toInt()}%",
                onValueChange = onSetReverbMix,
                testTag = "dsp_reverb_mix_slider",
                accentColor = NeonBlue
            )
            HardwareSliderRow(
                label = "Room Size",
                value = dspSettings.reverbRoomSize,
                valueRange = 0.1f..0.95f,
                valueText = "${(dspSettings.reverbRoomSize * 100).toInt()}%",
                onValueChange = onSetReverbRoomSize,
                testTag = "dsp_reverb_room_slider",
                accentColor = NeonBlue
            )

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Stereo Enhancer (M/S)", style = MaterialTheme.typography.titleSmall, color = IceCyan)
                HardwareSwitch(
                    checked = dspSettings.stereoEnhancerEnabled,
                    onCheckedChange = onSetStereoEnhancerEnabled,
                    testTag = "dsp_stereo_switch"
                )
            }
            HardwareSliderRow(
                label = "Stereo Width",
                value = dspSettings.stereoWidthPercent,
                valueRange = 0f..200f,
                valueText = "${dspSettings.stereoWidthPercent.toInt()}%",
                onValueChange = onSetStereoWidth,
                testTag = "dsp_stereo_width_slider",
                accentColor = IceCyan
            )
        }
    }
}

@Composable
private fun EqResponseCurveCanvas(bandsDb: List<Float>, eqEnabled: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(KaizoRecess)
            .border(1.dp, KaizoBezel, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val midY = size.height / 2f
            drawLine(
                color = KaizoBezelBright.copy(alpha = 0.6f),
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.dp.toPx()
            )
            if (bandsDb.isNotEmpty()) {
                val path = Path()
                val stepX = size.width / (bandsDb.size - 1).coerceAtLeast(1)
                val points = bandsDb.mapIndexed { idx, db ->
                    val y = midY - ((db.coerceIn(-12f, 12f) / 12f) * (size.height * 0.42f))
                    Offset(idx * stepX, y)
                }
                path.moveTo(points.first().x, points.first().y)
                for (i in 0 until points.lastIndex) {
                    val p0 = points[i]
                    val p1 = points[i + 1]
                    val cx = (p0.x + p1.x) / 2f
                    path.cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                }
                drawPath(
                    path = path,
                    color = if (eqEnabled) NeonBlue else TextMuted,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                )
                points.forEach { pt ->
                    drawCircle(
                        color = if (eqEnabled) IceCyan else TextMuted,
                        radius = 3.dp.toPx(),
                        center = pt
                    )
                }
            }
        }
    }
}
