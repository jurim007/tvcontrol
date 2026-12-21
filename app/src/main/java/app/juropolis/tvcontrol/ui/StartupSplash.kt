package app.juropolis.tvcontrol.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

private val SplashBackground = Color(0xFF07070D)
private val LogoLavender = Color(0xFFB4B1FB)
private val LogoRed = Color(0xFFFD4B5E)

/** Eases out past the target and settles back, for parts that pop into place. */
private val PopEasing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

/** The intro's length; the logo then sends out its signal until the app is ready. */
private const val INTRO_MS = 1_000
/** The screen stays at least this long, so it never just flashes. */
private const val MIN_SHOW_MS = 900L
/** And never longer than this: past it, the remote opens showing that it's still connecting. */
private const val MAX_SHOW_MS = 1_600L
private const val EXIT_MS = 280

/**
 * The startup screen: the app's logo builds itself up (ring, arrows, the red OK button, then the
 * signal arcs) while the app connects to the TV in the background. It leaves once [ready], or
 * after [MAX_SHOW_MS] at most, and then calls [onFinished].
 */
@Composable
internal fun StartupSplash(ready: Boolean, onFinished: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberRemoteHaptics()
    val currentReady by rememberUpdatedState(ready)
    val currentOnFinished by rememberUpdatedState(onFinished)
    val intro = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        val shownAt = SystemClock.elapsedRealtime()
        intro.animateTo(1f, tween(INTRO_MS, easing = LinearEasing))
        val minLeft = MIN_SHOW_MS - (SystemClock.elapsedRealtime() - shownAt)
        if (minLeft > 0) delay(minLeft)
        val maxLeft = MAX_SHOW_MS - (SystemClock.elapsedRealtime() - shownAt)
        withTimeoutOrNull(maxLeft.coerceAtLeast(0)) { snapshotFlow { currentReady }.first { it } }
        exit.animateTo(1f, tween(EXIT_MS, easing = FastOutSlowInEasing))
        currentOnFinished()
    }
    // A soft tap as the red OK button lands.
    LaunchedEffect(Unit) {
        snapshotFlow { intro.value >= 0.55f }.first { it }
        haptics.play(Haptic.TICK)
    }

    val idle = rememberInfiniteTransition(label = "splash signal")
    val wave by idle.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_200, easing = LinearEasing), RepeatMode.Restart),
        label = "splash wave",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 1f - exit.value }
            .background(SplashBackground)
            // Presses wait until the remote is showing.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(width = 150.dp, height = 224.dp)
                .graphicsLayer {
                    val grow = 1f + 0.08f * exit.value
                    scaleX = grow
                    scaleY = grow
                },
        ) {
            val elapsedMs = intro.value * INTRO_MS
            val idleMix = ((elapsedMs - 900f) / 100f).coerceIn(0f, 1f)
            // The logo is drawn in the 768-unit space of the app icon, around its visible part.
            val unit = size.width / LOGO_WIDTH
            scale(unit, unit, pivot = Offset.Zero) {
                translate(-LOGO_LEFT, -LOGO_TOP) {
                    drawRing(phase(elapsedMs, 0f, 450f, FastOutSlowInEasing))
                    ARROWS.forEachIndexed { index, arrow ->
                        drawPop(arrow.center, phase(elapsedMs, 250f + index * 50f, 260f, PopEasing)) {
                            drawArrow(arrow.points)
                        }
                    }
                    drawOkButton(phase(elapsedMs, 380f, 320f, PopEasing), if (idleMix > 0f) wave else -1f)
                    ARCS.forEachIndexed { index, arc ->
                        val shown = phase(elapsedMs, 550f + index * 100f, 250f, FastOutSlowInEasing)
                        // Once built, the arcs light up one after another, like a signal going out.
                        val pulse = 0.5f + 0.5f * sin(((wave - index * 0.18f) * 2f * Math.PI).toFloat())
                        val alpha = shown * (1f - idleMix * 0.45f * (1f - pulse))
                        drawArc(arc, alpha, lift = (1f - shown) * 14f)
                    }
                }
            }
        }
    }
}

private fun phase(elapsedMs: Float, startMs: Float, durationMs: Float, easing: androidx.compose.animation.core.Easing): Float {
    val linear = ((elapsedMs - startMs) / durationMs).coerceIn(0f, 1f)
    return easing.transform(linear)
}

