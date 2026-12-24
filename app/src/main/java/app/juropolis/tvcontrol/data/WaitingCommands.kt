package app.juropolis.tvcontrol.data

import android.os.SystemClock
import app.juropolis.tvcontrol.domain.RemoteCommand

/** Shown when a button is pressed while no TV is connected or on its way. */
internal const val NO_TV_CONNECTED = "No TV connected\nTap the TV name at the top to add or choose one."

/**
 * Presses made while the connection is being restored, for example right after coming back to
 * the app (Android pauses it in the background and the TV drops the link). They're sent once
 * it's back, so nothing is lost and no "connect first" message shows.
 */
internal class WaitingCommands(private val now: () -> Long = SystemClock::elapsedRealtime) {
    private class Waiting(val command: RemoteCommand, val at: Long)

    private val waiting = ArrayDeque<Waiting>()

    @Synchronized
    fun add(command: RemoteCommand) {
        // Two Power presses arriving together would turn the TV on and straight off again.
        if (command == RemoteCommand.Power) waiting.removeAll { it.command == RemoteCommand.Power }
        if (waiting.size >= MAX_WAITING) waiting.removeFirst()
        waiting.addLast(Waiting(command, now()))
    }

    /** The presses to send now, oldest first. Ones older than a few seconds are dropped: the user has moved on by then. */
    @Synchronized
    fun take(): List<RemoteCommand> {
        val fresh = waiting.filter { now() - it.at <= MAX_AGE_MS }.map(Waiting::command)
        waiting.clear()
        return fresh
    }

    @Synchronized
    fun clear() = waiting.clear()

    private companion object {
        const val MAX_WAITING = 20
        const val MAX_AGE_MS = 8_000L
    }
}
