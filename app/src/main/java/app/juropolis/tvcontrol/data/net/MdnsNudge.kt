package app.juropolis.tvcontrol.data.net

import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.MulticastSocket

/**
 * Wakes the network of a Google TV in deep sleep (network standby) without turning its screen on.
 * In that state it ignores the remote connection but answers network searches, waking its network
 * for a few seconds, so a key waiting on the connection gets through.
 */
internal object MdnsNudge {
    private const val SERVICE = "_androidtvremote2._tcp.local"
    private val GROUP = InetAddress.getByName("224.0.0.251")

    fun send() {
        val query = query(SERVICE)
        MulticastSocket().use { socket ->
            socket.timeToLive = 255
            socket.send(DatagramPacket(query, query.size, GROUP, 5353))
        }
    }

    /** A one-question mDNS query for the PTR records of [name]. */
    internal fun query(name: String): ByteArray = ByteArrayOutputStream().apply {
        write(byteArrayOf(0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0))
        name.split('.').forEach { label ->
            val bytes = label.toByteArray(Charsets.US_ASCII)
            write(bytes.size)
            write(bytes)
        }
        write(byteArrayOf(0, 0, 12, 0, 1))
    }.toByteArray()
}
