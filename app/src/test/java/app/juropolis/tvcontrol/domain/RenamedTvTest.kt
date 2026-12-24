package app.juropolis.tvcontrol.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RenamedTvTest {
    private val connected = TvDevice("192.168.1.20", "192.168.1.20")
    private val renamed = connected.copy(name = "Living room")
    private val state = TvConnectionState(TvConnectionPhase.CONNECTED, connected)

    @Test
    fun aRenamedTvShowsItsNewNameWhileItStaysConnected() {
        assertEquals("Living room", state.withSavedName(listOf(renamed)).device?.name)
    }

    @Test
    fun onlyTheNameIsTakenFromTheSavedTv() {
        val saved = renamed.copy(clientKey = "older key")
        val live = state.copy(device = connected.copy(clientKey = "newer key"))
        assertEquals(renamed.copy(clientKey = "newer key"), live.withSavedName(listOf(saved)).device)
    }

    @Test
    fun aTvThatIsNotSavedKeepsItsOwnName() {
        assertEquals("192.168.1.20", state.withSavedName(listOf(TvDevice("Bedroom", "192.168.1.30"))).device?.name)
        assertNull(TvConnectionState().withSavedName(listOf(renamed)).device)
    }
}
