package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.CaseLidState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LucidTheme
import kotlin.math.PI
import kotlin.math.sin

/**
 * Closed-first 3D glossy earbuds charging case illustration:
 * - ALWAYS starts CLOSED (lidOpen = 0f).
 * - Never opens artificially when lid sensor is UNKNOWN — opens ONLY on real CaseLidState.OPEN!
 * - Cinematic multi-stage spring lid swing, upward interior light spill, shimmer motes,
 *   elastic rising earbuds, magnetic clasp seam pulse, and real ON/OFF dimming per bud.
 */
@Composable
fun EarbudsCaseIllustration(
    caseBattery: Int?,
    isConnected: Boolean,
    leftActive: Boolean,
    rightActive: Boolean,
    caseCharging: Boolean = false,
    lidState: CaseLidState = CaseLidState.CLOSED,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    val infinite = rememberInfiniteTransition(label = "case_fx")

    val pulse by infinite.animateFloat(
        initialValue = 0.50f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "case_pulse",
    )

    val shimmerPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "case_shimmer",
    )

    // Strict real-time closed-first animation: ONLY opens when real CaseLidState.OPEN is detected!
    val lidTarget = if (lidState == CaseLidState.OPEN) 1f else 0f
    val lidOpen by animateFloatAsState(
        targetValue = lidTarget,
        animationSpec = spring(
            dampingRatio = if (lidTarget > 0.5f) Spring.DampingRatioLowBouncy else Spring.DampingRatioMediumBouncy,
            stiffness = if (lidTarget > 0.5f) 160f else 260f,
        ),
        label = "lid_hinge_spring",
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f

            // Ambient liquid halo (expands dramatically when the lid opens!)
            val haloScale = 0.50f + 0.16f * lidOpen
            val haloAlpha = when {
                lidOpen > 0.2f -> (0.24f + 0.18f * lidOpen) * pulse
                isConnected -> 0.18f * pulse
                else -> 0.08f
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accentPrimary.copy(alpha = haloAlpha),
                        palette.accentSecondary.copy(alpha = haloAlpha * 0.45f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, h * (0.56f - 0.08f * lidOpen)),
                    radius = w * haloScale,
                ),
                radius = w * haloScale,
                center = Offset(cx, h * (0.56f - 0.08f * lidOpen)),
            )

            // Soft reflection shadow beneath case
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accentPrimary.copy(alpha = if (isConnected || lidOpen > 0.1f) 0.34f else 0.14f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, h * 0.89f),
                    radius = w * 0.38f,
                ),
                topLeft = Offset(cx - w * 0.36f, h * 0.83f),
                size = Size(w * 0.72f, h * 0.12f),
            )

            val shellTop = if (palette.isDark) Color(0xFFF5F8FF) else Color(0xFFFFFFFF)
            val shellMid = if (palette.isDark) Color(0xFFD5E3FA) else Color(0xFFE4EEFB)
            val shellBot = if (palette.isDark) Color(0xFF9AB2D9) else Color(0xFFBACCE8)
            val offTop = if (palette.isDark) Color(0xFF475569) else Color(0xFFCBD5E1)
            val offBot = if (palette.isDark) Color(0xFF1E293B) else Color(0xFF94A3B8)

            // Fixed lower body coordinates
            val bodyW = w * 0.72f
            val bodyH = h * 0.42f
            val bodyLeft = cx - bodyW / 2f
            val bodyTop = h * 0.46f

            // Lid hinge swings smoothly upward from closed cap (lidOpen=0) to wide-open dome (lidOpen=1)
            val lidW = w * (0.72f - 0.05f * lidOpen)
            val lidH = h * (0.17f + 0.18f * lidOpen)
            val lidLeft = cx - lidW / 2f
            val lidTop = bodyTop - lidH + h * (0.03f * (1f - lidOpen))

            // Outer lid shell
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(shellTop, shellMid, shellBot),
                    startY = lidTop,
                    endY = lidTop + lidH,
                ),
                topLeft = Offset(lidLeft, lidTop),
                size = Size(lidW, lidH),
                cornerRadius = CornerRadius(w * (0.16f - 0.01f * lidOpen), w * (0.16f - 0.01f * lidOpen)),
            )

            // When closed, draw realistic top specular dome highlight
            if (lidOpen < 0.35f) {
                val topSheenAlpha = ((1f - lidOpen * 2.8f).coerceIn(0f, 1f)) * 0.52f
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = topSheenAlpha), Color.Transparent)
                    ),
                    topLeft = Offset(lidLeft + w * 0.12f, lidTop + h * 0.025f),
                    size = Size(lidW - w * 0.24f, h * 0.035f),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                )
            }

            // Inner dark glossy lid cavity + cinematic light spill when lid swings open
            if (lidOpen > 0.08f) {
                val cavAlpha = lidOpen.coerceIn(0f, 1f)
                val cavH = (lidH - h * 0.05f) * cavAlpha
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0E1730).copy(alpha = cavAlpha),
                            Color(0xFF1A284A).copy(alpha = cavAlpha),
                        ),
                        startY = lidTop + h * 0.05f,
                        endY = lidTop + h * 0.05f + cavH,
                    ),
                    topLeft = Offset(lidLeft + w * 0.05f, lidTop + h * 0.06f),
                    size = Size(lidW - w * 0.10f, cavH),
                    cornerRadius = CornerRadius(w * 0.11f, w * 0.11f),
                )

                // Upward glowing light cone spilling out of the open charging case
                val beamPath = Path().apply {
                    moveTo(bodyLeft + w * 0.08f, bodyTop + h * 0.02f)
                    lineTo(bodyLeft - w * 0.04f, bodyTop - h * 0.28f * cavAlpha)
                    lineTo(bodyLeft + bodyW + w * 0.04f, bodyTop - h * 0.28f * cavAlpha)
                    lineTo(bodyLeft + bodyW - w * 0.08f, bodyTop + h * 0.02f)
                    close()
                }
                drawPath(
                    path = beamPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            palette.accentPrimary.copy(alpha = 0.22f * cavAlpha * pulse),
                        ),
                        startY = bodyTop - h * 0.28f * cavAlpha,
                        endY = bodyTop + h * 0.02f,
                    ),
                )

                // Subtle rising energy shimmer motes inside the light beam
                for (i in 0..3) {
                    val mx = cx + (i - 1.5f) * w * 0.11f + sin(shimmerPhase + i * 1.4f) * w * 0.025f
                    val progress = ((shimmerPhase / (2f * PI.toFloat())) + i * 0.27f) % 1f
                    val my = bodyTop - progress * h * 0.24f * cavAlpha
                    drawCircle(
                        color = (if (i % 2 == 0) palette.accentPrimary else palette.accentSecondary)
                            .copy(alpha = (1f - progress) * 0.65f * cavAlpha),
                        radius = (2.2f + (1f - progress) * 1.5f).dp.toPx(),
                        center = Offset(mx, my),
                    )
                }
            }

            // Lid luminous rim border
            drawRoundRect(
                color = (if (lidOpen > 0.25f) palette.accentPrimary else if (isConnected) palette.accentPrimary.copy(alpha = 0.65f) else palette.textMuted).copy(alpha = 0.68f),
                topLeft = Offset(lidLeft, lidTop),
                size = Size(lidW, lidH),
                cornerRadius = CornerRadius(w * (0.16f - 0.01f * lidOpen), w * (0.16f - 0.01f * lidOpen)),
                style = Stroke(width = 1.6.dp.toPx()),
            )

            // Left & Right Earbuds rise smoothly with elastic ease as lid opens
            if (lidOpen > 0.05f) {
                val budAlpha = ((lidOpen - 0.05f) / 0.65f).coerceIn(0f, 1f)
                val riseOffset = (1f - lidOpen) * h * 0.19f
                val drawBud: (Boolean, Float, Color, Boolean) -> Unit = { isLeft, offsetX, accent, isOn ->
                    val budX = cx + offsetX
                    val stemW = w * 0.085f
                    val stemH = h * 0.24f
                    val budTop = h * 0.23f + riseOffset

                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = if (isOn) listOf(shellMid, shellTop, shellBot) else listOf(offBot, offTop, offBot),
                            startX = budX - stemW / 2f,
                            endX = budX + stemW / 2f,
                        ),
                        topLeft = Offset(budX - stemW / 2f, budTop + h * 0.11f),
                        size = Size(stemW, stemH),
                        cornerRadius = CornerRadius(stemW / 2f, stemW / 2f),
                        alpha = budAlpha,
                    )
                    val headShift = if (isLeft) -w * 0.045f else w * 0.045f
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = if (isOn) listOf(Color.White, shellMid, shellBot) else listOf(offTop, offBot),
                            center = Offset(budX + headShift * 0.5f, budTop + h * 0.05f),
                            radius = w * 0.14f,
                        ),
                        topLeft = Offset(budX - w * 0.10f + headShift * 0.35f, budTop),
                        size = Size(w * 0.20f, h * 0.17f),
                        alpha = budAlpha,
                    )
                    val tipX = if (isLeft) budX - w * 0.125f else budX + w * 0.055f
                    drawOval(
                        color = if (isOn) Color(0xFFBAC8E0) else offBot,
                        topLeft = Offset(tipX, budTop + h * 0.032f),
                        size = Size(w * 0.07f, h * 0.105f),
                        alpha = budAlpha,
                    )
                    drawCircle(
                        color = Color(0xFF1F2B44),
                        radius = w * 0.017f,
                        center = Offset(budX + headShift * 0.5f, budTop + h * 0.085f),
                        alpha = budAlpha,
                    )
                    if (isOn) {
                        drawCircle(
                            color = accent.copy(alpha = 0.42f * pulse * budAlpha),
                            radius = w * 0.032f,
                            center = Offset(budX, budTop + h * 0.16f),
                        )
                        drawCircle(
                            color = accent.copy(alpha = 0.96f * budAlpha),
                            radius = w * 0.016f,
                            center = Offset(budX, budTop + h * 0.16f),
                        )
                    } else {
                        drawCircle(
                            color = palette.statusAlert.copy(alpha = 0.65f * budAlpha),
                            radius = w * 0.014f,
                            center = Offset(budX, budTop + h * 0.16f),
                        )
                    }
                }
                drawBud(true, -w * 0.135f, palette.leftChannelColor, leftActive)
                drawBud(false, w * 0.135f, palette.rightChannelColor, rightActive)
            }

            // Main Case Body (front shell)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(shellTop, shellMid, shellBot),
                    startY = bodyTop,
                    endY = bodyTop + bodyH,
                ),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            )

            // Magnetic Clasp Seam Line (pulses softly while listening for real lid open event!)
            val seamGlow = when {
                lidOpen > 0.2f -> palette.statusGood.copy(alpha = 0.85f)
                isConnected -> palette.accentPrimary.copy(alpha = 0.35f + 0.50f * pulse)
                else -> Color(0xFF334466).copy(alpha = 0.45f)
            }
            drawLine(
                color = seamGlow,
                start = Offset(bodyLeft + w * 0.06f, bodyTop + 1.5.dp.toPx()),
                end = Offset(bodyLeft + bodyW - w * 0.06f, bodyTop + 1.5.dp.toPx()),
                strokeWidth = (if (lidOpen > 0.2f || isConnected) 2.4.dp else 1.8.dp).toPx(),
                cap = StrokeCap.Round,
            )

            // Small thumb notch indent centered under lid seam
            drawRoundRect(
                color = Color(0xFF334466).copy(alpha = 0.30f),
                topLeft = Offset(cx - w * 0.085f, bodyTop + h * 0.015f),
                size = Size(w * 0.17f, h * 0.025f),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
            )

            // Outer case luminous glass rim
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        (if (isConnected || lidOpen > 0.2f) palette.accentPrimary else palette.textMuted).copy(alpha = 0.72f),
                        Color.White.copy(alpha = 0.28f),
                        (if (isConnected || lidOpen > 0.2f) palette.accentSecondary else palette.textMuted).copy(alpha = 0.60f),
                    )
                ),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                style = Stroke(width = 1.6.dp.toPx()),
            )

            // Front OLED Battery Window
            val oledW = bodyW * 0.58f
            val oledH = bodyH * 0.31f
            val oledLeft = cx - oledW / 2f
            val oledTop = bodyTop + bodyH * 0.25f
            drawRoundRect(
                color = Color(0xFF060B18),
                topLeft = Offset(oledLeft, oledTop),
                size = Size(oledW, oledH),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
            )
            drawRoundRect(
                color = (if (caseBattery != null) palette.statusGood else palette.textMuted).copy(alpha = 0.55f),
                topLeft = Offset(oledLeft, oledTop),
                size = Size(oledW, oledH),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )

            // Glossy curve highlight
            val gloss = Path().apply {
                moveTo(bodyLeft + w * 0.06f, bodyTop + bodyH * 0.58f)
                quadraticTo(
                    bodyLeft + w * 0.07f,
                    bodyTop + bodyH * 0.86f,
                    bodyLeft + w * 0.25f,
                    bodyTop + bodyH * 0.90f,
                )
            }
            drawPath(
                path = gloss,
                color = Color.White.copy(alpha = 0.55f),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            )

            // Bottom LED status light
            val ledColor = when {
                caseCharging -> palette.statusWarn
                lidState == CaseLidState.OPEN -> palette.statusGood
                isConnected -> palette.accentPrimary
                else -> palette.textMuted
            }
            if (isConnected || caseCharging || lidState == CaseLidState.OPEN) {
                drawCircle(
                    color = ledColor.copy(alpha = 0.42f * pulse),
                    radius = 7.5.dp.toPx(),
                    center = Offset(cx, bodyTop + bodyH * 0.77f),
                )
            }
            drawCircle(
                color = ledColor.copy(alpha = if (isConnected || caseCharging) 0.96f else 0.45f),
                radius = 3.dp.toPx(),
                center = Offset(cx, bodyTop + bodyH * 0.77f),
            )
        }

        // OLED Front Readout — shows ONLY case's own battery percentage
        Row(
            modifier = Modifier.padding(top = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = if (caseCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.Bluetooth,
                contentDescription = null,
                tint = if (caseBattery != null) palette.statusGood else palette.textMuted,
                modifier = Modifier.size(11.dp),
            )
            Text(
                text = if (caseBattery != null) "$caseBattery%" else "--",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = if (caseBattery != null) palette.accentPrimary else palette.textMuted,
            )
        }

        // Real-time lid state badge (clearly closed-first!)
        val lidBadgeColor = when (lidState) {
            CaseLidState.OPEN -> palette.statusGood
            CaseLidState.CLOSED -> palette.accentPrimary
            CaseLidState.UNKNOWN -> if (isConnected) palette.accentPrimary else palette.textMuted
        }
        val lidText = when (lidState) {
            CaseLidState.OPEN -> "LID OPEN"
            CaseLidState.CLOSED -> "LID CLOSED"
            CaseLidState.UNKNOWN -> if (isConnected) "CLOSED • LIVE" else "CLOSED"
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(50))
                .background(palette.backgroundDeep.copy(alpha = 0.85f))
                .border(0.9.dp, lidBadgeColor.copy(alpha = 0.58f), RoundedCornerShape(50))
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = if (lidState == CaseLidState.OPEN) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                contentDescription = null,
                tint = lidBadgeColor,
                modifier = Modifier.size(10.dp),
            )
            Text(
                text = lidText,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = lidBadgeColor,
            )
        }
    }
}
