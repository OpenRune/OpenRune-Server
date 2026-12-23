package org.rsmod.api.shops

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.table.SkillcapeShopRow
import org.rsmod.game.entity.Player

/** Skill masters who run a shop stock their cape for players who have mastered the skill. */
internal object SkillcapeShops {
    private const val MAX_LEVEL = 99

    private val shops by lazy { SkillcapeShopRow.all().associateBy(SkillcapeShopRow::shop) }

    fun stockFor(player: Player, shopInv: String): String {
        val shop = shops[shopInv.asRSCM(RSCMType.INV)] ?: return shopInv
        if (player.statBase(shop.statGameval) < MAX_LEVEL) {
            return shopInv
        }
        val mastered = ServerCacheManager.getStats().values.count {
            player.statBase(it.gameval) >= MAX_LEVEL
        }
        val stock = if (mastered > 1) shop.trimmedCapeShop else shop.capeShop
        return RSCM.getReverseMapping(RSCMType.INV, stock)
    }
}
