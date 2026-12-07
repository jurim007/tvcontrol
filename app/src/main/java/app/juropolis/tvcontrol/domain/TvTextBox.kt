package app.juropolis.tvcontrol.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The cursor in the text box being typed in on the TV, as the TV reports it. */
data class TvTextBox(val selectionStart: Int, val selectionEnd: Int) {
    /** Whether Backspace would delete anything: text before the cursor, or selected text. */
    val canDelete: Boolean
        get() = selectionStart > 0 || selectionEnd > selectionStart
}

/** For TVs that don't report their text box. */
internal val UnknownTextBox: StateFlow<TvTextBox?> = MutableStateFlow<TvTextBox?>(null).asStateFlow()
