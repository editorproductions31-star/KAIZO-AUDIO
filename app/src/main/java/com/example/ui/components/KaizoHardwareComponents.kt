package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AudioSourceMode
import com.example.model.MeterTelemetry
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.IceCyan
import com.example.ui.theme.KaizoAbyss
import com.example.ui.theme.KaizoBezel
import com.example.ui.theme.KaizoBezelBright
import com.example.ui.theme.KaizoChassis
import com.example.ui.theme.KaizoPanel
import com.example.ui.theme.KaizoPanelElevated
import com.example.ui.theme.KaizoRecess
import com.example.ui.theme.MeterAmber
import com.example.ui.theme.MeterGreen
import com.example.ui.theme.MeterRed
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonBlueDim
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun KaizoRackPanel(
    title: String? = null,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailingHeader: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(KaizoPanelElevated, KaizoPanel)
                )
            )
            .border(1.dp, KaizoBezel, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        if (title != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(NeonBlue)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = title.uppercase(),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (trailingHeader != null) {
                    trailingHeader()
                }
            }
        }
        content()
    }
}

@Composable
fun KaizoHeaderBar(
    sourceMode: AudioSourceMode,
    telemetry: MeterTelemetry,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(KaizoChassis, KaizoPanel, KaizoChassis)
                )
            )
            .border(width = 1.dp, color = KaizoBezel)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "KAIZO",
                    style = MaterialTheme.typography.titleLarge,
                    color = NeonBlue,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "AUDIO VISUAL METER MIXER",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(3.dp))
            val isDspActive = sourceMode != AudioSourceMode.YOUTUBE
            val badgeColor = if (isDspActive) NeonBlue else MeterAmber
            val badgeText = when (sourceMode) {
                AudioSourceMode.LOCAL_FILE -> "LOCAL PCM • DSP ACTIVE (${telemetry.sampleRateHz / 1000}kHz)"
                AudioSourceMode.INTERNAL_SYNTH -> "STUDIO SYNTH • DSP ACTIVE (${telemetry.sampleRateHz / 1000}kHz)"
                AudioSourceMode.YOUTUBE -> "YOUTUBE IFRAME • DIRECT OUTPUT (NO LOCAL DSP)"
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (telemetry.isSignalActive || sourceMode == AudioSourceMode.YOUTUBE) badgeColor else TextMuted)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Compact Stereo LED Strip in Header
        Column(
            modifier = Modifier
                .width(104.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(KaizoRecess)
                .border(1.dp, KaizoBezel, RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            MiniLedRow(label = "L", db = if (sourceMode == AudioSourceMode.YOUTUBE) -60f else telemetry.vuLeftDb)
            MiniLedRow(label = "R", db = if (sourceMode == AudioSourceMode.YOUTUBE) -60f else telemetry.vuRightDb)
        }
    }
}

@Composable
private fun MiniLedRow(label: String, db: Float) {
    val norm = ((db + 60f) / 63f).coerceIn(0f, 1f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            fontSize = 9.sp,
            modifier = Modifier.width(11.dp)
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
        ) {
            val segments = 12
            val gap = 2.dp.toPx()
            val segW = (size.width - gap * (segments - 1)) / segments
            val activeCount = (norm * segments).roundToInt()
            for (i in 0 until segments) {
                val active = i < activeCount
                val baseColor = when {
                    i >= 10 -> MeterRed
                    i >= 8 -> MeterAmber
                    else -> NeonBlue
                }
                drawRoundRect(
                    color = if (active) baseColor else baseColor.copy(alpha = 0.14f),
                    topLeft = Offset(i * (segW + gap), 0f),
                    size = Size(segW, size.height),
                    cornerRadius = CornerRadius(1.5f, 1.5f)
                )
            }
        }
    }
}

@Composable
fun HardwareSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.testTag(testTag),
        colors = SwitchDefaults.colors(
            checkedThumbColor = KaizoAbyss,
            checkedTrackColor = NeonBlue,
            uncheckedThumbColor = TextSecondary,
            uncheckedTrackColor = KaizoRecess,
            uncheckedBorderColor = KaizoBezelBright
        )
    )
}

@Composable
fun HardwareSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValueChange: (Float) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    accentColor: Color = NeonBlue
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(KaizoRecess)
                    .border(1.dp, KaizoBezel, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor
                )
            }
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
            colors = SliderDefaults.colors(
                thumbColor = IceCyan,
                activeTrackColor = accentColor,
                inactiveTrackColor = KaizoRecess
            )
        )
    }
}

