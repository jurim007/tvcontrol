package app.juropolis.tvcontrol.data.net

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class MdnsNudgeTest {
    @Test
    fun buildsAOneQuestionPtrQuery() {
        val expected = byteArrayOf(0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0) +
            byteArrayOf(4) + "_tv1".toByteArray() +
            byteArrayOf(4) + "_tcp".toByteArray() +
            byteArrayOf(5) + "local".toByteArray() +
            byteArrayOf(0, 0, 12, 0, 1)
        assertArrayEquals(expected, MdnsNudge.query("_tv1._tcp.local"))
    }
}
