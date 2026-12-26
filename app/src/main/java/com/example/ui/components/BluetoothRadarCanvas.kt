package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LucidTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class RadarBlip(
    val id: String,
    val label: String,
    val distanceMeters: Float,
    val bearingDegrees: Float,
    val rssi: Int,
    val isPrimary: Boolean,
    val isCase: Boolean = false,
)

/**
 * Animated liquid-glass Bluetooth proximity sonar radar.
 * Distance rings scale dynamically up to maxRangeMeters.
 * Compass headingDegrees rotates the cardinal markings smoothly when device sensors are active.
 */
@Composable
fun BluetoothRadarCanvas(
    blips: List<RadarBlip>,
    isScanning: Boolean,
    headingDegrees: Float = 0f,
    maxRangeMeters: Float = 15f,
    compact: Boolean = false,
    showDistanceBadge: Boolean = true,
    primaryDistanceText: String? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    val sweepTransition = rememberInfiniteTransition(label = "radar_sweep")
    val sweepAngle by sweepTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isScanning) 3200 else 5800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sweep_angle",
    )
    val pingPulse by sweepTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ping_pulse",
    )

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val diameter = min(size.width, size.height)
            val radius = (diameter / 2f) * 0.90f
            val c = Offset(size.width / 2f, size.height / 2f)

            // Outer ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accentPrimary.copy(alpha = 0.18f),
                        palette.accentTertiary.copy(alpha = 0.08f),
                        Color.Transparent,
                    ),
                    center = c,
                    radius = radius * 1.15f,
                ),
                radius = radius * 1.15f,
                center = c,
            )

            // Radar disc fill
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accentPrimary.copy(alpha = if (palette.isDark) 0.14f else 0.10f),
                        palette.backgroundDeep.copy(alpha = if (palette.isDark) 0.72f else 0.25f),
                    ),
                    center = c,
                    radius = radius,
                ),
                radius = radius,
                center = c,
            )

            // Concentric meter rings
            val ringFractions = if (compact) listOf(0.35f, 0.67f, 1f) else listOf(0.25f, 0.50f, 0.75f, 1f)
            ringFractions.forEachIndexed { idx, frac ->
                val isOuter = idx == ringFractions.lastIndex
                drawCircle(
                    color = palette.accentPrimary.copy(alpha = if (isOuter) 0.78f else 0.28f),
                    radius = radius * frac,
                    center = c,
                    style = Stroke(width = if (isOuter) 2.dp.toPx() else 1.dp.toPx()),
                )
            }

            // Crosshair lines rotating with real device compass heading
            rotate(degrees = -headingDegrees, pivot = c) {
                val crossColor = palette.accentPrimary.copy(alpha = 0.24f)
                drawLine(
                    color = crossColor,
                    start = Offset(c.x - radius, c.y),
                    end = Offset(c.x + radius, c.y),
                    strokeWidth = 1.dp.toPx(),
                )
                drawLine(
                    color = crossColor,
                    start = Offset(c.x, c.y - radius),
                    end = Offset(c.x, c.y + radius),
                    strokeWidth = 1.dp.toPx(),
                )
                if (!compact) {
                    val diag = radius * 0.7071f
                    drawLine(
                        color = crossColor.copy(alpha = 0.15f),
                        start = Offset(c.x - diag, c.y - diag),
                        end = Offset(c.x + diag, c.y + diag),
                        strokeWidth = 1.dp.toPx(),
                    )
                    drawLine(
                        color = crossColor.copy(alpha = 0.15f),
                        start = Offset(c.x - diag, c.y + diag),
                        end = Offset(c.x + diag, c.y - diag),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            }

            // Rotating glowing sweep cone
            rotate(degrees = sweepAngle, pivot = c) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to Color.Transparent,
                        0.72f to Color.Transparent,
                        0.96f to palette.accentPrimary.copy(alpha = if (isScanning) 0.42f else 0.22f),
                        1f to palette.accentPrimary.copy(alpha = if (isScanning) 0.75f else 0.35f),
                        center = c,
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = true,
                    topLeft = Offset(c.x - radius, c.y - radius),
                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                )
                drawLine(
                    color = palette.accentPrimary.copy(alpha = 0.90f),
                    start = c,
                    end = Offset(c.x + radius, c.y),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Plot device blips
            blips.forEach { blip ->
                val normalizedDist = (blip.distanceMeters / maxRangeMeters).coerceIn(0.18f, 0.92f)
                val angleRad = (blip.bearingDegrees - headingDegrees - 90f) * (PI / 180.0)
                val bx = c.x + (radius * normalizedDist * cos(angleRad)).toFloat()
                val by = c.y + (radius * normalizedDist * sin(angleRad)).toFloat()
                val blipOffset = Offset(bx, by)
                val blipColor = when {
                    blip.isPrimary -> palette.accentPrimary
                    blip.isCase -> palette.statusGood
                    else -> palette.accentSecondary
                }

                // Dashed tether line from center phone to primary earbuds
                if (blip.isPrimary) {
                    drawLine(
                        color = palette.textPrimary.copy(alpha = 0.75f),
                        start = c,
                        end = blipOffset,
                        strokeWidth = 1.6.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                    )
                    // Expanding sonar ring around primary blip
                    drawCircle(
                        color = blipColor.copy(alpha = (1f - pingPulse) * 0.65f),
                        radius = (if (compact) 14.dp else 18.dp).toPx() * (0.6f + 1.1f * pingPulse),
                        center = blipOffset,
                        style = Stroke(width = 1.6.dp.toPx()),
                    )
                }

                val dotOuter = if (blip.isPrimary) (if (compact) 11.dp else 14.dp).toPx() else 7.dp.toPx()
                drawCircle(
                    color = blipColor.copy(alpha = 0.28f),
                    radius = dotOuter * 1.45f,
                    center = blipOffset,
                )
                drawCircle(
                    color = blipColor,
                    radius = dotOuter,
                    center = blipOffset,
                )
                drawCircle(
                    color = Color.White,
                    radius = dotOuter * 0.42f,
                    center = blipOffset,
                )
            }

            // Center Bluetooth Phone Node
            drawCircle(
                color = palette.accentTertiary.copy(alpha = 0.35f),
                radius = (if (compact) 15.dp else 20.dp).toPx(),
                center = c,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(palette.accentPrimary, palette.accentTertiary)
                ),
                radius = (if (compact) 11.dp else 14.dp).toPx(),
                center = c,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.9f),
                radius = (if (compact) 3.5.dp else 4.5.dp).toPx(),
                center = c,
            )
        }

        // Floating meter badge like the mockup
        if (showDistanceBadge && primaryDistanceText != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = if (compact) 4.dp else 14.dp, bottom = if (compact) 6.dp else 14.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.backgroundDeep.copy(alpha = 0.85f))
                    .border(
                        width = 1.dp,
                        color = palette.accentPrimary.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                    )
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Text(
                    text = primaryDistanceText,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 12.sp else 14.sp,
                    color = palette.textPrimary,
                )
            }
        }
    }
}