/**
 * Tactile vertical hardware fader with recessed track, neon-blue level fill, and machined cap.
 */
@Composable
fun VerticalHardwareFader(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    height: Dp = 176.dp,
    accentColor: Color = NeonBlue,
    muted: Boolean = false
) {
    var heightPx by remember { mutableFloatStateOf(1f) }
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
    val normalized = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val activeColor by animateColorAsState(
        targetValue = if (muted) TextMuted else accentColor,
        label = "faderAccent"
    )

    Box(
        modifier = modifier
            .width(48.dp)
            .height(height)
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .onSizeChanged { heightPx = it.height.toFloat().coerceAtLeast(1f) }
            .pointerInput(valueRange) {
                detectTapGestures { offset ->
                    val frac = 1f - (offset.y / heightPx).coerceIn(0f, 1f)
                    onValueChange(valueRange.start + frac * span)
                }
            }
            .pointerInput(valueRange) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val frac = 1f - (change.position.y / heightPx).coerceIn(0f, 1f)
                    onValueChange(valueRange.start + frac * span)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .width(36.dp)
                .fillMaxHeight()
        ) {
            val centerX = size.width / 2f
            val padY = 14.dp.toPx()
            val trackTop = padY
            val trackBottom = size.height - padY
            val trackHeight = (trackBottom - trackTop).coerceAtLeast(1f)

            // Calibration ticks on left & right
            for (t in 0..6) {
                val ty = trackTop + (t / 6f) * trackHeight
                val isCenter = t == 1 || t == 3
                val tickLen = if (isCenter) 6.dp.toPx() else 4.dp.toPx()
                drawLine(
                    color = if (t == 0) MeterAmber.copy(alpha = 0.6f) else KaizoBezelBright,
                    start = Offset(2f, ty),
                    end = Offset(2f + tickLen, ty),
                    strokeWidth = 1.2.dp.toPx()
                )
                drawLine(
                    color = if (t == 0) MeterAmber.copy(alpha = 0.6f) else KaizoBezelBright,
                    start = Offset(size.width - 2f - tickLen, ty),
                    end = Offset(size.width - 2f, ty),
                    strokeWidth = 1.2.dp.toPx()
                )
            }

            // Recessed groove
            val grooveW = 6.dp.toPx()
            drawRoundRect(
                color = KaizoRecess,
                topLeft = Offset(centerX - grooveW / 2f, trackTop),
                size = Size(grooveW, trackHeight),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )

            // Active neon glow fill
            val thumbY = trackBottom - normalized * trackHeight
            drawRoundRect(
                color = activeColor.copy(alpha = 0.85f),
                topLeft = Offset(centerX - grooveW / 2f + 1.dp.toPx(), thumbY),
                size = Size(grooveW - 2.dp.toPx(), (trackBottom - thumbY).coerceAtLeast(0f)),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )

            // Machined fader cap
            val capW = 28.dp.toPx()
            val capH = 18.dp.toPx()
            val capTop = (thumbY - capH / 2f).coerceIn(0f, size.height - capH)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF2B3D57), Color(0xFF152030), Color(0xFF23344C))
                ),
                topLeft = Offset(centerX - capW / 2f, capTop),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            // Cap border
            drawRoundRect(
                color = activeColor.copy(alpha = 0.65f),
                topLeft = Offset(centerX - capW / 2f, capTop),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
            )
            // Center illuminated indicator line
            drawLine(
                color = if (muted) TextMuted else IceCyan,
                start = Offset(centerX - capW / 2f + 4.dp.toPx(), capTop + capH / 2f),
                end = Offset(centerX + capW / 2f - 4.dp.toPx(), capTop + capH / 2f),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}

@Composable
fun LedToggleButton(
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (active) activeColor.copy(alpha = 0.22f) else KaizoRecess,
        label = "ledBg"
    )
    val border by animateColorAsState(
        targetValue = if (active) activeColor else KaizoBezel,
        label = "ledBorder"
    )
    val textCol by animateColorAsState(
        targetValue = if (active) activeColor else TextSecondary,
        label = "ledText"
    )
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = textCol,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun PresetChipButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val bg by animateColorAsState(
        targetValue = if (selected) NeonBlueDim else KaizoRecess,
        label = "presetBg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) NeonBlue else KaizoBezel,
        label = "presetBorder"
    )
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) IceCyan else TextSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

fun formatDurationMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}

fun formatSeconds(secFloat: Float): String {
    val totalSec = secFloat.toInt().coerceAtLeast(0)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return "%d:%02d".format(mins, secs)
}
