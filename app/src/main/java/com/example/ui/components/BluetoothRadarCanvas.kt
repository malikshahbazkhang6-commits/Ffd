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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LucidTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

data class RadarBlip(
    val id: String,
    val label: String,
    val distanceMeters: Float?,
    val bearingDegrees: Float,
    val rssi: Int?,
    val isPrimary: Boolean,
    val isCase: Boolean = false,
    val isOnline: Boolean = true,
)

/**
 * Phone-UP forward-facing liquid-glass Bluetooth proximity sonar radar.
 * - Top edge ("▲ UP") always represents the top edge of the user's phone!
 * - Shows a glowing forward vision cone from the phone's top edge.
 * - Plots ONLY the connected Bluetooth earbuds and its charging case using real compass-RSSI lock.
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
    directionHint: String? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    val sweepTransition = rememberInfiniteTransition(label = "radar_sweep")
    val sweepAngle by sweepTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isScanning) 3000 else 5600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sweep_angle",
    )
    val pingPulse by sweepTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ping_pulse",
    )

    BoxWithConstraints(modifier = modifier) {
        val boxW = constraints.maxWidth.toFloat()
        val boxH = constraints.maxHeight.toFloat()
        val diameter = min(boxW, boxH)
        val radius = (diameter / 2f) * 0.86f
        val cx = boxW / 2f
        val cy = boxH / 2f

        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = (min(size.width, size.height) / 2f) * 0.86f

            // Outer ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accentPrimary.copy(alpha = 0.18f),
                        palette.accentTertiary.copy(alpha = 0.08f),
                        Color.Transparent,
                    ),
                    center = c,
                    radius = r * 1.18f,
                ),
                radius = r * 1.18f,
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
                    radius = r,
                ),
                radius = r,
                center = c,
            )

            // Forward-facing PHONE TOP ("UP") translucent cone beam
            val conePath = Path().apply {
                moveTo(c.x, c.y)
                arcTo(
                    rect = androidx.compose.ui.geometry.Rect(
                        left = c.x - r,
                        top = c.y - r,
                        right = c.x + r,
                        bottom = c.y + r,
                    ),
                    startAngleDegrees = -112f,
                    sweepAngleDegrees = 44f,
                    forceMoveTo = false,
                )
                close()
            }
            drawPath(
                path = conePath,
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accentPrimary.copy(alpha = 0.26f),
                        palette.accentPrimary.copy(alpha = 0.08f),
                        Color.Transparent,
                    ),
                    center = c,
                    radius = r,
                ),
            )

            // Concentric meter rings
            val ringFractions = if (compact) listOf(0.35f, 0.67f, 1f) else listOf(0.25f, 0.50f, 0.75f, 1f)
            ringFractions.forEachIndexed { idx, frac ->
                val isOuter = idx == ringFractions.lastIndex
                drawCircle(
                    color = palette.accentPrimary.copy(alpha = if (isOuter) 0.78f else 0.28f),
                    radius = r * frac,
                    center = c,
                    style = Stroke(width = if (isOuter) 2.dp.toPx() else 1.dp.toPx()),
                )
            }

            // Crosshair lines rotating with real device compass heading (North-linked dial)
            rotate(degrees = -headingDegrees, pivot = c) {
                val crossColor = palette.accentPrimary.copy(alpha = 0.22f)
                drawLine(crossColor, Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1.dp.toPx())
                drawLine(crossColor, Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1.dp.toPx())
                if (!compact) {
                    val diag = r * 0.7071f
                    drawLine(crossColor.copy(alpha = 0.14f), Offset(c.x - diag, c.y - diag), Offset(c.x + diag, c.y + diag), 1.dp.toPx())
                    drawLine(crossColor.copy(alpha = 0.14f), Offset(c.x - diag, c.y + diag), Offset(c.x + diag, c.y - diag), 1.dp.toPx())
                }
            }

            // Center upward axis line straight toward phone top
            drawLine(
                color = palette.accentPrimary.copy(alpha = 0.48f),
                start = c,
                end = Offset(c.x, c.y - r),
                strokeWidth = 1.4.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
            )

            // Rotating glowing sonar sweep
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
                    topLeft = Offset(c.x - r, c.y - r),
                    size = Size(r * 2f, r * 2f),
                )
                drawLine(
                    color = palette.accentPrimary.copy(alpha = 0.90f),
                    start = c,
                    end = Offset(c.x + r, c.y),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Dashed tether lines & expanding sonar rings toward connected earbuds & case
            blips.forEach { blip ->
                val dist = blip.distanceMeters ?: 4.0f
                val normalizedDist = (dist / maxRangeMeters).coerceIn(0.32f, 0.80f)
                // bearingDegrees is compass heading; subtracting phone heading places straight-ahead at 12 o'clock (UP)!
                val angleRad = (blip.bearingDegrees - headingDegrees - 90f) * (PI / 180.0)
                val bx = c.x + (r * normalizedDist * cos(angleRad)).toFloat()
                val by = c.y + (r * normalizedDist * sin(angleRad)).toFloat()
                val blipOffset = Offset(bx, by)
                val blipColor = when {
                    !blip.isOnline -> palette.textMuted
                    blip.isCase -> palette.statusGood
                    else -> palette.accentPrimary
                }

                drawLine(
                    color = blipColor.copy(alpha = if (blip.isOnline) 0.78f else 0.32f),
                    start = c,
                    end = blipOffset,
                    strokeWidth = 1.6.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f),
                )
                if (blip.isOnline) {
                    drawCircle(
                        color = blipColor.copy(alpha = (1f - pingPulse) * 0.65f),
                        radius = (if (compact) 16.dp else 22.dp).toPx() * (0.65f + 0.95f * pingPulse),
                        center = blipOffset,
                        style = Stroke(width = 1.6.dp.toPx()),
                    )
                }
            }
        }

        // Fixed Top ("▲ UP") Phone Front Anchor Badge
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = if (compact) 0.dp else 2.dp)
                .clip(RoundedCornerShape(50))
                .background(palette.backgroundDeep.copy(alpha = 0.90f))
                .border(1.dp, palette.accentPrimary.copy(alpha = 0.80f), RoundedCornerShape(50))
                .padding(horizontal = if (compact) 5.dp else 8.dp, vertical = if (compact) 1.dp else 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = "Top side of phone",
                tint = palette.accentPrimary,
                modifier = Modifier.size(if (compact) 12.dp else 14.dp),
            )
            Text(
                text = if (compact) "UP" else "PHONE TOP",
                fontFamily = JetBrainsMonoFamily,
                fontSize = if (compact) 8.sp else 9.sp,
                fontWeight = FontWeight.Bold,
                color = palette.accentPrimary,
            )
        }

        // Center Phone Node with real Bluetooth Icon
        val centerNodeSize = if (compact) 28.dp else 36.dp
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(centerNodeSize)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(palette.accentPrimary, palette.accentTertiary)))
                .border(1.4.dp, Color.White.copy(alpha = 0.72f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Bluetooth,
                contentDescription = "Your phone Bluetooth",
                tint = Color.White,
                modifier = Modifier.size(if (compact) 16.dp else 21.dp),
            )
        }

        // Interactive icon markers anchored strictly relative to PHONE TOP ("UP")
        val blipSizeDp = if (compact) 26.dp else 36.dp
        blips.forEach { blip ->
            val dist = blip.distanceMeters ?: 4.0f
            val normalizedDist = (dist / maxRangeMeters).coerceIn(0.32f, 0.80f)
            val angleRad = (blip.bearingDegrees - headingDegrees - 90f) * (PI / 180.0)
            val bx = cx + (radius * normalizedDist * cos(angleRad)).toFloat()
            val by = cy + (radius * normalizedDist * sin(angleRad)).toFloat()
            val blipColor = when {
                !blip.isOnline -> palette.textMuted
                blip.isCase -> palette.statusGood
                else -> palette.accentPrimary
            }

            Box(
                modifier = Modifier.offset {
                    IntOffset(
                        (bx - (blipSizeDp.toPx() / 2f)).roundToInt(),
                        (by - (blipSizeDp.toPx() / 2f)).roundToInt(),
                    )
                },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(blipSizeDp)
                        .clip(CircleShape)
                        .background(palette.backgroundDeep.copy(alpha = 0.92f))
                        .border(2.dp, blipColor, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (blip.isCase) Icons.Rounded.Inventory2 else Icons.Rounded.Headphones,
                        contentDescription = blip.label,
                        tint = blipColor,
                        modifier = Modifier.size(if (compact) 14.dp else 19.dp),
                    )
                }
                if (!compact) {
                    val meterSuffix = blip.distanceMeters?.let { " • %.1fm".format(it) } ?: ""
                    val tagText = if (blip.isOnline) "${blip.label}$meterSuffix" else "${blip.label} • OFF"
                    Box(
                        modifier = Modifier
                            .offset(y = 26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.backgroundDeep.copy(alpha = 0.90f))
                            .border(0.8.dp, blipColor.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = tagText,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 8.8.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (blip.isOnline) palette.textPrimary else palette.textMuted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Bottom-left real direction guidance hint
        if (!compact && directionHint != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 6.dp, bottom = 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.backgroundDeep.copy(alpha = 0.88f))
                    .border(1.dp, palette.accentSecondary.copy(alpha = 0.60f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = directionHint,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                )
            }
        }

        // Empty state when no earbuds connected
        if (blips.isEmpty() && !compact) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.backgroundDeep.copy(alpha = 0.82f))
                    .border(1.dp, palette.glassBorderMid, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bluetooth,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "Connect earbuds to show on radar",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = palette.textMuted,
                    )
                }
            }
        }

        // Floating meter badge
        if (showDistanceBadge && primaryDistanceText != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = if (compact) 2.dp else 6.dp, bottom = if (compact) 2.dp else 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.backgroundDeep.copy(alpha = 0.88f))
                    .border(1.dp, palette.accentPrimary.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Text(
                    text = primaryDistanceText,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 11.5.sp else 13.5.sp,
                    color = palette.textPrimary,
                )
            }
        }
    }
}
