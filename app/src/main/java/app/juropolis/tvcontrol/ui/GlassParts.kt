package app.juropolis.tvcontrol.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.juropolis.tvcontrol.ui.theme.RemoteAccent
import app.juropolis.tvcontrol.ui.theme.RemoteBorder
import app.juropolis.tvcontrol.ui.theme.RemoteMuted
import app.juropolis.tvcontrol.ui.theme.RemoteSurface
import app.juropolis.tvcontrol.ui.theme.RemoteText

/*
 * The building blocks every window in the app is made of, so they all look like one family: the
 * see-through glass card, its header, its text fields and its buttons.
 */

internal val GlassCardShape = RoundedCornerShape(28.dp)
internal val GlassRowShape = RoundedCornerShape(18.dp)
private val PillShape = RoundedCornerShape(16.dp)
internal val SuccessTint = Color(0xFF52D18A)
internal val ProblemTint = Color(0xFFFF9A9A)

/** Text and icons on top of [RemoteAccent]. */
internal val OnAccent = Color(0xFF14152A)

/** The see-through glass of every window; the remote shows faintly behind it. */
internal fun Modifier.glassCard(): Modifier = this
    .clip(GlassCardShape)
    .background(Brush.linearGradient(listOf(Color(0xF01B1D30), Color(0xF011121E), Color(0xF00D0E19))))
    .border(1.dp, RemoteBorder, GlassCardShape)

/** A small window on the glass card, as tall as its content; larger content scrolls. */
@Composable
internal fun GlassDialog(
    onDismissRequest: () -> Unit,
    maxWidth: Dp = 420.dp,
    dismissOnTapOutside: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = dismissOnTapOutside),
    ) {
        ResizeDialogForKeyboard()
        KeepDialogFullScreen()
        SizeDialogWindow(maxWidth = maxWidth)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = dialogMaxHeight())
                .glassCard()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            content = content,
        )
    }
}

/** A window's header: what it is, more about it below, and a close button if [onClose] is given. */
@Composable
internal fun GlassHeader(
    title: String,
    subtitle: String?,
    onClose: (() -> Unit)?,
    leading: @Composable () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        leading()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            AnimatedContent(targetState = title, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) }, label = "title") {
                Text(it, color = RemoteText, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
            }
            if (subtitle != null) {
                Text(subtitle, color = RemoteMuted, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (onClose != null) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClickLabel = "Close", role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Close, contentDescription = "Close", tint = RemoteMuted, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** An icon in a tinted circle. With [onClick] it's a button, such as Back, described by [description]. */
@Composable
internal fun IconBadge(
    icon: ImageVector,
    tint: Color = RemoteAccent,
    size: Int = 42,
    description: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.13f), CircleShape)
            .border(1.dp, tint.copy(alpha = 0.28f), CircleShape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size((size * 0.52f).dp))
    }
}

/** How much a [PillButton] stands out. */
internal enum class PillStyle {
    PLAIN,

    /** The window's main action. */
    ACCENT,

    /** An action that removes something. */
    DANGER,
}

@Composable
internal fun PillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PillStyle = PillStyle.PLAIN,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val background = when (style) {
        PillStyle.PLAIN -> RemoteSurface
        PillStyle.ACCENT -> RemoteAccent
        PillStyle.DANGER -> ProblemTint.copy(alpha = 0.14f)
    }
    val border = when (style) {
        PillStyle.PLAIN -> RemoteBorder.copy(alpha = 0.55f)
        PillStyle.ACCENT -> RemoteAccent
        PillStyle.DANGER -> ProblemTint.copy(alpha = 0.45f)
    }
    val content = when (style) {
        PillStyle.PLAIN -> RemoteText
        PillStyle.ACCENT -> OnAccent
        PillStyle.DANGER -> ProblemTint
    }
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(PillShape)
            .background(background)
            .border(1.dp, border, PillShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, color = content, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

/** Buttons side by side, all as tall as the tallest: a long label wraps when the text is large. */
@Composable
internal fun PillRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** This text size, growing with the phone's text size only up to [limit], for controls of a fixed size. */
@Composable
internal fun TextUnit.scaledUpTo(limit: Float): TextUnit {
    val fontScale = LocalDensity.current.fontScale
    return if (fontScale <= limit) this else this * (limit / fontScale)
}

/** A text field with its [label] above it, like the ones for typing on the TV and adding one by address. */
@Composable
internal fun GlassTextField(
    label: String,
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    var focused by remember { mutableStateOf(false) }
    val border by animateColorAsState(
        targetValue = if (focused) RemoteAccent.copy(alpha = 0.6f) else RemoteBorder.copy(alpha = 0.55f),
        animationSpec = tween(160),
        label = "field border",
    )
    Column {
        Text(label, color = RemoteMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(8.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = RemoteText, fontSize = 16.sp),
            cursorBrush = SolidColor(RemoteAccent),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            modifier = modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                .semantics { contentDescription = label },
            // The whole box belongs to the field, so a tap anywhere in it starts typing.
            decorationBox = { field ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clip(GlassRowShape)
                        .background(RemoteSurface)
                        .border(1.dp, border, GlassRowShape)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.text.isEmpty() && placeholder.isNotEmpty()) {
                        Text(placeholder, color = RemoteMuted.copy(alpha = 0.7f), fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    field()
                }
            },
        )
    }
}

/** Asks before something that can't be undone with a tap. */
@Composable
internal fun ConfirmDialog(
    icon: ImageVector,
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    danger: Boolean = false,
) {
    val haptics = rememberRemoteHaptics()
    GlassDialog(onDismissRequest = onDismiss) {
        GlassHeader(title = title, subtitle = null, onClose = null) {
            IconBadge(icon, tint = if (danger) ProblemTint else RemoteAccent)
        }
        Spacer(Modifier.height(14.dp))
        Text(message, color = RemoteMuted, fontSize = 14.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(18.dp))
        PillRow {
            PillButton(label = "Cancel", modifier = Modifier.weight(1f).fillMaxHeight(), onClick = {
                haptics.play(Haptic.TAP)
                onDismiss()
            })
            PillButton(
                label = confirmLabel,
                style = if (danger) PillStyle.DANGER else PillStyle.ACCENT,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = {
                    haptics.play(Haptic.HEAVY)
                    onConfirm()
                },
            )
        }
    }
}
