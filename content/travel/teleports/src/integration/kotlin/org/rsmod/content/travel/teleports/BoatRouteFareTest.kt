package org.rsmod.content.travel.teleports

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.util.Wearpos
import net.rsprot.protocol.game.outgoing.interfaces.IfOpenSub
import net.rsprot.protocol.game.outgoing.inv.UpdateInvFull
import net.rsprot.protocol.game.outgoing.inv.UpdateInvPartial
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import net.rsprot.protocol.game.outgoing.misc.player.RunClientScript
import net.rsprot.protocol.game.outgoing.sound.MidiJingle
import net.rsprot.protocol.game.outgoing.varp.VarpSmall
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.music.MusicRepository
import org.rsmod.api.player.interact.NpcInteractions
import org.rsmod.api.player.startInvTransmit
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.interact.InteractionOp
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class BoatRouteFareTest {
    @Test
    fun GameTestState.`exact fare sails and a short fare keeps the whole pack`() {
        for (coins in listOf(29, 30, Int.MAX_VALUE)) {
            runGameTest(BoatRouteScript::class) {
                prepare(PORT_SARIM, coins)
                sail("npc.captain_tobias", InteractionOp.Op4)
                val paid = coins >= 30
                if (paid) {
                    assertMessageSent("You pay the boarding charge of 30 coins.")
                }
                advance(ticks = 7)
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
                    player.worn.set(Wearpos.Hands.slot, InvObj(gloves))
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
                    player.worn.set(Wearpos.Ring.slot, InvObj(ring))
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

    @Test
    fun GameTestState.`Barnaby collects the direct fare without taking excess coins`() {
        val legs =
            listOf(
                Leg("npc.captain_barnaby", InteractionOp.Op3, ARDOUGNE, BRIMHAVEN_DECK, 30),
                Leg("npc.captain_barnaby", InteractionOp.Op4, ARDOUGNE, RIMMINGTON_DECK, 30),
                Leg("npc.captain_barnaby_karamja", InteractionOp.Op3, BRIMHAVEN, ARDOUGNE_DECK, 30),
                Leg("npc.captain_barnaby_karamja", InteractionOp.Op4, BRIMHAVEN, RIMMINGTON_DECK, 30),
                Leg("npc.captain_barnaby_rimmington", InteractionOp.Op3, RIMMINGTON, ARDOUGNE_DECK, 30),
                Leg("npc.captain_barnaby_rimmington", InteractionOp.Op4, RIMMINGTON, BRIMHAVEN_DECK, 30),
            )
        for (leg in legs) {
            for (gloves in listOf(false, true)) {
                val fare = if (gloves) leg.fare / 2 else leg.fare
                val enough = if (gloves) fare else fare + 1
                for (coins in listOf(fare - 1, enough)) {
                    runInjectedGameTest(
                        MusicRepository::class,
                        MusicModule,
                        BoatRouteScript::class,
                    ) { music ->
                        music.load()
                        allocZoneCollision(leg.origin)
                        allocZoneCollision(leg.destination)
                        prepare(leg.origin, coins)
                        player.withProtectedAccess { vars["varbit.myarm_barnabyswap"] = 0 }
                        player.worn.set(Wearpos.Ring.slot, InvObj("obj.ring_of_charos_unlocked"))
                        if (gloves) {
                            player.worn.set(Wearpos.Hands.slot, InvObj("obj.atjun_gloves_elite"))
                        }
                        val before = player.inv.objs.toList()
                        player.startInvTransmit(player.inv)
                        // Varps are only sent once the player has been through a tick.
                        advance(ticks = 2)
                        val type = ServerCacheManager.getNpc(leg.npc.asRSCM(RSCMType.NPC))
                        val npc =
                            spawnNpc(leg.origin.translateZ(1), checkNotNull(type)) {
                                mode = NpcMode.None
                            }
                        if (leg.op == InteractionOp.Op3) {
                            player.opNpc3(npc)
                        } else {
                            player.opNpc4(npc)
                        }
                        // One tick's packets, including those sent at the end of the tick.
                        advance(ticks = 1)
                        val sent = client.outgoingMessages
                        val paid = coins >= fare
                        if (!paid) {
                            assertEquals(
                                0,
                                client.countOf<MessageGame> { it.message.startsWith("You pay ") },
                            )
                        } else {
                            if (!gloves) {
                                assertMessageSent("You pay Captain Barnaby 30 coins.")
                            }
                            val coinsLost = COINS_LOST.asRSCM(RSCMType.VARP)
                            val fadeOverlay = "interface.fade_overlay".asRSCM(RSCMType.INTERFACE)
                            val sequence =
                                listOf(
                                    sent.indexOfFirst {
                                        it is MessageGame && it.message.startsWith("You pay ")
                                    },
                                    sent.indexOfFirst { it is VarpSmall && it.id == coinsLost },
                                    sent.indexOfFirst {
                                        it is UpdateInvPartial &&
                                            it.inventoryId == player.inv.type.id
                                    },
                                    sent.indexOfFirst { it is MidiJingle },
                                    sent.indexOfFirst {
                                        it is IfOpenSub && it.interfaceId == fadeOverlay
                                    },
                                    sent.indexOfFirst { it is RunClientScript && it.id == 948 },
                                )
                            assertTrue(sequence.first() >= 0 && sequence == sequence.sorted()) {
                                "Departure packets missing or out of order: $sequence"
                            }
                            val fullUpdates =
                                client.countOf<UpdateInvFull> {
                                    it.inventoryId == player.inv.type.id
                                }
                            val partialUpdates =
                                client.countOf<UpdateInvPartial> {
                                    it.inventoryId == player.inv.type.id
                                }
                            assertEquals(0 to 1, fullUpdates to partialUpdates)
                        }
                        advance(ticks = 7)
                        assertEquals(if (paid) leg.destination else leg.origin, player.coords)
                        assertEquals(if (paid) coins - fare else coins, player.inv.count("obj.coins"))
                        assertEquals(if (paid) fare else 0, player.vars[COINS_LOST])
                        assertEquals(27, player.inv.count("obj.kebab"))
                        if (!paid) {
                            assertEquals(before, player.inv.objs.toList())
                        }
                    }
                }
            }
        }
    }

    private fun GameTestScope.prepare(origin: CoordGrid, coins: Int) {
        allocZoneCollision(PORT_SARIM)
        allocZoneCollision(MUSA_POINT)
        allocZoneCollision(PANDEMONIUM)
        player.teleport(origin)
        player.clearAllInvs()
        player.fillInv(InvObj("obj.kebab"))
        if (coins > 0) {
            player.inv.set(0, InvObj("obj.coins", coins))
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

    private object MusicModule : AbstractModule() {
        override fun configure() {
            bind(MusicRepository::class.java).`in`(Scopes.SINGLETON)
        }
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
        val ARDOUGNE = CoordGrid(2683, 3271)
        val BRIMHAVEN = CoordGrid(2772, 3234)
        val RIMMINGTON = CoordGrid(2915, 3225)
        val ARDOUGNE_DECK = CoordGrid(2683, 3263, 1)
        val BRIMHAVEN_DECK = CoordGrid(2775, 3233, 1)
        val RIMMINGTON_DECK = CoordGrid(2915, 3221, 1)
        val GLOVES =
            listOf(
                "obj.atjun_gloves_easy",
                "obj.atjun_gloves_med",
                "obj.atjun_gloves_hard",
                "obj.atjun_gloves_elite",
            )
    }
}
