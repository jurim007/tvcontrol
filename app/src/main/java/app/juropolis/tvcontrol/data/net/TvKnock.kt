package app.juropolis.tvcontrol.data.net

import android.system.ErrnoException
import android.system.OsConstants
import java.io.IOException
import java.net.InetSocketAddress
import java.net.NoRouteToHostException
import java.net.Socket
import java.net.SocketTimeoutException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What a TV's address did when [knock] tried to open a connection to it. */
internal enum class KnockResult {
    /** The TV accepted the connection: it's on and listening. */
    ANSWERED,

    /**
     * Nothing answered, as with a TV in deep sleep that keeps its network up for a wake-up but
     * ignores connections. Also a refused connection, or anything else that's unclear.
     */
    SILENT,

    /** The network reports no device at the address any more: the TV left the network. */
    GONE,
}

/**
 * Opens a TCP connection to [host]:[port] and closes it at once, sending nothing. A sleeping TV
 * ignores this without waking (unlike a network search, which wakes some), so it's safe to use
 * now and then to tell a sleeping TV from one that's switched off or back on.
 */
internal suspend fun knock(host: String, port: Int, timeoutMs: Int = KNOCK_TIMEOUT_MS): KnockResult =
    withContext(Dispatchers.IO) {
        Socket().use { socket ->
            try {
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                KnockResult.ANSWERED
            } catch (_: SocketTimeoutException) {
                KnockResult.SILENT
            } catch (error: IOException) {
                if (error.isNoDeviceAtAddress()) KnockResult.GONE else KnockResult.SILENT
            }
        }
    }

/**
 * Whether the error says no device answers at the address on the local network (EHOSTUNREACH),
 * which the phone only reports after asking the whole network for it. Not the phone itself being
 * offline (ENETUNREACH).
 */
private fun Throwable.isNoDeviceAtAddress(): Boolean = generateSequence(this) { it.cause }.any {
    it is NoRouteToHostException || (it is ErrnoException && it.errno == OsConstants.EHOSTUNREACH)
}

/** Long enough for the phone to finish asking the network who has the address (about 3 s). */
private const val KNOCK_TIMEOUT_MS = 4_500
