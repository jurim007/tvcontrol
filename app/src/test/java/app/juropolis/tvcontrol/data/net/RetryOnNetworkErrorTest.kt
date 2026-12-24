package app.juropolis.tvcontrol.data.net

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

class RetryOnNetworkErrorTest {
    @Test
    fun startsAgainOnceTheNetworkIsBack() = runBlocking {
        var tries = 0
        retryOnNetworkError(delayMs = 5, onError = {}) {
            tries++
            if (tries < 3) throw IOException("Network is unreachable")
        }
        assertEquals(3, tries)
    }

    @Test
    fun stopsWhenCancelled() = runBlocking {
        var tries = 0
        val failed = CompletableDeferred<Unit>()
        val job = launch {
            retryOnNetworkError(delayMs = 60_000, onError = { failed.complete(Unit) }) {
                tries++
                throw IOException("Network is unreachable")
            }
        }
        failed.await()
        withTimeout(2_000) { job.cancelAndJoin() }
        assertEquals(1, tries)
    }
}
