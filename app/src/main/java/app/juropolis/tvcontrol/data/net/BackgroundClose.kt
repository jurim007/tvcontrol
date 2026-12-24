package app.juropolis.tvcontrol.data.net

import java.io.Closeable
import java.io.IOException
import kotlin.concurrent.thread

/**
 * Closes [connections] on a thread of its own. Closing a TLS socket sends a last packet, which
 * Android forbids on the main thread, and that's where closing a window or the app ends up. The
 * thread belongs to no scope, so connections are also closed while the app is shutting down.
 */
internal fun closeInBackground(connections: List<Closeable>) {
    if (connections.isEmpty()) return
    thread(name = "TVControl close", isDaemon = true) {
        connections.forEach { connection ->
            try {
                connection.close()
            } catch (_: IOException) {
                // Already gone, which is what closing it was for.
            }
        }
    }
}
