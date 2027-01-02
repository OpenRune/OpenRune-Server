package org.rsmod.content.areas.misc.revenantcaves

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.events.ReceivedLoot
import org.rsmod.api.player.ironman.isAnyIronman
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.random.GameRandom
import org.rsmod.content.drops.LootDelivery
import org.rsmod.game.damage.DamageContributor
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList

/** Supplies for everyone who hurt the maledictus, on top of the loot for who hurt it most. */
class MaledictusSupplies
@Inject
constructor(
    private val players: PlayerList,
    private val loot: LootDelivery,
    private val random: GameRandom,
) {
    fun give(npc: Npc) {
        val best = npc.findHero(players)
        for (fighter in npc.damageContributions.entries()) {
            val player = (fighter as? DamageContributor.ByPlayer)?.resolve(players) ?: continue
            if (player.isAnyIronman && player !== best) {
                player.mes(HELPED_IRONMAN, ChatType.Spam)
                continue
            }
            val supplies =
                listOf(
                    DropRollItem("obj.blighted_4dose2restore", 1),
                    DropRollItem(FOOD[random.of(FOOD.size)], 2),
                )
            for (received in loot.give(player, LootSource.Npc(npc), supplies, destination = null)) {
                player.announce(npc, received)
            }
        }
    }

    private fun Player.announce(npc: Npc, received: ReceivedLoot) {
        val name = ServerCacheManager.getItem(received.item.asRSCM(RSCMType.OBJ))?.name
        val drop = if (received.count == 1) name else "${received.count} x $name"
        mes(
            "<col=005f00>$displayName received a drop: $drop</col> " +
                "<col=106f10>(${npc.visType.name})</col>"
        )
    }

    private companion object {
        private val FOOD = listOf("obj.blighted_anglerfish", "obj.blighted_mantaray")
        private const val HELPED_IRONMAN =
            "As an Ironman, you don't get loot if other players helped you kill the monster."
    }
}
