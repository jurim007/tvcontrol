package app.juropolis.tvcontrol.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HoldPaceTest {
    @Test
    fun navigationStartsCalmAndEndsAtItsTopSpeed() {
        val pace = HoldPace.NAVIGATION
        assertEquals(pace.startIntervalMs, pace.intervalAt(0))
        assertEquals(pace.fastestIntervalMs, pace.intervalAt(pace.rampMs))
        assertEquals(pace.fastestIntervalMs, pace.intervalAt(60_000))
    }

    @Test
    fun speedingUpIsSmoothAndNeverSlowsDown() {
        for (pace in HoldPace.entries) {
            var previous = pace.intervalAt(0)
            for (t in 0L..pace.rampMs + 500 step 10) {
                val interval = pace.intervalAt(t)
                assertTrue("$pace slowed down at $t", interval <= previous)
                // No sudden jumps: the S-curve changes by at most a few ms per 10 ms of holding.
                assertTrue("$pace jumped at $t", previous - interval <= 2)
                previous = interval
            }
        }
    }

    @Test
    fun topSpeedsStayReadable() {
        assertTrue(1000 / HoldPace.NAVIGATION.fastestIntervalMs <= 15)
        assertTrue(1000 / HoldPace.DELETE.fastestIntervalMs <= 25)
    }

    @Test
    fun steadyNeverSpeedsUp() {
        val pace = HoldPace.STEADY
        for (t in listOf(0L, 500L, 5_000L)) assertEquals(pace.startIntervalMs, pace.intervalAt(t))
    }

    @Test
    fun eachButtonGetsTheRightPace() {
        for (arrow in listOf(RemoteCommand.Up, RemoteCommand.Down, RemoteCommand.Left, RemoteCommand.Right)) {
            assertEquals(HoldPace.NAVIGATION, HoldPace.of(arrow))
        }
        assertEquals(HoldPace.DELETE, HoldPace.of(RemoteCommand.Delete))
        for (other in listOf(RemoteCommand.VolumeUp, RemoteCommand.ChannelDown, RemoteCommand.Select)) {
            assertEquals(HoldPace.STEADY, HoldPace.of(other))
        }
    }
}
