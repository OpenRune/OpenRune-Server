package org.rsmod.content.quest.area.kandarin.treegnomevillage

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.game.entity.Player

internal object TreeGnomeVillageItems {
    const val LOGS = "obj.logs"
    const val ORB = "obj.orb_of_protection"
    const val ORBS = "obj.orbs_of_protection"
    const val AMULET = "obj.gnome_amulet"

    const val LOGS_NEEDED = 6

    fun owns(player: Player, item: String): Boolean =
        item in player.inv || item in player.worn || item in player.invMap.getOrPut("inv.bank")

    fun giveLogs(player: Player): Boolean = take(player, LOGS, LOGS_NEEDED)

    fun handInOrb(player: Player): Boolean = takeAll(player, ORB)

    fun handInOrbs(player: Player): Boolean = takeAll(player, ORBS)

    fun give(player: Player, item: String): Boolean =
        player.invTransaction(player.inv) {
            add(select(player.inv), item.asRSCM(RSCMType.OBJ), count = 1)
        }.success

    private fun takeAll(player: Player, item: String): Boolean {
        val held = player.inv.count(item)
        return held > 0 && take(player, item, held)
    }

    private fun take(player: Player, item: String, count: Int): Boolean =
        player.invTransaction(player.inv) {
            delete(select(player.inv), item.asRSCM(RSCMType.OBJ), count)
        }.success
}
