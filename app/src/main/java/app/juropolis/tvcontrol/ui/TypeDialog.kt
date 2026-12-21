package app.juropolis.tvcontrol.ui

import android.content.ClipboardManager
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.juropolis.tvcontrol.domain.HoldPace
import app.juropolis.tvcontrol.domain.TvPlatform
import app.juropolis.tvcontrol.domain.TvTextBox
import app.juropolis.tvcontrol.ui.theme.RemoteAccent
import app.juropolis.tvcontrol.ui.theme.RemoteBorder
import app.juropolis.tvcontrol.ui.theme.RemoteMuted
import app.juropolis.tvcontrol.ui.theme.RemoteSurface
import app.juropolis.tvcontrol.ui.theme.RemoteText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val CardShape = RoundedCornerShape(28.dp)
private val FieldShape = RoundedCornerShape(18.dp)
private val KeyShape = RoundedCornerShape(16.dp)

/**
 * The box for typing on the TV with the phone's keyboard.
 *
 * Send puts the text into the TV's text box and keeps this open; Enter sends it and presses the
 * TV's search or done key. Backspace deletes on the TV, and keeps deleting, faster and faster,
 * while it's held.
 */
@Composable
internal fun TypeDialog(
    tvName: String?,
    platform: TvPlatform?,
    textBox: TvTextBox?,
    onSend: (String) -> Unit,
    onEnter: (String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberRemoteHaptics()
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var justSent by remember { mutableStateOf(false) }
    // Characters sent from this box, for TVs that don't say what's in their text box.
    var sentChars by remember { mutableIntStateOf(0) }
    var fieldFocused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val context = LocalContext.current
    val hasText = value.text.isNotBlank()
    val canDelete = platform != TvPlatform.SAMSUNG

    fun send() {
        if (!hasText) return
        haptics.play(Haptic.TAP)
        onSend(value.text)
        sentChars += value.text.length
        value = TextFieldValue("")
        justSent = true
    }
    LaunchedEffect(justSent) {
        if (justSent) {
            delay(900)
            justSent = false
        }
    }
    // Opens with the keyboard up, ready to type.
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ResizeDialogForKeyboard()
        KeepDialogFullScreen()
        SizeDialogWindow(maxWidth = 460.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // The same see-through glass as Remote settings, so the remote shows faintly behind.
                .clip(CardShape)
                .background(Brush.linearGradient(listOf(Color(0xF01B1D30), Color(0xF011121E), Color(0xF00D0E19))))
                .border(1.dp, RemoteBorder, CardShape)
                .padding(horizontal = 18.dp, vertical = 18.dp),
        ) {
            // Header: what this is and which TV it types on.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(RemoteAccent.copy(alpha = 0.13f), CircleShape)
                        .border(1.dp, RemoteAccent.copy(alpha = 0.28f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Keyboard, contentDescription = null, tint = RemoteAccent, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Type on TV", color = RemoteText, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = tvName?.let { "Typing on $it" } ?: "Select a text box on the TV first",
                        color = RemoteMuted,
                        fontSize = 13.sp,
                        maxLines = 1,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(onClickLabel = "Close", onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close", tint = RemoteMuted, modifier = Modifier.size(20.dp))
                }
            }

            Spacer(Modifier.height(16.dp))

            // The text field, with the send button inside it like a chat app.
            val fieldBorder by animateColorAsState(
                targetValue = if (fieldFocused) RemoteAccent.copy(alpha = 0.6f) else RemoteBorder.copy(alpha = 0.55f),
                animationSpec = tween(160),
                label = "type field border",
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(FieldShape)
                    .background(RemoteSurface)
                    .border(1.dp, fieldBorder, FieldShape)
                    .padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.text.isEmpty()) {
                        Text("Search or type…", color = RemoteMuted, fontSize = 16.sp)
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = { value = it },
                        singleLine = true,
                        textStyle = TextStyle(color = RemoteText, fontSize = 16.sp),
                        cursorBrush = SolidColor(RemoteAccent),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { send() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onFocusChanged { fieldFocused = it.isFocused }
                            .semantics { contentDescription = "Text to send to the TV" },
                    )
                }
                Spacer(Modifier.width(8.dp))
                val sendAlpha by animateFloatAsState(if (hasText || justSent) 1f else 0.35f, tween(160), label = "send alpha")
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .alpha(sendAlpha)
                        .clip(CircleShape)
                        .background(if (justSent) Color(0xFF52D18A) else RemoteAccent)
                        .clickable(enabled = hasText, onClickLabel = "Send text", onClick = ::send),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = justSent,
                        transitionSpec = { (fadeIn(tween(140)) + scaleIn(tween(180), initialScale = 0.6f)) togetherWith fadeOut(tween(100)) },
                        label = "send icon",
                    ) { sent ->
                        Icon(
                            imageVector = if (sent) Icons.Filled.Check else Icons.AutoMirrored.Filled.Send,
                            contentDescription = if (sent) "Sent" else null,
                            tint = Color(0xFF14152A),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Keys: paste, clear, backspace on the TV, and Enter.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TypeKey(
                    icon = Icons.Outlined.ContentPaste,
                    label = "Paste",
                    onClick = {
                        val clip = context.getSystemService(ClipboardManager::class.java)?.primaryClip
                        val pasted = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                        if (!pasted.isNullOrEmpty()) {
                            haptics.play(Haptic.KEY)
                            val text = value.text.replaceRange(value.selection.min, value.selection.max, pasted)
                            value = TextFieldValue(text, TextRange(value.selection.min + pasted.length))
                        }
                    },
                )
                TypeKey(
                    icon = null,
                    label = "Clear",
                    enabled = value.text.isNotEmpty(),
                    onClick = {
                        haptics.play(Haptic.KEY)
                        value = TextFieldValue("")
                    },
                )
                if (canDelete) BackspaceKey(
                    textBox = textBox,
                    sentChars = sentChars,
                    // On Google TV, a delete in an empty text box acts as Back.
                    holdOnlyKnownText = platform == TvPlatform.ANDROID_TV,
                    pace = if (platform == TvPlatform.ROKU) HoldPace.STEADY else HoldPace.DELETE,
                    haptics = haptics,
                    onDelete = onDelete,
                )
                TypeKey(
                    icon = Icons.AutoMirrored.Filled.KeyboardReturn,
                    label = "Enter",
                    accent = true,
                    weight = 1.25f,
                    onClick = {
                        haptics.play(Haptic.TAP)
                        onEnter(value.text)
                        sentChars += value.text.length
                    },
                )
            }

            typingHint(platform)?.let { hint ->
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = RemoteMuted, modifier = Modifier.size(15.dp).padding(top = 2.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(hint, color = RemoteMuted, fontSize = 12.sp, lineHeight = 16.sp)
                }
            }
        }
    }
}

/** A note about what typing can't do on this kind of TV, if anything. */
private fun typingHint(platform: TvPlatform?): String? = when (platform) {
    TvPlatform.SAMSUNG -> "Samsung TVs can’t delete text from the phone. Use the TV remote’s keyboard to delete."
    TvPlatform.WEBOS -> "Some LG apps, like YouTube, use their own keyboard and can’t receive typing."
    else -> null
}

@Composable
private fun RowScope.TypeKey(
    icon: ImageVector?,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    accent: Boolean = false,
    weight: Float = 1f,
) {
    val tint = if (accent) RemoteAccent else RemoteText
    Row(
        modifier = Modifier
            .weight(weight)
            .height(46.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(KeyShape)
            .background(if (accent) RemoteAccent.copy(alpha = 0.12f) else RemoteSurface)
            .border(1.dp, if (accent) RemoteAccent.copy(alpha = 0.4f) else RemoteBorder.copy(alpha = 0.55f), KeyShape)
            .clickable(enabled = enabled, onClickLabel = label, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, color = tint, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/**
 * Deletes one character on the TV per tap, and keeps deleting, faster and faster, while held.
 *
 * A hold stops once the text box is empty: on Google TV another delete would act as Back. When
 * the TV reports its text box, that decides; when it doesn't (YouTube, for one), a hold only
 * deletes the text sent from this box, if [holdOnlyKnownText].
 */
@Composable
private fun RowScope.BackspaceKey(
    textBox: TvTextBox?,
    sentChars: Int,
    holdOnlyKnownText: Boolean,
    pace: HoldPace,
    haptics: RemoteHaptics,
    onDelete: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val currentOnDelete by rememberUpdatedState(onDelete)
    val currentTextBox by rememberUpdatedState(textBox)
    val currentSentChars by rememberUpdatedState(sentChars)
    // Deletes the TV hasn't reported back yet. It reports each change to its text box, so each
    // report accounts for one of them; reports it merges only make a hold stop early, never late.
    var unreported by remember { mutableIntStateOf(0) }
    var lastDeleteAt by remember { mutableLongStateOf(0L) }
    // Deletes sent while the TV wasn't reporting its text box.
    var blindDeletes by remember { mutableIntStateOf(0) }
    LaunchedEffect(textBox) {
        unreported = if (SystemClock.elapsedRealtime() - lastDeleteAt > SETTLE_MS) 0 else (unreported - 1).coerceAtLeast(0)
    }
    var pressed by remember { mutableStateOf(false) }
    val glow by animateFloatAsState(if (pressed) 0.22f else 0f, tween(120), label = "backspace glow")

    /** How many more deletes would still delete something; null if that's unknown. */
    fun deletesLeft(): Int? {
        val box = currentTextBox
        if (box != null) {
            val selected = if (box.selectionEnd > box.selectionStart) 1 else 0
            return box.selectionStart + selected - unreported
        }
        return if (holdOnlyKnownText) currentSentChars - blindDeletes else null
    }
    fun deleteOnce() {
        if (SystemClock.elapsedRealtime() - lastDeleteAt > SETTLE_MS) unreported = 0
        lastDeleteAt = SystemClock.elapsedRealtime()
        if (currentTextBox != null) unreported++ else blindDeletes++
        currentOnDelete()
    }
    fun canRepeat(): Boolean = (deletesLeft() ?: 1) > 0
    Box(
        modifier = Modifier
            .weight(1f)
            .height(46.dp)
            .clip(KeyShape)
            .background(RemoteSurface)
            .background(RemoteAccent.copy(alpha = glow))
            .border(1.dp, RemoteBorder.copy(alpha = 0.55f), KeyShape)
            .pointerInput(pace) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false).consume()
                    pressed = true
                    // A tap always deletes when the TV doesn't report its text box: there may be
                    // text there that wasn't sent from here.
                    val repeating: Job? = if (currentTextBox != null && !canRepeat()) {
                        haptics.play(Haptic.LIMIT)
                        null
                    } else {
                        haptics.play(Haptic.KEY)
                        deleteOnce()
                        scope.launch {
                            delay(pace.initialDelayMs)
                            val start = System.nanoTime()
                            while (true) {
                                if (!canRepeat() && unreported > 0) {
                                    // The TV may have merged some reports: let it catch up,
                                    // then delete whatever it says is still there.
                                    delay(SETTLE_MS)
                                    unreported = 0
                                }
                                if (!canRepeat()) {
                                    haptics.play(Haptic.LIMIT)
                                    break
                                }
                                haptics.play(Haptic.TICK)
                                deleteOnce()
                                delay(pace.intervalAt((System.nanoTime() - start) / 1_000_000))
                            }
                        }
                    }
                    try {
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    } finally {
                        repeating?.cancel()
                        pressed = false
                    }
                }
            }
            .semantics {
                role = Role.Button
                contentDescription = "Delete on TV. Hold to keep deleting."
                onClick(label = "Delete") { deleteOnce(); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = null, tint = RemoteText, modifier = Modifier.size(20.dp))
    }
}

/** How long after the last delete the TV's reports are taken to include all of them. */
private const val SETTLE_MS = 400L
