package org.rsmod.content.skills.magic.alchemy

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import org.rsmod.api.config.refs.params
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess

object AlchemyItems {
    private val COINS = "obj.coins".asRSCM(RSCMType.OBJ)

    fun ItemServerType.isAlchable(): Boolean = param(params.no_alchemy) == 0

    /** Returns false, having changed nothing, if the item left [targetSlot] or there is no room. */
    fun ProtectedAccess.replaceWithCoins(
        targetSlot: Int,
        targetObj: ItemServerType,
        coins: Int,
        autoCommit: Boolean = true,
    ): Boolean {
        val transaction =
            player.invTransaction(inv, autoCommit = autoCommit) {
                val targetInv = select(inv)
                delete {
                    from = targetInv
                    obj = targetObj.id
                    strictCount = 1
                    strictSlot = targetSlot
                }
                if (coins > 0) {
                    insert {
                        into = targetInv
                        obj = COINS
                        strictCount = coins
                    }
                }
            }
        return transaction.success
    }
}
