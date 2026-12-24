package app.juropolis.tvcontrol.data.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TvMakerTest {
    private fun configure(deviceInfo: ByteArray?): ByteArray {
        val configure = ProtoWriter().int(1, 622).apply { deviceInfo?.let { bytes(2, it) } }.build()
        return ProtoWriter().bytes(1, configure).build()
    }

    @Test
    fun theMakerIsReadFromTheSetupMessage() {
        val info = ProtoWriter().string(1, "Smart TV Pro").string(2, "TCL").int(3, 1).string(4, "12").build()
        assertEquals("TCL", TvRemoteProtocol.tvMaker(configure(info)))
    }

    @Test
    fun aMissingMakerIsUnknown() {
        assertNull(TvRemoteProtocol.tvMaker(configure(null)))
        assertNull(TvRemoteProtocol.tvMaker(configure(ProtoWriter().string(1, "Smart TV").string(2, " ").build())))
    }
}
