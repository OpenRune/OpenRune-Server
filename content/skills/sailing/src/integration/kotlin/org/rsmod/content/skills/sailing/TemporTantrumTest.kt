@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import jakarta.inject.Inject
import java.nio.file.Files
import kotlin.random.Random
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
import org.rsmod.content.skills.sailing.barracuda.TemporHazards
import org.rsmod.content.skills.sailing.barracuda.TemporTantrum
import org.rsmod.content.skills.sailing.barracuda.TrialScoreboards
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.content.skills.sailing.scripts.TemporTantrumScript
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

@Execution(ExecutionMode.SAME_THREAD)
class TemporTantrumTest {
    @Test
    fun GameTestState.`Ralph's and the rum boat's ships and the storm clouds come out on the course`() =
        runTrialTest { trials ->
            // The water under Ralph's ship: tiles without collision loaded already count as blocked.
            val spot = TemporTantrum.RALPH.placement
            val moored = CoordGrid(spot.fineX / BoatMotion.FINE_PER_TILE, spot.fineZ / BoatMotion.FINE_PER_TILE, spot.level)
            for (dx in -16..16 step 8) {
                for (dz in -16..16 step 8) {
                    allocZoneCollision(moored.translate(dx, dz))
                }
            }
            advance(1)
            val ships = trials.ships
            val ralph = checkNotNull(ships.ship(TemporTantrum.RALPH.key))
            val rum = checkNotNull(ships.ship(TemporTantrum.RUM_BOAT.key))
            assertEquals(5, ships.all.size)
            assertEquals(TemporTantrum.MASTER_PARENT.asRSCM(RSCMType.NPC), ralph.npcs.single().id)
            assertEquals(TemporTantrum.RAT.asRSCM(RSCMType.NPC), rum.npcs.single().id)
            assertTrue(trials.hazards.cloudNpcs.isNotEmpty())
            assertTrue(ralph.npcs.single().movementLocked)
            val at = TemporTantrum.RALPH.placement
            val hull = BoatMovement.hullTiles(TemporTantrum.RALPH.hull, at.fineX, at.fineZ, at.angle)
            // Another test's ship may hold this water too: every tile is blocked, and Ralph's claim no others.
            assertTrue(hull.containsAll(ralph.blockedTiles))
            assertTrue(
                hull.all { water[BoatMovement.unpackX(it), BoatMovement.unpackZ(it), at.level] and CollisionFlag.BLOCK_WALK != 0 }
            )
            val start = TemporTantrum.START
            val startHull = BoatMovement.hullTiles(BoatType.Skiff.hull, start.fineX, start.fineZ, start.angle)
            assertTrue(startHull.none { it in ralph.blockedTiles })
        }

