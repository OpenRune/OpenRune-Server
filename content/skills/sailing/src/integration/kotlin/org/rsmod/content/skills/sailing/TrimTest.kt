@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.content.skills.sailing.scripts.TrimScript
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.worldentity.DeckEvent
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class TrimTest {
    @Test
    fun GameTestState.`every boat's helm, sail and wind animations are in the cache`() = runGameTest {
        for (type in BoatType.entries) {
            for (name in listOf("active01", "active01_loop", "inactive01", "trim_sails01", "trim_sails01_loop", "trim_sails02")) {
                BoatDeck.helmSeq(type, name).asRSCM(RSCMType.SEQ)
                // The helmsman has no inactive animation: letting go of the helm just stops.
                if (name != "inactive01") {
                    BoatDeck.playerHelmSeq(type, name).asRSCM(RSCMType.SEQ)
                }
            }
            val size = mapOf(BoatType.Raft to "1x3", BoatType.Skiff to "2x5", BoatType.Sloop to "3x8").getValue(type)
            val states = listOf("down", "half", "full")
            for (from in states) {
                for (to in states) {
                    val name = if (from == to) to else "${from}_to_$to"
                    SEQ_BOAT_SAIL_KANDARIN.getValue("$size|$name").asRSCM(RSCMType.SEQ)
                    SEQ_BOAT_SAIL_KANDARIN_OFFSET.getValue("$size|$name").asRSCM(RSCMType.SEQ)
                }
            }
            BoatDeck.gustSpotanim(type).asRSCM(RSCMType.SPOTANIM)
            BoatDeck.boostSpotanim(type).asRSCM(RSCMType.SPOTANIM)
            assertTrue(BoatParts.sailCloths(type).isNotEmpty()) { "$type has no sail cloth" }
            for (cloth in BoatParts.sailCloths(type)) {
                val ops = (0 until 5).map { locType(cloth).actions.getOpOrNull(it) }
                assertTrue("Trim" in ops && "Set" in ops && "Un-set" in ops) { "$cloth: $ops" }
            }
        }
        TrimScript.SOUNDS_TRIM.forEach { it.asRSCM(RSCMType.SYNTH) }
        TrimScript.SOUND_GUST.asRSCM(RSCMType.SYNTH)
    }

    @Test
    fun GameTestState.`a gust caught by trimming gives a burst of speed and sailing xp`() =
        runInjectedGameTest(SailingBoats::class, null, SailingScript::class, TrimScript::class) { boats ->
            val boat = board(boats, BoatType.Raft)
            boat.helmPlayer = player
            setSail(boat)
            assertEquals(OPS_SET, clothOps(boat))

            // The first gust comes 49 ticks after the sails are first set; Trim shows on the cloth.
            val gust = advanceCollecting({ boat.wind.gusting }, TrimScript.FIRST_GUST_DELAY + 2)
            assertTrue(TrimScript.GUST in gust) { gust.toString() }
            assertEquals(OPS_SET or OPS_TRIM, clothOps(boat))
            assertTrue(boat.entity.deckEventsFrom(0).any { it is DeckEvent.MapAnim }) { "no wind on the sails" }

            val xp = player.statMap.getFineXP("stat.sailing")
            val before = boat.motion.velocity
            op(cloth(boat), "Trim")
            advance(1)
            assertTrue(boat.wind.trimmed)
            assertEquals(BoatMovement.BURST_STEP, boat.motion.boost)
            assertFalse(boat.wind.gusting)
            assertEquals(OPS_SET, clothOps(boat))
            val gained = player.statMap.getFineXP("stat.sailing") - xp
            assertTrue(gained == (TrimScript.TRIM_XP[0] * 10).toInt()) { "gained $gained" }
            advance(3)
            assertTrue(boat.motion.velocity > before) { "${boat.motion.velocity} <= $before" }

            // A second trim with no gust waiting is already catching the wind.
            val again = advanceCollecting({ false }, 2) { op(cloth(boat), "Trim") }
            assertTrue(TrimScript.ALREADY_CATCHING in again) { again.toString() }

            // The burst dies down at the end of the sails' boost duration.
            val lull = advanceCollecting({ !boat.wind.trimmed }, 60)
            assertTrue(TrimScript.LULL in lull) { lull.toString() }
            assertEquals(0, boat.motion.boost)
        }

    @Test
    fun GameTestState.`an untrimmed gust dies down, and nobody at the helm can't trim`() =
        runInjectedGameTest(SailingBoats::class, null, SailingScript::class, TrimScript::class) { boats ->
            val boat = board(boats, BoatType.Raft)
            boat.helmPlayer = player
            setSail(boat)
            advanceCollecting({ boat.wind.gusting }, TrimScript.FIRST_GUST_DELAY + 2)
            assertTrue(boat.wind.gusting)
            val lull = advanceCollecting({ !boat.wind.gusting }, TrimScript.GUST_TICKS + 2)
            assertTrue(TrimScript.LULL in lull) { lull.toString() }
            assertEquals(OPS_SET, clothOps(boat))
            assertEquals(boat.wind.clock + TrimScript.GUST_DELAY_AFTER_LULL, boat.wind.nextGust)

            boat.helmPlayer = null
            val nobody = advanceCollecting({ false }, 2) { op(cloth(boat), "Trim") }
            assertTrue(TrimScript.NOT_AT_HELM in nobody) { nobody.toString() }
        }

    /** What setting the sails at the helm does to the wind and the cloth. */
    private fun setSail(boat: Boat) {
        boat.dockedAt = null
        boat.motion.moveMode = BoatMoveMode.Full
        TrimScript.startWind(boat)
        BoatDeck.setClothOps(boat, set = true)
    }

    private fun clothOps(boat: Boat): Int =
        boat.entity.deckLocs.first { BoatDeck.isSailCloth(boat, it) }.opFlags

    private fun GameTestScope.cloth(boat: Boat): BoundLocInfo {
        val deck = boat.entity.deckLocs.first { BoatDeck.isSailCloth(boat, it) }
        val type = checkNotNull(ServerCacheManager.getObject(deck.id))
        val coords = CoordGrid(boat.deckBase.x + deck.x, boat.deckBase.z + deck.z, 0)
        return BoundLocInfo(checkNotNull(findLoc(coords, type)) { "No cloth at $coords" }, type)
    }

    private fun locType(name: String) = checkNotNull(ServerCacheManager.getObject(name.asRSCM(RSCMType.LOC)))

    private fun GameTestScope.op(loc: BoundLocInfo, op: String) {
        val type = checkNotNull(ServerCacheManager.getObject(loc.id))
        when ((0 until 5).first { type.actions.getOpOrNull(it).equals(op, ignoreCase = true) } + 1) {
            1 -> player.opLoc1(loc)
            2 -> player.opLoc2(loc)
            3 -> player.opLoc3(loc)
            4 -> player.opLoc4(loc)
            else -> player.opLoc5(loc)
        }
    }

    private fun GameTestScope.board(boats: SailingBoats, type: BoatType): Boat {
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
        player.opLoc1(placeMapLoc(port.gangplank, GANGPLANK))
        val messages = advanceCollecting({ player.worldEntity != null }, 10)
        return checkNotNull(boats.boatOf(player)) { "Not aboard: $messages" }
    }

    private fun GameTestScope.advanceCollecting(done: () -> Boolean, ticks: Int, action: () -> Unit = {}): List<String> {
        val messages = ArrayList(client.mapOf(MessageGame::message))
        action()
        repeat(ticks) {
            advance(1)
            messages += client.mapOf(MessageGame::message)
            if (done()) {
                return messages
            }
        }
        return messages
    }

    private companion object {
        const val GANGPLANK = "loc.sailing_gangplank_port_sarim"
        const val OPS_SET = 0b10000
        const val OPS_DOWN = 0b10
        const val OPS_TRIM = 0b1
    }

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))
}

