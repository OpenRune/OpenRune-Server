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
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.QuestRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.barracuda.BarracudaShips
import org.rsmod.content.skills.sailing.barracuda.BarracudaTrials
import org.rsmod.content.skills.sailing.barracuda.CourseLocs
import org.rsmod.content.skills.sailing.barracuda.JubblyJive
import org.rsmod.content.skills.sailing.barracuda.JubblyMechanic
import org.rsmod.content.skills.sailing.barracuda.TemporHazards
import org.rsmod.content.skills.sailing.barracuda.TrialCourses
import org.rsmod.content.skills.sailing.barracuda.TrialScoreboards
import org.rsmod.content.skills.sailing.scripts.JubblyJiveScript
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.content.skills.sailing.scripts.TemporTantrumScript
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class JubblyJiveTest {
    @Test
    fun GameTestState.`Gurtob, Ros and the toad boat come out at Backwater`() =
        runJubblyTest { t ->
            advance(1)
            val gurtob = checkNotNull(t.ships.ship(JubblyJive.GURTOB.key))
            val toads = checkNotNull(t.ships.ship(JubblyJive.TOAD_BOAT.key))
            assertEquals(
                listOf(JubblyJive.MASTER_PARENT, JubblyJive.ROS_PARENT).map { it.asRSCM(RSCMType.NPC) },
                gurtob.npcs.map { it.id },
            )
            assertEquals(1, toads.npcs.size)
            assertTrue(gurtob.npcs[0].movementLocked)
            assertFalse(gurtob.npcs[1].movementLocked)
            assertTrue(gurtob.npcs.all { it.scriptedMovement })
            assertEquals(JubblyJive.COURSE, TrialCourses.at(2436, 3018))
            assertEquals(56, JubblyJive.COURSE.crates.size)
            assertTrue(JubblyJive.COURSE.rapids.all { it.tier == 2 })
            assertTrue(JubblyJive.COURSE.poolTiles.isNotEmpty())
        }

    @Test
    fun GameTestState.`a Swordfish run with toads, outcrops, the jubbly's hops and its lure to Gurtob`() =
        runJubblyTest { t ->
            val boat = board(t.boats)
            fitForTrials(boat)
            boat.helmPlayer = player
            val trials = t.trials
            val course = JubblyJive.COURSE
            val rank = course.ranks[1]
            assertEquals(1, rank.objectives)

            checkNotNull(trials.start(player, 1, course = course))
            advance(3)
            val run = checkNotNull(trials.runOf(player))
            assertEquals(course, run.course)
            for (n in 0..2) assertEquals(JubblyMechanic.UNUSED, player.vars[JubblyJive.pillarVarbit(n)])
            assertEquals(JubblyMechanic.JUBBLY, player.vars[JubblyJive.pillarVarbit(3)])
            assertEquals(JubblyMechanic.FREE, player.vars[JubblyJive.pillarVarbit(4)])
            assertEquals(2, player.vars[course.previousVarbit])
            assertEquals(1, t.jubbly.birds(run).size)

            boat.motion.moveMode = BoatMoveMode.Half
            advance(1)
            assertTrue(run.timing)
            boat.motion.moveMode = BoatMoveMode.Stopped
            boat.motion.velocity = 0

            // No toads yet; then a load of four, and the pile won't give more.
            t.jubbly.throwToad(player, 4)
            assertTrue(client.mapOf(MessageGame::message).contains(JubblyMechanic.NO_TOADS))
            t.jubbly.collect(player)
            assertTrue(
                client.mapOf(MessageGame::message).any { it.contains("You collect four balloon toads. Time to lure some jubblies!") }
            )
            t.jubbly.collect(player)
            assertTrue(client.mapOf(MessageGame::message).contains(JubblyMechanic.FULL))
            advance(3)
            assertTrue(t.jubbly.toadsOnDeck(boat))

            // A toad on each outcrop from 4 to 7; a second on 4 is refused.
            for (n in 4..7) t.jubbly.throwToad(player, n)
            t.jubbly.throwToad(player, 4)
            val thrown = client.mapOf(MessageGame::message)
            assertEquals(4, thrown.count { it == JubblyMechanic.THROWN })
            assertFalse(t.jubbly.toadsOnDeck(boat))
            advance(JubblyMechanic.LAND_TICKS + 1)
            for (n in 4..7) assertEquals(JubblyMechanic.TOAD, player.vars[JubblyJive.pillarVarbit(n)])

            // The lost supplies, sailed over.
            for (crate in course.crates.take(rank.supplies)) {
                sailTo(boat, crate)
                advance(1)
            }
            sailTo(boat, CoordGrid(2436, 3018, 0))
            assertTrue(run.remaining.isEmpty())

            // The jubbly hops outcrop by outcrop to Gurtob's.
            val messages = ArrayList<String>()
            repeat(80) {
                advance(1)
                messages += client.mapOf(MessageGame::message)
                if (trials.runOf(player) == null) return@repeat
            }
            assertTrue(messages.contains("<col=3366ff>You successfully lure a jubbly to Gurtob!</col>")) { messages.toString() }
            assertNull(trials.runOf(player))
            assertTrue(
                messages.any {
                    it ==
                        "You have completed the ${BarracudaTrials.blue("Jubbly Jive")} and achieved the " +
                            "${BarracudaTrials.blue("Swordfish rank")}."
                }
            ) { messages.toString() }
            assertEquals(1, trials.completions(player, course))
            assertTrue(trials.rankBeaten(player, 1, course))
            assertFalse(trials.rankBeaten(player, 1))
            for (n in 0 until 8) assertEquals(0, player.vars[JubblyJive.pillarVarbit(n)])
            assertTrue(player.inv.objs.any { it?.id == rank.reward })
        }

    @Test
    fun GameTestState.`fetid pools hold the boat to half a tile a tick unless a burst is up`() =
        runJubblyTest { t ->
            val boat = board(t.boats)
            fitForTrials(boat)
            val pool = CourseLocs.pools(JubblyJive.KEY).first().southWest
            val clear = clearOfPools(pool)
            sailTo(boat, clear)
            advance(1)
            sailTo(boat, pool)
            advance(1)
            assertTrue(client.mapOf(MessageGame::message).contains(TemporHazards.POOL_SLOWED))
            assertEquals(TemporHazards.POOL_SPEED, boat.motion.speedLimits[TemporHazards.FETID_KEY])
            sailTo(boat, clear)
            advance(TemporHazards.POOL_TICKS + 1)
            assertNull(boat.motion.speedLimits[TemporHazards.FETID_KEY])

            boat.motion.boost = BoatMovement.BURST_STEP
            advance(1)
            assertTrue(client.mapOf(MessageGame::message).contains(TemporHazards.POOL_PROTECTED))
            sailTo(boat, pool)
            advance(1)
            assertNull(boat.motion.speedLimits[TemporHazards.FETID_KEY])
        }

    @Test
    fun GameTestState.`strong rapids give a whole tile a tick to a helm that can take them`() =
        runJubblyTest { t ->
            val boat = board(t.boats)
            val rapid = JubblyJive.COURSE.rapids.first()
            val onto = rapid.southWest.translate(2, 2)
            val hp = t.hitpoints.current(boat)
            sailTo(boat, clearOfRapids(rapid.southWest))
            advance(1)
            sailTo(boat, onto)
            advance(1)
            assertTrue(
                client.mapOf(MessageGame::message).any { it.contains("helm was not strong enough to safely traverse the strong rapids") }
            )
            assertEquals(hp - TemporHazards.WEAK_HELM_DAMAGE, t.hitpoints.current(boat))

            fitForTrials(boat)
            // Off the rapid for a tick, so the next pass is a new one.
            sailTo(boat, clearOfRapids(rapid.southWest))
            advance(2)
            sailTo(boat, onto)
            advance(1)
            assertEquals(2, t.hazards.rapidStacks(boat))
        }

    /* Helpers */

    /** A tile on the course a little way from [near] with no fetid pool under the boat's path. */
    private fun clearOfPools(near: CoordGrid): CoordGrid {
        val tiles = JubblyJive.COURSE.poolTiles
        for (r in 6..40) {
            for ((dx, dz) in listOf(r to 0, -r to 0, 0 to r, 0 to -r)) {
                val x = near.x + dx
                val z = near.z + dz
                val path = (0..r).map { i -> CoordGrid(near.x + dx * i / r, near.z + dz * i / r, 0) }
                if (path.drop(2).none { CourseLocs.pack(it.x, it.z) in tiles } && JubblyJive.COURSE.inBounds(x, z)) {
                    return CoordGrid(x, z, 0)
                }
            }
        }
        error("No clear water near $near")
    }

    private fun clearOfRapids(sw: CoordGrid): CoordGrid {
        val rapids = JubblyJive.COURSE.rapids
        for (r in 8..40) {
            for ((dx, dz) in listOf(-r to 0, r to 0, 0 to -r, 0 to r)) {
                val x = sw.x + 2 + dx
                val z = sw.z + 2 + dz
                if (rapids.none { it.covers(x, z) } && JubblyJive.COURSE.inBounds(x, z)) return CoordGrid(x, z, 0)
            }
        }
        error("No clear water near $sw")
    }

    /** Puts the boat's centre on [tile], still. */
    private fun sailTo(boat: Boat, tile: CoordGrid) {
        boat.motion.fineX = tile.x * BoatMotion.FINE_PER_TILE + BoatMotion.FINE_PER_TILE / 2
        boat.motion.fineZ = tile.z * BoatMotion.FINE_PER_TILE + BoatMotion.FINE_PER_TILE / 2
    }

    /** The first helm with the rapid resistance the trial needs. */
    private fun GameTestScope.fitForTrials(boat: Boat) {
        val stats = { BoatParts.look(player, boat.slot, boat.type).stats }
        for (value in 0..12) {
            VarPlayerIntMapSetter.set(player, VARBIT_BOAT_STEERING.getValue("${boat.slot}"), value)
            if (stats().rapidResistance >= JubblyJive.RAPID_RESISTANCE) return
        }
        error("No helm fits")
    }

    private fun GameTestScope.board(boats: SailingBoats): Boat {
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
        val start = JubblyJive.START
        for (dx in -16..16 step 8) {
            for (dz in -16..16 step 8) {
                allocZoneCollision(CoordGrid((start.fineX shr 7) + dx, (start.fineZ shr 7) + dz, 0))
            }
        }
        player.placeAt(port.landing)
        PlayerBoats.add(player, 1, BoatType.Skiff, port)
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

    private fun GameTestState.runJubblyTest(body: GameTestScope.(JubblyTrial) -> Unit) =
        runInjectedGameTest(
            JubblyTrial::class,
            null,
            SailingScript::class,
            TemporTantrumScript::class,
            JubblyJiveScript::class,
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

    private companion object {
        const val GANGPLANK = "loc.sailing_gangplank_port_sarim"
        const val SAILING = "stat.sailing"
    }

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))
}

class JubblyTrial
@Inject
constructor(
    val trials: BarracudaTrials,
    val jubbly: JubblyMechanic,
    val hazards: TemporHazards,
    val ships: BarracudaShips,
    val boats: SailingBoats,
    val hitpoints: BoatHitpoints,
    val scoreboards: TrialScoreboards,
)

private val VARBIT_BOAT_STEERING: Map<String, String> =
    mapOf(
        "1" to "varbit.sailing_boat_1_steering",
        "2" to "varbit.sailing_boat_2_steering",
        "3" to "varbit.sailing_boat_3_steering",
        "4" to "varbit.sailing_boat_4_steering",
        "5" to "varbit.sailing_boat_5_steering",
    )
