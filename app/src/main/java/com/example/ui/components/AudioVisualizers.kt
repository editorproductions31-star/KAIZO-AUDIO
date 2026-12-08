package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MeterTelemetry
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.IceCyan
import com.example.ui.theme.KaizoBezel
import com.example.ui.theme.KaizoBezelBright
import com.example.ui.theme.KaizoRecess
import com.example.ui.theme.MeterAmber
import com.example.ui.theme.MeterGreen
import com.example.ui.theme.MeterRed
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private fun dbToNormalized(db: Float): Float = ((db + 60f) / 63f).coerceIn(0f, 1f)

/**
 * Dual illuminated analog-inspired Stereo VU Meter with neon-blue arc scales and physical-style needle pointers.
 */
@Composable
fun StereoVuMeterPanel(
    telemetry: MeterTelemetry,
    showScaleMarkers: Boolean,
    modifier: Modifier = Modifier
) {
    KaizoRackPanel(
        title = "Stereo VU Meter",
        subtitle = "300ms Ballistic Integration • dBFS",
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VuDialCard(
                channelLabel = "CH-L",
                vuDb = telemetry.vuLeftDb,
                showMarkers = showScaleMarkers,
                modifier = Modifier.weight(1f)
            )
            VuDialCard(
                channelLabel = "CH-R",
                vuDb = telemetry.vuRightDb,
                showMarkers = showScaleMarkers,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun VuDialCard(
    channelLabel: String,
    vuDb: Float,
    showMarkers: Boolean,
    modifier: Modifier = Modifier
) {
    val norm = dbToNormalized(vuDb)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(KaizoRecess)
            .border(1.dp, KaizoBezel, RoundedCornerShape(10.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = channelLabel,
                style = MaterialTheme.typography.labelMedium,
                color = NeonBlue,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${"%.1f".format(vuDb)} dB",
                style = MaterialTheme.typography.labelSmall,
                color = if (vuDb > -1f) MeterRed else TextPrimary
            )
        }
        Spacer(Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
        ) {
            val pivot = Offset(size.width / 2f, size.height * 0.92f)
            val radius = (size.width * 0.44f).coerceAtMost(size.height * 0.82f)
            val startAngleDeg = -142f
            val sweepTotalDeg = 104f

            // Background arc
            drawArc(
                color = KaizoBezelBright.copy(alpha = 0.45f),
                startAngle = startAngleDeg,
                sweepAngle = sweepTotalDeg,
                useCenter = false,
                topLeft = Offset(pivot.x - radius, pivot.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
            )

            // Red zone arc (last 20%)
            drawArc(
                color = MeterRed.copy(alpha = 0.55f),
                startAngle = startAngleDeg + sweepTotalDeg * 0.78f,
                sweepAngle = sweepTotalDeg * 0.22f,
                useCenter = false,
                topLeft = Offset(pivot.x - radius, pivot.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
            )

            // Active neon arc
            if (norm > 0.01f) {
                drawArc(
                    color = if (norm > 0.88f) MeterRed else if (norm > 0.75f) MeterAmber else NeonBlue,
                    startAngle = startAngleDeg,
                    sweepAngle = sweepTotalDeg * norm,
                    useCenter = false,
                    topLeft = Offset(pivot.x - radius, pivot.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            if (showMarkers) {
                val ticks = 10
                for (i in 0..ticks) {
                    val angRad = Math.toRadians((startAngleDeg + sweepTotalDeg * (i / ticks.toFloat())).toDouble())
                    val innerR = radius - 10.dp.toPx()
                    val outerR = radius - 5.dp.toPx()
                    drawLine(
                        color = if (i >= 8) MeterRed else TextMuted,
                        start = Offset(
                            pivot.x + (cos(angRad) * innerR).toFloat(),
                            pivot.y + (sin(angRad) * innerR).toFloat()
                        ),
                        end = Offset(
                            pivot.x + (cos(angRad) * outerR).toFloat(),
                            pivot.y + (sin(angRad) * outerR).toFloat()
                        ),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
            }

            // Needle
            val needleAngleRad = Math.toRadians((startAngleDeg + sweepTotalDeg * norm).toDouble())
            val needleTip = Offset(
                pivot.x + (cos(needleAngleRad) * (radius - 2.dp.toPx())).toFloat(),
                pivot.y + (sin(needleAngleRad) * (radius - 2.dp.toPx())).toFloat()
            )
            drawLine(
                color = IceCyan,
                start = pivot,
                end = needleTip,
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = NeonBlue,
                radius = 5.dp.toPx(),
                center = pivot
            )
        }
    }
}

/**
 * Peak Meter + RMS Meter + Compressor Gain Reduction Rack Panel.
 */
@Composable
fun PeakAndRmsMeterPanel(
    telemetry: MeterTelemetry,
    showScaleMarkers: Boolean,
    modifier: Modifier = Modifier
) {
    KaizoRackPanel(
        title = "Peak & RMS Telemetry",
        subtitle = "Instant Peak • Peak-Hold • RMS Power • Gain Reduction",
        modifier = modifier,
        trailingHeader = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (telemetry.isClipping) MeterRed.copy(alpha = 0.25f) else KaizoRecess)
                    .border(1.dp, if (telemetry.isClipping) MeterRed else KaizoBezel, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (telemetry.isClipping) MeterRed else TextMuted)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (telemetry.isClipping) "CLIP!" else "SAFE",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (telemetry.isClipping) MeterRed else MeterGreen,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SegmentedPeakBarRow(
                label = "PEAK L",
                levelDb = telemetry.peakLeftDb,
                holdDb = telemetry.peakHoldLeftDb
            )
            SegmentedPeakBarRow(
                label = "PEAK R",
                levelDb = telemetry.peakRightDb,
                holdDb = telemetry.peakHoldRightDb
            )

            if (showScaleMarkers) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 58.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("-60", "-36", "-18", "-6", "0dB").forEach { mark ->
                        Text(
                            text = mark,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            fontSize = 9.sp
                        )
                    }
                }
            }

            RmsBarRow(label = "RMS L", rmsDb = telemetry.rmsLeftDb)
            RmsBarRow(label = "RMS R", rmsDb = telemetry.rmsRightDb)

            // Compressor Gain Reduction Meter
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "COMP GR",
                    style = MaterialTheme.typography.labelSmall,
                    color = MeterAmber,
                    modifier = Modifier.width(58.dp)
                )
                val grNorm = ((-telemetry.gainReductionDb) / 24f).coerceIn(0f, 1f)
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(KaizoRecess)
                ) {
                    if (grNorm > 0.01f) {
                        val w = size.width * grNorm
                        drawRoundRect(
                            color = MeterAmber,
                            topLeft = Offset(size.width - w, 0f),
                            size = Size(w, size.height),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${"%.1f".format(telemetry.gainReductionDb)} dB",
                    style = MaterialTheme.typography.labelSmall,
                    color = MeterAmber,
                    modifier = Modifier.width(56.dp)
                )
            }
        }
    }
}

@Composable
private fun SegmentedPeakBarRow(
    label: String,
    levelDb: Float,
    holdDb: Float
) {
    val norm = dbToNormalized(levelDb)
    val holdNorm = dbToNormalized(holdDb)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            modifier = Modifier.width(58.dp)
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(KaizoRecess)
                .padding(horizontal = 3.dp, vertical = 2.dp)
        ) {
            val segments = 24
            val gap = 2.dp.toPx()
            val segW = (size.width - gap * (segments - 1)) / segments
            val activeCount = (norm * segments).roundToInt()
            val holdIdx = (holdNorm * (segments - 1)).roundToInt().coerceIn(0, segments - 1)

            for (i in 0 until segments) {
                val active = i < activeCount
                val isHold = i == holdIdx && holdDb > -58f
                val baseColor = when {
                    i >= 21 -> MeterRed
                    i >= 17 -> MeterAmber
                    i >= 12 -> MeterGreen
                    else -> NeonBlue
                }
                val color = when {
                    isHold -> IceCyan
                    active -> baseColor
                    else -> baseColor.copy(alpha = 0.14f)
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(i * (segW + gap), 0f),
                    size = Size(segW, size.height),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "${"%.1f".format(holdDb)} dB",
            style = MaterialTheme.typography.labelSmall,
            color = if (holdDb >= -0.5f) MeterRed else IceCyan,
            modifier = Modifier.width(56.dp)
        )
    }
}

@Composable
private fun RmsBarRow(label: String, rmsDb: Float) {
    val norm = dbToNormalized(rmsDb)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            modifier = Modifier.width(58.dp)
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(10.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(KaizoRecess)
        ) {
            if (norm > 0.01f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(ElectricCobalt, NeonBlue, MeterGreen)
                    ),
                    topLeft = Offset.Zero,
                    size = Size(size.width * norm, size.height),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "${"%.1f".format(rmsDb)} dB",
            style = MaterialTheme.typography.labelSmall,
            color = NeonBlue,
            modifier = Modifier.width(56.dp)
        )
    }
}

/**
 * 32-Band Real-Time Analyzer (RTA) Spectrum Analyzer with Peak-Hold LEDs.
 */
@Composable
fun RtaSpectrumPanel(
    telemetry: MeterTelemetry,
    modifier: Modifier = Modifier
) {
    KaizoRackPanel(
        title = "RTA 32-Band Spectrum Analyzer",
        subtitle = "1024-pt Radix-2 FFT • 30 Hz – 18 kHz Logarithmic",
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(KaizoRecess)
                .border(1.dp, KaizoBezel, RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Horizontal dB grid lines
                for (g in 1..3) {
                    val gy = size.height * (g / 4f)
                    drawLine(
                        color = KaizoBezel.copy(alpha = 0.55f),
                        start = Offset(0f, gy),
                        end = Offset(size.width, gy),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val bands = telemetry.rtaBands
                val peaks = telemetry.rtaPeaks
                val count = bands.size.coerceAtLeast(1)
                val gap = 3.dp.toPx()
                val barW = (size.width - gap * (count - 1)) / count

                for (i in 0 until count) {
                    val mag = bands.getOrElse(i) { 0f }.coerceIn(0f, 1f)
                    val peak = peaks.getOrElse(i) { 0f }.coerceIn(0f, 1f)
                    val x = i * (barW + gap)

                    // Faint background column
                    drawRoundRect(
                        color = KaizoBezel.copy(alpha = 0.2f),
                        topLeft = Offset(x, 0f),
                        size = Size(barW, size.height),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )

                    if (mag > 0.01f) {
                        val barH = size.height * mag
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(IceCyan, NeonBlue, ElectricCobalt),
                                startY = size.height - barH,
                                endY = size.height
                            ),
                            topLeft = Offset(x, size.height - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                    }

                    if (peak > 0.02f) {
                        val peakY = (size.height * (1f - peak)).coerceIn(0f, size.height - 3.dp.toPx())
                        drawRoundRect(
                            color = if (peak > 0.9f) MeterRed else IceCyan,
                            topLeft = Offset(x, peakY),
                            size = Size(barW, 2.5.dp.toPx()),
                            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("31Hz", "125Hz", "500Hz", "2kHz", "8kHz", "16kHz").forEach { freq ->
                Text(
                    text = freq,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    fontSize = 10.sp
                )
            }
        }
    }
}

/**
 * Dual-Channel Real-Time Waveform Oscilloscope.
 */
@Composable
fun WaveformVisualizerPanel(
    telemetry: MeterTelemetry,
    modifier: Modifier = Modifier
) {
    KaizoRackPanel(
        title = "Stereo Waveform Oscilloscope",
        subtitle = "Real-time Post-DSP L/R Time Domain",
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(KaizoRecess)
                .border(1.dp, KaizoBezel, RoundedCornerShape(10.dp))
                .padding(8.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val midY = size.height / 2f
                // Center axis & +/-50% grid
                drawLine(
                    color = KaizoBezelBright.copy(alpha = 0.5f),
                    start = Offset(0f, midY),
                    end = Offset(size.width, midY),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = KaizoBezel.copy(alpha = 0.4f),
                    start = Offset(0f, size.height * 0.25f),
                    end = Offset(size.width, size.height * 0.25f),
                    strokeWidth = 0.8.dp.toPx()
                )
                drawLine(
                    color = KaizoBezel.copy(alpha = 0.4f),
                    start = Offset(0f, size.height * 0.75f),
                    end = Offset(size.width, size.height * 0.75f),
                    strokeWidth = 0.8.dp.toPx()
                )

                val waveL = telemetry.waveformLeft
                val waveR = telemetry.waveformRight
                if (waveL.size > 1) {
                    val pathL = Path()
                    val pathR = Path()
                    val stepX = size.width / (waveL.size - 1).coerceAtLeast(1)
                    for (i in waveL.indices) {
                        val x = i * stepX
                        val yL = midY - waveL[i].coerceIn(-1f, 1f) * (size.height * 0.44f)
                        val yR = midY - waveR.getOrElse(i) { 0f }.coerceIn(-1f, 1f) * (size.height * 0.44f)
                        if (i == 0) {
                            pathL.moveTo(x, yL)
                            pathR.moveTo(x, yR)
                        } else {
                            pathL.lineTo(x, yL)
                            pathR.lineTo(x, yR)
                        }
                    }
                    drawPath(
                        path = pathR,
                        color = MeterGreen.copy(alpha = 0.55f),
                        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawPath(
                        path = pathL,
                        color = NeonBlue,
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(NeonBlue))
                Spacer(Modifier.width(5.dp))
                Text("LEFT CH", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(MeterGreen))
                Spacer(Modifier.width(5.dp))
                Text("RIGHT CH", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
        }
    }
}
