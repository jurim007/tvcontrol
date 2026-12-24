package app.juropolis.tvcontrol.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoticesTest {
    private val job = Job()
    private val notices = Notices(CoroutineScope(job + Dispatchers.Unconfined))
    private val shown get() = notices.host.currentSnackbarData?.visuals?.message

    @After
    fun stop() = job.cancel()

    @Test
    fun aNewMessageReplacesTheOneOnScreen() {
        notices.show("Reconnecting to the TV")
        notices.show("The TV is off")
        assertEquals("The TV is off", shown)
        notices.host.currentSnackbarData?.dismiss()
        assertNull(shown)
    }

    @Test
    fun pressingAgainDoesNotLineUpTheSameMessage() {
        repeat(5) { notices.show("No TV connected") }
        assertEquals("No TV connected", shown)
        notices.host.currentSnackbarData?.dismiss()
        assertNull(shown)
    }

    @Test
    fun aMessageCanShowAgainOnceItIsGone() {
        notices.show("No TV connected")
        notices.host.currentSnackbarData?.dismiss()
        notices.show("No TV connected")
        assertEquals("No TV connected", shown)
    }
}
