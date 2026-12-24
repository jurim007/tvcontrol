package app.juropolis.tvcontrol.data.net

import java.io.Closeable
import java.io.IOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundCloseTest {
    /** Android stops the app when a secure connection is closed on the thread that draws the screen. */
    @Test
    fun closesAwayFromTheCallersThread() {
        val closedOn = CompletableFuture<Thread>()
        closeInBackground(listOf(Closeable { closedOn.complete(Thread.currentThread()) }))
        assertNotSame(Thread.currentThread(), closedOn.get(2, TimeUnit.SECONDS))
    }

    @Test
    fun oneFailingConnectionDoesNotKeepTheOthersOpen() {
        val closed = CompletableFuture<Boolean>()
        closeInBackground(listOf(Closeable { throw IOException("already gone") }, Closeable { closed.complete(true) }))
        assertTrue(closed.get(2, TimeUnit.SECONDS))
    }
}
