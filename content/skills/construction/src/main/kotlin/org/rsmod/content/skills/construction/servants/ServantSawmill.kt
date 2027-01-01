package org.rsmod.content.skills.construction.servants

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.table.SawmillPlanksRow
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

object ServantSawmill {
    fun sendToSawmill(
        player: Player,
        type: ServantType,
        inv: Inventory,
        held: Inventory,
        planks: SawmillPlanksRow,
        count: Int,
    ): Boolean {
        if (!type.canSawmill) return false
        val logs = minOf(count, inv.count(planks.logsGameval), type.capacity)
        return loadServant(
            player,
            inv,
            held,
            cost =
                listOf(
                    ObjCount(planks.logs.id, logs),
                    ObjCount("obj.coins".asRSCM(RSCMType.OBJ), logs * planks.price),
                ),
            goods = ObjCount(planks.plank.id, logs),
        )
    }
}
