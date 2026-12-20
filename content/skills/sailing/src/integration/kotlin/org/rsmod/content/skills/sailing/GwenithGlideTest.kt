@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import jakarta.inject.Inject
import java.nio.file.Files
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.hit.plugin.PlayerHitScript
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.QuestRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.barracuda.BarracudaShips
import org.rsmod.content.skills.sailing.barracuda.BarracudaTrials
import org.rsmod.content.skills.sailing.barracuda.CourseLocs
import org.rsmod.content.skills.sailing.barracuda.GwenithGlide
import org.rsmod.content.skills.sailing.barracuda.GwenithMechanic
import org.rsmod.content.skills.sailing.barracuda.ResonanceCrystals
import org.rsmod.content.skills.sailing.barracuda.TrialCourses
import org.rsmod.content.skills.sailing.barracuda.TrialScoreboards
import org.rsmod.content.skills.sailing.scripts.GwenithGlideScript
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.content.skills.sailing.scripts.TemporTantrumScript
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class GwenithGlideTest {
    @Test
    fun GameTestState.`Gwyna, the portals, motes and resonance crystals are out by Port Gwenith`() =
        runGwenithTest { t ->
            advance(1)
            val gwyna = checkNotNull(t.ships.ship(GwenithGlide.GWYNA.key))
            assertEquals(listOf(GwenithGlide.MASTER_PARENT.asRSCM(RSCMType.NPC)), gwyna.npcs.map { it.id })
            assertEquals(GwenithGlide.COURSE, TrialCourses.at(2258, 3495))
            assertEquals(96, GwenithGlide.COURSE.crates.size)
            assertEquals(26, CourseLocs.locs(GwenithGlide.KEY, "portal").size)
            assertEquals(20, CourseLocs.locs(GwenithGlide.KEY, "mote").size)
            val pairTiles = GwenithGlide.PORTAL_PAIRS.flatMap { it.portals } + GwenithGlide.RETURN_PORTALS.map { it.at }
            assertEquals(pairTiles.toSet(), CourseLocs.locs(GwenithGlide.KEY, "portal").map { it.southWest }.toSet())
        }

    @Test
    fun GameTestState.`a Swordfish run imbues Ithell, Amlodd and Cadarn through their portals`() =
        runGwenithTest { t ->
            val boat = board(t.boats)
            boat.helmPlayer = player
            val trials = t.trials
            val course = GwenithGlide.COURSE
            val rank = course.ranks[1]
            assertEquals(3, rank.objectives)

            checkNotNull(trials.start(player, 1, course = course))
            advance(3)
            val run = checkNotNull(trials.runOf(player))
            for (clan in GwenithGlide.CLANS.take(3)) assertEquals(1, player.vars[GwenithGlide.crystalVarbit(clan)])
            assertEquals(0, player.vars[GwenithGlide.crystalVarbit("crwys")])
            boat.motion.moveMode = BoatMoveMode.Half
            advance(1)
            assertTrue(run.timing)
            boat.motion.moveMode = BoatMoveMode.Stopped
            boat.motion.velocity = 0

            for (crate in course.crates.take(rank.supplies)) {
                sailTo(boat, crate)
                advance(1)
            }
            assertTrue(run.remaining.isEmpty())

            val messages = ArrayList<String>()
            for ((n, clan) in GwenithGlide.CLANS.take(3).withIndex()) {
                val pair = GwenithGlide.PORTAL_PAIRS.first { it.clan == clan }
                sailTo(boat, pair.portals[1])
                advance(1)
                advance(1)
                messages += client.mapOf(MessageGame::message)
                assertEquals(tileOf(pair.exits[1]), CoordGrid(boat.motion.tileX, boat.motion.tileZ, 0))
                assertTrue(boat.motion.bursts.containsKey("gwenith:portal"))
                advance(GwenithMechanic.PORTAL_WAIT)
                val back = GwenithGlide.RETURN_PORTALS.first { it.clan == clan }
                sailTo(boat, back.at)
                advance(1)
                messages += client.mapOf(MessageGame::message)
                val name = clan.replaceFirstChar { it.uppercase() }
                assertTrue(messages.contains("<col=3366ff>You imbue the Crystal of $name (${n + 1}/3)!</col>")) { messages.toString() }
                if (n < 2) {
                    advance(1)
                    // Back beside the pair's other portal, the one not left through.
                    assertEquals(tileOf(back.exits[1]), CoordGrid(boat.motion.tileX, boat.motion.tileZ, 0))
                    assertEquals(0, player.vars[GwenithGlide.crystalVarbit(clan)])
                    advance(GwenithMechanic.PORTAL_WAIT)
                }
            }
            repeat(6) {
                advance(1)
                messages += client.mapOf(MessageGame::message)
            }
            assertTrue(messages.contains(GwenithMechanic.SUCKED))
            assertTrue(
                messages.any {
                    it ==
                        "You have completed the ${BarracudaTrials.blue("Gwenith Glide")} and achieved the " +
                            "${BarracudaTrials.blue("Swordfish rank")}."
                }
            ) { messages.toString() }
            assertNull(trials.runOf(player))
            assertEquals(1, trials.completions(player, course))
            for (clan in GwenithGlide.CLANS) assertEquals(0, player.vars[GwenithGlide.crystalVarbit(clan)])
        }

    @Test
    fun GameTestState.`a crystallised helm hurts its holder and breaks after three strikes with a burst`() =
        runGwenithTest { t ->
            val boat = board(t.boats)
            boat.helmPlayer = player
            val helm = checkNotNull(boat.entity.deckLocs.firstOrNull { BoatDeck.isHelm(boat, it) })
            val name = BoatDeck.nameOf(helm)
            t.resonance.crystallise(boat)
            assertTrue(t.resonance.crystallised(boat))
            assertTrue(client.mapOf(MessageGame::message).contains(ResonanceCrystals.CRYSTALLISED))
            val crystal = checkNotNull(ResonanceCrystals.crystallisedName(name))
            assertTrue(boat.entity.deckLocs.any { it.x == helm.x && it.z == helm.z && it.id == crystal.asRSCM(RSCMType.LOC) })
            player.setBaseLevel("stat.hitpoints", 99)
            player.setCurrentLevel("stat.hitpoints", 99)
            val hp = player.hitpoints
            advance(3)
            assertTrue(player.hitpoints < hp)

            repeat(3) { t.resonance.strike(player, boat) }
            assertFalse(t.resonance.crystallised(boat))
            assertTrue(client.mapOf(MessageGame::message).contains(ResonanceCrystals.CLEARED))
            assertTrue(boat.entity.deckLocs.any { it.x == helm.x && it.z == helm.z && it.id == helm.id })
            assertTrue(boat.motion.bursts.containsKey("gwenith:crystals"))
        }

    @Test
    fun GameTestState.`a crystal mote gives a burst of speed once in a while`() =
        runGwenithTest { t ->
            val boat = board(t.boats, withCatcher = true)
            assertTrue(WindCatcher.setEnabled(player, boat, on = true))
            val mote = CourseLocs.locs(GwenithGlide.KEY, "mote").first().southWest
            sailTo(boat, mote.translate(20, 0))
            advance(1)
            sailTo(boat, mote)
            advance(1)
            assertTrue(client.mapOf(MessageGame::message).contains(GwenithMechanic.MOTE_MESSAGE))
            assertTrue(boat.motion.bursts.containsKey("gwenith:mote"))
            assertEquals(1, WindCatcher.motes(player, boat.slot))
            advance(1)
            assertFalse(client.mapOf(MessageGame::message).contains(GwenithMechanic.MOTE_MESSAGE))
        }

    @Test
    fun GameTestState.`a crystal mote gives nothing without a catcher to hold it`() =
        runGwenithTest { t ->
            val boat = board(t.boats)
            val mote = CourseLocs.locs(GwenithGlide.KEY, "mote").first().southWest
            sailTo(boat, mote.translate(20, 0))
            advance(1)
            sailTo(boat, mote)
            advance(1)
            assertFalse(client.mapOf(MessageGame::message).contains(GwenithMechanic.MOTE_MESSAGE))
            assertFalse(boat.motion.bursts.containsKey("gwenith:mote"))
        }

    /* Helpers */

    private fun tileOf(placement: BoatPlacement): CoordGrid =
        CoordGrid(Math.floorDiv(placement.fineX, BoatMotion.FINE_PER_TILE), Math.floorDiv(placement.fineZ, BoatMotion.FINE_PER_TILE), 0)

    /** Puts the boat's centre on [tile], still. */
    private fun sailTo(boat: Boat, tile: CoordGrid) {
        boat.motion.fineX = tile.x * BoatMotion.FINE_PER_TILE + BoatMotion.FINE_PER_TILE / 2
        boat.motion.fineZ = tile.z * BoatMotion.FINE_PER_TILE + BoatMotion.FINE_PER_TILE / 2
    }

    private fun GameTestScope.board(boats: SailingBoats, withCatcher: Boolean = false): Boat {
        boats.sailable = SailableCheck { _, _, level -> level == 0 }
        for (tile in listOf(port.landing, port.gangplank)) {
            allocZoneCollision(tile)
        }
        val mooring = port.mooring(BoatType.Skiff)
        for (dx in -40..40 step 8) {
            for (dz in -40..40 step 8) {
                allocZoneCollision(CoordGrid((mooring.fineX shr 7) + dx, (mooring.fineZ shr 7) + dz, 0))
            }
        }
        val start = GwenithGlide.START
        for (dx in -16..16 step 8) {
            for (dz in -16..16 step 8) {
                allocZoneCollision(CoordGrid((start.fineX shr 7) + dx, (start.fineZ shr 7) + dz, 0))
            }
        }
        player.placeAt(port.landing)
        PlayerBoats.add(player, 1, BoatType.Skiff, port)
        if (withCatcher) {
            val hotspot = BoatFacilities.hotspots(BoatType.Skiff).first { spot -> spot.allowed.any(::isCatcher) }
            BoatFacilities.build(player, 1, BoatType.Skiff, hotspot.id, hotspot.allowed.first(::isCatcher))
        }
        val gangplank = checkNotNull(ServerCacheManager.getObject(GANGPLANK.asRSCM(RSCMType.LOC)))
        player.opLoc1(placeMapLoc(port.gangplank, GANGPLANK))
        repeat(10) {
            advance(1)
            if (player.worldEntity != null) {
                return checkNotNull(boats.boatOf(player))
            }
        }
        error("Not aboard (${gangplank.name})")
    }

    private fun GameTestState.runGwenithTest(body: GameTestScope.(GwenithTrial) -> Unit) =
        runInjectedGameTest(
            GwenithTrial::class,
            null,
            SailingScript::class,
            TemporTantrumScript::class,
            GwenithGlideScript::class,
            PlayerHitScript::class,
        ) { trial ->
            VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", QuestRow.getRow("dbrow.quest_pandemonium").endstate)
            player.setBaseLevel(SAILING, 99)
            val scoreboard = Files.createTempFile("barracuda-trials", ".properties")
            Files.delete(scoreboard)
            trial.scoreboards.file = scoreboard
            try {
                body(trial)
            } finally {
                Files.deleteIfExists(scoreboard)
            }
        }

    private fun isCatcher(facility: Facility): Boolean =
        WindCatcher.kindOf(checkNotNull(ServerCacheManager.getObject(facility.loc)).internalName) != null

    private companion object {
        const val GANGPLANK = "loc.sailing_gangplank_port_sarim"
        const val SAILING = "stat.sailing"
    }

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))
}

class GwenithTrial
@Inject
constructor(
    val trials: BarracudaTrials,
    val gwenith: GwenithMechanic,
    val resonance: ResonanceCrystals,
    val ships: BarracudaShips,
    val boats: SailingBoats,
    val scoreboards: TrialScoreboards,
)
