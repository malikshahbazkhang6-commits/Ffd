package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LucidTheme

/**
 * Dynamic theme-tinted glossy earbuds-in-charging-case illustration with live case OLED display.
 */
@Composable
fun EarbudsCaseIllustration(
    caseBattery: Int?,
    isConnected: Boolean,
    leftActive: Boolean,
    rightActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    val pulse by rememberInfiniteTransition(label = "case_glow").animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "case_glow_alpha",
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f

            // Ambient liquid halo behind the case
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accentPrimary.copy(alpha = if (isConnected) 0.30f * pulse else 0.14f),
                        palette.accentSecondary.copy(alpha = if (isConnected) 0.14f else 0.05f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, h * 0.54f),
                    radius = w * 0.56f,
                ),
                radius = w * 0.56f,
                center = Offset(cx, h * 0.54f),
            )

            // Soft reflection shadow beneath case
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accentPrimary.copy(alpha = 0.32f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, h * 0.90f),
                    radius = w * 0.38f,
                ),
                topLeft = Offset(cx - w * 0.36f, h * 0.84f),
                size = Size(w * 0.72f, h * 0.12f),
            )

            val shellTop = if (palette.isDark) Color(0xFFF3F7FF) else Color(0xFFFFFFFF)
            val shellMid = if (palette.isDark) Color(0xFFD6E4FA) else Color(0xFFE5EFFB)
            val shellBot = if (palette.isDark) Color(0xFF9EB5D9) else Color(0xFFBDD0EC)

            // Open Lid (upper rounded dome)
            val lidW = w * 0.66f
            val lidH = h * 0.30f
            val lidLeft = cx - lidW / 2f
            val lidTop = h * 0.09f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(shellTop, shellMid, shellBot),
                    startY = lidTop,
                    endY = lidTop + lidH,
                ),
                topLeft = Offset(lidLeft, lidTop),
                size = Size(lidW, lidH),
                cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
            )
            // Inner cavity of lid
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF1A2542), Color(0xFF0E162B)),
                    startY = lidTop + h * 0.05f,
                    endY = lidTop + lidH,
                ),
                topLeft = Offset(lidLeft + w * 0.05f, lidTop + h * 0.07f),
                size = Size(lidW - w * 0.10f, lidH - h * 0.05f),
                cornerRadius = CornerRadius(w * 0.11f, w * 0.11f),
            )
            // Lid specular cyan rim
            drawRoundRect(
                color = palette.accentPrimary.copy(alpha = 0.55f),
                topLeft = Offset(lidLeft, lidTop),
                size = Size(lidW, lidH),
                cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
                style = Stroke(width = 1.6.dp.toPx()),
            )

            // Left & Right Earbuds peeking out of the case
            val drawBud: (Boolean, Float, Color) -> Unit = { isLeft, offsetX, accent ->
                val budX = cx + offsetX
                val stemW = w * 0.085f
                val stemH = h * 0.24f
                val budTop = h * 0.25f

                // Stem
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(shellMid, shellTop, shellBot),
                        startX = budX - stemW / 2f,
                        endX = budX + stemW / 2f,
                    ),
                    topLeft = Offset(budX - stemW / 2f, budTop + h * 0.11f),
                    size = Size(stemW, stemH),
                    cornerRadius = CornerRadius(stemW / 2f, stemW / 2f),
                )

                // Earbud acoustic head
                val headShift = if (isLeft) -w * 0.045f else w * 0.045f
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, shellMid, shellBot),
                        center = Offset(budX + headShift * 0.5f, budTop + h * 0.05f),
                        radius = w * 0.14f,
                    ),
                    topLeft = Offset(budX - w * 0.10f + headShift * 0.35f, budTop),
                    size = Size(w * 0.20f, h * 0.17f),
                )
                // Silicone ear tip accent
                val tipX = if (isLeft) budX - w * 0.125f else budX + w * 0.055f
                drawOval(
                    color = Color(0xFFBAC8E0),
                    topLeft = Offset(tipX, budTop + h * 0.032f),
                    size = Size(w * 0.07f, h * 0.105f),
                )
                // Speaker grille dot
                drawCircle(
                    color = Color(0xFF1F2B44),
                    radius = w * 0.017f,
                    center = Offset(budX + headShift * 0.5f, budTop + h * 0.085f),
                )
                // Glowing active aura dot on bud
                val isLit = if (isLeft) leftActive else rightActive
                if (isLit) {
                    drawCircle(
                        color = accent.copy(alpha = 0.85f * pulse),
                        radius = w * 0.016f,
                        center = Offset(budX, budTop + h * 0.16f),
                    )
                }
            }
            drawBud(true, -w * 0.135f, palette.leftChannelColor)
            drawBud(false, w * 0.135f, palette.rightChannelColor)

            // Main Case Body (front shell covering lower stems)
            val bodyW = w * 0.72f
            val bodyH = h * 0.44f
            val bodyLeft = cx - bodyW / 2f
            val bodyTop = h * 0.43f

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
            // Rim line along lid seam
            drawLine(
                color = Color(0xFF334466).copy(alpha = 0.38f),
                start = Offset(bodyLeft + w * 0.05f, bodyTop + 1.5.dp.toPx()),
                end = Offset(bodyLeft + bodyW - w * 0.05f, bodyTop + 1.5.dp.toPx()),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            // Luminous rim highlight around case
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        palette.accentPrimary.copy(alpha = 0.75f),
                        Color.White.copy(alpha = 0.3f),
                        palette.accentSecondary.copy(alpha = 0.65f),
                    )
                ),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                style = Stroke(width = 1.6.dp.toPx()),
            )

            // Dark OLED Battery Readout Window on Case Front
            val oledW = bodyW * 0.56f
            val oledH = bodyH * 0.30f
            val oledLeft = cx - oledW / 2f
            val oledTop = bodyTop + bodyH * 0.25f
            drawRoundRect(
                color = Color(0xFF060B18),
                topLeft = Offset(oledLeft, oledTop),
                size = Size(oledW, oledH),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
            )
            drawRoundRect(
                color = palette.accentPrimary.copy(alpha = 0.55f),
                topLeft = Offset(oledLeft, oledTop),
                size = Size(oledW, oledH),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )

            // Subtle curve specular highlight on bottom-left of case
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

            // Bottom charging LED status indicator
            val ledColor = if (isConnected) palette.statusGood else palette.accentPrimary
            drawCircle(
                color = ledColor.copy(alpha = 0.35f * pulse),
                radius = 7.dp.toPx(),
                center = Offset(cx, bodyTop + bodyH * 0.77f),
            )
            drawCircle(
                color = ledColor.copy(alpha = if (isConnected) 0.95f else 0.55f),
                radius = 3.dp.toPx(),
                center = Offset(cx, bodyTop + bodyH * 0.77f),
            )
        }

        // Overlay text inside the OLED screen
        Text(
            text = if (caseBattery != null) "$caseBattery% ▮" else "-- %",
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = if (caseBattery != null) palette.accentPrimary else palette.textMuted,
            modifier = Modifier.padding(top = 22.dp),
        )
    }
}
