@file:OptIn(dev.openrune.types.util.UncheckedType::class)

package org.rsmod.content.skills.sailing

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dtx.core.ArgMap
import dtx.impl.chain.ChainRollableImpl
import dtx.impl.chain.ChainedTable
import jakarta.inject.Inject
import net.rsprot.protocol.game.outgoing.inv.UpdateInvPartial
import net.rsprot.protocol.game.outgoing.misc.player.RunClientScript
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDropReceiveHook
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.droptable.toml.DropTableTomlResolver
import org.rsmod.api.player.startInvTransmit
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.drops.toml.ContentDropTableTomlResolver
import org.rsmod.content.other.treasuretrails.TreasureTrailsScript
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirementPolicy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.sailing.salvage.Salvages
import org.rsmod.content.skills.sailing.salvage.Shipwrecks
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.content.skills.sailing.scripts.SalvagingScript
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

class SalvagingDeps @Inject constructor(val boats: SailingBoats, val wrecks: Shipwrecks)

@Execution(ExecutionMode.SAME_THREAD)
class SalvagingTest {
    @Test
    fun GameTestState.`every wreck, site and salvage table comes from the cache and the drop tables`() =
        runInjectedGameTest(DropTableRegistry::class, LootDependencies()) { drops ->
            assertEquals(8, Salvages.wrecks.size)
            assertEquals(35, Salvages.sites.size)
            assertEquals(185, Salvages.sites.sumOf { it.spots.size })
            for (type in Salvages.wrecks.values) {
                assertEquals(7, type.success.size)
                assertTrue(Salvages.sites.any { it.type == type }) { type.key }
                val table = checkNotNull(drops.forObj(type.salvage)) { "No table for ${type.key}" }
                assertEquals(type.salvageName, table.tableIdentifier)
                repeat(500) {
                    for (drop in table.roll(player, ArgMap()).toDropList().filter { !it.isNothing }) {
                        assertTrue(drop.obj.asRSCM(RSCMType.OBJ) > 0)
                    }
                }
            }
        }

    @Test
    fun GameTestState.`a sailors' amulet isn't found by a player who has one`() =
        runInjectedGameTest(DropTableRegistry::class, LootDependencies()) { drops ->
            val table = checkNotNull(drops.forObj("obj.sailing_merchant_shipwreck_salvage"))
            val finds = table.tableEntries.filterIsInstance<ChainedTable<Player, DropRollItem>>().single()
            val amulet =
                finds.tableEntries.filterIsInstance<ChainRollableImpl<Player, DropRollItem>>().single { link ->
                    link.rollable.roll(player, ArgMap()).toDropList().any { it.obj == AMULET }
                }
            player.clearAllInvs()
            assertFalse(amulet.hooks.skipLink(player))
            player.inv[0] = InvObj("obj.sailors_amulet".asRSCM(RSCMType.OBJ), 1)
            assertTrue(amulet.hooks.skipLink(player))
        }

    @Test
    fun GameTestState.`a clue roll at the clue limit still gives the salvage's normal loot`() =
        runInjectedGameTest(DropTableRegistry::class, LootDependencies(), TreasureTrailsScript::class) { drops ->
            val policy = QuestRequirements.activePolicy()
            try {
                // With X Marks the Spot done, clues come in scroll boxes.
                QuestRequirements.install(QuestRequirementPolicy(QuestRequirementMode.AssumeCompleted))
                for ((salvage, box) in SALVAGE_CLUES) {
                    val table = checkNotNull(drops.forObj(salvage))
                    val chain = table.tableEntries.filterIsInstance<ChainedTable<Player, DropRollItem>>().single()
                    val clue = chain.tableEntries.filterIsInstance<ChainRollableImpl<Player, DropRollItem>>().first()
                    fun roll() = clue.rollable.roll(player, ArgMap()).toDropList().filter { !it.isNothing }

                    player.clearAllInvs()
                    assertEquals(listOf(box), roll().map { it.obj })
                    player.inv[0] = InvObj(box.asRSCM(RSCMType.OBJ), MORE_THAN_THE_LIMIT)
                    repeat(20) {
                        val found = roll().single()
                        assertNull(found.clue)
                        assertTrue(found.obj != box)
                    }
                }
            } finally {
                QuestRequirements.install(policy)
            }
        }

    @Test
    fun GameTestState.`a hook loc's name gives its tier`() = runGameTest {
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

            player.startInvTransmit(player.inv)
            player.opLoc1(hook)
            advanceUntil({ player.inv.count(SMALL_SALVAGE) > 0 }, timeoutTicks = 60)
            assertTrue(player.statMap.getFineXP("stat.sailing") > xp)
            // As live: the backpack first, then the loot tracker.
            val sent = client.outgoingMessages
            val backpack = sent.indexOfLast { it is UpdateInvPartial && it.inventoryId == player.inv.type.id }
            assertTrue(backpack in 0 until sent.indexOfFirst { it is RunClientScript && it.id in LOOT_SCRIPTS })
            val (source, loot) =
                client.filterIsInstance<RunClientScript>().filter { it.id in LOOT_SCRIPTS }.also { scripts ->
                    assertEquals(LOOT_SCRIPTS, scripts.map { it.id })
                }.map { it.values }
            val wreckLoc = "loc.sailing_small_shipwreck".asRSCM(RSCMType.LOC)
            assertEquals(wreckLoc, source[0])
            assertEquals(listOf(wreckLoc, source[1], SMALL_SALVAGE.asRSCM(RSCMType.OBJ), 1), loot)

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
        runInjectedGameTest(SalvagingDeps::class, LootDependencies(), SailingScript::class, SalvagingScript::class) { deps ->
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

    private class LootDependencies : AbstractModule() {
        override fun configure() {
            bind(DropTableTomlResolver::class.java).to(ContentDropTableTomlResolver::class.java)
            Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
            Multibinder.newSetBinder(binder(), NpcDropReceiveHook::class.java)
        }
    }

    private companion object {
        const val HOOK = "loc.salvaging_hook_raft_bronze"
        const val SMALL_SALVAGE = "obj.sailing_small_shipwreck_salvage"
        const val AMULET = "obj.sailors_amulet_empty"
        const val MORE_THAN_THE_LIMIT = 100

        val SALVAGE_CLUES =
            mapOf(
                "obj.sailing_fisherman_shipwreck_salvage" to "obj.league_clue_box_easy",
                "obj.sailing_mercenary_shipwreck_salvage" to "obj.league_clue_box_hard",
            )

        /** The loot tracker's scripts for a loc: its source, then what it gave. */
        val LOOT_SCRIPTS = listOf(7193, 7194)
    }
}
