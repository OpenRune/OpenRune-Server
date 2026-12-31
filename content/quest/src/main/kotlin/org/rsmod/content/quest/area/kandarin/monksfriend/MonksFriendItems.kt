package org.rsmod.content.quest.area.kandarin.monksfriend

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.game.entity.Player

internal object MonksFriendItems {
    const val BLANKET = "obj.childs_blanket"
    const val JUG_WATER = "obj.jug_water"
    const val JUG_EMPTY = "obj.jug_empty"
    const val LOGS = "obj.logs"
    const val PLANK = "obj.woodplank"
    const val LAW_RUNE = "obj.lawrune"
    const val LAW_RUNE_COUNT = 8

    fun hasBlanket(player: Player): Boolean = player.inv.count(BLANKET) > 0

    fun hasWater(player: Player): Boolean = player.inv.count(JUG_WATER) > 0

    fun wood(player: Player): String? =
        when {
            player.inv.count(LOGS) > 0 -> LOGS
            player.inv.count(PLANK) > 0 -> PLANK
            else -> null
        }

    fun takeBlanket(player: Player): Boolean = take(player, BLANKET)

    fun giveWater(player: Player): Boolean =
        player.invTransaction(player.inv) {
            val inventory = select(player.inv)
            delete {
                from = inventory
                obj = JUG_WATER.asRSCM(RSCMType.OBJ)
                strictCount = 1
            }
            insert {
                into = inventory
                obj = JUG_EMPTY.asRSCM(RSCMType.OBJ)
                strictCount = 1
            }
        }.success

    fun takeWood(player: Player): Boolean {
        val wood = wood(player) ?: return false
        return take(player, wood)
    }

    private fun take(player: Player, item: String): Boolean =
        player.invTransaction(player.inv) {
            val inventory = select(player.inv)
            delete {
                from = inventory
                obj = item.asRSCM(RSCMType.OBJ)
                strictCount = 1
            }
        }.success
}
