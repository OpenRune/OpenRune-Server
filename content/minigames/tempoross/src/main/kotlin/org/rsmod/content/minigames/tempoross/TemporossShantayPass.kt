package org.rsmod.content.minigames.tempoross

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants
import org.rsmod.game.entity.Player

internal const val SHANTAY_PASS_PRICE = 5

internal enum class ShantayPassPurchase {
    BOUGHT,
    NOT_ENOUGH_COINS,
    NO_SPACE,
}

internal fun Player.buyShantayPass(): ShantayPassPurchase {
    val bought =
        invTransaction(inv) {
            val target = select(inv)
            delete(target, TemporossConstants.COINS.asRSCM(RSCMType.OBJ), SHANTAY_PASS_PRICE)
            add(target, TemporossConstants.SHANTAY_PASS.asRSCM(RSCMType.OBJ), 1)
        }
        .success
    if (bought) {
        return ShantayPassPurchase.BOUGHT
    }
    if (inv.count(TemporossConstants.COINS) < SHANTAY_PASS_PRICE) {
        return ShantayPassPurchase.NOT_ENOUGH_COINS
    }
    return ShantayPassPurchase.NO_SPACE
}