// The logo's shapes, measured from the app icon (768 × 768).
private const val LOGO_LEFT = 190f
private const val LOGO_TOP = 95f
private const val LOGO_WIDTH = 388f
private const val STROKE = 26f
private val RING_CENTER = Offset(384f, 475.5f)
private const val RING_RADIUS = 168.5f
private val OK_CENTER = Offset(385f, 473.5f)
private const val OK_RADIUS = 35f

private class SignalArc(val left: Offset, val top: Offset)

/** Smallest to largest: each runs from its left end, over its top, to the mirrored right end. */
private val ARCS = listOf(
    SignalArc(left = Offset(336f, 255f), top = Offset(384f, 243f)),
    SignalArc(left = Offset(290f, 214f), top = Offset(384f, 184f)),
    SignalArc(left = Offset(247f, 168f), top = Offset(384f, 121f)),
)

private class Arrow(val center: Offset, val points: List<Offset>)

/** Up, right, down, left. */
private val ARROWS = listOf(
    Arrow(Offset(385f, 375f), listOf(Offset(385f, 350f), Offset(409f, 388f), Offset(361f, 388f))),
    Arrow(Offset(480f, 473f), listOf(Offset(504f, 473f), Offset(467f, 448f), Offset(467f, 498f))),
    Arrow(Offset(385f, 570f), listOf(Offset(385f, 595f), Offset(409f, 557f), Offset(361f, 557f))),
    Arrow(Offset(290f, 473f), listOf(Offset(267f, 473f), Offset(303f, 448f), Offset(303f, 498f))),
)

/** The ring draws itself around from the top. */
private fun DrawScope.drawRing(progress: Float) {
    if (progress <= 0f) return
    val diameter = RING_RADIUS * 2
    drawArc(
        color = LogoLavender,
        startAngle = -90f,
        sweepAngle = 360f * progress,
        useCenter = false,
        topLeft = Offset(RING_CENTER.x - RING_RADIUS, RING_CENTER.y - RING_RADIUS),
        size = Size(diameter, diameter),
        style = Stroke(width = STROKE, cap = if (progress < 1f) StrokeCap.Round else StrokeCap.Butt),
    )
}

/** Draws [content] grown from nothing around [center] as [progress] goes from 0 to 1. */
private inline fun DrawScope.drawPop(center: Offset, progress: Float, content: DrawScope.() -> Unit) {
    if (progress <= 0f) return
    scale(progress, progress, pivot = center) { content() }
}

private fun DrawScope.drawArrow(points: List<Offset>) {
    val path = Path().apply {
        moveTo(points[0].x, points[0].y)
        points.drop(1).forEach { lineTo(it.x, it.y) }
        close()
    }
    drawPath(path, LogoLavender)
    // A thin round-joined outline rounds the corners, as in the icon.
    drawPath(path, LogoLavender, style = Stroke(width = 10f, join = StrokeJoin.Round))
}

/** The red OK button pops in; while waiting, a soft ring keeps spreading out from it. */
private fun DrawScope.drawOkButton(progress: Float, wave: Float) {
    if (progress <= 0f) return
    if (wave >= 0f) {
        drawCircle(
            color = LogoRed.copy(alpha = 0.32f * (1f - wave)),
            radius = OK_RADIUS * (1f + 0.9f * wave),
            center = OK_CENTER,
        )
    }
    drawCircle(LogoRed, radius = OK_RADIUS * progress, center = OK_CENTER)
}

/** One signal arc, through its two ends and its top, rising [lift] units into place. */
private fun DrawScope.drawArc(arc: SignalArc, alpha: Float, lift: Float) {
    if (alpha <= 0f) return
    val dx = arc.top.x - arc.left.x
    // The circle through both ends and the top has its center straight below the top.
    val centerY = (dx * dx + arc.left.y * arc.left.y - arc.top.y * arc.top.y) / (2 * (arc.left.y - arc.top.y))
    val radius = centerY - arc.top.y
    val startAngle = Math.toDegrees(atan2((arc.left.y - centerY).toDouble(), -dx.toDouble())).toFloat()
    drawArc(
        color = LogoLavender.copy(alpha = alpha.coerceIn(0f, 1f)),
        startAngle = startAngle,
        sweepAngle = -180f - 2 * startAngle,
        useCenter = false,
        topLeft = Offset(arc.top.x - radius, centerY - radius + lift),
        size = Size(radius * 2, radius * 2),
        style = Stroke(width = STROKE, cap = StrokeCap.Round),
    )
}
