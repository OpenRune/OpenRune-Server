@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import dev.openrune.types.varp.baseVar
import dev.openrune.types.varp.bits
import jakarta.inject.Inject
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.QuestRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.barracuda.TemporHazards
import org.rsmod.content.skills.sailing.barracuda.TrialCourses
import org.rsmod.content.skills.sailing.charting.Charting
import org.rsmod.content.skills.sailing.hazards.Hazard
import org.rsmod.content.skills.sailing.hazards.HazardWaters
import org.rsmod.content.skills.sailing.hazards.SeaHazards
import org.rsmod.content.skills.sailing.hazards.SeaRapids
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.content.skills.sailing.scripts.SeaHazardsScript
import org.rsmod.content.skills.sailing.scripts.TemporTantrumScript
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class SeaHazardsTest {
    @Test
    fun GameTestState.`every sea's charting rapids belong to a sea with rapids, and every hazard has waters`() = runGameTest {
        val rapids = SeaRapids.all
        assertTrue(rapids.size > 380) { "${rapids.size}" }
        val (alwaysFlowing, charting) = rapids.partition { it.varbit < 0 }
        assertTrue(charting.all { it.rapid.tier in 1..3 && it.rapid.size == 5 })
        val seas = Charting.seas.values.map { SEA_COMPLETION_VARPS[it.uid shr 5].asRSCM(RSCMType.VARP) to (it.uid and 31) }
        for (sea in charting) {
            val varbit = checkNotNull(ServerCacheManager.getVarbit(sea.varbit))
            assertTrue((varbit.baseVar.id to varbit.bits.first) in seas) { "${sea.loc} has no charting sea" }
        }
        // The two strong rapids by the Jubbly Jive always flow.
        assertEquals(listOf("loc.sailing_rapids_strong", "loc.sailing_rapids_strong"), alwaysFlowing.filter { it.rapid.tier == 2 }.map { it.loc })
        for (hazard in Hazard.entries) {
            assertTrue(HazardWaters.zonesOf(hazard).isNotEmpty()) { "$hazard" }
        }
        // The courses keep their own waters, but for the Storm Tempor's storm.
        for (hazard in Hazard.entries - Hazard.Stormy) {
            assertTrue(HazardWaters.zonesOf(hazard).none { (x, z) -> TrialCourses.at(x * 8 + 4, z * 8 + 4) != null }) { "$hazard" }
        }
    }

    @Test
    fun GameTestState.`a sea's rapids flow once it's fully charted, and speed the boat`() = runWatersTest { w ->
        val sea = SeaRapids.all.first { it.loc == "loc.sailing_charting_rapids_bay_of_sarim" }
        val rapid = sea.rapid
        assertFalse(SeaRapids.flows(player, sea))

        val boat = board(w.boats)
        fit(boat, "steering") { it.rapidResistance >= rapid.tier }
        val before = CoordGrid(rapid.southWest.x - 8, rapid.southWest.z + 2, 0)
        val onto = CoordGrid(rapid.southWest.x + 2, rapid.southWest.z + 2, 0)
        sailTo(boat, before)
        advance(1)
        sailTo(boat, onto)
        advance(1)
        assertEquals(0, w.rapids.rapidStacks(boat))

        Charting.seas.values.first { it.key == "bay_of_sarim" }.spots.forEach { Charting.mark(player, it) }
        assertTrue(SeaRapids.flows(player, sea))
        sailTo(boat, before)
        advance(1)
        sailTo(boat, onto)
        advance(1)
        assertEquals(rapid.tier, w.rapids.rapidStacks(boat))
    }

    @Test
    fun GameTestState.`tangled kelp slows and damages a boat whose helm isn't adamant`() = runWatersTest { w ->
        val boat = board(w.boats)
        val hp = w.hitpoints.current(boat)
        val messages = sailInto(boat, Hazard.TangledKelp, ticks = 4)
        assertEquals(Hazard.TangledKelp, w.hazards.exposure(boat))
        assertEquals(SeaHazards.SLOW_SPEED, boat.motion.speedLimits[SeaHazards.SLOW_KEY])
        assertTrue(SeaHazards.KELP in messages) { messages.toString() }
        assertEquals(hp - 4, w.hitpoints.current(boat))

        // Out of the kelp, the boat sails freely again; an adamant helm keeps it off.
        sailTo(boat, port.landing)
        advance(1)
        assertNull(w.hazards.exposure(boat))
        assertNull(boat.motion.speedLimits[SeaHazards.SLOW_KEY])
        fit(boat, "steering") { it.tangledKelpResistance >= 1 }
        val after = sailInto(boat, Hazard.TangledKelp, ticks = 4)
        assertNull(w.hazards.exposure(boat))
        assertTrue(after.none { it == SeaHazards.KELP })
    }

    @Test
    fun GameTestState.`the icy seas warn, then freeze the player without a brazier`() = runWatersTest { w ->
        val boat = board(w.boats)
        val messages = sailInto(boat, Hazard.Icy, ticks = SeaHazards.WARNING + 1)
        assertTrue(SeaHazards.ICY_WARNING in messages) { messages.toString() }
        assertTrue(SeaHazards.ICY_FREEZES in messages) { messages.toString() }
        assertTrue(player.isFrozen)
        sailTo(boat, port.landing)
        advance(1)
        assertFalse(player.isFrozen)
    }

    @Test
    fun GameTestState.`the profane waters hurt the player and the boat and drain prayer`() = runWatersTest { w ->
        val boat = board(w.boats)
        val hp = w.hitpoints.current(boat)
        player.setBaseLevel("stat.prayer", 99)
        player.setCurrentLevel("stat.prayer", 99)
        val prayer = player.stat("stat.prayer")
        val messages = sailInto(boat, Hazard.Profane, ticks = SeaHazards.PROFANE_TICKS + 1)
        assertTrue(SeaHazards.PROFANE in messages) { messages.toString() }
        assertEquals(hp - 5, w.hitpoints.current(boat))
        assertEquals(prayer - 5, player.stat("stat.prayer"))
    }

    /** Puts the boat on the first zone of [hazard] and collects the messages for [ticks] ticks. */
    private fun GameTestScope.sailInto(boat: Boat, hazard: Hazard, ticks: Int): List<String> {
        val (zx, zz) = HazardWaters.zonesOf(hazard).sortedWith(compareBy({ it.first }, { it.second })).first()
        sailTo(boat, CoordGrid(zx * 8 + 4, zz * 8 + 4, 0))
        val messages = ArrayList<String>()
        repeat(ticks) {
            advance(1)
            messages += client.mapOf(MessageGame::message)
        }
        return messages
    }

    private fun sailTo(boat: Boat, tile: CoordGrid) {
        boat.motion.fineX = tile.x * BoatMotion.FINE_PER_TILE + BoatMotion.FINE_PER_TILE / 2
        boat.motion.fineZ = tile.z * BoatMotion.FINE_PER_TILE + BoatMotion.FINE_PER_TILE / 2
    }

    private fun GameTestScope.fit(boat: Boat, part: String, ok: (BoatStats) -> Boolean) {
        for (value in 0..12) {
            VarPlayerIntMapSetter.set(player, VARBIT_BOAT.getValue("${boat.slot}|$part"), value)
            if (ok(BoatParts.look(player, boat.slot, boat.type).stats)) return
        }
        error("No $part fits")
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

    private fun GameTestState.runWatersTest(body: GameTestScope.(Waters) -> Unit) =
        runInjectedGameTest(Waters::class, null, SailingScript::class, TemporTantrumScript::class, SeaHazardsScript::class) { w ->
            VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", QuestRow.getRow("dbrow.quest_pandemonium").endstate)
            player.setBaseLevel("stat.sailing", 99)
            body(w)
        }

    private companion object {
        const val GANGPLANK = "loc.sailing_gangplank_port_sarim"
        val SEA_COMPLETION_VARPS =
            listOf(
                "varp.sailing_charting_sea_completion_0",
                "varp.sailing_charting_sea_completion_1",
                "varp.sailing_charting_sea_completion_2",
            )
    }

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))
}

class Waters
@Inject
constructor(
    val boats: SailingBoats,
    val hitpoints: BoatHitpoints,
    val rapids: TemporHazards,
    val hazards: SeaHazards,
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
