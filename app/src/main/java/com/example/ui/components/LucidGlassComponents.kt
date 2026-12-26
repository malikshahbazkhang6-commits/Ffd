package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LucidTheme
import com.example.ui.theme.OutfitFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LiquidAuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LucidTheme.palette
    val transition = rememberInfiniteTransition(label = "aurora_drift")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "aurora_phase",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        palette.backgroundDeep,
                        palette.backgroundMid,
                        palette.backgroundDeep,
                    )
                )
            )
            .drawBehind {
                val w = size.width
                val h = size.height

                // Primary drifting liquid orb (top-left to center)
                val orb1Center = Offset(
                    x = w * (0.22f + 0.14f * sin(phase)),
                    y = h * (0.14f + 0.06f * cos(phase * 0.9f)),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.auroraPrimary.copy(alpha = if (palette.isDark) 0.30f else 0.24f),
                            palette.auroraPrimary.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                        center = orb1Center,
                        radius = w * 0.85f,
                    ),
                    radius = w * 0.85f,
                    center = orb1Center,
                )

                // Secondary drifting orb (bottom-right)
                val orb2Center = Offset(
                    x = w * (0.82f + 0.12f * cos(phase * 0.8f)),
                    y = h * (0.48f + 0.10f * sin(phase)),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.auroraSecondary.copy(alpha = if (palette.isDark) 0.28f else 0.20f),
                            palette.auroraSecondary.copy(alpha = 0.04f),
                            Color.Transparent,
                        ),
                        center = orb2Center,
                        radius = w * 0.92f,
                    ),
                    radius = w * 0.92f,
                    center = orb2Center,
                )

                // Tertiary soft orb (bottom-left)
                val orb3Center = Offset(
                    x = w * (0.18f + 0.16f * cos(phase + 1.2f)),
                    y = h * (0.86f + 0.05f * sin(phase * 1.1f)),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.auroraTertiary.copy(alpha = if (palette.isDark) 0.26f else 0.22f),
                            palette.auroraTertiary.copy(alpha = 0.04f),
                            Color.Transparent,
                        ),
                        center = orb3Center,
                        radius = w * 0.78f,
                    ),
                    radius = w * 0.78f,
                    center = orb3Center,
                )

                // Subtle flowing liquid silk ribbons
                val ribbonPath = Path().apply {
                    moveTo(0f, h * 0.22f)
                    cubicTo(
                        w * 0.30f, h * (0.12f + 0.05f * sin(phase)),
                        w * 0.65f, h * (0.34f + 0.05f * cos(phase)),
                        w, h * 0.18f,
                    )
                }
                drawPath(
                    path = ribbonPath,
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            palette.auroraPrimary.copy(alpha = if (palette.isDark) 0.22f else 0.18f),
                            palette.auroraSecondary.copy(alpha = if (palette.isDark) 0.18f else 0.14f),
                            Color.Transparent,
                        )
                    ),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )
            },
        content = content,
    )
}