    @Test
    fun GameTestState.`a Swordfish run with its timer, lost supplies, rum and the rank's first-time rewards`() =
        runTrialTest { t ->
            val boat = board(t.boats)
            fitForTrials(boat)
            boat.helmPlayer = player
            val trials = t.trials
            val rank = trials.ranks[1]
            val xp = player.statMap.getXP(SAILING)

            // From a test the clock has already moved on: a script's start lands a tick sooner.
            checkNotNull(trials.start(player, 1))
            advance(2)
            val opening = client.mapOf(MessageGame::message)
            assertTrue(opening.any { it.startsWith("You prepare to begin the") }) { opening.toString() }
            assertEquals(2, player.vars[BarracudaTrials.VARBIT_IN_TRIAL])
            assertEquals(BarracudaTrials.MASTER_IN_TRIAL, player.vars[BarracudaTrials.VARBIT_MASTER_STATE])
            assertEquals(2, player.vars[BarracudaTrials.VARBIT_PREVIOUS])
            assertEquals(1, player.vars[BarracudaTrials.objectiveVarbit(rank.supplies - 1)])
            assertEquals(TemporTantrum.START.fineX, boat.motion.fineX)
            assertEquals(TemporTantrum.START.fineZ, boat.motion.fineZ)
            advance(1)
            assertTrue(player.ui.containsOverlay(BarracudaTrials.HUD))

            // The timer starts when the boat gets moving.
            val run = checkNotNull(trials.runOf(player))
            assertFalse(run.timing)
            boat.motion.moveMode = BoatMoveMode.Half
            advance(1)
            assertTrue(run.timing)
            boat.motion.moveMode = BoatMoveMode.Stopped
            boat.motion.velocity = 0

            // Sailing over each lost crate takes it.
            for (k in 0 until rank.supplies) {
                sailTo(boat, TemporTantrum.COURSE.crates[k])
                advance(1)
            }
            assertEquals(rank.supplies, run.crates)
            assertTrue(run.remaining.isEmpty())
            assertEquals(0, player.vars[BarracudaTrials.objectiveVarbit(0)])

            // The rum: none to deliver at first, then one shipment at a time.
            trials.deliverRum(player)
            assertTrue(client.mapOf(MessageGame::message).any { it.contains("You don't have any rum to deliver.") })
            trials.collectRum(player)
            trials.collectRum(player)
            assertTrue(client.mapOf(MessageGame::message).any { it.contains("You already have some rum to deliver.") })
            advance(3)
            assertTrue(trials.crateOnDeck(boat))
            trials.deliverRum(player)
            assertFalse(trials.crateOnDeck(boat))
            assertEquals(1, run.delivered)

            val messages = ArrayList<String>()
            repeat(6) {
                advance(1)
                messages += client.mapOf(MessageGame::message)
            }
            assertNull(trials.runOf(player))
            assertTrue(
                messages.any {
                    it ==
                        "You have completed the ${BarracudaTrials.blue("Tempor Tantrum")} and achieved the " +
                            "${BarracudaTrials.blue("Swordfish rank")}."
                }
            ) { messages.toString() }
            assertTrue(messages.any { it.startsWith("Time: ") && it.endsWith("(new personal best).") }) { messages.toString() }
            assertEquals(1, trials.completions(player))
            assertTrue(trials.rankBeaten(player, 1))
            assertTrue(trials.personalBest(player, 1) in 1..rank.limitTicks)
            assertEquals(0, player.vars[BarracudaTrials.VARBIT_IN_TRIAL])
            assertEquals(BarracudaTrials.MASTER_READY, player.vars[BarracudaTrials.VARBIT_MASTER_STATE])
            assertTrue(player.inv.objs.any { it?.id == rank.reward })
            val expected = rank.supplies * TemporTantrum.CRATE_XP + rank.xp + rank.bonusXp
            assertTrue(player.statMap.getXP(SAILING) - xp >= expected.toInt() - 1) {
                "${player.statMap.getXP(SAILING) - xp} vs $expected"
            }
        }

    @Test
    fun GameTestState.`a coupon found while sailing over a crate with a full pack is kept and claimed once`() =
        runTrialTest { t ->
            val boat = board(t.boats)
            fitForTrials(boat)
            boat.helmPlayer = player
            val trials = t.trials
            val coupon = TemporTantrum.COUPON.asRSCM(RSCMType.OBJ)
            val filler = (1..30_000).filter { it != coupon && ServerCacheManager.getItem(it) != null }.iterator()
            for (slot in player.inv.indices) player.inv[slot] = InvObj(filler.next(), 1)
            checkNotNull(trials.start(player, 0))
            advance(3)
            val run = checkNotNull(trials.runOf(player))
            boat.motion.moveMode = BoatMoveMode.Half
            advance(1)
            boat.motion.moveMode = BoatMoveMode.Stopped
            boat.motion.velocity = 0

            val random = trials.random
            trials.random = AlwaysFinds
            try {
                sailTo(boat, TemporTantrum.COURSE.crates[run.remaining.first()])
                advance(1)
            } finally {
                trials.random = random
            }
            // The boat's way to the crate may have crossed others: each one taken had a coupon.
            val found = run.crates
            assertTrue(found > 0)
            assertEquals(0, player.inv.count(TemporTantrum.COUPON))
            assertEquals(found, player.vars[BarracudaTrials.VARP_COUPON_OWED])
            assertFalse(trials.takeOwedCoupon(player, TemporTantrum.COUPON))

            for (slot in 0..found) player.inv[slot] = null
            repeat(found) { assertTrue(trials.takeOwedCoupon(player, TemporTantrum.COUPON)) }
            assertFalse(trials.takeOwedCoupon(player, TemporTantrum.COUPON))
            assertEquals(found, player.inv.count(TemporTantrum.COUPON))
            assertEquals(0, player.vars[BarracudaTrials.VARP_COUPON_OWED])
        }

