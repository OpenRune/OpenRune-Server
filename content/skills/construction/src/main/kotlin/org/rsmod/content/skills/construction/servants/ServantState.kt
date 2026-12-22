package org.rsmod.content.skills.construction.servants

import org.rsmod.api.attr.AttributeKey

/**
 * Session view of the player's servant. [type] and [tripsUntilPay] are mirrored into
 * `varp.poh_house_data` and the carried items live in `inv.poh_servant_inv`, so nothing here needs
 * to survive a logout; the attribute is deliberately transient.
 */
data class ServantState(
    var type: ServantType,
    var phase: Phase = Phase.Idle,
    var tripsUntilPay: Int = TRIPS_PER_PAYMENT,
    var returnTick: Int = 0,
) {
    enum class Phase { Idle, Fetching, AwaitingPickup, AwaitingPayment }

    companion object {
        const val TRIPS_PER_PAYMENT = 8
        const val MONEY_BAG_MAX = 3_000_000
        val ATTR = AttributeKey<ServantState>()
        val MONEY_BAG_ATTR = AttributeKey<Int>(persistenceKey = "poh_servant_moneybag")
    }
}
