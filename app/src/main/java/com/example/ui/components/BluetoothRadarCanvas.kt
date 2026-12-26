package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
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
 * Phone-UP live compass-tracking Bluetooth Radar:
 * - Zero label overlap! Minimum polar radius keeps blips well clear of the center Bluetooth node.
 * - Radial outward labels place tags away from the center circle.
 * - Smooth spring rotation tracks live phone movement & Bluetooth waves in real time.
 * - Continuous live sonar waves pulse out from center Bluetooth phone node & active earbuds blip.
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
            animation = tween(durationMillis = if (isScanning) 2600 else 5000, easing = LinearEasing),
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
    val smoothHeading by animateFloatAsState(
        targetValue = headingDegrees,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "smooth_heading",
    )

    BoxWithConstraints(modifier = modifier) {
        val boxW = constraints.maxWidth.toFloat()
        val boxH = constraints.maxHeight.toFloat()
        val diameter = min(boxW, boxH)
        val radius = (diameter / 2f) * 0.85f
        val cx = boxW / 2f
        val cy = boxH / 2f

        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = (min(size.width, size.height) / 2f) * 0.85f

            // Ambient outer aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accentPrimary.copy(alpha = 0.20f),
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
                        palette.backgroundDeep.copy(alpha = if (palette.isDark) 0.74f else 0.25f),
                    ),
                    center = c,
                    radius = r,
                ),
                radius = r,
                center = c,
            )

            // Forward PHONE TOP ("UP") cone beam
            val conePath = Path().apply {
                moveTo(c.x, c.y)
                arcTo(
                    rect = Rect(left = c.x - r, top = c.y - r, right = c.x + r, bottom = c.y + r),
                    startAngleDegrees = -114f,
                    sweepAngleDegrees = 48f,
                    forceMoveTo = false,
                )
                close()
            }
            drawPath(
                path = conePath,
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accentPrimary.copy(alpha = 0.28f),
                        palette.accentPrimary.copy(alpha = 0.06f),
                        Color.Transparent,
                    ),
                    center = c,
                    radius = r,
                ),
            )

            // Concentric meter rings
            val ringFractions = if (compact) listOf(0.38f, 0.70f, 1f) else listOf(0.28f, 0.54f, 0.78f, 1f)
            ringFractions.forEachIndexed { idx, frac ->
                val isOuter = idx == ringFractions.lastIndex
                drawCircle(
                    color = palette.accentPrimary.copy(alpha = if (isOuter) 0.80f else 0.26f),
                    radius = r * frac,
                    center = c,
                    style = Stroke(width = if (isOuter) 2.dp.toPx() else 1.dp.toPx()),
                )
            }

            // Live pulsing radio wave rings expanding from phone center Bluetooth node
            val wave1 = pingPulse
            val wave2 = (pingPulse + 0.5f) % 1f
            listOf(wave1, wave2).forEach { p ->
                drawCircle(
                    color = palette.accentPrimary.copy(alpha = (1f - p) * (if (isScanning) 0.42f else 0.22f)),
                    radius = r * (0.14f + 0.86f * p),
                    center = c,
                    style = Stroke(width = 1.6.dp.toPx()),
                )
            }

            // Crosshair compass dial rotating smoothly with real phone heading
            rotate(degrees = -smoothHeading, pivot = c) {
                val crossColor = palette.accentPrimary.copy(alpha = 0.22f)
                drawLine(crossColor, Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1.dp.toPx())
                drawLine(crossColor, Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1.dp.toPx())
                if (!compact) {
                    val diag = r * 0.7071f
                    drawLine(crossColor.copy(alpha = 0.14f), Offset(c.x - diag, c.y - diag), Offset(c.x + diag, c.y + diag), 1.dp.toPx())
                    drawLine(crossColor.copy(alpha = 0.14f), Offset(c.x - diag, c.y + diag), Offset(c.x + diag, c.y - diag), 1.dp.toPx())
                }
            }

            // Center dashed vertical reference axis to ▲ PHONE TOP
            drawLine(
                color = palette.accentPrimary.copy(alpha = 0.52f),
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
                        0.96f to palette.accentPrimary.copy(alpha = if (isScanning) 0.45f else 0.22f),
                        1f to palette.accentPrimary.copy(alpha = if (isScanning) 0.78f else 0.35f),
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

            // Dashed tether lines & live pulse rings around connected earbuds & case
            blips.forEach { blip ->
                val rawNorm = if (blip.distanceMeters != null) {
                    (blip.distanceMeters / maxRangeMeters).coerceIn(0.56f, 0.80f)
                } else {
                    if (blip.isCase) 0.68f else 0.62f
                }
                val angleRad = (blip.bearingDegrees - smoothHeading - 90f) * (PI / 180.0)
                val bx = c.x + (r * rawNorm * cos(angleRad)).toFloat()
                val by = c.y + (r * rawNorm * sin(angleRad)).toFloat()
                val blipOffset = Offset(bx, by)
                val blipColor = when {
                    !blip.isOnline -> palette.textMuted
                    blip.isCase -> palette.statusGood
                    else -> palette.accentPrimary
                }

                drawLine(
                    color = blipColor.copy(alpha = if (blip.isOnline) 0.78f else 0.35f),
                    start = c,
                    end = blipOffset,
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                )
                if (blip.isOnline) {
                    drawCircle(
                        color = blipColor.copy(alpha = (1f - pingPulse) * 0.70f),
                        radius = (if (compact) 16.dp else 22.dp).toPx() * (0.65f + 0.95f * pingPulse),
                        center = blipOffset,
                        style = Stroke(width = 1.6.dp.toPx()),
                    )
                }
            }
        }

        // Fixed Top ("▲ PHONE TOP") Anchor
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = if (compact) 0.dp else 2.dp)
                .clip(RoundedCornerShape(50))
                .background(palette.backgroundDeep.copy(alpha = 0.92f))
                .border(1.dp, palette.accentPrimary.copy(alpha = 0.82f), RoundedCornerShape(50))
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
                .border(1.4.dp, Color.White.copy(alpha = 0.75f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Bluetooth,
                contentDescription = "Your phone Bluetooth",
                tint = Color.White,
                modifier = Modifier.size(if (compact) 16.dp else 21.dp),
            )
        }

        // Icon Markers spaced well away from center node with non-overlapping outward labels!
        val blipSizeDp = if (compact) 26.dp else 36.dp
        blips.forEach { blip ->
            val rawNorm = if (blip.distanceMeters != null) {
                (blip.distanceMeters / maxRangeMeters).coerceIn(0.56f, 0.80f)
            } else {
                if (blip.isCase) 0.68f else 0.62f
            }
            val angleRad = (blip.bearingDegrees - smoothHeading - 90f) * (PI / 180.0)
            val cosA = cos(angleRad).toFloat()
            val sinA = sin(angleRad).toFloat()
            val bx = cx + radius * rawNorm * cosA
            val by = cy + radius * rawNorm * sinA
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
                        .background(palette.backgroundDeep.copy(alpha = 0.94f))
                        .border(2.dp, blipColor, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(
                            id = if (blip.isCase) R.drawable.ic_charging_case else R.drawable.ic_earbuds_pro
                        ),
                        contentDescription = blip.label,
                        tint = blipColor,
                        modifier = Modifier.size(if (compact) 15.dp else 21.dp),
                    )
                }
                if (!compact) {
                    // Place pill label OUTWARD from center along the radial vector so it NEVER covers the center Bluetooth circle!
                    val labelDx = (cosA * 18f).dp
                    val labelDy = (sinA * 28f).dp
                    val meterSuffix = blip.distanceMeters?.let { " • %.1fm".format(it) } ?: ""
                    val tagText = if (blip.isOnline) "${blip.label}$meterSuffix" else "${blip.label} • OFF"
                    Box(
                        modifier = Modifier
                            .offset(x = labelDx, y = labelDy)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.backgroundDeep.copy(alpha = 0.92f))
                            .border(0.9.dp, blipColor.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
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
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        // Empty state
        if (blips.isEmpty() && !compact) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.backgroundDeep.copy(alpha = 0.85f))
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
                    fontSize = if (compact) 11.sp else 13.sp,
                    color = palette.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