    @Test
    fun GameTestState.`out of bounds too long loses the run, and the reset button's restart starts over`() =
        runTrialTest { t ->
            val boat = board(t.boats)
            fitForTrials(boat)
            boat.helmPlayer = player
            val trials = t.trials
            trials.start(player, 0)
            advance(3)
            val run = checkNotNull(trials.runOf(player))
            trials.restart(run)
            advance(2)
            assertTrue(client.mapOf(MessageGame::message).any { it.startsWith("You reset your progress in the") })
            val again = checkNotNull(trials.runOf(player))
            assertTrue(run !== again)
            advance(1)

            boat.motion.moveMode = BoatMoveMode.Half
            advance(1)
            boat.motion.moveMode = BoatMoveMode.Stopped
            boat.motion.velocity = 0
            sailTo(boat, CoordGrid(TemporTantrum.MAX_X + 20, TemporTantrum.MAX_Z + 20, 0))
            val messages = ArrayList<String>()
            repeat(BarracudaTrials.OUT_OF_BOUNDS_TICKS + 4) {
                advance(1)
                messages += client.mapOf(MessageGame::message)
            }
            assertTrue(messages.any { it.contains("You are out of bounds for the Tempor Tantrum") }) { messages.toString() }
            assertTrue(messages.any { it.contains("You didn't return in time") }) { messages.toString() }
            assertNull(trials.runOf(player))
            assertEquals(0, player.vars[BarracudaTrials.VARBIT_IN_TRIAL])
        }

    @Test
    fun GameTestState.`rapids give a burst of speed, and a helm too weak for them takes damage`() =
        runTrialTest { t ->
            val boat = board(t.boats)
            val hazards = t.hazards
            val rapid = TemporTantrum.COURSE.rapids[0].southWest
            val before = CoordGrid(rapid.x - 8, rapid.z + 2, 0)
            val onto = CoordGrid(rapid.x + 2, rapid.z + 2, 0)

            // The skiff's first helm has no rapid resistance.
            val far = CoordGrid(rapid.x - 16, rapid.z + 2, 0)
            val hp = t.hitpoints.current(boat)
            sailTo(boat, before)
            advance(1)
            sailTo(boat, onto)
            advance(1)
            assertTrue(
                client.mapOf(MessageGame::message).any { it.contains("helm was not strong enough to safely traverse the gentle rapids") }
            )
            assertEquals(hp - TemporHazards.WEAK_HELM_DAMAGE, t.hitpoints.current(boat))
            assertEquals(0, hazards.rapidStacks(boat))

            fitForTrials(boat)
            sailTo(boat, far)
            advance(1)
            sailTo(boat, before)
            advance(1)
            sailTo(boat, onto)
            advance(1)
            assertEquals(1, hazards.rapidStacks(boat))
            assertEquals(TemporHazards.STEP, boat.motion.speedBonuses[TemporHazards.RAPIDS_KEY])
            advance(TemporHazards.RAPIDS_TICKS + 1)
            assertNull(boat.motion.speedBonuses[TemporHazards.RAPIDS_KEY])
        }

    @Test
    fun GameTestState.`the rapids' extra goes on top of the sails, up to the hull's cap`() = runGameTest {
        val motion = BoatMotion(BoatHull(0, 0, 3, 5), 0, 0, 0, 0, baseSpeed = 128, speedCap = 160)
        motion.moveMode = BoatMoveMode.Full
        assertEquals(128, BoatMovement.targetSpeed(motion))
        motion.speedBonuses[TemporHazards.RAPIDS_KEY] = 64
        assertEquals(160, BoatMovement.targetSpeed(motion))
        motion.speedBonuses[TemporHazards.LIGHTNING_KEY] = TemporHazards.SLOW
        assertEquals(128, BoatMovement.targetSpeed(motion))
        motion.speedLimits["test"] = 64
        assertEquals(64, BoatMovement.targetSpeed(motion))
    }

    /* Helpers */

    /** Puts the boat's centre on [tile], still. */
    private fun sailTo(boat: Boat, tile: CoordGrid) {
        boat.motion.fineX = tile.x * BoatMotion.FINE_PER_TILE + BoatMotion.FINE_PER_TILE / 2
        boat.motion.fineZ = tile.z * BoatMotion.FINE_PER_TILE + BoatMotion.FINE_PER_TILE / 2
    }

