package org.rsmod.content.skills.construction.servants

import org.rsmod.api.attr.AttributeKey

data class ServantState(
    var type: ServantType,
    var phase: Phase = Phase.Idle,
    var tripsUntilPay: Int = TRIPS_PER_PAYMENT,
    var heldItems: MutableList<Pair<Int, Int>> = mutableListOf(),
    var returnTick: Int = 0,
) {
    enum class Phase { Idle, Fetching, AwaitingPickup, AwaitingPayment }

    companion object {
        const val TRIPS_PER_PAYMENT = 8
        const val MONEY_BAG_MAX = 3_000_000
        val ATTR = AttributeKey<ServantState>(persistenceKey = "poh_servant")
        val MONEY_BAG_ATTR = AttributeKey<Int>(persistenceKey = "poh_servant_moneybag")
    }
}
