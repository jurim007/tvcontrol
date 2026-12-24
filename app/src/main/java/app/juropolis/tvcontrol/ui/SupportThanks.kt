package app.juropolis.tvcontrol.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.juropolis.tvcontrol.ui.theme.RemoteAccent
import app.juropolis.tvcontrol.ui.theme.RemoteBorder
import app.juropolis.tvcontrol.ui.theme.RemoteMuted
import app.juropolis.tvcontrol.ui.theme.RemoteText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

private val CardShape = RoundedCornerShape(30.dp)
private val Pink = Color(0xFFFF8FC4)
private val Gold = Color(0xFFFFD77A)
private val Sky = Color(0xFF9AD8FF)
private val ConfettiColors = listOf(RemoteAccent, Pink, Gold, Sky, Color.White, RemoteAccent, Pink)

/**
 * Celebrates a completed support purchase: the heart pops in and keeps beating, glow rings ripple
 * out, and a burst of hearts, confetti and sparkles falls across the screen.
 */
@Composable
internal fun SupportThanksDialog(onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        KeepDialogFullScreen()
        val haptics = LocalHapticFeedback.current
        val scrim = remember { Animatable(0f) }
        val heartPop = remember { Animatable(0f) }
        val rings = remember { Animatable(0f) }
        val burst = remember { Animatable(0f) }
        val reveal = remember { List(4) { Animatable(0f) } }
        var heartCenter by remember { mutableStateOf<Offset?>(null) }
        var canDismiss by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            launch { scrim.animateTo(1f, tween(320)) }
            delay(140)
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            launch { heartPop.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessLow)) }
            launch { rings.animateTo(1f, tween(1300, easing = FastOutSlowInEasing)) }
            launch { burst.animateTo(1f, tween(BurstMillis, easing = LinearEasing)) }
            reveal.forEach { step ->
                delay(110)
                launch { step.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
            }
            delay(250)
            canDismiss = true
        }

        val beat = rememberInfiniteTransition(label = "heartbeat").animateFloat(
            initialValue = 1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                keyframes {
                    durationMillis = 1500
                    1f at 0
                    1.09f at 140
                    1f at 300
                    1.06f at 440
                    1f at 640
                },
                RepeatMode.Restart,
            ),
            label = "heartbeat scale",
        )
        val particles = remember { confettiBurst(Random(System.nanoTime())) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = scrim.value }
                .background(Color(0xCC05050A))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { if (canDismiss) onDismiss() },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 400.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val scale = 0.92f + 0.08f * scrim.value
                        scaleX = scale
                        scaleY = scale
                    }
                    .background(
                        Brush.linearGradient(listOf(Color(0xF21B1D30), Color(0xF211121E), Color(0xF20D0E19))),
                        CardShape,
                    )
                    .border(1.dp, RemoteBorder, CardShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(horizontal = 24.dp, vertical = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(132.dp)
                        .onGloballyPositioned { heartCenter = it.boundsInRoot().center }
                        .drawBehind { drawRipples(rings.value, beat.value) },
                ) {
                    val shape = RoundedCornerShape(30.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(92.dp)
                            .graphicsLayer {
                                val scale = heartPop.value * beat.value
                                scaleX = scale
                                scaleY = scale
                                rotationZ = (1f - heartPop.value) * -18f
                            }
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF3A3870), Color(0xFF26254A))),
                                shape,
                            )
                            .border(1.dp, RemoteAccent.copy(alpha = 0.35f), shape),
                    ) {
                        Icon(
                            Icons.Filled.Favorite,
                            contentDescription = null,
                            tint = RemoteAccent,
                            modifier = Modifier.size(50.dp),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Thank you!",
                    style = TextStyle(
                        brush = Brush.linearGradient(listOf(Color.White, RemoteAccent, Pink)),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    modifier = Modifier.revealed(reveal[0].value),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "You’re now a TVControl supporter. The banner is gone for good, " +
                        "and your support keeps the app improving.",
                    color = RemoteMuted,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.revealed(reveal[1].value),
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .revealed(reveal[2].value)
                        .background(RemoteAccent.copy(alpha = 0.12f), CircleShape)
                        .border(1.dp, RemoteAccent.copy(alpha = 0.35f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Icon(Icons.Filled.Favorite, contentDescription = null, tint = Pink, modifier = Modifier.size(15.dp))
                    Text("Lifetime supporter", color = RemoteText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .revealed(reveal[3].value)
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RemoteAccent,
                        contentColor = Color(0xFF15142A),
                    ),
                ) {
                    Text("Done", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            // Drawn above the card; it takes no touches.
            Canvas(Modifier.fillMaxSize()) {
                val origin = heartCenter ?: return@Canvas
                drawBurst(particles, origin, burst.value)
            }
        }
    }
}

/** Fades and lifts content in as [progress] goes from 0 to 1. */
private fun Modifier.revealed(progress: Float): Modifier = graphicsLayer {
    alpha = progress
    translationY = (1f - progress) * 18.dp.toPx()
}

/** Two glow rings that ripple out from the heart once, over a soft glow that breathes with it. */
private fun DrawScope.drawRipples(progress: Float, beat: Float) {
    val base = size.minDimension * 0.36f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(RemoteAccent.copy(alpha = 0.30f * (0.7f + 3f * (beat - 1f))), Color.Transparent),
            center = center,
            radius = size.minDimension * 0.62f,
        ),
        radius = size.minDimension * 0.62f,
    )
    for (ring in 0..1) {
        val t = ((progress - ring * 0.18f) / 0.82f).coerceIn(0f, 1f)
        if (t <= 0f || t >= 1f) continue
        drawCircle(
            color = (if (ring == 0) RemoteAccent else Pink).copy(alpha = 0.55f * (1f - t)),
            radius = base + base * 1.6f * t,
            style = Stroke(width = (3.dp.toPx() * (1f - t)).coerceAtLeast(0.5f)),
        )
    }
}

private const val BurstMillis = 2300
private const val BurstSeconds = BurstMillis / 1000f

private enum class Shape { HEART, CONFETTI, SPARKLE }

private class Particle(
    val angle: Float,
    val speed: Float,
    val size: Float,
    val spin: Float,
    val startRotation: Float,
    val color: Color,
    val shape: Shape,
    val delay: Float,
    val wobble: Float,
)

/** About fifty pieces flying out from the heart, most of them upwards. */
private fun confettiBurst(random: Random): List<Particle> = List(52) { index ->
    val upward = -PI.toFloat() / 2f
    val spread = if (index % 4 == 0) PI.toFloat() else PI.toFloat() * 0.62f
    Particle(
        angle = upward + (random.nextFloat() - 0.5f) * 2f * spread,
        speed = 0.55f + random.nextFloat() * 0.75f,
        size = 0.7f + random.nextFloat() * 0.8f,
        spin = (random.nextFloat() - 0.5f) * 720f,
        startRotation = random.nextFloat() * 360f,
        color = ConfettiColors[random.nextInt(ConfettiColors.size)],
        shape = when {
            index % 3 == 0 -> Shape.HEART
            index % 3 == 1 -> Shape.CONFETTI
            else -> Shape.SPARKLE
        },
        delay = if (index < 36) 0f else 0.12f + random.nextFloat() * 0.1f,
        wobble = random.nextFloat() * 2f * PI.toFloat(),
    )
}

private fun DrawScope.drawBurst(particles: List<Particle>, origin: Offset, progress: Float) {
    if (progress <= 0f || progress >= 1f) return
    val reach = size.minDimension * 1.6f
    val gravity = size.height * 0.55f
    val drag = 2.4f
    val unit = 9.dp.toPx()
    particles.forEach { p ->
        val t = progress * BurstSeconds - p.delay
        if (t <= 0f) return@forEach
        // Fast out of the heart, slowed by air, then pulled down.
        val travel = reach * p.speed * (1f - exp(-drag * t)) / 1.6f
        val x = origin.x + cos(p.angle) * travel + sin(t * 5f + p.wobble) * unit * 0.6f
        val y = origin.y + sin(p.angle) * travel + 0.5f * gravity * t * t
        val life = t / (BurstSeconds - p.delay)
        val alpha = (1f - life * life).coerceIn(0f, 1f) * (t / 0.08f).coerceAtMost(1f)
        val color = p.color.copy(alpha = alpha)
        val rotation = p.startRotation + p.spin * t
        val s = unit * p.size
        translate(x, y) {
            rotate(rotation, pivot = Offset.Zero) {
                when (p.shape) {
                    Shape.HEART -> scale(s * 1.5f, s * 1.5f, pivot = Offset.Zero) {
                        translate(-0.5f, -0.5f) { drawPath(UnitHeart, color) }
                    }
                    Shape.CONFETTI -> {
                        // A flat strip that flips as it falls.
                        val height = s * 1.5f * abs(cos(t * 9f + p.wobble)).coerceAtLeast(0.08f)
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(-s * 0.35f, -height / 2f),
                            size = Size(s * 0.7f, height),
                            cornerRadius = CornerRadius(s * 0.15f),
                        )
                    }
                    Shape.SPARKLE -> {
                        val twinkle = 0.6f + 0.4f * sin(t * 14f + p.wobble)
                        drawSparkle(color.copy(alpha = alpha * twinkle), s * 0.75f)
                    }
                }
            }
        }
    }
}

/** A four-pointed star. */
private fun DrawScope.drawSparkle(color: Color, radius: Float) {
    val inner = radius * 0.28f
    val path = Path().apply {
        for (i in 0 until 8) {
            val r = if (i % 2 == 0) radius else inner
            val a = i * PI.toFloat() / 4f - PI.toFloat() / 2f
            if (i == 0) moveTo(cos(a) * r, sin(a) * r) else lineTo(cos(a) * r, sin(a) * r)
        }
        close()
    }
    drawPath(path, color)
}

/** A heart in a 1 × 1 box. */
private val UnitHeart = Path().apply {
    moveTo(0.5f, 0.9f)
    cubicTo(0.1f, 0.62f, -0.06f, 0.3f, 0.2f, 0.14f)
    cubicTo(0.34f, 0.05f, 0.46f, 0.12f, 0.5f, 0.24f)
    cubicTo(0.54f, 0.12f, 0.66f, 0.05f, 0.8f, 0.14f)
    cubicTo(1.06f, 0.3f, 0.9f, 0.62f, 0.5f, 0.9f)
    close()
}
