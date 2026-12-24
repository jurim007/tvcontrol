package app.juropolis.tvcontrol.ui

import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import app.juropolis.tvcontrol.hideSystemBars

/**
 * Makes the enclosing dialog shrink above the keyboard instead of sliding up behind it.
 *
 * When Android slides a dialog window to keep a text field visible, the cursor's drag handle is
 * drawn where the field was before the slide, away from the cursor. Resizing keeps them together.
 * Call this inside the content of any dialog with a text field.
 */
@Composable
internal fun ResizeDialogForKeyboard() {
    val view = LocalView.current
    SideEffect {
        @Suppress("DEPRECATION") // Still honored while the dialog fits system windows, as these do.
        (view.parent as? DialogWindowProvider)?.window
            ?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    }
}

/**
 * Keeps the app full screen while the enclosing dialog is open. A dialog is its own window, so
 * without this the status and navigation bars come back while it has focus.
 * It also notes touches in the dialog for Keep screen on.
 * Call this inside the content of every dialog.
 */
@Composable
internal fun KeepDialogFullScreen() {
    val view = LocalView.current
    SideEffect {
        (view.parent as? DialogWindowProvider)?.window?.let { window ->
            window.hideSystemBars()
            // Touches here count as using the app, so Keep screen on doesn't dim meanwhile.
            if (window.callback !is TouchNotingCallback) window.callback = TouchNotingCallback(window.callback)
        }
    }
}

/**
 * Keeps the app full screen while the enclosing popup, such as a dropdown menu, is open. A popup
 * is its own window too, and without this its focus brings the navigation bar back.
 * Call this inside the content of every popup.
 */
@Composable
internal fun KeepPopupFullScreen() {
    val view = LocalView.current
    SideEffect {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            view.rootView.windowInsetsController?.apply {
                systemBarsBehavior = android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(android.view.WindowInsets.Type.systemBars())
            }
        }
    }
}

/**
 * Makes the enclosing dialog's window exactly [fraction] of the screen wide (at most [maxWidth]),
 * so the dialog's content starts at the window's left edge.
 *
 * With a full-width dialog window and the content centered inside it, Compose draws the text
 * cursor's drag handle as if the content started at the window's edge, shifted left by the side
 * margin. Sizing the window to the content keeps the handle under the cursor. Give the dialog's
 * content `fillMaxWidth()`.
 */
@Composable
internal fun SizeDialogWindow(fraction: Float = 0.9f, maxWidth: Dp = Dp.Infinity) {
    val view = LocalView.current
    val density = LocalDensity.current
    val screenWidth = LocalWindowInfo.current.containerSize.width
    SideEffect {
        val maxPx = if (maxWidth == Dp.Infinity) Int.MAX_VALUE else with(density) { maxWidth.roundToPx() }
        val width = minOf((screenWidth * fraction).toInt(), maxPx)
        (view.parent as? DialogWindowProvider)?.window?.let { window ->
            if (window.attributes.width != width) {
                window.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT)
            }
        }
    }
}

/**
 * The most height a dialog may take: nearly all of the screen, leaving a little of the remote
 * around it. It follows the screen rather than a fixed size, so large text has room to grow.
 */
@Composable
internal fun dialogMaxHeight(): Dp = LocalConfiguration.current.screenHeightDp.dp * 0.92f
