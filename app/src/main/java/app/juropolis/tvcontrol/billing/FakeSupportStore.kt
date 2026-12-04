package app.juropolis.tvcontrol.billing

import android.app.Activity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * A stand-in for Google Play in debug builds and previews. Buying always succeeds after a short
 * pause and lasts until the app is closed, so the banner comes back on the next launch.
 */
internal class FakeSupportStore : SupportStore {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow(SupportState(price = FAKE_PRICE))
    override val state = mutableState.asStateFlow()
    private val mutableMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    override val messages = mutableMessages.asSharedFlow()

    override fun refresh() = Unit

    override fun purchase(activity: Activity) {
        scope.launch {
            if (state.value.owned) {
                mutableMessages.emit(SupportPurchases.ALREADY_SUPPORTER)
                return@launch
            }
            delay(800)
            mutableState.update { it.copy(owned = true) }
            mutableMessages.emit(SupportPurchases.THANK_YOU)
        }
    }

    override fun restore() {
        scope.launch {
            delay(500)
            val ownership = SupportOwnership(owned = state.value.owned, pending = false, toAcknowledge = emptyList())
            mutableMessages.emit(SupportPurchases.restoreMessage(ownership))
        }
    }

    override fun close() {
        scope.cancel()
    }

    private companion object {
        /** Debug only. Real builds always show the price Google Play gives. */
        const val FAKE_PRICE = "$2.99 (test)"
    }
}
