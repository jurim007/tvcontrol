package app.juropolis.tvcontrol.data.protocol

import app.juropolis.tvcontrol.domain.TvTextBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TvTextBoxTest {
    /** The TV's report of a text box's contents after a change. */
    private fun textUpdate(counter: Int, text: String, start: Int, end: Int): ByteArray {
        val status = ProtoWriter().int(1, counter.toLong()).string(2, text).int(3, start.toLong()).int(4, end.toLong()).build()
        val update = ProtoWriter().bytes(2, status).build()
        return ProtoWriter().bytes(22, update).build()
    }

    @Test
    fun theTextBoxIsUnknownUntilTheTvReportsIt() {
        assertNull(TvImeField(id = 90).textBox)
    }

    @Test
    fun textUpdatesGiveTheCursor() {
        val field = TvRemoteProtocol.updateImeField(textUpdate(12, "hello", 5, 5), TvImeField(id = 90))
        assertEquals(TvTextBox(selectionStart = 5, selectionEnd = 5), field?.textBox)
        assertEquals(12, field?.counter)
    }

    @Test
    fun backspaceStopsWhenNothingIsBeforeTheCursor() {
        assertTrue(TvTextBox(5, 5).canDelete)
        assertTrue(TvTextBox(0, 3).canDelete)
        assertFalse(TvTextBox(0, 0).canDelete)
    }
}