@Composable
fun LucidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    contentPadding: Dp = 16.dp,
    borderWidth: Dp = 1.25.dp,
    accentGlow: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LucidTheme.palette
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (accentGlow != null) {
        Brush.linearGradient(
            colors = listOf(
                accentGlow.copy(alpha = 0.90f),
                palette.glassBorderMid,
                palette.glassBorderEnd.copy(alpha = 0.65f),
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                palette.glassBorderStart,
                palette.glassBorderMid,
                palette.glassBorderEnd,
            )
        )
    }

    val clickableMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(color = palette.accentPrimary.copy(alpha = 0.25f)),
            onClick = onClick,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        palette.glassFillTop,
                        palette.glassFillBottom,
                    )
                )
            )
            .border(width = borderWidth, brush = borderBrush, shape = shape)
            .drawBehind {
                // Top liquid specular glass reflection sheen
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            palette.glassSpecular.copy(alpha = if (palette.isDark) 0.14f else 0.45f),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = size.height * 0.34f,
                    ),
                    cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
                    size = Size(size.width, size.height * 0.36f),
                )
            }
            .then(clickableMod)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun LucidWaveformLogo(
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
) {
    val palette = LucidTheme.palette
    val infinite = rememberInfiniteTransition(label = "logo_wave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 2200 else 5000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "logo_phase",
    )

    Box(
        modifier = modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        palette.accentPrimary.copy(alpha = 0.22f),
                        palette.glassFillBottom,
                    )
                )
            )
            .border(
                width = 1.4.dp,
                brush = Brush.linearGradient(
                    listOf(palette.accentPrimary, palette.accentSecondary)
                ),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(30.dp)) {
            val midY = size.height / 2f
            val amps = floatArrayOf(0.22f, 0.45f, 0.85f, 0.55f, 0.96f, 0.42f, 0.25f)
            val step = size.width / (amps.size - 1)
            val path = Path()
            amps.forEachIndexed { idx, baseAmp ->
                val x = idx * step
                val wave = if (isActive) 0.72f + 0.28f * sin(phase + idx * 1.1f) else 0.7f
                val signed = if (idx % 2 == 0) 1f else -1f
                val y = midY + signed * baseAmp * wave * (size.height * 0.40f)
                if (idx == 0) path.moveTo(x, midY) else path.lineTo(x, y)
            }
            path.lineTo(size.width, midY)
            drawPath(
                path = path,
                brush = Brush.horizontalGradient(
                    listOf(palette.accentPrimary, palette.accentTertiary, palette.accentSecondary)
                ),
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
fun LucidStatusPill(
    label: String,
    isConnected: Boolean,
    isWarning: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val palette = LucidTheme.palette
    val dotColor = when {
        isConnected -> palette.statusGood
        isWarning -> palette.statusWarn
        else -> palette.textMuted
    }
    val pulse by rememberInfiniteTransition(label = "status_pulse").animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "status_alpha",
    )

    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(palette.glassFillTop, palette.glassFillBottom)
                )
            )
            .border(
                width = 1.1.dp,
                color = dotColor.copy(alpha = if (isConnected) 0.70f else 0.45f),
                shape = shape,
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = dotColor.copy(alpha = 0.25f)),
                        onClick = onClick,
                    )
                } else Modifier
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(dotColor.copy(alpha = if (isConnected) pulse else 0.85f)),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun LucidBatteryRing(
    percentage: Int?,
    label: String,
    badge: String,
    ringSize: Dp = 74.dp,
    accentOverride: Color? = null,
    isCharging: Boolean = false,
    isOff: Boolean = false,
    badgeIcon: ImageVector? = null,
    badgePainter: Painter? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    val effectivePct = if (isOff) null else percentage
    val targetSweep = if (effectivePct != null) (effectivePct.coerceIn(0, 100) / 100f) * 360f else 0f
    val animatedSweep by animateFloatAsState(
        targetValue = targetSweep,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
        label = "battery_sweep",
    )

    val ringColor = when {
        isOff -> palette.textMuted.copy(alpha = 0.42f)
        effectivePct == null -> (accentOverride ?: palette.accentPrimary).copy(alpha = 0.85f)
        accentOverride != null -> accentOverride
        effectivePct <= 20 -> palette.statusAlert
        effectivePct <= 40 -> palette.statusWarn
        else -> palette.statusGood
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(ringSize),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 6.5.dp.toPx()
                val inset = strokeWidth / 2f + 2.dp.toPx()
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)

                drawArc(
                    color = if (!isOff && effectivePct == null) ringColor.copy(alpha = 0.25f) else palette.ringTrack,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )

                if (animatedSweep > 1f) {
                    drawArc(
                        color = ringColor.copy(alpha = 0.25f),
                        startAngle = -90f,
                        sweepAngle = animatedSweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth + 5.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(ringColor, palette.accentPrimary, ringColor)
                        ),
                        startAngle = -90f,
                        sweepAngle = animatedSweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                } else if (!isOff && effectivePct == null) {
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = when {
                        effectivePct != null -> "$effectivePct%"
                        isOff -> "OFF"
                        else -> "ON"
                    },
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = when {
                        effectivePct != null && ringSize >= 72.dp -> 18.sp
                        effectivePct != null -> 15.sp
                        else -> 13.5.sp
                    },
                    color = when {
                        effectivePct != null -> palette.textPrimary
                        isOff -> palette.textMuted
                        else -> (accentOverride ?: palette.accentPrimary)
                    },
                    maxLines = 1,
                )
                if (isCharging && !isOff) {
                    Text(
                        text = "⚡",
                        fontSize = 10.sp,
                        color = palette.statusWarn,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (isOff) palette.textMuted else palette.textSecondary,
            maxLines = 1,
        )
        if (badge.isNotEmpty() || badgeIcon != null || badgePainter != null) {
            Spacer(modifier = Modifier.height(2.dp))
            val badgeAccent = if (isOff) palette.textMuted else (accentOverride ?: palette.accentPrimary)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(badgeAccent.copy(alpha = 0.18f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (badgePainter != null) {
                    Icon(
                        painter = badgePainter,
                        contentDescription = null,
                        tint = badgeAccent,
                        modifier = Modifier.size(13.dp),
                    )
                } else if (badgeIcon != null) {
                    Icon(
                        imageVector = badgeIcon,
                        contentDescription = null,
                        tint = badgeAccent,
                        modifier = Modifier.size(12.dp),
                    )
                }
                if (badge.isNotEmpty()) {
                    Text(
                        text = badge,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeAccent,
                    )
                }
            }
        }
    }
}

@Composable
fun LucidSignalBars(
    rssi: Int?,
    modifier: Modifier = Modifier,
    barCount: Int = 8,
    height: Dp = 36.dp,
) {
    val palette = LucidTheme.palette
    val level = when {
        rssi == null -> 0
        rssi >= -55 -> barCount
        rssi >= -62 -> (barCount * 0.85f).toInt()
        rssi >= -70 -> (barCount * 0.68f).toInt()
        rssi >= -78 -> (barCount * 0.50f).toInt()
        rssi >= -86 -> (barCount * 0.30f).toInt()
        else -> 1
    }
    val activeColor = when {
        rssi == null -> palette.textMuted
        rssi >= -65 -> palette.statusGood
        rssi >= -80 -> palette.statusWarn
        else -> palette.statusAlert
    }

    Canvas(modifier = modifier.height(height).fillMaxWidth()) {
        val spacing = 5.dp.toPx()
        val barWidth = ((size.width - spacing * (barCount - 1)) / barCount).coerceAtLeast(3.dp.toPx())
        for (i in 0 until barCount) {
            val fraction = (i + 1).toFloat() / barCount.toFloat()
            val barH = size.height * (0.24f + 0.76f * fraction)
            val x = i * (barWidth + spacing)
            val y = size.height - barH
            val isLit = i < level
            drawRoundRect(
                color = if (isLit) activeColor else palette.ringTrack,
                topLeft = Offset(x, y),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
            if (isLit) {
                drawRoundRect(
                    color = palette.glassSpecular.copy(alpha = 0.28f),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barH * 0.35f),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
            }
        }
    }
}

@Composable
fun LucidProximityPulse(
    hasSignal: Boolean,
    proximityColor: Color,
    modifier: Modifier = Modifier,
) {
    val pulse by rememberInfiniteTransition(label = "prox_pulse").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "prox_wave",
    )

    Canvas(modifier = modifier.size(56.dp)) {
        val c = center
        val maxR = size.minDimension / 2f
        // Static concentric rings
        listOf(0.95f, 0.68f, 0.42f).forEach { f ->
            drawCircle(
                color = proximityColor.copy(alpha = if (hasSignal) 0.30f else 0.16f),
                radius = maxR * f,
                center = c,
                style = Stroke(width = 1.4.dp.toPx()),
            )
        }
        // Expanding ping wave
        if (hasSignal) {
            drawCircle(
                color = proximityColor.copy(alpha = (1f - pulse) * 0.55f),
                radius = maxR * (0.20f + 0.78f * pulse),
                center = c,
                style = Stroke(width = 2.dp.toPx()),
            )
        }
        drawCircle(
            color = if (hasSignal) proximityColor else proximityColor.copy(alpha = 0.45f),
            radius = 5.5.dp.toPx(),
            center = c,
        )
    }
}

@Composable
fun LucidVolumeSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
) {
    val palette = LucidTheme.palette
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        modifier = modifier,
        colors = SliderDefaults.colors(
            thumbColor = accentColor,
            activeTrackColor = accentColor,
            inactiveTrackColor = palette.ringTrack,
        ),
    )
}

@Composable
fun LucidSectionHeader(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LucidTheme.palette
    val iconTint = accentColor ?: palette.accentPrimary
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailing != null) trailing()
    }
}

@Composable
fun LucidSectionHeader(
    painter: Painter,
    title: String,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LucidTheme.palette
    val iconTint = accentColor ?: palette.accentPrimary
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painter,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailing != null) trailing()
    }
}
