package org.rsmod.content.skills.fishing

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.inv.storage.VirtualStorage
import org.rsmod.api.inv.storage.mutate
import org.rsmod.api.table.fishing.FishingSpotRow
import org.rsmod.api.table.hunter.HunterAerialFishRow
import org.rsmod.game.entity.Player

object FishBarrel : VirtualStorage {
    const val BARREL_CLOSED: String = "obj.fish_barrel_closed"
    const val BARREL_OPEN: String = "obj.fish_barrel_open"
    const val SACK_CLOSED: String = "obj.fish_sack_barrel_closed"
    const val SACK_OPEN: String = "obj.fish_sack_barrel_open"
    const val CAPACITY: Int = 28

    private val CONTENTS: AttributeKey<MutableMap<String, Int>> =
        AttributeKey(persistenceKey = "fish_barrel")

    val storable: Set<String> =
        (FishingSpotRow.all().map { it.fish } + HunterAerialFishRow.all().map { it.fish })
            .filterNot { it.isStackable }
            .mapTo(mutableSetOf("obj.tbwt_raw_karambwan")) { it.internalName }

    fun contents(player: Player): Map<String, Int> = player.attr[CONTENTS]?.toMap() ?: emptyMap()

    private fun mutableContents(player: Player): MutableMap<String, Int> =
        player.attr.getOrPut(CONTENTS) { mutableMapOf() }

    override fun snapshot(player: Player): Map<Int, Int> {
        val stored = player.attr[CONTENTS] ?: return emptyMap()
        return stored.mapNotNull { (obj, amount) ->
            if (amount > 0) obj.asRSCM(RSCMType.OBJ) to amount else null
        }.toMap()
    }

    fun freeSpace(player: Player): Int =
        (CAPACITY - (player.attr[CONTENTS]?.values?.sum() ?: 0)).coerceAtLeast(0)

    fun deposit(player: Player, obj: String, amount: Int) {
        if (amount <= 0) return
        mutate(player) {
            val contents = mutableContents(player)
            contents[obj] = (contents[obj] ?: 0) + amount
        }
    }

    fun withdraw(player: Player, obj: String, amount: Int): Int =
        mutate(player) {
            val contents = mutableContents(player)
            val stored = contents[obj] ?: 0
            val removed = minOf(amount, stored).coerceAtLeast(0)
            if (removed <= 0) return@mutate 0
            val left = stored - removed
            if (left <= 0) {
                contents.remove(obj)
            } else {
                contents[obj] = left
            }
            removed
        }

    fun clear(player: Player) {
        mutate(player) { player.attr.remove(CONTENTS) }
    }

    fun takesIncoming(player: Player, obj: String): Boolean =
        obj in storable && isOpen(player) && freeSpace(player) > 0

    private fun isOpen(player: Player): Boolean =
        SACK_OPEN in player.worn || SACK_OPEN in player.inv || BARREL_OPEN in player.inv
}