private val SEQ_BOAT_SAIL_KANDARIN: Map<String, String> =
    mapOf(
        "1x3|down" to "seq.sailing_boat_sail_kandarin_1x3_down",
        "1x3|full" to "seq.sailing_boat_sail_kandarin_1x3_full",
        "1x3|half" to "seq.sailing_boat_sail_kandarin_1x3_half",
        "2x5|down" to "seq.sailing_boat_sail_kandarin_2x5_down",
        "2x5|full" to "seq.sailing_boat_sail_kandarin_2x5_full",
        "2x5|half" to "seq.sailing_boat_sail_kandarin_2x5_half",
        "3x8|down" to "seq.sailing_boat_sail_kandarin_3x8_down",
        "3x8|full" to "seq.sailing_boat_sail_kandarin_3x8_full",
        "3x8|half" to "seq.sailing_boat_sail_kandarin_3x8_half",
        "3x10|down" to "seq.sailing_boat_sail_kandarin_3x10_down",
        "3x10|full" to "seq.sailing_boat_sail_kandarin_3x10_full",
        "3x10|half" to "seq.sailing_boat_sail_kandarin_3x10_half",
        "3x10|furled" to "seq.sailing_boat_sail_kandarin_3x10_furled",
        "3x8|bindpose" to "seq.sailing_boat_sail_kandarin_3x8_bindpose",
        "1x3|down_to_half" to "seq.sailing_boat_sail_kandarin_1x3_down_to_half",
        "1x3|down_to_full" to "seq.sailing_boat_sail_kandarin_1x3_down_to_full",
        "1x3|half_to_down" to "seq.sailing_boat_sail_kandarin_1x3_half_to_down",
        "1x3|half_to_full" to "seq.sailing_boat_sail_kandarin_1x3_half_to_full",
        "1x3|full_to_down" to "seq.sailing_boat_sail_kandarin_1x3_full_to_down",
        "1x3|full_to_half" to "seq.sailing_boat_sail_kandarin_1x3_full_to_half",
        "2x5|down_to_half" to "seq.sailing_boat_sail_kandarin_2x5_down_to_half",
        "2x5|down_to_full" to "seq.sailing_boat_sail_kandarin_2x5_down_to_full",
        "2x5|half_to_down" to "seq.sailing_boat_sail_kandarin_2x5_half_to_down",
        "2x5|half_to_full" to "seq.sailing_boat_sail_kandarin_2x5_half_to_full",
        "2x5|full_to_down" to "seq.sailing_boat_sail_kandarin_2x5_full_to_down",
        "2x5|full_to_half" to "seq.sailing_boat_sail_kandarin_2x5_full_to_half",
        "3x8|down_to_half" to "seq.sailing_boat_sail_kandarin_3x8_down_to_half",
        "3x8|down_to_full" to "seq.sailing_boat_sail_kandarin_3x8_down_to_full",
        "3x8|half_to_down" to "seq.sailing_boat_sail_kandarin_3x8_half_to_down",
        "3x8|half_to_full" to "seq.sailing_boat_sail_kandarin_3x8_half_to_full",
        "3x8|full_to_down" to "seq.sailing_boat_sail_kandarin_3x8_full_to_down",
        "3x8|full_to_half" to "seq.sailing_boat_sail_kandarin_3x8_full_to_half",
    )

