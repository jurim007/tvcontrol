package app.juropolis.tvcontrol.ui

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import app.juropolis.tvcontrol.BuildConfig
import app.juropolis.tvcontrol.billing.FakeSupportStore
import app.juropolis.tvcontrol.billing.PlaySupportStore
import app.juropolis.tvcontrol.billing.SupportStore

/** Holds the support purchase for the remote screen, across rotations. */
class SupportViewModel(application: Application) : AndroidViewModel(application) {
    private val store: SupportStore =
        if (BuildConfig.FAKE_BILLING) FakeSupportStore() else PlaySupportStore(application)

    internal val state = store.state
    internal val messages = store.messages

    fun refresh() = store.refresh()

    fun purchase(activity: Activity) = store.purchase(activity)

    fun restore() = store.restore()

    override fun onCleared() = store.close()
}
