package app.juropolis.tvcontrol.billing

import android.app.Activity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** The Google Play product for the optional one-time support purchase. It never unlocks features. */
internal const val SUPPORT_PRODUCT_ID = "support_lifetime"

/** What the app knows about the support purchase. */
internal data class SupportState(
    /** This Google account bought the support purchase, so the banner stays hidden. */
    val owned: Boolean = false,
    /** A purchase is waiting for payment, such as cash at a store. */
    val pending: Boolean = false,
    /** The price as Google Play formats it for the user, or null until it loads. */
    val price: String? = null,
)

/**
 * The support purchase. The real one goes through Google Play Billing; debug builds use a fake,
 * because only a copy installed from Google Play can buy.
 */
internal interface SupportStore {
    val state: StateFlow<SupportState>

    /** Short notices for the user, as "Title\nDetails". */
    val messages: Flow<String>

    /** Checks the purchase again, such as when the app returns to the foreground. */
    fun refresh()

    /** Opens Google Play's purchase sheet. */
    fun purchase(activity: Activity)

    /** Looks for an earlier purchase on this Google account and reports what it found. */
    fun restore()

    fun close()
}
