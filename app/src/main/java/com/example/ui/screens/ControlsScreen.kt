package com.example.ui.screens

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AudioChannel
import com.example.data.AudioFlowUiState
import com.example.ui.components.LucidGlassCard
import com.example.ui.components.LucidSectionHeader
import com.example.ui.components.LucidVolumeSlider
import com.example.ui.components.StereoReverseAudioSection
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LucidTheme
import com.example.ui.theme.OutfitFamily
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun ControlsScreen(
    state: AudioFlowUiState,
    onLeftBalanceChange: (Float) -> Unit,
    onRightBalanceChange: (Float) -> Unit,
    onResetCenter: () -> Unit,
    onToggleLinkBalance: (Boolean) -> Unit,
    onMasterVolumeChange: (Float) -> Unit,
    onStepMasterVolume: (Int) -> Unit,
    onPlayTestTone: (Float, AudioChannel) -> Unit,
    onStopPlayback: () -> Unit,
    onToggleFindEarbuds: (AudioChannel) -> Unit,
    onToggleStereoReverse: (Boolean) -> Unit,
    onTogglePubgTest: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    val prefs = state.preferences
    val t = state.telemetry
    val testFreqs = listOf(250f, 500f, 1000f, 2000f, 4000f)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Audio & Hearing Lab",
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.textPrimary,
                )
                Text(
                    text = "Stereo balance, system volume & earbud codec monitor",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
            }
        }

        // New: Stereo Reverse Audio Section (Real PCM L <-> R channel swap + PUBG spatial test)
        item {
            StereoReverseAudioSection(
                state = state,
                onToggleReverse = onToggleStereoReverse,
                onPlayChannelTest = { ch -> onPlayTestTone(state.activeTestToneHz, ch) },
                onStopPlayback = onStopPlayback,
                onTogglePubgTest = onTogglePubgTest,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            )
        }

        // Master System Volume (real AudioManager STREAM_MUSIC)
        item {
            LucidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    LucidSectionHeader(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        title = "Master Media Volume",
                        trailing = {
                            Text(
                                text = "${state.masterVolumeStep} / ${state.masterVolumeMax}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                color = palette.accentPrimary,
                            )
                        },
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${(state.masterVolume * 100).roundToInt()}%",
                        fontFamily = OutfitFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                        color = palette.textPrimary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { onStepMasterVolume(-1) },
                            modifier = Modifier.testTag("master_vol_minus"),
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease master volume", tint = palette.textPrimary)
                        }
                        LucidVolumeSlider(
                            value = state.masterVolume,
                            onValueChange = onMasterVolumeChange,
                            accentColor = palette.accentPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { onStepMasterVolume(1) },
                            modifier = Modifier.testTag("master_vol_plus"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase master volume", tint = palette.accentPrimary)
                        }
                    }
                    Text(
                        text = "Synced directly with Android STREAM_MUSIC hardware volume.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted,
                        fontSize = 11.5.sp,
                    )
                }
            }
        }

        // Separate Left / Right Earbud Stereo Balance
        item {
            LucidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LucidSectionHeader(
                        icon = Icons.Rounded.Tune,
                        title = "Left / Right Balance",
                        accentColor = palette.accentSecondary,
                        trailing = {
                            IconButton(
                                onClick = { onToggleLinkBalance(!prefs.linkedBalance) },
                                modifier = Modifier.testTag("link_balance_button"),
                            ) {
                                Icon(
                                    imageVector = if (prefs.linkedBalance) Icons.Rounded.Link else Icons.Rounded.LinkOff,
                                    contentDescription = if (prefs.linkedBalance) "Unlink channels" else "Link channels",
                                    tint = if (prefs.linkedBalance) palette.accentPrimary else palette.textMuted,
                                )
                            }
                        },
                    )
                    ChannelBalanceRow(
                        label = "Left Earbud (L)",
                        value = prefs.leftBalance,
                        accent = palette.leftChannelColor,
                        onChange = onLeftBalanceChange,
                        testTagPrefix = "ctrl_left",
                    )
                    ChannelBalanceRow(
                        label = "Right Earbud (R)",
                        value = prefs.rightBalance,
                        accent = palette.rightChannelColor,
                        onChange = onRightBalanceChange,
                        testTagPrefix = "ctrl_right",
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onResetCenter,
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reset Center")
                        }
                        Button(
                            onClick = { onToggleFindEarbuds(AudioChannel.BOTH) },
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isFindingEarbuds) palette.statusAlert else palette.accentPrimary,
                                contentColor = Color(0xFF04101D),
                            ),
                        ) {
                            Icon(
                                imageVector = if (state.isFindingEarbuds) Icons.Rounded.StopCircle else Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (state.isFindingEarbuds) "Stop Ping" else "Find Buds", fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Android does not expose per-earbud hardware gain registers over standard A2DP. These sliders control stereo test-tone balance inside Audio Flow.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textMuted,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }

        // Hearing & Stereo Test Tone Generator
        item {
            LucidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LucidSectionHeader(
                        icon = Icons.Rounded.Hearing,
                        title = "Hearing & Channel Test",
                        accentColor = palette.statusGood,
                    )
                    OscilloscopeWave(
                        isPlaying = state.isPlayingTestTone || state.isFindingEarbuds,
                        accentLeft = palette.leftChannelColor,
                        accentRight = palette.rightChannelColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.backgroundDeep.copy(alpha = if (palette.isDark) 0.65f else 0.50f))
                            .border(1.dp, palette.glassBorderMid, RoundedCornerShape(14.dp)),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        testFreqs.forEach { hz ->
                            val label = if (hz >= 1000f) "${(hz / 1000f).toInt()}kHz" else "${hz.toInt()}Hz"
                            val selected = state.activeTestToneHz == hz
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) palette.accentPrimary.copy(alpha = 0.24f) else palette.glassFillBottom)
                                    .border(1.dp, if (selected) palette.accentPrimary else palette.glassBorderMid, RoundedCornerShape(12.dp))
                                    .clickable { onPlayTestTone(hz, state.activeTestChannel) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) palette.textPrimary else palette.textSecondary,
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AudioChannel.entries.forEach { ch ->
                            val accent = when (ch) {
                                AudioChannel.LEFT -> palette.leftChannelColor
                                AudioChannel.RIGHT -> palette.rightChannelColor
                                AudioChannel.BOTH -> palette.statusGood
                            }
                            Button(
                                onClick = {
                                    if (state.isPlayingTestTone && state.activeTestChannel == ch) onStopPlayback()
                                    else onPlayTestTone(state.activeTestToneHz, ch)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("test_tone_${ch.name.lowercase()}"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent.copy(alpha = 0.22f),
                                    contentColor = palette.textPrimary,
                                ),
                                contentPadding = PaddingValues(horizontal = 6.dp),
                            ) {
                                Text(
                                    text = "Test ${ch.shortLabel}",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Codec & Output Telemetry Card
        item {
            LucidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LucidSectionHeader(
                        icon = Icons.Rounded.GraphicEq,
                        title = "Codec & Audio Stream",
                    )
                    InfoTelemetryRow("Negotiated Codec", t.codecName ?: "Unavailable")
                    InfoTelemetryRow("Sample Rate", t.sampleRateHz?.let { "$it Hz" } ?: "--")
                    InfoTelemetryRow("Bit Depth", t.bitsPerSample?.let { "$it-bit" } ?: "--")
                    InfoTelemetryRow("Channel Mode", t.channelMode ?: "--")
                    InfoTelemetryRow("Radio Band", t.frequencyText)
                    Text(
                        text = t.codecNote,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted,
                        fontSize = 11.5.sp,
                    )
                }
            }
        }

        // Active Audio Outputs from AudioManager
        if (state.audioOutputs.isNotEmpty()) {
            item {
                LucidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LucidSectionHeader(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            title = "Audio Output Routes",
                            accentColor = palette.statusGood,
                        )
                        state.audioOutputs.take(5).forEach { out ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.backgroundDeep.copy(alpha = if (palette.isDark) 0.45f else 0.55f))
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = out.productName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (out.isBluetooth) palette.accentPrimary else palette.textPrimary,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = out.typeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                    )
                                }
                                Text(
                                    text = out.sampleRates.maxOrNull()?.let { "${it / 1000} kHz" } ?: "Auto",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    color = palette.textSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelBalanceRow(
    label: String,
    value: Float,
    accent: Color,
    onChange: (Float) -> Unit,
    testTagPrefix: String,
) {
    val palette = LucidTheme.palette
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = palette.textSecondary)
            Text(
                text = "${(value * 100).roundToInt()}%",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { onChange(value - 0.05f) },
                modifier = Modifier.testTag("${testTagPrefix}_minus"),
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label", tint = palette.textSecondary)
            }
            LucidVolumeSlider(
                value = value,
                onValueChange = onChange,
                accentColor = accent,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = { onChange(value + 0.05f) },
                modifier = Modifier.testTag("${testTagPrefix}_plus"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase $label", tint = accent)
            }
        }
    }
}

@Composable
private fun OscilloscopeWave(
    isPlaying: Boolean,
    accentLeft: Color,
    accentRight: Color,
    modifier: Modifier = Modifier,
) {
    val phase by rememberInfiniteTransition(label = "osc").animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 900 else 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "osc_phase",
    )

    Canvas(modifier = modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
        val midY = size.height / 2f
        val path = Path()
        val amp = size.height * (if (isPlaying) 0.40f else 0.14f)
        val steps = 80
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val x = t * size.width
            val envelope = sin(t * PI).toFloat()
            val y = midY + sin((t * 6f * PI + phase).toDouble()).toFloat() * amp * envelope
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            brush = Brush.horizontalGradient(listOf(accentLeft, accentRight, accentLeft)),
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}