    /** The first sails and helm with the storm and rapid resistance the trial needs. */
    private fun GameTestScope.fitForTrials(boat: Boat) {
        fun fit(part: String, ok: () -> Boolean) {
            for (value in 0..12) {
                VarPlayerIntMapSetter.set(player, VARBIT_BOAT.getValue("${boat.slot}|$part"), value)
                if (ok()) return
            }
            error("No $part fits")
        }
        val stats = { BoatParts.look(player, boat.slot, boat.type).stats }
        fit("sail") { stats().stormResistance >= TemporTantrum.STORM_RESISTANCE }
        fit("steering") { stats().rapidResistance >= TemporTantrum.RAPID_RESISTANCE }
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
        val start = TemporTantrum.START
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

    private fun GameTestState.runTrialTest(body: GameTestScope.(TemporTrial) -> Unit) =
        runInjectedGameTest(TrialDeps::class, null, SailingScript::class, TemporTantrumScript::class) { deps ->
            val trial = deps.trial
            water = deps.collision
            VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", QuestRow.getRow("dbrow.quest_pandemonium").endstate)
            player.setBaseLevel(SAILING, 99)
            val scoreboard = Files.createTempFile("barracuda-trials", ".properties")
            Files.delete(scoreboard)
            trial.scoreboards.file = scoreboard
            try {
                body(trial)
            } finally {
                // The collision map outlives a test, so put the water the ships blocked back.
                trial.ships.all.map { it.spec.key }.forEach(trial.ships::despawn)
                Files.deleteIfExists(scoreboard)
            }
        }

    /** Every chance comes up. */
    private object AlwaysFinds : Random() {
        override fun nextBits(bitCount: Int): Int = 0
    }

    private lateinit var water: CollisionFlagMap

    private class TrialDeps @Inject constructor(val trial: TemporTrial, val collision: CollisionFlagMap)

    private companion object {
        const val GANGPLANK = "loc.sailing_gangplank_port_sarim"
        const val SAILING = "stat.sailing"
    }

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))
}

class TemporTrial
@Inject
constructor(
    val trials: BarracudaTrials,
    val hazards: TemporHazards,
    val ships: BarracudaShips,
    val boats: SailingBoats,
    val hitpoints: BoatHitpoints,
    val scoreboards: TrialScoreboards,
)

