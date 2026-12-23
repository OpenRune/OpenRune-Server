@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import kotlin.random.Random
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.QuestRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.crew.Crew
import org.rsmod.content.skills.sailing.crew.CrewDeck
import org.rsmod.content.skills.sailing.crew.CrewLine
import org.rsmod.content.skills.sailing.crew.CrewLines
import org.rsmod.content.skills.sailing.scripts.CrewDeckScript
import org.rsmod.content.skills.sailing.scripts.CrewScript
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class CrewDeckTest {
    @Test
    fun GameTestState.`the crew board a sloop, wander its deck, and the first waits on the docks`() = runCrewDeckTest { deck ->
        val crew = recruit("generic_1", "captain_siad", "ghost_jenkins")
        val boat = board(deck.boats, BoatType.Sloop)
        val tile = boat.deck(BoatType.Sloop.boardingTile)

        assertEquals(crew.map { it.id }, boat.crew.map { it.crew.id })
        assertTrue(boat.crew.all { it.npc.isSlotAssigned && it.npc.coords == tile })
        for ((slot, mate) in crew.withIndex()) {
            assertEquals(mate.id, player.vars[Crew.sidepanelVarbit(slot)])
            assertEquals(Crew.ABOARD, player.vars[mate.varbitVisibility])
        }
        assertEquals(0, player.vars[Crew.VARBIT_ON_DOCK])

        // Idle on deck they walk it, staying on its walkable tiles.
        deck.random = Random(7)
        advance(40)
        val walkable = BoatType.Sloop.walkable.map(boat::deck).toSet() + tile
        assertTrue(boat.crew.any { it.npc.coords != tile }) { "nobody moved off the boarding tile" }
        assertTrue(boat.crew.all { it.npc.coords in walkable }) { boat.crew.map { it.npc.coords }.toString() }

        val npcs = boat.crew.map { it.npc }
        player.opLoc1(gangplank())
        advanceUntil({ player.worldEntity == null }, timeoutTicks = 10)
        assertTrue(npcs.none { it.isSlotAssigned })
        assertEquals(0, player.vars[Crew.sidepanelVarbit(0)])
        assertEquals(crew[0].id, player.vars[Crew.VARBIT_ON_DOCK])
        assertEquals(Crew.ON_DOCK, player.vars[crew[0].varbitVisibility])
        assertEquals(Crew.AT_PANDEMONIUM, player.vars[crew[1].varbitVisibility])
    }

    @Test
    fun GameTestState.`the crewmate waits only on the pier where the boat was left`() = runCrewDeckTest { deck ->
        val crew = recruit("generic_1")
        board(deck.boats, BoatType.Sloop)
        player.opLoc1(gangplank())
        advanceUntil({ player.worldEntity == null }, timeoutTicks = 10)
        assertEquals(crew[0].id, player.vars[Crew.VARBIT_ON_DOCK])

        val elsewhere = SailingPorts.all.first { it.portId != port.portId && port.landing.chebyshevDistance(it.landing) > 100 }
        allocZoneCollision(elsewhere.landing)
        player.placeAt(elsewhere.landing)
        advance(3)
        assertEquals(0, player.vars[Crew.VARBIT_ON_DOCK])
        assertEquals(Crew.ON_DOCK, player.vars[crew[0].varbitVisibility])

        player.placeAt(port.landing)
        advance(3)
        assertEquals(crew[0].id, player.vars[Crew.VARBIT_ON_DOCK])
    }

    @Test
    fun GameTestState.`banking the cargo moves what the bank can take and leaves the rest in the hold`() =
        runCrewDeckTest { _ ->
            val hold = CargoHold.inventory(player, 1)
            hold.indices.forEach { hold[it] = null }
            val bank = player.invMap.getOrPut("inv.bank")
            bank.indices.forEach { bank[it] = null }
            VarPlayerIntMapSetter.set(player, "varbit.bank_capacity", 1)
            hold[0] = InvObj("obj.mcannonball", 50)
            hold[1] = InvObj("obj.bronze_cannonball", 30)

            assertEquals(1, CargoHold.bank(player, hold))
            assertEquals(50, bank.count("obj.mcannonball"))
            assertEquals(0, hold.count("obj.mcannonball"))
            assertEquals(30, hold.count("obj.bronze_cannonball"))
            assertEquals(0, bank.count("obj.bronze_cannonball"))
        }

    @Test
    fun GameTestState.`a skiff takes two, and crew management at sea changes who is aboard`() = runCrewDeckTest { deck ->
        val crew = recruit("generic_1", "captain_siad", "ghost_jenkins")
        val messages = ArrayList<String>()
        val boat = board(deck.boats, BoatType.Skiff) { messages += it }
        assertTrue(Crew.TOO_MANY in messages) { messages.toString() }
        assertEquals(crew.take(2).map { it.id }, boat.crew.map { it.crew.id })
        assertEquals(Crew.AT_PANDEMONIUM, player.vars[crew[2].varbitVisibility])

        // Jim cleared from the crew: he leaves the sidepanel at once and the deck when the interface
        // closes; Jenkins, now in the second sailing slot, comes aboard then.
        val jim = boat.crew.first().npc
        Crew.setSlot(player, 0, 0)
        deck.crewChanged(player, closed = false)
        assertEquals(listOf(crew[1].id), boat.crew.map { it.crew.id })
        assertEquals(0, player.vars[Crew.sidepanelVarbit(0)])
        assertTrue(jim.isSlotAssigned)
        deck.crewChanged(player, closed = true)
        assertFalse(jim.isSlotAssigned)
        assertEquals(listOf(crew[1].id, crew[2].id), boat.crew.map { it.crew.id })
        assertEquals(crew[2].id, player.vars[Crew.sidepanelVarbit(2)])
        // Jim sailed this trip, so he counts as aboard until it ends.
        assertEquals(Crew.ABOARD, player.vars[crew[0].varbitVisibility])
    }

    @Test
    fun GameTestState.`crewmates say their own lines at sea`() = runGameTest {
        assertTrue("Wish I had a boat." in CrewLines.of(Crew.byKey("generic_1"), CrewLine.Idle))
        assertTrue("I'm just happy to be here." in CrewLines.of(Crew.byKey("captain_siad"), CrewLine.Idle))
        assertTrue(CrewLines.of(Crew.byKey("ghost_jenkins"), CrewLine.Idle).all { it.startsWith("Woo") })
        assertTrue(CrewLines.of(Crew.byKey("generic_2"), CrewLine.Idle).isEmpty())
        for (crew in Crew.ALL) {
            assertNotNull(ServerCacheManager.getNpc(crew.shipNpc.asRSCM(RSCMType.NPC)))
        }
    }

    private fun locType(name: String) = checkNotNull(ServerCacheManager.getObject(name.asRSCM(RSCMType.LOC)))

    private fun GameTestScope.recruit(vararg keys: String): List<org.rsmod.content.skills.sailing.crew.Crewmate> {
        player.setBaseLevel("stat.sailing", 99)
        player.setCurrentLevel("stat.sailing", 99)
        return keys.map { key -> Crew.byKey(key).also { Crew.recruit(player, it) } }
    }

    private fun GameTestScope.gangplank(): BoundLocInfo =
        findLoc(port.gangplank, locType(GANGPLANK))?.let { BoundLocInfo(it, locType(GANGPLANK)) }
            ?: placeMapLoc(port.gangplank, GANGPLANK)

    private fun GameTestScope.board(boats: SailingBoats, type: BoatType, heard: (String) -> Unit = {}): Boat {
        boats.sailable = SailableCheck { _, _, level -> level == 0 }
        for (tile in listOf(port.landing, port.gangplank)) {
            allocZoneCollision(tile)
        }
        val mooring = port.mooring(type)
        for (dx in -40..40 step 8) {
            for (dz in -40..40 step 8) {
                allocZoneCollision(CoordGrid((mooring.fineX shr 7) + dx, (mooring.fineZ shr 7) + dz, 0))
            }
        }
        player.placeAt(port.landing)
        PlayerBoats.add(player, 1, type, port)
        player.opLoc1(gangplank())
        repeat(10) {
            advance(1)
            client.mapOf(MessageGame::message).forEach(heard)
            if (player.worldEntity != null) {
                return checkNotNull(boats.boatOf(player))
            }
        }
        error("Not aboard")
    }

    private fun GameTestState.runCrewDeckTest(body: GameTestScope.(CrewDeck) -> Unit) =
        runInjectedGameTest(CrewDeck::class, null, SailingScript::class, CrewDeckScript::class, CrewScript::class) { deck ->
            VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", QuestRow.getRow("dbrow.quest_pandemonium").endstate)
            body(deck)
        }

    private companion object {
        const val GANGPLANK = "loc.sailing_gangplank_port_sarim"
    }

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))
}
