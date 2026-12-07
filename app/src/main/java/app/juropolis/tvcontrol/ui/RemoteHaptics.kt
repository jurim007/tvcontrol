package app.juropolis.tvcontrol.ui

import android.annotation.SuppressLint
import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import app.juropolis.tvcontrol.domain.HoldPace
import kotlinx.coroutines.delay

/** The kinds of vibration the app plays. Each one has its own feel, so actions are told apart by touch. */
internal enum class Haptic {
    /** A normal button press: short and crisp. */
    TAP,

    /** One step of a held button or swipe: very light, so fast repeats feel like a soft purr. */
    TICK,

    /** A swipe catches and starts moving: a little firmer than a tick. */
    SWIPE_START,

    /** A press turns into a hold, such as holding OK: firm and deep. */
    LONG_PRESS,

    /** Letting go of a hold: the lightest tick. */
    RELEASE,

    /** A big, deliberate action such as Power. */
    HEAVY,

    /** A key on the typing box, such as backspace. */
    KEY,

    TOGGLE_ON,
    TOGGLE_OFF,

    /** A dragged item passes another one. */
    DRAG_TICK,

    /** An item is picked up to be dragged. */
    PICK_UP,

    /** A dragged item is dropped in place. */
    DROP,

    /** Something worked, such as connecting to a TV. */
    SUCCESS,

    /** Something failed. */
    ERROR,

    /** Nothing more to do, such as deleting when the TV's text box is already empty: two quick, light taps. */
    LIMIT,
}

/** Whether the "Vibrate on button press" setting is on. */
internal val LocalRemoteVibration = staticCompositionLocalOf { true }

/**
 * Whether held buttons repeat from the app (Android TV and LG), so each repeat can tick in step.
 * Samsung and Roku TVs repeat a held key by themselves, at their own pace, so they don't tick.
 */
internal val LocalAppRepeats = staticCompositionLocalOf { false }

/** Plays [Haptic]s through the system's haptic feedback, which follows the phone's touch vibration setting. */
internal class RemoteHaptics(private val view: View, private val enabled: Boolean) {
    private var lastTickAt = 0L

    fun play(haptic: Haptic) {
        if (!enabled) return
        if (haptic == Haptic.TICK || haptic == Haptic.DRAG_TICK) {
            // Never closer than this, so very fast repeats can't turn into a continuous buzz.
            val now = SystemClock.uptimeMillis()
            if (now - lastTickAt < MIN_TICK_GAP_MS) return
            lastTickAt = now
        }
        if (haptic == Haptic.LIMIT) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            view.postDelayed({ view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }, LIMIT_GAP_MS)
            return
        }
        view.performHapticFeedback(constantFor(haptic))
    }

    /** Ticks in step with a held button repeating at [pace], until cancelled. */
    suspend fun tickWhileHeld(pace: HoldPace) {
        delay(pace.initialDelayMs)
        val start = SystemClock.uptimeMillis()
        while (true) {
            play(Haptic.TICK)
            delay(pace.intervalAt(SystemClock.uptimeMillis() - start))
        }
    }

    private companion object {
        const val MIN_TICK_GAP_MS = 45L
        const val LIMIT_GAP_MS = 75L

        // Each newer constant is only used on the Android version that has it, checked through `sdk`.
        @SuppressLint("InlinedApi")
        fun constantFor(haptic: Haptic): Int {
            val sdk = Build.VERSION.SDK_INT
            return when (haptic) {
                Haptic.TAP -> HapticFeedbackConstants.VIRTUAL_KEY
                Haptic.TICK -> HapticFeedbackConstants.CLOCK_TICK
                Haptic.KEY -> HapticFeedbackConstants.KEYBOARD_TAP
                Haptic.LONG_PRESS, Haptic.HEAVY -> HapticFeedbackConstants.LONG_PRESS
                Haptic.SWIPE_START -> when {
                    sdk >= 34 -> HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
                    else -> HapticFeedbackConstants.CONTEXT_CLICK
                }
                // The lightest tick there is, so letting go of a hold is felt but barely.
                Haptic.RELEASE -> if (sdk >= 27) HapticFeedbackConstants.TEXT_HANDLE_MOVE else HapticFeedbackConstants.CLOCK_TICK
                Haptic.DROP -> when {
                    sdk >= 30 -> HapticFeedbackConstants.GESTURE_END
                    sdk >= 27 -> HapticFeedbackConstants.VIRTUAL_KEY_RELEASE
                    else -> HapticFeedbackConstants.CLOCK_TICK
                }
                Haptic.TOGGLE_ON -> if (sdk >= 34) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.CONTEXT_CLICK
                Haptic.TOGGLE_OFF -> if (sdk >= 34) HapticFeedbackConstants.TOGGLE_OFF else HapticFeedbackConstants.CLOCK_TICK
                Haptic.DRAG_TICK -> if (sdk >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK
                Haptic.PICK_UP -> if (sdk >= 34) HapticFeedbackConstants.DRAG_START else HapticFeedbackConstants.LONG_PRESS
                Haptic.SUCCESS -> if (sdk >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK
                Haptic.ERROR -> if (sdk >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
                Haptic.LIMIT -> HapticFeedbackConstants.CLOCK_TICK
            }
        }
    }
}

@Composable
internal fun rememberRemoteHaptics(): RemoteHaptics {
    val view = LocalView.current
    val enabled = LocalRemoteVibration.current
    return remember(view, enabled) { RemoteHaptics(view, enabled) }
}
