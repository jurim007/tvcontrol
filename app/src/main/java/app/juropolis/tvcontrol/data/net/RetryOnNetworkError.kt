package app.juropolis.tvcontrol.data.net

import java.io.IOException
import kotlinx.coroutines.delay

/** Runs [block] until it ends normally, starting it again [delayMs] after a network error, such as Wi-Fi dropping. */
internal suspend fun retryOnNetworkError(delayMs: Long, onError: (IOException) -> Unit, block: suspend () -> Unit) {
    while (true) {
        try {
            return block()
        } catch (error: IOException) {
            onError(error)
        }
        delay(delayMs)
    }
}
