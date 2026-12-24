package app.juropolis.tvcontrol.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AllInclusive
import androidx.compose.material.icons.outlined.DesktopAccessDisabled
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.juropolis.tvcontrol.ui.theme.RemoteAccent
import app.juropolis.tvcontrol.ui.theme.RemoteBorder
import app.juropolis.tvcontrol.ui.theme.RemoteMuted
import app.juropolis.tvcontrol.ui.theme.RemoteText

private val SheetShape = RoundedCornerShape(28.dp)

/**
 * Offers the optional one-time support purchase, in the same glass style as Remote settings.
 * [price] is Google Play's formatted price, or null until it loads; the button then shows no price.
 */
@Composable
internal fun SupportSheet(
    price: String?,
    onPurchase: () -> Unit,
    onRestore: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        KeepDialogFullScreen()
        SizeDialogWindow(maxWidth = 440.dp)
        val entrance = remember { Animatable(0f) }
        LaunchedEffect(Unit) { entrance.animateTo(1f, tween(260, easing = FastOutSlowInEasing)) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = dialogMaxHeight())
                .graphicsLayer {
                    alpha = entrance.value
                    val scale = 0.94f + 0.06f * entrance.value
                    scaleX = scale
                    scaleY = scale
                    translationY = (1f - entrance.value) * 24.dp.toPx()
                }
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xF01B1D30), Color(0xF011121E), Color(0xF00D0E19)),
                    ),
                    SheetShape,
                )
                .border(1.dp, RemoteBorder, SheetShape),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Only this part scrolls, on small screens or with large text; the buttons stay in view.
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, top = 24.dp, end = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.heartHalo()) {
                    SupportHeart(Modifier.size(76.dp), iconSize = 42.dp, corner = 24.dp)
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Support TVControl",
                    color = RemoteText,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Remove this banner permanently and support the ongoing development of the app.",
                    color = RemoteMuted,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0x6611121E), RoundedCornerShape(22.dp))
                        .border(1.dp, RemoteBorder.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    SupportPerk(Icons.Outlined.DesktopAccessDisabled, "Remove this banner", "It won’t show again.")
                    PerkDivider()
                    SupportPerk(Icons.Outlined.AllInclusive, "Lifetime license", "One-time payment, no subscription.")
                    PerkDivider()
                    SupportPerk(Icons.Outlined.RocketLaunch, "Support development", "Help keep TVControl improving.")
                }
            }
            Column(
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(22.dp))
                Button(
                    onClick = onPurchase,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RemoteAccent,
                        contentColor = Color(0xFF15142A),
                    ),
                ) {
                    // One line always: with large text it shrinks a little rather than cutting the price off.
                    Text(
                        text = buildAnnotatedString {
                            append("Continue to Purchase")
                            if (price != null) {
                                withStyle(SpanStyle(fontWeight = FontWeight.Normal)) { append("  ·  ") }
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 1.06.em)) { append(price) }
                            }
                        },
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 16.sp, stepSize = 0.5.sp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    shape = CircleShape,
                    border = androidx.compose.foundation.BorderStroke(1.dp, RemoteBorder),
                ) {
                    Text("Not Now", color = RemoteAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onRestore) {
                    Text("Restore purchase", color = RemoteMuted, fontSize = 14.sp)
                }
                Text(
                    text = "One-time purchase through Google Play.",
                    color = RemoteMuted.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun SupportPerk(icon: ImageVector, title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = RemoteAccent, modifier = Modifier.size(28.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = RemoteText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = RemoteMuted, fontSize = 13.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun PerkDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 44.dp),
        color = RemoteBorder.copy(alpha = 0.55f),
    )
}

/** A soft accent glow behind the heart tile. */
private fun Modifier.heartHalo(): Modifier = drawBehind {
    drawCircle(
        brush = Brush.radialGradient(
            listOf(RemoteAccent.copy(alpha = 0.22f), Color.Transparent),
            center = Offset(size.width / 2, size.height / 2),
            radius = size.maxDimension * 0.95f,
        ),
        radius = size.maxDimension * 0.95f,
    )
}
