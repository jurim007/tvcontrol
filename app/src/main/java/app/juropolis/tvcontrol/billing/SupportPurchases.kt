package app.juropolis.tvcontrol.billing

import com.android.billingclient.api.BillingClient.BillingResponseCode

/** A purchase from Google Play, reduced to what the support logic needs. */
internal data class PurchaseRecord(
    val products: List<String>,
    val state: PurchaseRecord.State,
    val acknowledged: Boolean,
    val token: String,
) {
    enum class State { PURCHASED, PENDING, UNSPECIFIED }
}

/** What a list of purchases means for the support purchase. */
internal data class SupportOwnership(
    val owned: Boolean,
    val pending: Boolean,
    /** Purchase tokens Google Play still needs acknowledged, or it refunds them after three days. */
    val toAcknowledge: List<String>,
)

/** Why a Google Play request didn't go through, in terms the user can act on. */
internal enum class SupportProblem {
    CANCELLED,
    ALREADY_OWNED,
    NETWORK,
    PLAY_UNAVAILABLE,
    PRODUCT_UNAVAILABLE,
    UNKNOWN,
}

internal object SupportPurchases {
    fun ownership(purchases: List<PurchaseRecord>): SupportOwnership {
        val support = purchases.filter { SUPPORT_PRODUCT_ID in it.products }
        val purchased = support.filter { it.state == PurchaseRecord.State.PURCHASED }
        return SupportOwnership(
            owned = purchased.isNotEmpty(),
            pending = purchased.isEmpty() && support.any { it.state == PurchaseRecord.State.PENDING },
            toAcknowledge = purchased.filterNot { it.acknowledged }.map { it.token },
        )
    }

    /** The problem behind a Google Play response code, or null when the request succeeded. */
    fun problem(responseCode: Int): SupportProblem? = when (responseCode) {
        BillingResponseCode.OK -> null
        BillingResponseCode.USER_CANCELED -> SupportProblem.CANCELLED
        BillingResponseCode.ITEM_ALREADY_OWNED -> SupportProblem.ALREADY_OWNED
        BillingResponseCode.NETWORK_ERROR,
        BillingResponseCode.SERVICE_TIMEOUT,
        BillingResponseCode.SERVICE_UNAVAILABLE,
        BillingResponseCode.SERVICE_DISCONNECTED -> SupportProblem.NETWORK
        BillingResponseCode.BILLING_UNAVAILABLE,
        BillingResponseCode.FEATURE_NOT_SUPPORTED -> SupportProblem.PLAY_UNAVAILABLE
        BillingResponseCode.ITEM_UNAVAILABLE,
        BillingResponseCode.DEVELOPER_ERROR -> SupportProblem.PRODUCT_UNAVAILABLE
        else -> SupportProblem.UNKNOWN
    }

    /** The notice for a failed purchase, or null when there's nothing to say (the user cancelled). */
    fun purchaseMessage(problem: SupportProblem): String? = when (problem) {
        SupportProblem.CANCELLED -> null
        SupportProblem.ALREADY_OWNED -> RESTORED
        SupportProblem.NETWORK ->
            "Couldn’t reach Google Play\nCheck your internet connection and try again."
        SupportProblem.PLAY_UNAVAILABLE ->
            "Google Play isn’t available\nSign in to the Play Store on this device, update it, and try again."
        SupportProblem.PRODUCT_UNAVAILABLE ->
            "Not available right now\nThe support purchase can’t be bought at the moment. Try again later."
        SupportProblem.UNKNOWN ->
            "Purchase didn’t go through\nYou weren’t charged. Try again in a moment."
    }

    /** The notice after a restore that reached Google Play. */
    fun restoreMessage(ownership: SupportOwnership): String = when {
        ownership.owned -> RESTORED
        ownership.pending -> PENDING
        else -> "No purchase found\nThis Google account hasn’t bought the support purchase."
    }

    /** The notice when a restore couldn't reach Google Play. */
    fun restoreFailedMessage(problem: SupportProblem): String = when (problem) {
        SupportProblem.PLAY_UNAVAILABLE ->
            "Google Play isn’t available\nSign in to the Play Store on this device, update it, and try again."
        else -> "Couldn’t check your purchase\nCheck your internet connection and try again."
    }

    const val THANK_YOU = "Thank you for your support!\nThe banner won’t show again."
    const val RESTORED = "Purchase restored\nThanks for supporting TVControl. The banner won’t show again."
    const val PENDING = "Payment pending\nThe banner goes away once Google Play confirms your payment."
    const val ALREADY_SUPPORTER = "You’re a supporter\nThanks for supporting TVControl!"
}
