package org.rsmod.api.droptable

import org.rsmod.game.entity.Player

private val PLAIN_RINGS =
    listOf(
        "obj.ring_of_wealth",
        "obj.ring_of_wealth_1",
        "obj.ring_of_wealth_2",
        "obj.ring_of_wealth_3",
        "obj.ring_of_wealth_4",
        "obj.ring_of_wealth_5",
    )

private val IMBUED_RINGS =
    listOf(
        "obj.ring_of_wealth_i",
        "obj.ring_of_wealth_i1",
        "obj.ring_of_wealth_i2",
        "obj.ring_of_wealth_i3",
        "obj.ring_of_wealth_i4",
        "obj.ring_of_wealth_i5",
    )

public fun Player.wearingRingOfWealth(): Boolean =
    PLAIN_RINGS.any { it in worn } || wearingImbuedRingOfWealth()

public fun Player.wearingImbuedRingOfWealth(): Boolean = IMBUED_RINGS.any { it in worn }
