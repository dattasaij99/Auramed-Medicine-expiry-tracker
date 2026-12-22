package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.pow
import kotlin.math.sin

// Exact AuraMed brand palette — strictly locked
private val CharcoalBg = Color(0xFF171923)
private val RoyalLavender = Color(0xFF8B7CF6)
private val LightLavender = Color(0xFFC5BBFF)
private val SoftSilver = Color(0xFFD4D4D4)

/**
 * Process-scoped guard so the launch animation plays only once on a fresh cold launch
 * and never replays across navigation or configuration changes.
 */
object LaunchAnimationState {
    var hasPlayedThisLaunch: Boolean = false
}

/**
 * Minimal, lightweight 3.2-second AuraMed launch animation built exclusively with
 * native Compose animations and vector Canvas graphics:
 *  - 0.0–0.5s: Soft lavender glowing orb fades in at center on Charcoal Black (#171923)
 *  - 0.5–1.5s: Orb expands into a slowly rotating glowing circular ring
 *  - 1.5–2.5s: Ring transforms into a refined medical plus + capsule vector emblem & reveals AuraMed
 *  - 2.5–3.2s: Logo scales down & glides upward as the live login/home screen emerges behind it
 */
@Composable
fun CapsuleLaunchSplash(
    onFinished: () -> Unit
) {
    val clockMs = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        clockMs.animateTo(
            targetValue = 3200f,
            animationSpec = tween(durationMillis = 3200, easing = LinearEasing)
        )
        LaunchAnimationState.hasPlayedThisLaunch = true
        onFinished()
    }

    val tMs = clockMs.value

    // Exact phase progress (0..1)
    val pOrbAppear = segment(tMs, 0f, 500f)         // 0.0–0.5s
    val pRingExpand = segment(tMs, 500f, 1500f)     // 0.5–1.5s
    val pBrandReveal = segment(tMs, 1500f, 2500f)   // 1.5–2.5s
    val pTransition = segment(tMs, 2500f, 3200f)    // 2.5–3.2s

    val bgAlpha = if (tMs < 2500f) 1f else 1f - easeInOutCubic(pTransition)
    val liftEase = easeInOutCubic(pTransition)

    val density = LocalDensity.current
    val liftDistancePx = with(density) { 210.dp.toPx() }
    val wordmarkRisePx = with(density) { 14.dp.toPx() }

    val logoReveal = easeOutCubic(segment(tMs, 1580f, 2220f))
    val wordmarkReveal = easeOutCubic(segment(tMs, 1780f, 2400f))
    val wordmarkExit = 1f - easeOutCubic(segment(tMs, 2500f, 2900f))
    val emblemExit = 1f - easeInCubic(segment(tMs, 2760f, 3200f))

    val balancedWordmark = remember {
        buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = SoftSilver,
                    fontWeight = FontWeight.Light
                )
            ) {
                append("Aura")
            }
            withStyle(
                SpanStyle(
                    color = RoyalLavender,
                    fontWeight = FontWeight.SemiBold
                )
            ) {
                append("Med")
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { }
            },
        contentAlignment = Alignment.Center
    ) {
        // Pure Charcoal Black backdrop fading naturally into the live login/home screen
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(color = CharcoalBg, alpha = bgAlpha)
        }

        // Centered emblem + wordmark stack that lifts smoothly upward in 2.5–3.2s
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                translationY = -liftDistancePx * liftEase
                val scale = lerp(1.0f, 0.56f, liftEase)
                scaleX = scale
                scaleY = scale
            }
        ) {
            Box(
                modifier = Modifier.size(168.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(emblemExit)
                ) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f

                    // ── Ambient subtle lavender aura behind orb / ring / emblem ──
                    val auraStrength = when {
                        tMs < 500f -> easeOutCubic(pOrbAppear) * 0.34f
                        tMs < 1500f -> lerp(0.34f, 0.42f, easeInOutCubic(pRingExpand))
                        tMs < 2500f -> lerp(0.42f, 0.32f, easeInOutCubic(pBrandReveal))
                        else -> lerp(0.32f, 0f, easeInOutCubic(pTransition))
                    }
                    val auraRadius = lerp(38.dp.toPx(), 82.dp.toPx(), easeOutCubic(segment(tMs, 0f, 1500f)))
                    if (auraStrength > 0.005f) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    LightLavender.copy(alpha = auraStrength * 0.7f),
                                    RoyalLavender.copy(alpha = auraStrength * 0.4f),
                                    Color.Transparent
                                ),
                                center = Offset(cx, cy),
                                radius = auraRadius
                            ),
                            radius = auraRadius,
                            center = Offset(cx, cy)
                        )
                    }

                    // ── Phase 1 (0.0–0.5s): Soft lavender glowing orb ──
                    if (tMs < 1150f) {
                        val orbIn = easeOutCubic(pOrbAppear)
                        val orbFadeOut = 1f - easeInOutCubic(segment(tMs, 520f, 1080f))
                        val orbAlpha = (orbIn * orbFadeOut).coerceIn(0f, 1f)
                        val orbRadius = lerp(5.dp.toPx(), 13.dp.toPx(), orbIn) +
                            easeOutCubic(segment(tMs, 500f, 1050f)) * 18.dp.toPx()

                        if (orbAlpha > 0.01f) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        LightLavender.copy(alpha = orbAlpha * 0.95f),
                                        RoyalLavender.copy(alpha = orbAlpha * 0.75f),
                                        Color.Transparent
                                    ),
                                    center = Offset(cx, cy),
                                    radius = orbRadius * 1.9f
                                ),
                                radius = orbRadius * 1.9f,
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = LightLavender.copy(alpha = orbAlpha),
                                radius = orbRadius * 0.58f,
                                center = Offset(cx, cy)
                            )
                        }
                    }

                    // ── Phase 2 (0.5–1.5s) -> Morph into Phase 3 (1.5–2.5s): Rotating glowing circular ring ──
                    if (tMs in 480f..2260f) {
                        val expandEase = easeInOutCubic(pRingExpand)
                        val morphOut = easeInOutCubic(segment(tMs, 1500f, 2180f))
                        val ringAlpha = (easeOutCubic(segment(tMs, 500f, 760f)) * (1f - morphOut)).coerceIn(0f, 1f)
                        val ringRadius = lerp(12.dp.toPx(), 54.dp.toPx(), expandEase) *
                            lerp(1f, 0.80f, morphOut)
                        val ringStroke = lerp(8.dp.toPx(), 3.2.dp.toPx(), expandEase)

                        if (ringAlpha > 0.01f) {
                            val rotationDeg = lerp(0f, 210f, easeInOutCubic(segment(tMs, 500f, 2200f)))

                            // Soft glowing outer halo ring
                            drawCircle(
                                color = RoyalLavender.copy(alpha = ringAlpha * 0.28f),
                                radius = ringRadius,
                                center = Offset(cx, cy),
                                style = Stroke(width = ringStroke * 3.8f)
                            )

                            rotate(degrees = rotationDeg, pivot = Offset(cx, cy)) {
                                // Base continuous subtle ring
                                drawCircle(
                                    color = RoyalLavender.copy(alpha = ringAlpha * 0.35f),
                                    radius = ringRadius,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = ringStroke * 0.85f)
                                )
                                // Primary luminous sweeping arc
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        0.0f to Color.Transparent,
                                        0.28f to RoyalLavender.copy(alpha = ringAlpha * 0.85f),
                                        0.62f to LightLavender.copy(alpha = ringAlpha),
                                        0.85f to RoyalLavender.copy(alpha = ringAlpha * 0.45f),
                                        1.0f to Color.Transparent
                                    ),
                                    startAngle = -90f,
                                    sweepAngle = 290f,
                                    useCenter = false,
                                    topLeft = Offset(cx - ringRadius, cy - ringRadius),
                                    size = Size(ringRadius * 2f, ringRadius * 2f),
                                    style = Stroke(width = ringStroke, cap = StrokeCap.Round)
                                )
                                // Secondary delicate opposing accent arc
                                val innerR = ringRadius - 9.dp.toPx()
                                if (innerR > 4f && expandEase > 0.2f) {
                                    drawArc(
                                        color = LightLavender.copy(alpha = ringAlpha * 0.40f * expandEase),
                                        startAngle = 110f,
                                        sweepAngle = 82f,
                                        useCenter = false,
                                        topLeft = Offset(cx - innerR, cy - innerR),
                                        size = Size(innerR * 2f, innerR * 2f),
                                        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }
                            }
                        }
                    }

                    // ── Phase 3 (1.5–2.5s): Refined geometric medical plus + capsule emblem ──
                    if (logoReveal > 0.01f) {
                        val symbolScale = lerp(0.76f, 1.0f, logoReveal)
                        val subtlePulse = 1f + 0.025f * sin(segment(tMs, 2000f, 2500f) * Math.PI).toFloat()
                        val finalScale = symbolScale * subtlePulse

                        // Soft rim halo behind emblem
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    LightLavender.copy(alpha = logoReveal * 0.26f),
                                    RoyalLavender.copy(alpha = logoReveal * 0.14f),
                                    Color.Transparent
                                ),
                                center = Offset(cx, cy),
                                radius = 64.dp.toPx()
                            ),
                            radius = 64.dp.toPx(),
                            center = Offset(cx, cy)
                        )

                        // Minimal rounded squircle housing
                        val badgeSize = 86.dp.toPx() * finalScale
                        val badgeCorner = 24.dp.toPx() * finalScale
                        val badgeTopLeft = Offset(cx - badgeSize / 2f, cy - badgeSize / 2f)

                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF232638).copy(alpha = logoReveal),
                                    CharcoalBg.copy(alpha = logoReveal)
                                ),
                                start = badgeTopLeft,
                                end = Offset(badgeTopLeft.x + badgeSize, badgeTopLeft.y + badgeSize)
                            ),
                            topLeft = badgeTopLeft,
                            size = Size(badgeSize, badgeSize),
                            cornerRadius = CornerRadius(badgeCorner, badgeCorner)
                        )
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    LightLavender.copy(alpha = logoReveal * 0.65f),
                                    RoyalLavender.copy(alpha = logoReveal * 0.30f)
                                ),
                                start = badgeTopLeft,
                                end = Offset(badgeTopLeft.x + badgeSize, badgeTopLeft.y + badgeSize)
                            ),
                            topLeft = badgeTopLeft,
                            size = Size(badgeSize, badgeSize),
                            cornerRadius = CornerRadius(badgeCorner, badgeCorner),
                            style = Stroke(width = 1.4.dp.toPx())
                        )

                        drawMedicalPlusCapsuleSymbol(
                            cx = cx,
                            cy = cy,
                            armLength = 48.dp.toPx() * finalScale,
                            armThickness = 17.dp.toPx() * finalScale,
                            alpha = logoReveal
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Balanced "Aura" + "Med" wordmark beneath the vector symbol
            Text(
                text = balancedWordmark,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 34.sp,
                    letterSpacing = 1.2.sp
                ),
                modifier = Modifier
                    .alpha(wordmarkReveal * wordmarkExit)
                    .graphicsLayer {
                        translationY = wordmarkRisePx * (1f - wordmarkReveal)
                    }
            )
        }
    }
}

