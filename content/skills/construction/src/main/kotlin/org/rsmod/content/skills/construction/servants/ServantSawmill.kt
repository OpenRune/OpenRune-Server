package org.rsmod.content.skills.construction.servants

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

object ServantSawmill {
    data class PlankConversion(val logObj: String, val plankObj: String, val cost: Int)

    val CONVERSIONS = listOf(
        PlankConversion("obj.logs", "obj.woodplank", 100),
        PlankConversion("obj.oak_logs", "obj.plank_oak", 250),
        PlankConversion("obj.teak_logs", "obj.plank_teak", 500),
        PlankConversion("obj.mahogany_logs", "obj.plank_mahogany", 1500),
    )

    fun sendToSawmill(
        player: Player,
        type: ServantType,
        inv: Inventory,
        held: Inventory,
        logObj: String,
        count: Int,
    ): Boolean {
        val conversion = CONVERSIONS.find { it.logObj == logObj } ?: return false
        if (!type.canSawmill) return false
        val logs = minOf(count, inv.count(logObj), type.capacity)
        return loadServant(
            player,
            inv,
            held,
            cost =
                listOf(
                    ObjCount(logObj.asRSCM(RSCMType.OBJ), logs),
                    ObjCount("obj.coins".asRSCM(RSCMType.OBJ), logs * conversion.cost),
                ),
            goods = ObjCount(conversion.plankObj.asRSCM(RSCMType.OBJ), logs),
        )
    }
}
