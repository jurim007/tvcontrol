package app.juropolis.tvcontrol.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TvAddressTest {
    private fun assertAddresses(valid: Boolean, vararg addresses: String) =
        addresses.forEach { assertEquals(it, valid, isValidTvAddress(it)) }

    @Test
    fun homeNetworkAddressesAreAccepted() =
        assertAddresses(true, "192.168.1.20", "10.0.0.5", "172.16.254.1", "192.168.0.255")

    @Test
    fun addressesNoTvCanHaveAreRejected() =
        assertAddresses(false, "999.1.1.1", "192.168.1.256", "0.0.0.0", "239.255.255.250", "255.255.255.255")

    @Test
    fun unfinishedAddressesAreRejected() =
        assertAddresses(false, "192.168.1", "192.168.1.", "192.168..20", "192", "1.2.3.4.5", "")

    /** Android reads 020 as octal, so it would connect to a different device. */
    @Test
    fun leadingZerosAreRejected() = assertAddresses(false, "192.168.001.020")

    @Test
    fun hostNamesAreAccepted() = assertAddresses(true, "localhost", "living-room-tv", "tv.home.lan", "BRAVIA-4K")

    @Test
    fun brokenHostNamesAreRejected() = assertAddresses(false, "tv..lan", "-tv", "tv-", "my tv", "http://tv")
}
