package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CaseLidState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LucidTheme

/**
 * Photorealistic 3D Pro 2 Wireless Earbuds & Charging Case using real transparent studio renders:
 * - Closed state (Bluetooth OFF or real LID CLOSED): glossy 3D closed case with braided lanyard
 * - Open state (Bluetooth ON / Connected or real LID OPEN): smoothly transitions to the real
 *   3D open twin-bay charging case with emerald LED while both 3D Pro 2 earbuds float upward!
 * - Tap the case anytime to smoothly preview the open/close animation.
 */
@Composable
fun EarbudsCaseIllustration(
    caseBattery: Int?,
    isConnected: Boolean,
    leftActive: Boolean,
    rightActive: Boolean,
    caseCharging: Boolean = false,
    lidState: CaseLidState = CaseLidState.UNKNOWN,
    modifier: Modifier = Modifier,
) {
    val palette = LucidTheme.palette
    var manualPreviewOpen by remember { mutableStateOf(false) }

    val infinite = rememberInfiniteTransition(label = "pro2_real_fx")
    val pulse by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pro2_glow_pulse",
    )
    val floatBob by infinite.animateFloat(
        initialValue = -3.5f,
        targetValue = 3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pro2_bud_bob",
    )

    val shouldBeOpen = when {
        manualPreviewOpen -> !isConnected
        lidState == CaseLidState.OPEN -> true
        lidState == CaseLidState.CLOSED -> false
        else -> isConnected
    }

    val openProgress by animateFloatAsState(
        targetValue = if (shouldBeOpen) 1f else 0f,
        animationSpec = spring(
            dampingRatio = if (shouldBeOpen) 0.65f else 0.78f,
            stiffness = if (shouldBeOpen) 160f else 220f,
        ),
        label = "pro2_open_progress",
    )

    val offMatrix = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.15f) })
    }

    BoxWithConstraints(
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
        ) { manualPreviewOpen = !manualPreviewOpen },
        contentAlignment = Alignment.Center,
    ) {
        val boxH = maxHeight
        val closedCaseH = boxH * 0.58f
        val openCaseH = boxH * 0.56f
        val openCaseW = openCaseH * 0.917f // pro2_case_open.png aspect ratio (495x540)
        val budSize = boxH * 0.25f

        // Liquid theme ambient glow behind the 3D earbuds
        Canvas(modifier = Modifier.fillMaxSize()) {
            val haloAlpha = (0.14f + 0.22f * openProgress) * pulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accentPrimary.copy(alpha = haloAlpha),
                        palette.accentSecondary.copy(alpha = haloAlpha * 0.48f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.48f, size.height * 0.48f),
                    radius = size.minDimension * 0.48f,
                ),
                radius = size.minDimension * 0.48f,
                center = Offset(size.width * 0.48f, size.height * 0.48f),
            )
            // Soft emerald/amber upward bloom when lid opens
            if (openProgress > 0.08f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            (if (caseCharging) palette.statusWarn else palette.statusGood).copy(alpha = 0.20f * openProgress * pulse),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.44f, size.height * 0.42f),
                        radius = size.minDimension * 0.30f,
                    ),
                    radius = size.minDimension * 0.30f,
                    center = Offset(size.width * 0.44f, size.height * 0.42f),
                )
            }
        }

        // CLOSED 3D Case (visible when Bluetooth is OFF / closed)
        if (openProgress < 0.98f) {
            Image(
                painter = painterResource(id = R.drawable.pro2_case_closed),
                contentDescription = "Closed wireless earbuds charging case",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(closedCaseH)
                    .align(Alignment.Center)
                    .offset(y = -(boxH * 0.06f) + (openProgress * 10f).dp)
                    .scale(1f - openProgress * 0.08f)
                    .alpha((1f - openProgress).coerceIn(0f, 1f)),
            )
        }

        // OPEN 3D Case + Floating Left & Right 3D Earbuds
        if (openProgress > 0.02f) {
            val openAlpha = openProgress.coerceIn(0f, 1f)
            // Open case sits neatly in lower center with generous margin above bottom badge
            Image(
                painter = painterResource(id = R.drawable.pro2_case_open),
                contentDescription = "Open wireless earbuds charging case",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(openCaseH)
                    .align(Alignment.Center)
                    .offset(y = (boxH * 0.08f) + ((1f - openProgress) * 12f).dp)
                    .scale(0.90f + 0.10f * openProgress)
                    .alpha(openAlpha),
            )

            // Floating Left & Right 3D Pro 2 Earbuds aligned above the twin bays
            val budRiseDp = ((1f - openProgress) * 28f) + (if (openProgress > 0.85f) floatBob else 0f)
            val budBaseY = boxH * 0.04f
            val leftIsActive = leftActive || shouldBeOpen
            Image(
                painter = painterResource(id = R.drawable.pro2_bud_left),
                contentDescription = "Left earbud",
                contentScale = ContentScale.Fit,
                colorFilter = if (leftIsActive) null else offMatrix,
                modifier = Modifier
                    .size(budSize)
                    .align(Alignment.TopCenter)
                    .offset(x = -(openCaseW * 0.31f), y = budBaseY + budRiseDp.dp)
                    .scale(0.84f + 0.16f * openProgress)
                    .alpha(if (leftIsActive) openAlpha else openAlpha * 0.55f),
            )

            val rightIsActive = rightActive || shouldBeOpen
            val rightRiseDp = ((1f - openProgress) * 28f) - (if (openProgress > 0.85f) floatBob else 0f)
            Image(
                painter = painterResource(id = R.drawable.pro2_bud_right),
                contentDescription = "Right earbud",
                contentScale = ContentScale.Fit,
                colorFilter = if (rightIsActive) null else offMatrix,
                modifier = Modifier
                    .size(budSize)
                    .align(Alignment.TopCenter)
                    .offset(x = openCaseW * 0.01f, y = budBaseY + rightRiseDp.dp)
                    .scale(0.84f + 0.16f * openProgress)
                    .alpha(if (rightIsActive) openAlpha else openAlpha * 0.55f),
            )
        }

        // Clean status chip positioned neatly at the bottom
        val statusColor = when {
            !isConnected && !shouldBeOpen -> palette.textMuted
            shouldBeOpen -> palette.statusGood
            else -> palette.accentPrimary
        }
        val statusLabel = when {
            !isConnected && !manualPreviewOpen -> "OFF"
            caseBattery != null && shouldBeOpen -> "OPEN • $caseBattery%"
            caseBattery != null -> "CLOSED • $caseBattery%"
            shouldBeOpen && isConnected -> "OPEN • ON"
            shouldBeOpen -> "OPEN PREVIEW"
            else -> "CLOSED"
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(50))
                .background(palette.backgroundDeep.copy(alpha = 0.90f))
                .border(1.dp, statusColor.copy(alpha = 0.65f), RoundedCornerShape(50))
                .padding(horizontal = 9.dp, vertical = 2.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (isConnected) Icons.Rounded.Bluetooth else Icons.Rounded.BluetoothDisabled,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(11.dp),
            )
            Text(
                text = statusLabel,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 8.8.sp,
                fontWeight = FontWeight.Bold,
                color = statusColor,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
