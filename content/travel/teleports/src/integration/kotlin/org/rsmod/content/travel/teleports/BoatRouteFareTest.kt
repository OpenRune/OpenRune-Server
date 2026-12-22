package org.rsmod.content.travel.teleports

import dev.openrune.util.Wearpos
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.interact.NpcInteractions
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.interact.InteractionOp
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class BoatRouteFareTest {
    @Test
    fun GameTestState.`exact fare sails and a short fare keeps the whole pack`() {
        for (coins in listOf(29, 30, Int.MAX_VALUE)) {
            runGameTest(BoatRouteScript::class) {
                prepare(PORT_SARIM, coins)
                sail("npc.captain_tobias", InteractionOp.Op4)
                advance(ticks = 7)
                val paid = coins >= 30
                assertEquals(if (paid) coins - 30 else coins, player.inv.count("obj.coins"))
                assertEquals(if (paid) PANDEMONIUM else PORT_SARIM, player.coords)
                assertEquals(if (paid) 30 else 0, player.vars[COINS_LOST])
                assertEquals(27, player.inv.count("obj.kebab"))
            }
        }
    }

    @Test
    fun GameTestState.`all glove tiers discount only the eligible ferry legs`() {
        val legs =
            listOf(
                Leg("npc.captain_tobias", InteractionOp.Op4, PORT_SARIM, PANDEMONIUM, 30),
                Leg("npc.captain_tobias", InteractionOp.Op3, PORT_SARIM, MUSA_POINT, 15),
                Leg("npc.seaman_morris", InteractionOp.Op3, PANDEMONIUM, PORT_SARIM, 30),
                Leg("npc.seaman_morris", InteractionOp.Op4, PANDEMONIUM, MUSA_POINT, 15),
                Leg("npc.customs_officer", InteractionOp.Op4, MUSA_POINT, PANDEMONIUM, 15),
            )
        for (gloves in GLOVES) {
            for (leg in legs) {
                runGameTest(BoatRouteScript::class) {
                    prepare(leg.origin, 30)
                    player.worn[Wearpos.Hands.slot] = InvObj(gloves)
                    sail(leg.npc, leg.op)
                    advance(ticks = 7)
                    assertEquals(30 - leg.fare, player.inv.count("obj.coins"))
                    assertEquals(leg.fare, player.vars[COINS_LOST])
                    assertEquals(leg.destination, player.coords)
                    assertEquals(InvObj(gloves), player.worn[Wearpos.Hands.slot])
                    assertEquals(27, player.inv.count("obj.kebab"))
                }
            }
        }
    }

    @Test
    fun GameTestState.`rings do not waive destination option fares`() {
        for (ring in listOf("obj.ring_of_charos_unlocked", "obj.ring_of_charos")) {
            for (coins in listOf(0, 29, 30)) {
                runGameTest(BoatRouteScript::class) {
                    prepare(PORT_SARIM, coins)
                    player.worn[Wearpos.Ring.slot] = InvObj(ring)
                    val before = player.inv.objs.toList()
                    sail("npc.captain_tobias", InteractionOp.Op4)
                    advance(ticks = 7)
                    val paid = coins >= 30
                    assertEquals(if (paid) PANDEMONIUM else PORT_SARIM, player.coords)
                    assertEquals(if (paid) coins - 30 else coins, player.inv.count("obj.coins"))
                    assertEquals(if (paid) 30 else 0, player.vars[COINS_LOST])
                    assertEquals(InvObj(ring), player.worn[Wearpos.Ring.slot])
                    if (!paid) {
                        assertEquals(before, player.inv.objs.toList())
                    }
                }
            }
        }
    }

    @Test
    fun GameTestState.`an active travel cooldown cannot take another fare`() =
        runGameTest(BoatRouteScript::class) {
            prepare(PORT_SARIM, 30)
            player.withProtectedAccess { actionDelay = mapClock + 10 }
            val before = player.inv.objs.toList()
            sail("npc.captain_tobias", InteractionOp.Op4)
            advance(ticks = 7)
            assertEquals(PORT_SARIM, player.coords)
            assertEquals(before, player.inv.objs.toList())
            assertEquals(0, player.vars[COINS_LOST])
        }

    @Test
    fun GameTestState.`return travel takes one fare and preserves every other item`() =
        runGameTest(BoatRouteScript::class) {
            prepare(PANDEMONIUM, 60)
            sail("npc.seaman_morris", InteractionOp.Op3)
            advance(ticks = 7)
            assertEquals(PORT_SARIM, player.coords)
            assertEquals(30, player.inv.count("obj.coins"))
            assertEquals(30, player.vars[COINS_LOST])
            assertEquals(27, player.inv.count("obj.kebab"))
        }

    private fun GameTestScope.prepare(origin: CoordGrid, coins: Int) {
        allocZoneCollision(PORT_SARIM)
        allocZoneCollision(MUSA_POINT)
        allocZoneCollision(PANDEMONIUM)
        player.teleport(origin)
        player.clearAllInvs()
        player.fillInv(InvObj("obj.kebab"))
        if (coins > 0) {
            player.inv[0] = InvObj("obj.coins", coins)
        }
        player.withProtectedAccess { vars["varbit.sailing_intro"] = 19 }
    }

    private fun GameTestScope.sail(symbol: String, op: InteractionOp) {
        val npc = Npc(symbol, player.coords.translateZ(1))
        val producer = NpcInteractions(eventBus)
        check(producer.hasOp(npc, player.vars, op))
        val event = checkNotNull(producer.opTrigger(player, npc, op))
        player.withProtectedAccess { check(eventBus.publish(this, event)) }
    }

    private data class Leg(
        val npc: String,
        val op: InteractionOp,
        val origin: CoordGrid,
        val destination: CoordGrid,
        val fare: Int,
    )

    private companion object {
        const val COINS_LOST = "varp.tracking_coins_lost"
        val PORT_SARIM = CoordGrid(3029, 3217)
        val MUSA_POINT = CoordGrid(2956, 3146)
        val PANDEMONIUM = CoordGrid(3064, 3003)
        val GLOVES =
            listOf(
                "obj.atjun_gloves_easy",
                "obj.atjun_gloves_med",
                "obj.atjun_gloves_hard",
                "obj.atjun_gloves_elite",
            )
    }
}