private fun DrawScope.drawMedicalPlusCapsuleSymbol(
    cx: Float,
    cy: Float,
    armLength: Float,
    armThickness: Float,
    alpha: Float
) {
    val cr = armThickness * 0.34f
    val crossBrush = Brush.linearGradient(
        colors = listOf(
            LightLavender.copy(alpha = alpha),
            RoyalLavender.copy(alpha = alpha)
        ),
        start = Offset(cx - armLength / 2f, cy - armLength / 2f),
        end = Offset(cx + armLength / 2f, cy + armLength / 2f)
    )

    // Vertical bar
    drawRoundRect(
        brush = crossBrush,
        topLeft = Offset(cx - armThickness / 2f, cy - armLength / 2f),
        size = Size(armThickness, armLength),
        cornerRadius = CornerRadius(cr, cr)
    )
    // Horizontal bar
    drawRoundRect(
        brush = crossBrush,
        topLeft = Offset(cx - armLength / 2f, cy - armThickness / 2f),
        size = Size(armLength, armThickness),
        cornerRadius = CornerRadius(cr, cr)
    )

    // Recessed Charcoal capsule cavity nestled cleanly at the center of the plus
    val capW = armThickness * 1.48f
    val capH = armThickness * 0.72f
    val capR = capH / 2f
    val gap = 2.dp.toPx()

    rotate(degrees = -45f, pivot = Offset(cx, cy)) {
        // Dark cutout ring around the capsule
        drawRoundRect(
            color = CharcoalBg.copy(alpha = alpha),
            topLeft = Offset(cx - (capW + gap * 2f) / 2f, cy - (capH + gap * 2f) / 2f),
            size = Size(capW + gap * 2f, capH + gap * 2f),
            cornerRadius = CornerRadius(capR + gap, capR + gap)
        )
        // Left half: Soft Silver
        val leftHalfPath = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = cx - capW / 2f,
                    top = cy - capH / 2f,
                    right = cx - 0.5f,
                    bottom = cy + capH / 2f,
                    topLeftCornerRadius = CornerRadius(capR, capR),
                    bottomLeftCornerRadius = CornerRadius(capR, capR)
                )
            )
        }
        drawPath(path = leftHalfPath, color = SoftSilver.copy(alpha = alpha))

        // Right half: Royal Lavender
        val rightHalfPath = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = cx + 0.5f,
                    top = cy - capH / 2f,
                    right = cx + capW / 2f,
                    bottom = cy + capH / 2f,
                    topRightCornerRadius = CornerRadius(capR, capR),
                    bottomRightCornerRadius = CornerRadius(capR, capR)
                )
            )
        }
        drawPath(path = rightHalfPath, color = RoyalLavender.copy(alpha = alpha))
    }
}

private fun segment(value: Float, start: Float, end: Float): Float {
    if (end <= start) return 1f
    return ((value - start) / (end - start)).coerceIn(0f, 1f)
}

private fun lerp(start: Float, end: Float, fraction: Float): Float =
    start + (end - start) * fraction

private fun easeOutCubic(x: Float): Float = 1f - (1f - x).pow(3)

private fun easeInCubic(x: Float): Float = x * x * x

private fun easeInOutCubic(x: Float): Float =
    if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).pow(3) / 2f
