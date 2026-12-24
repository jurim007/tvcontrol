package app.juropolis.tvcontrol.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LostTvTest {
    private val livingRoom = TvDevice("Living room", "192.168.1.20")
    private val wrongAddress = TvDevice("192.168.1.99", "192.168.1.99")

    @Test
    fun aStoppedSearchLeavesNoTv() {
        assertTrue(TvConnectionState().lost(livingRoom))
    }

    @Test
    fun aFailedNewTvLeavesTheSelectedOneBehind() {
        assertTrue(TvConnectionState(TvConnectionPhase.ERROR, wrongAddress).lost(livingRoom))
    }

    @Test
    fun aConnectedOrConnectingTvIsLeftAlone() {
        assertFalse(TvConnectionState(TvConnectionPhase.CONNECTED, livingRoom).lost(livingRoom))
        assertFalse(TvConnectionState(TvConnectionPhase.CONNECTING, wrongAddress).lost(livingRoom))
    }

    @Test
    fun aSelectedTvThatIsOffIsAlreadyBeingWatched() {
        assertFalse(TvConnectionState(TvConnectionPhase.ERROR, livingRoom).lost(livingRoom))
        assertFalse(TvConnectionState(TvConnectionPhase.DISCONNECTED, livingRoom, turnedOffAt = 5).lost(livingRoom))
    }
}
