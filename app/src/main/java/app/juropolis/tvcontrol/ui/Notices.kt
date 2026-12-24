package app.juropolis.tvcontrol.ui

import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Shows short messages over the remote, one at a time. A new message replaces the one on screen,
 * so it's always about the latest press, and a repeat of it doesn't line up behind it.
 */
internal class Notices(private val scope: CoroutineScope) {
    val host = SnackbarHostState()

    private var latest: String? = null
    private var showing: Job? = null

    fun show(message: String) {
        if (message == latest && showing?.isActive == true) return
        showing?.cancel()
        latest = message
        showing = scope.launch { host.showSnackbar(message, duration = noticeDuration(message)) }
    }
}
