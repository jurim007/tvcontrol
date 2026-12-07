package app.juropolis.tvcontrol.ui

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.juropolis.tvcontrol.ui.theme.RemoteBorder
import app.juropolis.tvcontrol.ui.theme.RemoteSurface
import app.juropolis.tvcontrol.ui.theme.RemoteText
import kotlin.math.roundToInt

/** One choice in an [InWindowMenuHost] menu. */
internal data class MenuAction(val label: String, val onClick: () -> Unit)

/**
 * A small menu drawn inside the current window instead of in a popup window of its own.
 *
 * A popup window takes focus from the dialog under it, which briefly brings the navigation bar
 * back and makes the dialog re-center and jump. Drawing the menu in the same window avoids that.
 */
@Stable
internal class InWindowMenuState {
    internal var anchor by mutableStateOf(Offset.Zero)
        private set
    internal var actions by mutableStateOf<List<MenuAction>>(emptyList())
        private set
    internal val visible = MutableTransitionState(false)
    internal var hostOrigin = Offset.Zero

    val isOpen: Boolean get() = visible.targetState

    /** Opens the menu with its top-left corner at [anchor], in root (window) coordinates. */
    fun open(anchor: Offset, actions: List<MenuAction>) {
        this.anchor = anchor
        this.actions = actions
        visible.targetState = true
    }

    fun close() {
        visible.targetState = false
    }
}

internal val LocalInWindowMenu = staticCompositionLocalOf<InWindowMenuState?> { null }

/**
 * Draws [content] and, above it, the menu opened through [state]. While the menu is open, a tap
 * anywhere else only closes it, and nothing underneath reacts. Callers close it on Back.
 */
@Composable
internal fun InWindowMenuHost(
    state: InWindowMenuState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    var hostSize by remember { mutableStateOf(IntSize.Zero) }
    Box(
        modifier
            .onSizeChanged { hostSize = it }
            .onGloballyPositioned { state.hostOrigin = it.positionInRoot() },
    ) {
        content()
        if (state.isOpen) {
            Box(
                Modifier
                    .matchParentSize()
                    .pointerInput(state) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            state.close()
                            // Swallow the rest of this touch so it can't scroll or press anything.
                            do {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                        }
                    },
            )
        }
        var menuSize by remember { mutableStateOf(IntSize.Zero) }
        AnimatedVisibility(
            visibleState = state.visible,
            enter = fadeIn(tween(110)) + scaleIn(tween(130), initialScale = 0.86f, transformOrigin = TransformOrigin(0f, 0f)),
            exit = fadeOut(tween(90)) + scaleOut(tween(90), targetScale = 0.92f, transformOrigin = TransformOrigin(0f, 0f)),
            modifier = Modifier.offset {
                // Keeps the menu inside the window when it's opened near an edge.
                val margin = 8.dp.toPx()
                val anchor = state.anchor - state.hostOrigin
                val x = anchor.x.coerceIn(margin, (hostSize.width - menuSize.width - margin).coerceAtLeast(margin))
                val y = anchor.y.coerceIn(margin, (hostSize.height - menuSize.height - margin).coerceAtLeast(margin))
                IntOffset(x.roundToInt(), y.roundToInt())
            },
        ) {
            val shape = RoundedCornerShape(16.dp)
            Column(
                modifier = Modifier
                    .onSizeChanged { menuSize = it }
                    .width(IntrinsicSize.Max)
                    .widthIn(min = 132.dp)
                    .shadow(12.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(shape)
                    .background(RemoteSurface)
                    .border(1.dp, RemoteBorder, shape)
                    .padding(vertical = 6.dp),
            ) {
                state.actions.forEach { action ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(onClickLabel = action.label) {
                                state.close()
                                action.onClick()
                            }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(action.label, color = RemoteText, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
