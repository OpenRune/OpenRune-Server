@file:OptIn(dev.openrune.types.util.UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import kotlin.random.Random
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.salvage.SalvageRoll
import org.rsmod.content.skills.sailing.salvage.Salvages
import org.rsmod.content.skills.sailing.salvage.Shipwrecks
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.content.skills.sailing.scripts.SalvagingScript
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

class SalvagingDeps @Inject constructor(val boats: SailingBoats, val wrecks: Shipwrecks)

@Execution(ExecutionMode.SAME_THREAD)
class SalvagingTest {
    @Test
    fun GameTestState.`every salvage rolls only its own table`() = runGameTest {
        val random = Random(242)
        for (type in Salvages.salvage) {
            val objs = type.preRolls.map { it.find.obj } + type.table.mapNotNull { it.find?.obj }
            repeat(500) {
                when (val roll = Salvages.roll(type, random)) {
                    is SalvageRoll.Found -> assertTrue(roll.obj in objs)
                    is SalvageRoll.Shared -> assertTrue(type.table.any { it.shared == roll.table })
                    SalvageRoll.Clue -> error("No clue without a clue chance")
                    SalvageRoll.Nothing -> error("${type.name}'s table has no blank")
                }
            }
            for (obj in objs) {
                assertTrue(obj.asRSCM(RSCMType.OBJ) > 0)
            }
        }
        assertEquals(0, Salvages.hookTier("loc.salvaging_hook_raft_bronze"))
        assertEquals(6, Salvages.hookTier("loc.salvaging_hook_large_dragon_b"))
        assertEquals(3, Salvages.hookTier("loc.salvaging_hook_mithril"))
        assertEquals(-1, Salvages.hookTier("loc.sailing_salvaging_station_3x8"))
    }

    @Test
    fun GameTestState.`a hook reels salvage in from a raised wreck for sailing xp`() =
        runSalvagingTest { boats, wrecks ->
            val hook = boardWithHook(boats)
            val boat = checkNotNull(boats.boatOf(player))
            val wreck = wrecks.spawn("small", boat.entity.deckToRoot(hook.coords).translate(3, 0))
            val xp = player.statMap.getFineXP("stat.sailing")

            player.opLoc1(hook)
            advanceUntil({ player.inv.count(SMALL_SALVAGE) > 0 }, timeoutTicks = 60)
            assertTrue(player.statMap.getFineXP("stat.sailing") > xp)

            // Its first salvage started the wreck's timer; when it sinks, the salvage ends.
            wrecks.sink(wreck)
            advance(2)
            val count = player.inv.count(SMALL_SALVAGE)
            advance(12)
            assertEquals(count, player.inv.count(SMALL_SALVAGE))
        }

    @Test
    fun GameTestState.`a hook with no wreck in range reels nothing`() =
        runSalvagingTest { boats, wrecks ->
            val hook = boardWithHook(boats)
            val boat = checkNotNull(boats.boatOf(player))
            wrecks.spawn("small", boat.entity.deckToRoot(hook.coords).translate(20, 0))
            player.opLoc1(hook)
            advance(20)
            assertEquals(0, player.inv.count(SMALL_SALVAGE))
        }

    @Test
    fun GameTestState.`a wreck above the player's level can't be salvaged`() =
        runSalvagingTest { boats, wrecks ->
            val hook = boardWithHook(boats)
            val boat = checkNotNull(boats.boatOf(player))
            wrecks.spawn("merchant", boat.entity.deckToRoot(hook.coords).translate(3, 0))
            player.setBaseLevel("stat.sailing", 50)
            player.setCurrentLevel("stat.sailing", 50)
            player.opLoc1(hook)
            advance(20)
            assertEquals(0, player.inv.count("obj.sailing_merchant_shipwreck_salvage"))
        }

    @Test
    fun GameTestState.`a sunk wreck makes way for another of its site`() =
        runSalvagingTest { _, wrecks ->
            val wreck = wrecks.spawn("small", port.landing.translate(10, 10))
            val generation = wreck.generation
            wrecks.sink(wreck)
            assertFalse(wreck.raised)
            assertEquals(generation + 1, wreck.generation)
            // Alone at its site, it rises again a tick later.
            advanceUntil({ wreck.raised }, timeoutTicks = 3)
        }

    @Test
    fun GameTestState.`a port salvaging station sorts salvage into loot and xp`() =
        runSalvagingTest { _, _ ->
            player.inv[0] = InvObj(SMALL_SALVAGE.asRSCM(RSCMType.OBJ), 1)
            player.inv[1] = InvObj(SMALL_SALVAGE.asRSCM(RSCMType.OBJ), 1)
            val station = placeMapLoc(STATION_TILE, "loc.sailing_port_salvaging_station_port_sarim")
            val xp = player.statMap.getFineXP("stat.sailing")

            player.opLoc1(station)
            advanceUntil({ player.inv.count(SMALL_SALVAGE) == 0 }, timeoutTicks = 20)
            assertTrue(player.inv.objs.count { it != null } >= 1)
            assertTrue(player.statMap.getFineXP("stat.sailing") > xp)
        }

    @Test
    fun GameTestState.`salvage above the player's level isn't sorted`() =
        runSalvagingTest { _, _ ->
            player.setBaseLevel("stat.sailing", 10)
            player.setCurrentLevel("stat.sailing", 10)
            player.inv[0] = InvObj(SMALL_SALVAGE.asRSCM(RSCMType.OBJ), 1)
            val station = placeMapLoc(STATION_TILE, "loc.sailing_port_salvaging_station_port_sarim")
            player.opLoc1(station)
            advance(10)
            assertEquals(1, player.inv.count(SMALL_SALVAGE))
        }

    /* Helpers */

    /** The station is worked from its south side: put it just north of the player. */
    private val STATION_TILE: CoordGrid
        get() = port.landing.translate(-1, 1)

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))

    /** Gives the raft a bronze hook in place of its hold, boards it and finds the hook on deck. */
    private fun GameTestScope.boardWithHook(boats: SailingBoats): BoundLocInfo {
        val facility =
            BoatFacilities.hotspots(BoatType.Raft)[0].allowed.first {
                ServerCacheManager.getObject(it.loc)?.internalName == HOOK
            }
        BoatFacilities.build(player, 1, BoatType.Raft, 0, facility)
        player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
        advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
        val boat = checkNotNull(boats.boatOf(player))
        val spot = BoatFacilities.hotspots(BoatType.Raft)[0]
        val type = checkNotNull(ServerCacheManager.getObject(HOOK.asRSCM(RSCMType.LOC)))
        val coords = boat.deck(spot.tile)
        val loc = checkNotNull(findLoc(coords, type)) { "No hook at $coords" }
        return BoundLocInfo(loc, type)
    }

    private fun GameTestState.runSalvagingTest(body: GameTestScope.(SailingBoats, Shipwrecks) -> Unit) =
        runInjectedGameTest(SalvagingDeps::class, null, SailingScript::class, SalvagingScript::class) { deps ->
            val boats = deps.boats
            val wrecks = deps.wrecks
            boats.sailable = SailableCheck { _, _, level -> level == 0 }
            for (tile in listOf(port.landing, port.gangplank, STATION_TILE)) {
                allocZoneCollision(tile)
            }
            allocAround(port.mooring(BoatType.Raft))
            player.placeAt(port.landing)
            player.clearInv()
            player.setBaseLevel("stat.sailing", 99)
            player.setCurrentLevel("stat.sailing", 99)
            PlayerBoats.add(player, 1, BoatType.Raft, port)
            body(boats, wrecks)
        }

    private fun GameTestScope.allocAround(placement: BoatPlacement) {
        val x = placement.fineX shr 7
        val z = placement.fineZ shr 7
        for (dx in -40..40 step 8) {
            for (dz in -40..40 step 8) {
                allocZoneCollision(CoordGrid(x + dx, z + dz, 0))
            }
        }
    }

    private companion object {
        const val HOOK = "loc.salvaging_hook_raft_bronze"
        const val SMALL_SALVAGE = "obj.sailing_small_shipwreck_salvage"
    }
}
