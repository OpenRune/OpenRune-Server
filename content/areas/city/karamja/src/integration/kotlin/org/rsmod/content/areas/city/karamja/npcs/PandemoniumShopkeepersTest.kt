package org.rsmod.content.areas.city.karamja.npcs

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Test
import org.rsmod.api.player.interact.NpcInteractions
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.interact.InteractionOp
import org.rsmod.map.CoordGrid

class PandemoniumShopkeepersTest {
    @Test
    fun GameTestState.`bar trade waits for counter range and respects the claimed reward`() {
        for (claimed in listOf(0, 1)) {
            runGameTest(PandemoniumShopkeepersScript::class) {
                val counter = CoordGrid(3050, 2966)
                allocZoneCollision(counter)
                allocZoneCollision(counter.translateZ(3))
                player.teleport(counter.translateZ(3))
                player.withProtectedAccess {
                    vars["varbit.sailing_intro"] = 19
                    vars["varbit.sailing_bt_tempor_tantrum_collected_whirlpool_surprise"] = claimed
                }
                val npc =
                    spawnNpc(
                        counter,
                        checkNotNull(ServerCacheManager.getNpc("npc.steve_beanie")),
                    )
                val producer = NpcInteractions(eventBus)
                check(producer.hasOp(npc, player.vars, InteractionOp.Op3))
                producer.interact(player, npc, InteractionOp.Op3)
                val first = checkNotNull(producer.apTrigger(player, npc, InteractionOp.Op3))
                player.withProtectedAccess { check(eventBus.publish(this, first)) }
                assertEquals(null, player.openedShop)

                player.teleport(counter.translateZ(2))
                producer.interact(player, npc, InteractionOp.Op3)
                val second = checkNotNull(producer.apTrigger(player, npc, InteractionOp.Op3))
                player.withProtectedAccess { check(eventBus.publish(this, second)) }
                val shop = checkNotNull(player.openedShop)
                assertEquals(true, shop.inv.count("obj.beer") > 0)
                assertEquals(claimed == 1, shop.inv.count("obj.whirlpool_surprise") > 0)
            }
        }
    }
}
