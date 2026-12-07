package app.juropolis.tvcontrol.domain

import kotlin.math.roundToLong

/**
 * How fast a held button repeats.
 *
 * After [initialDelayMs] the button repeats every [startIntervalMs], then speeds up smoothly over
 * [rampMs] until it repeats every [fastestIntervalMs]. The speed-up follows an S-curve, so it eases
 * in and eases out instead of jumping. [STEADY] never speeds up.
 */
enum class HoldPace(
    val initialDelayMs: Long,
    val startIntervalMs: Long,
    val fastestIntervalMs: Long,
    val rampMs: Long,
) {
    /** Arrows and swipes: from about 7 moves a second up to about 14. */
    NAVIGATION(initialDelayMs = 400, startIntervalMs = 150, fastestIntervalMs = 70, rampMs = 2_000),

    /** Deleting text: from about 8 characters a second up to 25, so long links go quickly. */
    DELETE(initialDelayMs = 380, startIntervalMs = 120, fastestIntervalMs = 40, rampMs = 1_600),

    /** Volume and channels keep an even pace, so it's easy to stop at the right level. */
    STEADY(initialDelayMs = 420, startIntervalMs = 145, fastestIntervalMs = 145, rampMs = 0);

    /** The wait before the next repeat, [elapsedMs] after the repeating started. */
    fun intervalAt(elapsedMs: Long): Long {
        if (rampMs <= 0L) return startIntervalMs
        val t = (elapsedMs.toFloat() / rampMs).coerceIn(0f, 1f)
        val eased = t * t * (3f - 2f * t)
        return (startIntervalMs + (fastestIntervalMs - startIntervalMs) * eased).roundToLong()
    }

    companion object {
        fun of(command: RemoteCommand): HoldPace = when (command) {
            RemoteCommand.Up, RemoteCommand.Down, RemoteCommand.Left, RemoteCommand.Right -> NAVIGATION
            RemoteCommand.Delete -> DELETE
            else -> STEADY
        }
    }
}
