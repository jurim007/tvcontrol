package app.juropolis.tvcontrol.data.net

/**
 * Tells when a TV that was turned off from the app is back on, for example with its own remote. A
 * TV still answers for a few seconds while it shuts down, and some answer all through standby, so
 * only an answer that follows a silence counts.
 */
internal class OffTvWatch {
    private var wasSilent = false

    fun isBackOn(answersAsOn: Boolean): Boolean {
        val backOn = answersAsOn && wasSilent
        wasSilent = !answersAsOn
        return backOn
    }

    fun reset() {
        wasSilent = false
    }
}