private val SEQ_BOAT_SAIL_KANDARIN_OFFSET: Map<String, String> =
    mapOf(
        "1x3|down" to "seq.sailing_boat_sail_kandarin_1x3_down_offset",
        "1x3|full" to "seq.sailing_boat_sail_kandarin_1x3_full_offset",
        "1x3|half" to "seq.sailing_boat_sail_kandarin_1x3_half_offset",
        "2x5|down" to "seq.sailing_boat_sail_kandarin_2x5_down_offset",
        "2x5|full" to "seq.sailing_boat_sail_kandarin_2x5_full_offset",
        "2x5|half" to "seq.sailing_boat_sail_kandarin_2x5_half_offset",
        "3x8|down" to "seq.sailing_boat_sail_kandarin_3x8_down_offset",
        "3x8|full" to "seq.sailing_boat_sail_kandarin_3x8_full_offset",
        "3x8|half" to "seq.sailing_boat_sail_kandarin_3x8_half_offset",
        "1x3|down_to_half" to "seq.sailing_boat_sail_kandarin_1x3_down_to_half_offset",
        "1x3|down_to_full" to "seq.sailing_boat_sail_kandarin_1x3_down_to_full_offset",
        "1x3|half_to_down" to "seq.sailing_boat_sail_kandarin_1x3_half_to_down_offset",
        "1x3|half_to_full" to "seq.sailing_boat_sail_kandarin_1x3_half_to_full_offset",
        "1x3|full_to_down" to "seq.sailing_boat_sail_kandarin_1x3_full_to_down_offset",
        "1x3|full_to_half" to "seq.sailing_boat_sail_kandarin_1x3_full_to_half_offset",
        "2x5|down_to_half" to "seq.sailing_boat_sail_kandarin_2x5_down_to_half_offset",
        "2x5|down_to_full" to "seq.sailing_boat_sail_kandarin_2x5_down_to_full_offset",
        "2x5|half_to_down" to "seq.sailing_boat_sail_kandarin_2x5_half_to_down_offset",
        "2x5|half_to_full" to "seq.sailing_boat_sail_kandarin_2x5_half_to_full_offset",
        "2x5|full_to_down" to "seq.sailing_boat_sail_kandarin_2x5_full_to_down_offset",
        "2x5|full_to_half" to "seq.sailing_boat_sail_kandarin_2x5_full_to_half_offset",
        "3x8|down_to_half" to "seq.sailing_boat_sail_kandarin_3x8_down_to_half_offset",
        "3x8|down_to_full" to "seq.sailing_boat_sail_kandarin_3x8_down_to_full_offset",
        "3x8|half_to_down" to "seq.sailing_boat_sail_kandarin_3x8_half_to_down_offset",
        "3x8|half_to_full" to "seq.sailing_boat_sail_kandarin_3x8_half_to_full_offset",
        "3x8|full_to_down" to "seq.sailing_boat_sail_kandarin_3x8_full_to_down_offset",
        "3x8|full_to_half" to "seq.sailing_boat_sail_kandarin_3x8_full_to_half_offset",
    )