private val VARBIT_BOAT: Map<String, String> =
    mapOf(
        "1|flag" to "varbit.sailing_boat_1_flag",
        "1|hull" to "varbit.sailing_boat_1_hull",
        "1|keel" to "varbit.sailing_boat_1_keel",
        "1|port" to "varbit.sailing_boat_1_port",
        "1|sail" to "varbit.sailing_boat_1_sail",
        "1|trim" to "varbit.sailing_boat_1_trim",
        "1|type" to "varbit.sailing_boat_1_type",
        "2|flag" to "varbit.sailing_boat_2_flag",
        "2|hull" to "varbit.sailing_boat_2_hull",
        "2|keel" to "varbit.sailing_boat_2_keel",
        "2|port" to "varbit.sailing_boat_2_port",
        "2|sail" to "varbit.sailing_boat_2_sail",
        "2|trim" to "varbit.sailing_boat_2_trim",
        "2|type" to "varbit.sailing_boat_2_type",
        "3|flag" to "varbit.sailing_boat_3_flag",
        "3|hull" to "varbit.sailing_boat_3_hull",
        "3|keel" to "varbit.sailing_boat_3_keel",
        "3|port" to "varbit.sailing_boat_3_port",
        "3|sail" to "varbit.sailing_boat_3_sail",
        "3|trim" to "varbit.sailing_boat_3_trim",
        "3|type" to "varbit.sailing_boat_3_type",
        "4|flag" to "varbit.sailing_boat_4_flag",
        "4|hull" to "varbit.sailing_boat_4_hull",
        "4|keel" to "varbit.sailing_boat_4_keel",
        "4|port" to "varbit.sailing_boat_4_port",
        "4|sail" to "varbit.sailing_boat_4_sail",
        "4|trim" to "varbit.sailing_boat_4_trim",
        "4|type" to "varbit.sailing_boat_4_type",
        "5|flag" to "varbit.sailing_boat_5_flag",
        "5|hull" to "varbit.sailing_boat_5_hull",
        "5|keel" to "varbit.sailing_boat_5_keel",
        "5|port" to "varbit.sailing_boat_5_port",
        "5|sail" to "varbit.sailing_boat_5_sail",
        "5|trim" to "varbit.sailing_boat_5_trim",
        "5|type" to "varbit.sailing_boat_5_type",
        "1|owned" to "varbit.sailing_boat_1_owned",
        "2|owned" to "varbit.sailing_boat_2_owned",
        "3|owned" to "varbit.sailing_boat_3_owned",
        "4|owned" to "varbit.sailing_boat_4_owned",
        "5|owned" to "varbit.sailing_boat_5_owned",
        "1|name_1" to "varbit.sailing_boat_1_name_1",
        "1|name_2" to "varbit.sailing_boat_1_name_2",
        "1|name_3" to "varbit.sailing_boat_1_name_3",
        "2|name_1" to "varbit.sailing_boat_2_name_1",
        "2|name_2" to "varbit.sailing_boat_2_name_2",
        "2|name_3" to "varbit.sailing_boat_2_name_3",
        "3|name_1" to "varbit.sailing_boat_3_name_1",
        "3|name_2" to "varbit.sailing_boat_3_name_2",
        "3|name_3" to "varbit.sailing_boat_3_name_3",
        "4|name_1" to "varbit.sailing_boat_4_name_1",
        "4|name_2" to "varbit.sailing_boat_4_name_2",
        "4|name_3" to "varbit.sailing_boat_4_name_3",
        "5|name_1" to "varbit.sailing_boat_5_name_1",
        "5|name_2" to "varbit.sailing_boat_5_name_2",
        "5|name_3" to "varbit.sailing_boat_5_name_3",
        "1|brazier" to "varbit.sailing_boat_1_brazier",
        "2|brazier" to "varbit.sailing_boat_2_brazier",
        "3|brazier" to "varbit.sailing_boat_3_brazier",
        "4|brazier" to "varbit.sailing_boat_4_brazier",
        "5|brazier" to "varbit.sailing_boat_5_brazier",
        "1|steering" to "varbit.sailing_boat_1_steering",
        "2|steering" to "varbit.sailing_boat_2_steering",
        "3|steering" to "varbit.sailing_boat_3_steering",
        "4|steering" to "varbit.sailing_boat_4_steering",
        "5|steering" to "varbit.sailing_boat_5_steering",
        "1|hotspot_0" to "varbit.sailing_boat_1_hotspot_0",
        "1|hotspot_1" to "varbit.sailing_boat_1_hotspot_1",
        "1|hotspot_2" to "varbit.sailing_boat_1_hotspot_2",
        "1|hotspot_3" to "varbit.sailing_boat_1_hotspot_3",
        "1|hotspot_4" to "varbit.sailing_boat_1_hotspot_4",
        "1|hotspot_5" to "varbit.sailing_boat_1_hotspot_5",
        "1|hotspot_6" to "varbit.sailing_boat_1_hotspot_6",
        "1|hotspot_7" to "varbit.sailing_boat_1_hotspot_7",
        "1|hotspot_8" to "varbit.sailing_boat_1_hotspot_8",
        "1|hotspot_9" to "varbit.sailing_boat_1_hotspot_9",
        "1|stored_hp" to "varbit.sailing_boat_1_stored_hp",
        "2|hotspot_0" to "varbit.sailing_boat_2_hotspot_0",
        "2|hotspot_1" to "varbit.sailing_boat_2_hotspot_1",
        "2|hotspot_2" to "varbit.sailing_boat_2_hotspot_2",
        "2|hotspot_3" to "varbit.sailing_boat_2_hotspot_3",
        "2|hotspot_4" to "varbit.sailing_boat_2_hotspot_4",
        "2|hotspot_5" to "varbit.sailing_boat_2_hotspot_5",
        "2|hotspot_6" to "varbit.sailing_boat_2_hotspot_6",
        "2|hotspot_7" to "varbit.sailing_boat_2_hotspot_7",
        "2|hotspot_8" to "varbit.sailing_boat_2_hotspot_8",
        "2|hotspot_9" to "varbit.sailing_boat_2_hotspot_9",
        "2|stored_hp" to "varbit.sailing_boat_2_stored_hp",
        "3|hotspot_0" to "varbit.sailing_boat_3_hotspot_0",
        "3|hotspot_1" to "varbit.sailing_boat_3_hotspot_1",
        "3|hotspot_2" to "varbit.sailing_boat_3_hotspot_2",
        "3|hotspot_3" to "varbit.sailing_boat_3_hotspot_3",
        "3|hotspot_4" to "varbit.sailing_boat_3_hotspot_4",
        "3|hotspot_5" to "varbit.sailing_boat_3_hotspot_5",
        "3|hotspot_6" to "varbit.sailing_boat_3_hotspot_6",
        "3|hotspot_7" to "varbit.sailing_boat_3_hotspot_7",
        "3|hotspot_8" to "varbit.sailing_boat_3_hotspot_8",
        "3|hotspot_9" to "varbit.sailing_boat_3_hotspot_9",
        "3|stored_hp" to "varbit.sailing_boat_3_stored_hp",
        "4|hotspot_0" to "varbit.sailing_boat_4_hotspot_0",
        "4|hotspot_1" to "varbit.sailing_boat_4_hotspot_1",
        "4|hotspot_2" to "varbit.sailing_boat_4_hotspot_2",
        "4|hotspot_3" to "varbit.sailing_boat_4_hotspot_3",
        "4|hotspot_4" to "varbit.sailing_boat_4_hotspot_4",
        "4|hotspot_5" to "varbit.sailing_boat_4_hotspot_5",
        "4|hotspot_6" to "varbit.sailing_boat_4_hotspot_6",
        "4|hotspot_7" to "varbit.sailing_boat_4_hotspot_7",
        "4|hotspot_8" to "varbit.sailing_boat_4_hotspot_8",
        "4|hotspot_9" to "varbit.sailing_boat_4_hotspot_9",
        "4|stored_hp" to "varbit.sailing_boat_4_stored_hp",
        "5|hotspot_0" to "varbit.sailing_boat_5_hotspot_0",
        "5|hotspot_1" to "varbit.sailing_boat_5_hotspot_1",
        "5|hotspot_2" to "varbit.sailing_boat_5_hotspot_2",
        "5|hotspot_3" to "varbit.sailing_boat_5_hotspot_3",
        "5|hotspot_4" to "varbit.sailing_boat_5_hotspot_4",
        "5|hotspot_5" to "varbit.sailing_boat_5_hotspot_5",
        "5|hotspot_6" to "varbit.sailing_boat_5_hotspot_6",
        "5|hotspot_7" to "varbit.sailing_boat_5_hotspot_7",
        "5|hotspot_8" to "varbit.sailing_boat_5_hotspot_8",
        "5|hotspot_9" to "varbit.sailing_boat_5_hotspot_9",
        "5|stored_hp" to "varbit.sailing_boat_5_stored_hp",
        "1|hotspot_10" to "varbit.sailing_boat_1_hotspot_10",
        "1|hotspot_11" to "varbit.sailing_boat_1_hotspot_11",
        "1|hotspot_12" to "varbit.sailing_boat_1_hotspot_12",
        "2|hotspot_10" to "varbit.sailing_boat_2_hotspot_10",
        "2|hotspot_11" to "varbit.sailing_boat_2_hotspot_11",
        "2|hotspot_12" to "varbit.sailing_boat_2_hotspot_12",
        "3|hotspot_10" to "varbit.sailing_boat_3_hotspot_10",
        "3|hotspot_11" to "varbit.sailing_boat_3_hotspot_11",
        "3|hotspot_12" to "varbit.sailing_boat_3_hotspot_12",
        "4|hotspot_10" to "varbit.sailing_boat_4_hotspot_10",
        "4|hotspot_11" to "varbit.sailing_boat_4_hotspot_11",
        "4|hotspot_12" to "varbit.sailing_boat_4_hotspot_12",
        "5|hotspot_10" to "varbit.sailing_boat_5_hotspot_10",
        "5|hotspot_11" to "varbit.sailing_boat_5_hotspot_11",
        "5|hotspot_12" to "varbit.sailing_boat_5_hotspot_12",
        "1|stored_maxhp" to "varbit.sailing_boat_1_stored_maxhp",
        "2|stored_maxhp" to "varbit.sailing_boat_2_stored_maxhp",
        "3|stored_maxhp" to "varbit.sailing_boat_3_stored_maxhp",
        "4|stored_maxhp" to "varbit.sailing_boat_4_stored_maxhp",
        "5|stored_maxhp" to "varbit.sailing_boat_5_stored_maxhp",
        "1|teleport_focus" to "varbit.sailing_boat_1_teleport_focus",
        "2|teleport_focus" to "varbit.sailing_boat_2_teleport_focus",
        "3|teleport_focus" to "varbit.sailing_boat_3_teleport_focus",
        "4|teleport_focus" to "varbit.sailing_boat_4_teleport_focus",
        "5|teleport_focus" to "varbit.sailing_boat_5_teleport_focus",
        "1|facilities_unaltered" to "varbit.sailing_boat_1_facilities_unaltered",
        "2|facilities_unaltered" to "varbit.sailing_boat_2_facilities_unaltered",
        "3|facilities_unaltered" to "varbit.sailing_boat_3_facilities_unaltered",
        "4|facilities_unaltered" to "varbit.sailing_boat_4_facilities_unaltered",
        "5|facilities_unaltered" to "varbit.sailing_boat_5_facilities_unaltered",
    )
