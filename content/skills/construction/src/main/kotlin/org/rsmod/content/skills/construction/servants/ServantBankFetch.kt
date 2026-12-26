package org.rsmod.content.skills.construction.servants

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

object ServantBankFetch {
    fun fetchFromBank(
        player: Player,
        type: ServantType,
        bank: Inventory,
        held: Inventory,
        objName: String,
        count: Int,
    ): Boolean {
        val goods = ObjCount(objName.asRSCM(RSCMType.OBJ), minOf(count, bank.count(objName), type.capacity))
        return loadServant(player, bank, held, cost = listOf(goods), goods = goods)
    }
}
