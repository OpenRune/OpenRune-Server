package org.rsmod.content.minigames.mixology

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.obj.charges.ObjChargeManager
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.interfaces.omnishop.OmnishopBuyHook
import org.rsmod.content.skills.herblore.AlchemistsAmulet
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType
import org.rsmod.plugin.module.PluginModule

private var Player.shopPotionStorageUnlocked by boolVarBit("varbit.mm_potion_storage_unlocked")

class MixologyShopHooks @Inject constructor(private val charges: ObjChargeManager) :
    OmnishopBuyHook {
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

    override fun purchased(player: Player, shopRow: Int, stockRow: Int, obj: Int, quantity: Int) {
        if (stockRow == POTION_STORAGE.asRSCM(RSCMType.DBROW)) {
            player.shopPotionStorageUnlocked = true
            player.mes("You have unlocked potion storage within the bank!")
        }
        if (stockRow == AMULET.asRSCM(RSCMType.DBROW)) {
            chargeNewAmulets(player)
        }
        if (shopRow == SHOP.asRSCM(RSCMType.DBROW)) {
            CollectionLog.grant(player, obj, quantity)
        }
    }

    private fun chargeNewAmulets(player: Player) {
        for (slot in player.inv.objs.indices) {
            val obj = player.inv[slot] ?: continue
            if (!obj.isType(AlchemistsAmulet.CHARGED)) continue
            if (charges.getCharges(obj, AlchemistsAmulet.CHARGES) != 0) continue
            charges.setValue(player.inv, slot, AlchemistsAmulet.CHARGES, AlchemistsAmulet.FREE_CHARGES)
        }
    }

    private companion object {
        const val SHOP = "dbrow.mixology_rewards"
        const val POTION_STORAGE = "dbrow.mixology_stock_potion_storage"
        const val AMULET = "dbrow.mixology_stock_amulet"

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
