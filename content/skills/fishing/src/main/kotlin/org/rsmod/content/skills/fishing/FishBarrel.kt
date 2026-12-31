package org.rsmod.content.skills.fishing

import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.table.fishing.FishingSpotRow
import org.rsmod.api.table.hunter.HunterAerialFishRow
import org.rsmod.game.entity.Player

internal object FishBarrel {
    const val BARREL_CLOSED: String = "obj.fish_barrel_closed"
    const val BARREL_OPEN: String = "obj.fish_barrel_open"
    const val SACK_CLOSED: String = "obj.fish_sack_barrel_closed"
    const val SACK_OPEN: String = "obj.fish_sack_barrel_open"
    const val CAPACITY: Int = 28

    val CONTENTS: AttributeKey<MutableMap<String, Int>> = AttributeKey(persistenceKey = "fish_barrel")

    val storable: Set<String> =
        (FishingSpotRow.all().map { it.fish } + HunterAerialFishRow.all().map { it.fish })
            .filterNot { it.isStackable }
            .mapTo(mutableSetOf("obj.tbwt_raw_karambwan")) { it.internalName }

    fun contents(player: Player): MutableMap<String, Int> =
        player.attr.getOrPut(CONTENTS) { mutableMapOf() }

    fun freeSpace(player: Player): Int =
        (CAPACITY - (player.attr[CONTENTS]?.values?.sum() ?: 0)).coerceAtLeast(0)

    fun deposit(player: Player, obj: String, amount: Int) {
        val contents = contents(player)
        contents[obj] = (contents[obj] ?: 0) + amount
    }

    fun takesIncoming(player: Player, obj: String): Boolean =
        obj in storable && isOpen(player) && freeSpace(player) > 0

    private fun isOpen(player: Player): Boolean =
        SACK_OPEN in player.worn || SACK_OPEN in player.inv || BARREL_OPEN in player.inv
}
