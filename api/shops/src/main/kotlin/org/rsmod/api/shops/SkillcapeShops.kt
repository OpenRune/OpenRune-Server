package org.rsmod.api.shops

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.invtx.invAddOrDrop
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onPlayerShopBought
import org.rsmod.api.table.SkillcapeShopRow
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal object SkillcapeShops {
    private const val MAX_LEVEL = 99

    private val shops = SkillcapeShopRow.all().associateBy(SkillcapeShopRow::shop)

    fun stockFor(player: Player, shopInv: String): String {
        val shop = shops[shopInv.asRSCM(RSCMType.INV)] ?: return shopInv
        if (player.statBase(shop.statGameval) < MAX_LEVEL) {
            return shopInv
        }
        val mastered = ServerCacheManager.getStats().values.count {
            player.statBase(it.gameval) >= MAX_LEVEL
        }
        val stock = if (mastered > 1) shop.trimmedCapeShop else shop.capeShop
        return checkNotNull(ServerCacheManager.getInventory(stock)).gameval
    }
}

public class SkillcapeHoodScript @Inject constructor(private val objRepo: ObjRepository) :
    PluginScript() {
    override fun ScriptContext.startup() {
        val hoods = buildMap {
            for (row in SkillcapeShopRow.all()) {
                put(row.capeShop to row.cape.id, row.hoodGameval)
                put(row.trimmedCapeShop to row.trimmedCape.id, row.hoodGameval)
            }
        }
        onPlayerShopBought {
            val hood = hoods[shop.inv.type.id to item.id] ?: return@onPlayerShopBought
            player.invAddOrDrop(objRepo, hood, count)
        }
    }
}
