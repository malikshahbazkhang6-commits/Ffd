package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AudioChannel
import com.example.data.AudioFlowUiState
import com.example.data.PubgTestCue
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LucidTheme
import com.example.ui.theme.OutfitFamily

/**
 * Full 3D Liquid Glass "Stereo Reverse Audio" section containing:
 * 1. Reverse Audio ON/OFF switch
 * 2. Normal Audio vs Reverse L <-> R mode selector
 * 3. Live Left <-> Right channel crossover diagram
 * 4. Bluetooth earbuds connection status pill
 * 5. Real Left & Right audio channel testing (with Source -> Output readout)
 * 6. PUBG gaming spatial audio test (Footsteps, Gunshot, Vehicle sweep, Grenade)
 * 7. Honest Android OS capability notice + one-tap Accessibility Audio Settings button
 */
@Composable
fun StereoReverseAudioSection(
    state: AudioFlowUiState,
    onToggleReverse: (Boolean) -> Unit,
    onPlayChannelTest: (AudioChannel) -> Unit,
    onStopPlayback: () -> Unit,
    onTogglePubgTest: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    val t = state.telemetry
    val isReversed = state.preferences.stereoReverseEnabled
    val modeColor by animateColorAsState(
        targetValue = if (isReversed) palette.accentSecondary else palette.accentPrimary,
        animationSpec = tween(280),
        label = "reverse_mode_color",
    )
    val swapRotation by animateFloatAsState(
        targetValue = if (isReversed) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 240f),
        label = "swap_icon_rotation",
    )
    val pulse by rememberInfiniteTransition(label = "stereo_pulse").animateFloat(
        initialValue = 0.5f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "stereo_pulse_alpha",
    )

    LucidGlassCard(
        modifier = modifier.fillMaxWidth(),
        accentGlow = if (isReversed) palette.accentSecondary else null,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Header + Reverse Audio ON/OFF Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(modeColor.copy(alpha = 0.20f))
                        .border(1.dp, modeColor.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        tint = modeColor,
                        modifier = Modifier
                            .size(21.dp)
                            .rotate(swapRotation),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Stereo Reverse Audio",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (isReversed) "L ↔ R Reversed (In-App Engine)" else "Normal Stereo (L → L, R → R)",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = modeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Switch(
                    checked = isReversed,
                    onCheckedChange = onToggleReverse,
                    modifier = Modifier.testTag("stereo_reverse_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF06101B),
                        checkedTrackColor = palette.accentSecondary,
                        uncheckedThumbColor = palette.textSecondary,
                        uncheckedTrackColor = palette.ringTrack,
                    ),
                )
            }

            // Bluetooth Earbuds Live Connection Status Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.backgroundDeep.copy(alpha = if (palette.isDark) 0.52f else 0.60f))
                    .border(
                        width = 1.dp,
                        color = (if (t.isConnected) palette.statusGood else palette.textMuted).copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (t.isConnected) Icons.Rounded.Bluetooth else Icons.Rounded.BluetoothDisabled,
                    contentDescription = null,
                    tint = if (t.isConnected) palette.statusGood else palette.textMuted,
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = t.deviceName ?: "No Earbuds Connected",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            t.isConnected && t.codecName != null -> "Bluetooth Ready • ${t.codecName} • ${t.frequencyText}"
                            t.isConnected -> "Bluetooth Connected • Stereo output ready"
                            t.isBtEnabled -> "Bluetooth ON • Connect earbuds to test"
                            else -> "Bluetooth OFF • Plays on device speaker"
                        },
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.8.sp,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(
                            (if (t.isConnected) palette.statusGood else palette.textMuted)
                                .copy(alpha = if (t.isConnected) pulse else 0.7f)
                        ),
                )
            }

            // Mode Selector: Normal Audio vs Reverse Left/Right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ModePillButton(
                    title = "Normal Audio",
                    subtitle = "L → L  |  R → R",
                    selected = !isReversed,
                    accent = palette.accentPrimary,
                    onClick = { onToggleReverse(false) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mode_normal_audio_button"),
                )
                ModePillButton(
                    title = "Reverse L ↔ R",
                    subtitle = "L → R  |  R → L",
                    selected = isReversed,
                    accent = palette.accentSecondary,
                    onClick = { onToggleReverse(true) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mode_reverse_audio_button"),
                )
            }

            // Animated L <-> R Signal Routing Visualizer
            ChannelCrossoverVisualizer(
                isReversed = isReversed,
                activeOutput = state.lastActualOutputChannel,
                leftColor = palette.leftChannelColor,
                rightColor = palette.rightChannelColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.backgroundDeep.copy(alpha = if (palette.isDark) 0.58f else 0.52f))
                    .border(1.dp, modeColor.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )

            // Left & Right Channel Audio Testing (Real PCM Output)
            Text(
                text = "Left & Right Audio Test",
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val testItems = listOf(
                    Triple(AudioChannel.LEFT, R.drawable.ic_earbud_left, palette.leftChannelColor),
                    Triple(AudioChannel.BOTH, R.drawable.ic_earbuds_pro, palette.statusGood),
                    Triple(AudioChannel.RIGHT, R.drawable.ic_earbud_right, palette.rightChannelColor),
                )
                testItems.forEach { (ch, iconRes, accent) ->
                    val isThisPlaying = state.isPlayingTestTone && state.activeTestChannel == ch
                    val mapped = if (!isReversed) ch else when (ch) {
                        AudioChannel.LEFT -> AudioChannel.RIGHT
                        AudioChannel.RIGHT -> AudioChannel.LEFT
                        AudioChannel.BOTH -> AudioChannel.BOTH
                    }
                    val subLabel = if (ch == AudioChannel.BOTH) "Both" else "${ch.shortLabel} → ${mapped.shortLabel}"
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isThisPlaying) accent.copy(alpha = 0.30f) else accent.copy(alpha = 0.14f))
                            .border(
                                width = if (isThisPlaying) 1.5.dp else 1.dp,
                                color = accent.copy(alpha = if (isThisPlaying) 0.95f else 0.48f),
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable {
                                if (isThisPlaying) onStopPlayback() else onPlayChannelTest(ch)
                            }
                            .testTag("reverse_test_${ch.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = "Test ${ch.label}",
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isThisPlaying) "Stop" else subLabel,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }

            // PUBG Gaming Spatial Audio Test
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                palette.statusWarn.copy(alpha = if (state.isPlayingPubgTest) 0.22f else 0.11f),
                                palette.backgroundDeep.copy(alpha = if (palette.isDark) 0.50f else 0.58f),
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = (if (state.isPlayingPubgTest) palette.statusWarn else palette.glassBorderMid),
                        shape = RoundedCornerShape(16.dp),
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = null,
                            tint = palette.statusWarn,
                            modifier = Modifier.size(19.dp),
                        )
                        Text(
                            text = "PUBG Gaming Audio Test",
                            style = MaterialTheme.typography.titleMedium,
                            fontSize = 14.5.sp,
                            color = palette.textPrimary,
                        )
                    }
                    Text(
                        text = if (isReversed) "SWAP ON" else "NORMAL",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isReversed) palette.accentSecondary else palette.statusGood,
                    )
                }

                // 4 spatial cues chip row showing live cue progress + actual L/R ear mapping
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    PubgTestCue.entries.forEach { cue ->
                        val active = state.isPlayingPubgTest && state.activePubgCue == cue
                        val physicalSide = when {
                            cue == PubgTestCue.VEHICLE_SWEEP && isReversed -> "R→L"
                            cue == PubgTestCue.VEHICLE_SWEEP -> "L→R"
                            cue.sourceChannel == AudioChannel.LEFT && isReversed -> "R Ear"
                            cue.sourceChannel == AudioChannel.LEFT -> "L Ear"
                            cue.sourceChannel == AudioChannel.RIGHT && isReversed -> "L Ear"
                            else -> "R Ear"
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (active) palette.statusWarn.copy(alpha = 0.28f)
                                    else palette.backgroundDeep.copy(alpha = 0.45f)
                                )
                                .border(
                                    width = if (active) 1.2.dp else 0.7.dp,
                                    color = if (active) palette.statusWarn else palette.glassBorderMid,
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .padding(horizontal = 3.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = cue.title.substringBefore(" "),
                                fontSize = 9.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) palette.textPrimary else palette.textSecondary,
                                maxLines = 1,
                            )
                            Text(
                                text = physicalSide,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 8.5.sp,
                                color = if (active) palette.statusWarn else modeColor,
                                maxLines = 1,
                            )
                        }
                    }
                }

                Button(
                    onClick = onTogglePubgTest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pubg_audio_test_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isPlayingPubgTest) palette.statusAlert else palette.statusWarn,
                        contentColor = Color(0xFF120C03),
                    ),
                ) {
                    Icon(
                        imageVector = if (state.isPlayingPubgTest) Icons.Rounded.StopCircle else Icons.Rounded.SportsEsports,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (state.isPlayingPubgTest) "Stop PUBG Spatial Test" else "Start PUBG Spatial Audio Test",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Honest Android Platform Capability Notice + System Accessibility shortcut
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.backgroundDeep.copy(alpha = if (palette.isDark) 0.44f else 0.50f))
                    .border(0.9.dp, palette.glassBorderMid, RoundedCornerShape(14.dp))
                    .padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Real L ↔ R stereo reversal is active for all Audio Flow sounds, channel tests, and the PUBG cue test via direct PCM sample swapping. Android OS blocks third-party apps from modifying another app's live audio (like PUBG Mobile) system-wide.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    )
                }
                OutlinedButton(
                    onClick = onOpenAccessibilitySettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_accessibility_audio_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "System Audio Balance (Accessibility)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ModePillButton(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    Column(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accent.copy(alpha = 0.24f) else palette.glassFillBottom)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else palette.glassBorderMid,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = title,
            fontFamily = OutfitFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.5.sp,
            color = if (selected) palette.textPrimary else palette.textSecondary,
            maxLines = 1,
        )
        Text(
            text = subtitle,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.5.sp,
            color = if (selected) accent else palette.textMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun ChannelCrossoverVisualizer(
    isReversed: Boolean,
    activeOutput: AudioChannel?,
    leftColor: Color,
    rightColor: Color,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    val crossProgress by animateFloatAsState(
        targetValue = if (isReversed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 200f),
        label = "crossover_progress",
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ChannelTag("SRC L", leftColor, active = activeOutput != null)
            ChannelTag("SRC R", rightColor, active = activeOutput != null)
        }
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .padding(horizontal = 8.dp),
        ) {
            val w = size.width
            val h = size.height
            val yTop = h * 0.22f
            val yBot = h * 0.78f
            val targetLeftY = yTop + (yBot - yTop) * crossProgress
            val targetRightY = yBot - (yBot - yTop) * crossProgress
            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)

            val pathL = Path().apply {
                moveTo(0f, yTop)
                cubicTo(w * 0.42f, yTop, w * 0.58f, targetLeftY, w, targetLeftY)
            }
            val pathR = Path().apply {
                moveTo(0f, yBot)
                cubicTo(w * 0.42f, yBot, w * 0.58f, targetRightY, w, targetRightY)
            }

            drawPath(
                path = pathL,
                color = leftColor.copy(alpha = 0.85f),
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, pathEffect = if (activeOutput == null) dash else null),
            )
            drawPath(
                path = pathR,
                color = rightColor.copy(alpha = 0.85f),
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, pathEffect = if (activeOutput == null) dash else null),
            )
            drawCircle(color = leftColor, radius = 3.5.dp.toPx(), center = Offset(w, targetLeftY))
            drawCircle(color = rightColor, radius = 3.5.dp.toPx(), center = Offset(w, targetRightY))
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.End,
        ) {
            val outLActive = activeOutput == AudioChannel.LEFT || activeOutput == AudioChannel.BOTH
            val outRActive = activeOutput == AudioChannel.RIGHT || activeOutput == AudioChannel.BOTH
            ChannelTag("OUT L", if (isReversed) rightColor else leftColor, active = outLActive)
            ChannelTag("OUT R", if (isReversed) leftColor else rightColor, active = outRActive)
        }
    }
}

@Composable
private fun ChannelTag(
    label: String,
    color: Color,
    active: Boolean,
) {
    val palette = LucidTheme.palette
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = if (active) 0.28f else 0.14f))
            .border(0.8.dp, color.copy(alpha = if (active) 0.90f else 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 8.8.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) palette.textPrimary else color,
            maxLines = 1,
        )
    }
}
