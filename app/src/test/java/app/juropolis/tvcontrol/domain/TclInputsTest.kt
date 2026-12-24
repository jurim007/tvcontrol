package app.juropolis.tvcontrol.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TclInputsTest {
    private val tv = TvDevice("Living room", "192.168.1.20")

    private fun offered(maker: String?, enabled: Boolean = false, device: TvDevice = tv, phase: TvConnectionPhase = TvConnectionPhase.CONNECTED) =
        TvConnectionState(phase, device, maker = maker).offersTclInputs(enabled)

    @Test
    fun onlyTclTvsOfferIt() {
        assertEquals(true, offered("TCL"))
        assertEquals(true, offered("tcl"))
        assertEquals(false, offered("Sony"))
        assertEquals(false, offered("Xiaomi"))
    }

    @Test
    fun itStaysWhereItIsAlreadyOnSoItCanBeTurnedOff() = assertEquals(true, offered("Sony", enabled = true))

    @Test
    fun aTvThatDoesNotSayWhoMadeItKeepsIt() = assertEquals(true, offered(null))

    @Test
    fun itNeedsAConnectedAndroidTv() {
        assertEquals(false, offered("TCL", phase = TvConnectionPhase.CONNECTING))
        assertEquals(false, offered("TCL", device = tv.copy(platform = TvPlatform.ROKU)))
    }
}
