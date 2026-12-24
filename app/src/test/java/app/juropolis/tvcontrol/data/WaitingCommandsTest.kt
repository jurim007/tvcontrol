package app.juropolis.tvcontrol.data

import app.juropolis.tvcontrol.domain.RemoteCommand
import org.junit.Assert.assertEquals
import org.junit.Test

class WaitingCommandsTest {
    private var now = 0L
    private val waiting = WaitingCommands { now }

    @Test
    fun pressesAreHandedOverOnceInOrder() {
        waiting.add(RemoteCommand.Up)
        waiting.add(RemoteCommand.Up)
        waiting.add(RemoteCommand.Select)
        assertEquals(listOf(RemoteCommand.Up, RemoteCommand.Up, RemoteCommand.Select), waiting.take())
        assertEquals(emptyList<RemoteCommand>(), waiting.take())
    }

    @Test
    fun oldPressesAreDropped() {
        waiting.add(RemoteCommand.Up)
        now = 8_001
        waiting.add(RemoteCommand.Down)
        assertEquals(listOf<RemoteCommand>(RemoteCommand.Down), waiting.take())
    }

    /** Two Power presses arriving together would turn the TV on and straight off again. */
    @Test
    fun powerPressedTwiceIsSentOnce() {
        waiting.add(RemoteCommand.Power)
        waiting.add(RemoteCommand.Power)
        assertEquals(listOf<RemoteCommand>(RemoteCommand.Power), waiting.take())
    }

    @Test
    fun aLaterPowerPressReplacesAnOldOne() {
        waiting.add(RemoteCommand.Power)
        now = 7_000
        waiting.add(RemoteCommand.Power)
        now = 9_000
        assertEquals(listOf<RemoteCommand>(RemoteCommand.Power), waiting.take())
    }
}
