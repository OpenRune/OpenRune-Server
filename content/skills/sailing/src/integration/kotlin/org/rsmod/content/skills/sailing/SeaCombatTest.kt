@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.combat.manager.CombatManagerModule
import org.rsmod.api.death.PvPPlayerHitHook
import org.rsmod.api.droptable.toml.DropTableTomlResolver
import org.rsmod.api.hit.plugin.NpcHitScript
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.drops.toml.ContentDropTableTomlResolver
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.content.skills.sailing.scripts.SeaCombatScript
import org.rsmod.content.skills.sailing.seacombat.Cannonball
import org.rsmod.content.skills.sailing.seacombat.Cannons
import org.rsmod.content.skills.sailing.seacombat.SeaCombat
import org.rsmod.content.skills.sailing.seacombat.SeaCreature
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class SeaCombatTest {
    @Test
    fun GameTestState.`every sea creature, its corpse, cannon and cannonball is in the cache`() = runGameTest {
        for (creature in SeaCreature.entries) {
            checkNotNull(ServerCacheManager.getNpc(creature.npcName.asRSCM(RSCMType.NPC))) { creature.npcName }
            checkNotNull(ServerCacheManager.getNpc(creature.deadName.asRSCM(RSCMType.NPC))) { creature.deadName }
            checkNotNull(ServerCacheManager.getAnim(creature.deathSeq.asRSCM(RSCMType.SEQ))) { creature.deathSeq }
        }
        for (cannon in Cannons.all) {
            checkNotNull(ServerCacheManager.getObject(cannon.loc)) { cannon.toString() }
        }
        for (ball in Cannonball.entries) {
            checkNotNull(ServerCacheManager.getItem(ball.obj.asRSCM(RSCMType.OBJ))) { ball.obj }
        }
        assertNotNull(ServerCacheManager.getAnim(SeaCombat.SEQ_PICK_UP.asRSCM(RSCMType.SEQ)))
        // Better gear and a better ball always hit more often than worse.
        assertTrue(SeaCombat.hitChance(10_000, 5_000) > SeaCombat.hitChance(5_000, 5_000))
        assertTrue(SeaCombat.hitChance(1, 10_000) < 0.01)
    }

    @Test
    fun GameTestState.`every spawn in the list is a sea creature`() = runGameTest {
        val stream = checkNotNull(SeaCombat::class.java.classLoader.getResourceAsStream("sailing/sea-creature-spawns.tsv"))
        val rows = stream.bufferedReader().readLines().filter { it.isNotBlank() && !it.startsWith("#") }
        assertTrue(rows.size > 1000) { "${rows.size} spawns" }
        for (row in rows) {
            checkNotNull(SeaCreature.of(row.split('\t')[0])) { row }
        }
    }

    @Test
    fun GameTestState.`a manned cannon sinks a creature in reach, and its corpse harvests`() =
        runInjectedGameTest(SeaCombat::class, DropsOnly(), SailingScript::class, SeaCombatScript::class, NpcHitScript::class) { combat ->
            val boats = combat.boats
            val (type, hotspot, facility) = cannonHotspot()
            val cannonLoc = facility.locs.first { Cannons.of(it) != null }
            player.setBaseLevel("stat.sailing", 99)
            player.setCurrentLevel("stat.sailing", 99)
            player.setBaseLevel("stat.ranged", 99)
            player.setCurrentLevel("stat.ranged", 99)
            val boat = board(boats, type) { BoatFacilities.build(player, 1, type, hotspot.id, facility) }
            boat.dockedAt = null

            // Man it, with bronze cannonballs to fire.
            player.clearInv()
            player.inv[0] = InvObj(Cannonball.Bronze.obj.asRSCM(RSCMType.OBJ), 200)
            val cannonType = checkNotNull(ServerCacheManager.getObject(cannonLoc))
            val loc = checkNotNull(findLoc(boat.deck(hotspot.tile), cannonType)) { "No cannon on the deck" }
            player.opLoc1(BoundLocInfo(loc, cannonType))
            advanceUntil({ combat.manning(player) }, timeoutTicks = 20)
            assertTrue(combat.manning(player))

            // A shark off the side the cannon faces, then Attack aims the cannon at it.
            val creature = SeaCreature.BullShark
            val outward = if (hotspot.side == 1) -1 else 1
            var shark: Npc? = null
            for (d in 3..10) {
                val tile = boat.rootOf(DeckTile(hotspot.tile.x + outward * d, hotspot.tile.z))
                val npc = combat.spawn(creature, tile, 0)
                if (combat.inReach(player, npc)) {
                    shark = npc
                    break
                }
                combat.removeCorpse(npc)
            }
            val target = checkNotNull(shark) { "No tile in the cannon's reach" }
            target.hitpoints = 1
            val xp = player.statMap.getFineXP("stat.sailing")
            combat.target(player, target)
            advanceUntil({ !target.isValidTarget() }, timeoutTicks = 120)
            assertTrue(player.statMap.getFineXP("stat.sailing") > xp)
            assertTrue(player.inv[0]!!.count < 200)

            // Its corpse floats up, the killer's to harvest.
            advanceUntil({ combat.corpses.isNotEmpty() }, timeoutTicks = 30)
            val corpse = checkNotNull(combat.corpses.keys.firstOrNull()) { "No corpse" }
            assertTrue(combat.corpses.getValue(corpse).owner === player)
            player.opNpc1(corpse)
            advanceUntil({ combat.corpses.isEmpty() }, timeoutTicks = 20)
            assertTrue(combat.corpses.isEmpty())
            // The loot comes at once; the net takes the corpse once it has dragged it in.
            advanceUntil({ !corpse.isSlotAssigned }, timeoutTicks = 20)
            assertFalse(corpse.isSlotAssigned)
            // Its loot (the seeded roll isn't the 1 in 50 of nothing) lands in the pack.
            assertTrue((1 until player.inv.size).any { player.inv[it] != null })
        }

    @Test
    fun GameTestState.`a cannon can't be worked while the boat is docked`() =
        runInjectedGameTest(SeaCombat::class, DropsOnly(), SailingScript::class, SeaCombatScript::class) { combat ->
            val (type, hotspot, facility) = cannonHotspot()
            board(combat.boats, type) { BoatFacilities.build(player, 1, type, hotspot.id, facility) }
            // Docked: still in port.
            combat.operate(player, hotspot.tile)
            assertFalse(combat.manning(player))
            assertTrue(client.mapOf(MessageGame::message).any { "own boat" in it })
        }

    private fun cannonHotspot(): Triple<BoatType, BoatHotspot, Facility> {
        for (type in BoatType.entries) {
            for (spot in BoatFacilities.hotspots(type)) {
                val facility =
                    spot.allowed
                        .filter { f -> f.locs.any { Cannons.of(it) != null } }
                        .minByOrNull { it.sailingLevel } ?: continue
                return Triple(type, spot, facility)
            }
        }
        error("No boat takes a cannon")
    }

    private fun GameTestScope.board(boats: SailingBoats, type: BoatType, before: () -> Unit = {}): Boat {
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
        if (PlayerBoats.get(player, 1) == null) {
            player.placeAt(port.landing)
            PlayerBoats.add(player, 1, type, port)
        }
        before()
        player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
        advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
        return checkNotNull(boats.boatOf(player)) { "Not aboard" }
    }

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))

    /** The combat managers, and the drop tables' resolver so harvest can roll a creature's table. */
    private class DropsOnly : AbstractModule() {
        override fun configure() {
            // Cannons are fired through the combat managers, which need their set bindings.
            install(CombatManagerModule())
            Multibinder.newSetBinder(binder(), PvPPlayerHitHook::class.java)
            bind(DropTableTomlResolver::class.java).to(ContentDropTableTomlResolver::class.java)
        }
    }
}
