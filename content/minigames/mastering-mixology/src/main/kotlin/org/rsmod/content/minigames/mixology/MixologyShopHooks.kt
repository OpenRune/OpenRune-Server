package org.rsmod.content.minigames.mixology

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.content.interfaces.omnishop.OmnishopBuyHook
import org.rsmod.game.entity.Player
import org.rsmod.plugin.module.PluginModule

private var Player.shopPotionStorageUnlocked by boolVarBit("varbit.mm_potion_storage_unlocked")

class MixologyShopHooks @Inject constructor() : OmnishopBuyHook {
    override fun denial(player: Player, stockRow: Int): String? {
        val level = HERBLORE_GATES.entries.firstOrNull { it.key.asRSCM(RSCMType.DBROW) == stockRow }?.value
        if (level != null && player.statBase("stat.herblore") < level) {
            return "You need a Herblore level of $level to buy that."
        }
        if (stockRow == POTION_STORAGE.asRSCM(RSCMType.DBROW) && player.shopPotionStorageUnlocked) {
            return "You have already unlocked potion storage."
        }
        return null
    }

    override fun replacesObj(stockRow: Int): Boolean =
        stockRow == POTION_STORAGE.asRSCM(RSCMType.DBROW)

    override fun purchased(player: Player, stockRow: Int, quantity: Int) {
        if (stockRow == POTION_STORAGE.asRSCM(RSCMType.DBROW)) {
            player.shopPotionStorageUnlocked = true
        }
    }

    private companion object {
        const val POTION_STORAGE = "dbrow.mixology_stock_potion_storage"

        val HERBLORE_GATES =
            mapOf(
                "dbrow.mixology_stock_low_potion_pack" to 60,
                "dbrow.mixology_stock_med_potion_pack" to 70,
                "dbrow.mixology_stock_high_potion_pack" to 85,
            )
    }
}

class MixologyShopModule : PluginModule() {
    override fun bind() {
        addSetBinding<OmnishopBuyHook>(MixologyShopHooks::class.java)
    }
}
