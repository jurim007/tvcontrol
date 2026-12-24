package app.juropolis.tvcontrol.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs
import kotlin.math.ln

/** The dimmed remote's shade on phones without a light sensor. */
internal const val DEFAULT_SHADE = 0.78f

/**
 * Room light in lux, and how dark the dimmed remote gets in it: from 0 (no shade) to 1 (black).
 *
 * A phone in the hand measures far less than the usual figures for a lit room: about 50 lux in an
 * ordinary room and under 100 in a bright one, measured on a Galaxy Note20 Ultra.
 */
private val ShadeByLight = listOf(
    5f to 0.88f, // a dark room, with only the TV on
    50f to 0.50f, // an ordinary room with the light on
    90f to 0.30f, // a bright living room
    500f to 0.15f, // daylight, where a darker remote couldn't be read
)

/** Smaller differences than this are left alone, so the glow of a changing TV picture doesn't show. */
private const val SHADE_STEP = 0.12f

/** How dark the dimmed remote should be in a room with this much light, or [DEFAULT_SHADE] if unknown. */
internal fun shadeForLight(lux: Float?): Float {
    if (lux == null || lux.isNaN()) return DEFAULT_SHADE
    if (lux <= ShadeByLight.first().first) return ShadeByLight.first().second
    // Eyes judge light by ratio, not by difference, so the steps between are logarithmic.
    ShadeByLight.zipWithNext { (fromLux, fromShade), (toLux, toShade) ->
        if (lux <= toLux) {
            val part = ln(lux / fromLux) / ln(toLux / fromLux)
            return fromShade + (toShade - fromShade) * part
        }
    }
    return ShadeByLight.last().second
}

/**
 * The shade to move to from [current], or null to stay.
 *
 * Two readings in a row must ask for the same direction, so a passing shadow or a flash from the
 * TV changes nothing.
 */
internal fun nextShade(current: Float, earlier: Float, latest: Float): Float? {
    val lasting = when {
        earlier > current && latest > current -> minOf(earlier, latest)
        earlier < current && latest < current -> maxOf(earlier, latest)
        else -> return null
    }
    return lasting.takeIf { abs(it - current) >= SHADE_STEP }
}

/** The room's light in lux while [enabled]. Null until the first reading, or without a light sensor. */
@Composable
internal fun rememberRoomLight(enabled: Boolean): StateFlow<Float?> {
    val context = LocalContext.current
    val light = remember { MutableStateFlow<Float?>(null) }
    DisposableEffect(context, enabled) {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensors?.getDefaultSensor(Sensor.TYPE_LIGHT)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                light.value = event.values.firstOrNull()
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (enabled && sensor != null) sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        onDispose { sensors?.unregisterListener(listener) }
    }
    return light
}
