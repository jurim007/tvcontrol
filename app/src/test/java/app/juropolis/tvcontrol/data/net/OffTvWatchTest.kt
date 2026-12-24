package app.juropolis.tvcontrol.data.net

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OffTvWatchTest {
    private val watch = OffTvWatch()

    @Test
    fun aTvThatAnswersAgainAfterASilenceIsBackOn() {
        assertFalse("still shutting down", watch.isBackOn(answersAsOn = true))
        assertFalse(watch.isBackOn(answersAsOn = false))
        assertTrue(watch.isBackOn(answersAsOn = true))
    }

    @Test
    fun aTvThatKeepsAnsweringInStandbyIsNotBackOn() {
        repeat(5) { assertFalse(watch.isBackOn(answersAsOn = true)) }
    }

    @Test
    fun turningTheTvOffAgainStartsOver() {
        watch.isBackOn(answersAsOn = false)
        watch.reset()
        assertFalse(watch.isBackOn(answersAsOn = true))
    }
}
