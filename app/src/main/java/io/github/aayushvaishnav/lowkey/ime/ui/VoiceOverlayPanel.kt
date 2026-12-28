package io.github.aayushvaishnav.lowkey.ime.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aayushvaishnav.lowkey.asr.AsrModelDescriptor
import io.github.aayushvaishnav.lowkey.asr.VoiceSessionState
import io.github.aayushvaishnav.lowkey.asr.VoiceSessionStatus
import io.github.aayushvaishnav.lowkey.core.animation.VoiceVisualizerStyle
import io.github.aayushvaishnav.lowkey.core.theme.KeyboardThemeSpec
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun VoiceOverlayPanel(
    theme: KeyboardThemeSpec,
    visualizerStyle: VoiceVisualizerStyle,
    voiceState: VoiceSessionState,
    hasMicPermission: Boolean,
    downloadedModels: List<AsrModelDescriptor>,
    activeModel: AsrModelDescriptor?,
    vadAutoStop: Boolean,
    previewBeforeInsert: Boolean,
    onBackToKeyboard: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onOpenModelHub: () -> Unit,
    onSelectModel: (String) -> Unit,
    onToggleVad: () -> Unit,
    onStartListening: () -> Unit,
    onStopAndTranscribe: () -> Unit,
    onCancel: () -> Unit,
    onClear: () -> Unit,
    onInsertPreview: (String) -> Unit,
    panelHeightDp: Dp = 280.dp,
) {
    val bg = Color(theme.backgroundColor)
    val cardBg = Color(theme.modifierKeyColor)
    val fg = Color(theme.contentColorOn(theme.backgroundColor))
    val secondary = Color(theme.contentColorOn(theme.backgroundColor, theme.secondaryTextColor, minContrast = 3.5))
    val accent = Color(theme.accentColor)

    var modelMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(panelHeightDp)
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        // Voice Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBackToKeyboard),
                ) {
                    Icon(Icons.Rounded.Keyboard, contentDescription = "Back to keyboard", tint = fg)
                }
                Spacer(Modifier.width(6.dp))

                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .clickable {
                                if (downloadedModels.isEmpty()) onOpenModelHub() else modelMenuExpanded = true
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = activeModel?.displayName ?: "No Model",
                            color = fg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                    }

                    DropdownMenu(
                        expanded = modelMenuExpanded,
                        onDismissRequest = { modelMenuExpanded = false },
                    ) {
                        downloadedModels.forEach { model ->
                            DropdownMenuItem(
                                text = { Text("${model.displayName} (${model.mode.label})") },
                                onClick = {
                                    modelMenuExpanded = false
                                    onSelectModel(model.id)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Manage Models in Voice AI Hub...") },
                            onClick = {
                                modelMenuExpanded = false
                                onOpenModelHub()
                            },
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (vadAutoStop) accent.copy(alpha = 0.2f) else cardBg)
                        .clickable(onClick = onToggleVad)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (vadAutoStop) "VAD: Auto" else "VAD: Manual",
                        color = if (vadAutoStop) accent else secondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenModelHub),
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Voice Hub", tint = secondary, modifier = Modifier.size(19.dp))
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Body States
        when {
            !hasMicPermission -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardBg)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, tint = accent, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Microphone access needed", color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Audio is processed 100% locally on your device.",
                        color = secondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(accent)
                            .clickable(onClick = onRequestMicPermission)
                            .padding(horizontal = 18.dp, vertical = 9.dp),
                    ) {
                        Text("Allow Microphone", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            downloadedModels.isEmpty() || activeModel == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardBg)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("No local voice model installed", color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Download a local English AI voice model (starting at 29.9 MB) for 100% offline dictation.",
                        color = secondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(accent)
                            .clickable(onClick = onOpenModelHub)
                            .padding(horizontal = 18.dp, vertical = 9.dp),
                    ) {
                        Text("Open Voice AI Hub", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            else -> {
                // Live transcript area
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(cardBg.copy(alpha = 0.65f))
                        .padding(horizontal = 12.dp),
                ) {
                    val textToShow = when {
                        voiceState.errorMessage != null -> voiceState.errorMessage
                        voiceState.liveTranscript.isNotBlank() -> voiceState.liveTranscript
                        voiceState.status == VoiceSessionStatus.LOADING_MODEL -> "Loading ${activeModel.displayName}..."
                        voiceState.status == VoiceSessionStatus.TRANSCRIBING -> "Transcribing locally..."
                        voiceState.status == VoiceSessionStatus.LISTENING -> "Listening... speak naturally"
                        else -> "Tap the mic below to dictate offline"
                    }
                    Text(
                        text = textToShow,
                        color = if (voiceState.errorMessage != null) Color(0xFFFF6B6B) else fg,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }

                // Customizable 60fps Voice Visualizer
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clickable {
                            if (voiceState.status == VoiceSessionStatus.LISTENING) onStopAndTranscribe()
                            else if (voiceState.status == VoiceSessionStatus.IDLE || voiceState.status == VoiceSessionStatus.ERROR) onStartListening()
                        },
                ) {
                    VoiceVisualizerCanvas(
                        style = visualizerStyle,
                        amplitude = voiceState.amplitude,
                        isActive = voiceState.status == VoiceSessionStatus.LISTENING,
                        isSpeechDetected = voiceState.isSpeechDetected,
                        silenceProgress = voiceState.silenceProgress,
                        accentColor = accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(82.dp),
                    )
                    if (voiceState.status == VoiceSessionStatus.LISTENING) {
                        val sec = (voiceState.elapsedMs / 1000L).toInt()
                        Text(
                            text = String.format("%02d:%02d", sec / 60, sec % 60),
                            color = secondary,
                            fontSize = 11.sp,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }

                // Bottom Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VoiceActionChip(
                        label = "Cancel",
                        icon = Icons.Rounded.Close,
                        bg = cardBg,
                        fg = fg,
                        onClick = onCancel,
                    )

                    if (previewBeforeInsert && voiceState.status == VoiceSessionStatus.IDLE && voiceState.finalTranscript.isNotBlank()) {
                        VoiceActionChip(
                            label = "Insert Text",
                            icon = Icons.Rounded.Mic,
                            bg = accent,
                            fg = Color.Black,
                            onClick = { onInsertPreview(voiceState.finalTranscript) },
                        )
                    } else if (voiceState.status == VoiceSessionStatus.LISTENING) {
                        VoiceActionChip(
                            label = "Stop & Insert",
                            icon = Icons.Rounded.Stop,
                            bg = accent,
                            fg = Color.Black,
                            onClick = onStopAndTranscribe,
                        )
                    } else {
                        VoiceActionChip(
                            label = "Speak",
                            icon = Icons.Rounded.Mic,
                            bg = accent,
                            fg = Color.Black,
                            onClick = onStartListening,
                        )
                    }

                    VoiceActionChip(
                        label = "Clear",
                        icon = Icons.AutoMirrored.Rounded.Backspace,
                        bg = cardBg,
                        fg = fg,
                        onClick = onClear,
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    bg: Color,
    fg: Color,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

/**
 * Reusable 5-style voice visualizer used in BOTH VoiceOverlayPanel and Studio FX preview.
 */
@Composable
fun VoiceVisualizerCanvas(
    style: VoiceVisualizerStyle,
    amplitude: Float,
    isActive: Boolean,
    isSpeechDetected: Boolean,
    silenceProgress: Float,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "voice_vis")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )

    val amp = if (isActive) amplitude.coerceIn(0.08f, 1f) else 0.08f
    val activeAccent = if (isSpeechDetected) accentColor else accentColor.copy(alpha = 0.7f)

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f

        when (style) {
            VoiceVisualizerStyle.PULSE_ORB -> {
                val baseR = size.minDimension * 0.24f
                val pulseR = baseR + size.minDimension * 0.22f * amp
                drawCircle(color = activeAccent.copy(alpha = 0.16f), radius = pulseR * 1.35f, center = Offset(cx, cy))
                drawCircle(color = activeAccent.copy(alpha = 0.30f), radius = pulseR, center = Offset(cx, cy))
                drawCircle(color = activeAccent, radius = baseR, center = Offset(cx, cy))
                if (silenceProgress > 0.05f) {
                    drawArc(
                        color = Color.White.copy(alpha = 0.75f),
                        startAngle = -90f,
                        sweepAngle = 360f * (1f - silenceProgress),
                        useCenter = false,
                        topLeft = Offset(cx - baseR - 6f, cy - baseR - 6f),
                        size = Size((baseR + 6f) * 2f, (baseR + 6f) * 2f),
                        style = Stroke(width = 3f, cap = StrokeCap.Round),
                    )
                }
            }

            VoiceVisualizerStyle.LIQUID_WAVEFORM -> {
                val waveCount = 3
                for (w in 0 until waveCount) {
                    val path = Path()
                    val step = 6f
                    val waveAmp = size.height * 0.34f * amp * (1f - w * 0.22f)
                    val freq = 0.022f + w * 0.008f
                    var x = 16f
                    while (x <= size.width - 16f) {
                        val env = sin(((x - 16f) / (size.width - 32f)) * PI).toFloat()
                        val y = cy + sin(x * freq + phase * (w + 1)) * waveAmp * env
                        if (x == 16f) path.moveTo(x, y) else path.lineTo(x, y)
                        x += step
                    }
                    drawPath(
                        path = path,
                        color = activeAccent.copy(alpha = 0.9f - w * 0.25f),
                        style = Stroke(width = (4.5f - w).coerceAtLeast(2f), cap = StrokeCap.Round),
                    )
                }
            }

            VoiceVisualizerStyle.EQUALIZER_BARS -> {
                val barCount = 19
                val spacing = (size.width * 0.75f) / barCount
                val startX = (size.width - spacing * barCount) / 2f
                for (i in 0 until barCount) {
                    val distFromCenter = kotlin.math.abs(i - barCount / 2f) / (barCount / 2f)
                    val wave = (0.45f + 0.55f * sin(phase * 2f + i * 0.65f))
                    val barH = (size.height * 0.78f * amp * (1f - distFromCenter * 0.6f) * wave).coerceAtLeast(8f)
                    val x = startX + i * spacing
                    drawRoundRect(
                        color = activeAccent.copy(alpha = 0.55f + 0.45f * (1f - distFromCenter)),
                        topLeft = Offset(x, cy - barH / 2f),
                        size = Size((spacing * 0.55f).coerceAtLeast(4f), barH),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                }
            }

            VoiceVisualizerStyle.PARTICLE_RING -> {
                val dots = 24
                val ringR = size.minDimension * (0.28f + 0.16f * amp)
                for (i in 0 until dots) {
                    val angle = (2.0 * PI * i / dots) + phase * 0.5
                    val jitter = 1f + 0.22f * amp * sin(phase * 3f + i * 1.1f)
                    val px = cx + (cos(angle) * ringR * jitter).toFloat()
                    val py = cy + (sin(angle) * ringR * jitter).toFloat()
                    drawCircle(
                        color = activeAccent.copy(alpha = 0.45f + 0.55f * amp),
                        radius = 3.5f + 3f * amp,
                        center = Offset(px, py),
                    )
                }
            }

            VoiceVisualizerStyle.MINIMAL_LINE -> {
                val halfLen = size.width * (0.14f + 0.30f * amp)
                drawLine(
                    color = activeAccent,
                    start = Offset(cx - halfLen, cy),
                    end = Offset(cx + halfLen, cy),
                    strokeWidth = 5f + 5f * amp,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
