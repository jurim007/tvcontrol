package app.juropolis.tvcontrol.ui

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import android.view.MotionEvent
import android.view.Window
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.core.content.ContextCompat
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** How long the remote waits, untouched, before it starts to dim. */
private const val IDLE_BEFORE_DIM_MS = 30_000L

/** Dimming is slow and gentle, starting almost imperceptibly. */
private val DimEasing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
private const val DIM_MS = 3_000

/** How often the dimmed remote checks whether the room got lighter or darker. */
private const val ROOM_LIGHT_CHECK_MS = 600L

/** Following the room is quicker than dimming, so the remote visibly answers a light switch. */
private const val FOLLOW_LIGHT_MS = 900

/** Waking is quick but not abrupt: it starts fast and settles softly. */
private val WakeEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private const val WAKE_MS = 400

/** Below this battery level, unless charging, the screen is allowed to turn off as usual. */
private const val LOW_BATTERY_PERCENT = 15

/**
 * Keeps the phone's screen on while [enabled], dimming the remote after a while without a touch.
 *
 * The phone never locks by itself while the app is open, whatever its own screen timeout and
 * whether or not a TV is connected, so the remote is always ready. After [IDLE_BEFORE_DIM_MS]
 * untouched, the remote fades slowly to dark, as far as suits the light in the room, and follows
 * that light while dimmed; a touch brings it back quickly. The dimmed remote
 * stays visible, so that touch also presses whatever it lands on. The phone's own brightness
 * setting is never changed. Any touch anywhere in the app counts as use, as do the phone's
 * volume keys. It stops on battery saver or low battery.
 */
@Composable
internal fun KeepAwake(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val batteryAllows = rememberBatteryAllowsKeepAwake()
    val focused = LocalWindowInfo.current.isWindowFocused
    val active = enabled && batteryAllows
    val view = LocalView.current
    DisposableEffect(view, active) {
        // Set on the window, not with View.keepScreenOn: after leaving the app and coming back,
        // Android no longer lets go of the screen when the view's flag is cleared.
        val window = (view.context as? Activity)?.window
        if (active) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    val roomLight = rememberRoomLight(enabled = active && focused)
    val shade = remember { Animatable(0f) }
    LaunchedEffect(active, focused) {
        if (!active || !focused) {
            if (shade.value > 0f) shade.animateTo(0f, tween(WAKE_MS, easing = WakeEasing))
            return@LaunchedEffect
        }
        // Coming back from a dialog or the keyboard counts as use, so the wait starts over.
        RemoteActivity.mark()
        while (true) {
            // A finger resting on the screen, such as holding a swipe, is never idle.
            if (RemoteActivity.touching.value) {
                RemoteActivity.touching.first { !it }
                RemoteActivity.mark()
            }
            // Waits until the app has been left alone long enough.
            val wait = RemoteActivity.lastAt.value + IDLE_BEFORE_DIM_MS - System.currentTimeMillis()
            if (wait > 0L) {
                delay(wait)
                continue
            }
            // Dims slowly, until the app is used again.
            val untouchedSince = RemoteActivity.lastAt.value
            coroutineScope {
                val dimming = launch {
                    var earlier = shadeForLight(roomLight.value)
                    shade.animateTo(earlier, tween(DIM_MS, easing = DimEasing))
                    while (true) {
                        delay(ROOM_LIGHT_CHECK_MS)
                        val latest = shadeForLight(roomLight.value)
                        nextShade(shade.value, earlier, latest)?.let {
                            shade.animateTo(it, tween(FOLLOW_LIGHT_MS, easing = DimEasing))
                        }
                        earlier = latest
                    }
                }
                RemoteActivity.lastAt.first { it != untouchedSince }
                dimming.cancel()
            }
            // Wakes all the way; more touches meanwhile don't interrupt it.
            shade.animateTo(0f, tween(WAKE_MS, easing = WakeEasing))
        }
    }

    Box(
        modifier = modifier
            .drawWithContent {
                drawContent()
                val alpha = shade.value
                if (alpha > 0f) drawRect(Color.Black.copy(alpha = alpha))
            },
    ) {
        content()
    }
}

/**
 * When the app was last used: any touch anywhere in it, in the remote or in any of its windows
 * such as Remote settings, or a key such as the phone's volume buttons. Keep screen on dims the
 * remote only after a while without any of them.
 */
internal object RemoteActivity {
    val lastAt = MutableStateFlow(System.currentTimeMillis())

    /** Whether a finger is on the screen now. */
    val touching = MutableStateFlow(false)

    fun mark() {
        lastAt.value = System.currentTimeMillis()
    }

    fun onTouch(event: MotionEvent) {
        mark()
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> touching.value = true
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> touching.value = false
        }
    }
}

/** Passes every touch in a dialog's window to [RemoteActivity] before the dialog handles it. */
internal class TouchNotingCallback(private val base: Window.Callback) : Window.Callback by base {
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        RemoteActivity.onTouch(event)
        return base.dispatchTouchEvent(event)
    }
}

/** False on battery saver, or when the battery is low and not charging. */
@Composable
private fun rememberBatteryAllowsKeepAwake(): Boolean {
    val context = LocalContext.current
    var allows by remember { mutableStateOf(batteryAllowsKeepAwake(context, null)) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                allows = batteryAllowsKeepAwake(context, intent.takeIf { it.action == Intent.ACTION_BATTERY_CHANGED })
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return allows
}

private fun batteryAllowsKeepAwake(context: Context, batteryIntent: Intent?): Boolean {
    val powerManager = context.getSystemService(PowerManager::class.java)
    if (powerManager?.isPowerSaveMode == true) return false
    val battery = batteryIntent
        ?: context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        ?: return true
    val status = battery.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    val level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
    if (level < 0 || scale <= 0) return true
    return charging || level * 100 / scale > LOW_BATTERY_PERCENT
}
