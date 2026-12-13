package com.example.data.monetization

import com.example.data.model.BillingPurchaseResult
import com.example.data.model.MembershipPlan
import com.example.data.model.MembershipTier

/**
 * Clean architecture boundary for future Google Play Billing Library integration
 * (`com.android.billingclient:billing-ktx`) with server-side purchase verification.
 *
 * SECURITY POLICY:
 * - Never simulates a successful subscription purchase.
 * - Never activates Premium membership locally without verified Google Play Billing confirmation.
 */
interface MembershipBillingProvider {
    val isPlayBillingConnected: Boolean
    val billingStatusLabel: String
    fun currentPlan(): MembershipPlan
    fun verifiedTierForCurrentUser(): MembershipTier
    suspend fun requestSubscriptionPurchase(): BillingPurchaseResult
}

class PlayBillingReadyMembershipManager : MembershipBillingProvider {
    override val isPlayBillingConnected: Boolean = false

    override val billingStatusLabel: String = "Google Play Billing Ready (Not Connected)"

    override fun currentPlan(): MembershipPlan = MembershipPlan()

    /**
     * Always returns FREE until a real, server-verified Google Play Billing subscription
     * entitlement is active.
     */
    override fun verifiedTierForCurrentUser(): MembershipTier = MembershipTier.FREE

    override suspend fun requestSubscriptionPurchase(): BillingPurchaseResult {
        val plan = currentPlan()
        return BillingPurchaseResult.BillingNotConnected(
            productId = plan.productId,
            priceDisplay = plan.priceDisplay,
            message = "Google Play Billing is not connected in this prototype build. " +
                "No charge was made and Premium (${plan.priceDisplay}) has not been activated. " +
                "Subscription activation will occur only after a verified Google Play Billing purchase."
        )
    }
}
