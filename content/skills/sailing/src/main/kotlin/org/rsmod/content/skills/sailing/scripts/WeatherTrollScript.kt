package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.roundToInt
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onApNpc2
import org.rsmod.api.script.onApNpc3
import org.rsmod.api.script.onApNpc4
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc2
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.charting.Charting
import org.rsmod.content.skills.sailing.charting.ChartingSpot
import org.rsmod.content.skills.sailing.charting.ChartingType
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

/**
 * - Meaty Aura Logist stands on each weather task's island. Collect-data, from the deck within its
 *   reach, at 57 Sailing: she hands over a portable weather station (one at a time, and only her
 *   own is taken back).
 * - Take-reading tells which way the wind blows: it circles the task's calm spot, bending in
 *   towards it. At the spot the station fills.
 * - The filled station handed back to the same troll charts the task (250 XP).
 */
class WeatherTrollScript
@Inject
constructor(
    private val boats: SailingBoats,
    private val npcRepo: NpcRepository,
    private val collision: CollisionFlagMap,
) : PluginScript() {
    private val pending = ArrayList<ChartingSpot>()

    override fun ScriptContext.startup() {
        val troll = checkNotNull(ServerCacheManager.getNpc(TROLL.asRSCM(RSCMType.NPC)))
        val collect = (0 until 5).first { troll.actions.getOpOrNull(it).equals("Collect-data", ignoreCase = true) } + 1
        when (collect) {
            1 -> {
                onOpNpc1(TROLL) { across(it.npc) }
                onApNpc1(TROLL) { across(it.npc) }
            }
            2 -> {
                onOpNpc2(TROLL) { across(it.npc) }
                onApNpc2(TROLL) { across(it.npc) }
            }
            3 -> {
                onOpNpc3(TROLL) { across(it.npc) }
                onApNpc3(TROLL) { across(it.npc) }
            }
            else -> {
                onOpNpc4(TROLL) { across(it.npc) }
                onApNpc4(TROLL) { across(it.npc) }
            }
        }
        for (station in listOf(EMPTY, FULL)) {
            val item = checkNotNull(ServerCacheManager.getItem(station.asRSCM(RSCMType.OBJ)))
            for ((index, op) in item.interfaceOptions.withIndex()) {
                val action: (suspend ProtectedAccess.(Int) -> Unit)? =
                    when (op?.lowercase()) {
                        "take-reading" -> { slot -> takeReading(slot) }
                        "inspect" -> { _ -> objbox(station, INSPECT) }
                        else -> null
                    }
                action ?: continue
                when (index + 1) {
                    1 -> onOpHeld1(item) { action(it.slot) }
                    2 -> onOpHeld2(item) { action(it.slot) }
                    3 -> onOpHeld3(item) { action(it.slot) }
                    4 -> onOpHeld4(item) { action(it.slot) }
                    5 -> onOpHeld5(item) { action(it.slot) }
                }
            }
        }
        pending += spots().filter { it.data.location != null }
        onEvent<GameLifecycle.StartCycle> { spawnTrolls() }
    }

    private fun spawnTrolls() {
        if (pending.isEmpty()) {
            return
        }
        val ready = pending.filter { spot ->
            val at = checkNotNull(spot.data.location)
            collision.isZoneAllocated(at.x, at.z, at.level)
        }
        for (spot in ready) {
            npcRepo.add(Npc(TROLL, checkNotNull(spot.data.location)), Int.MAX_VALUE)
        }
        pending.removeAll(ready.toSet())
    }

    /** The trolls stand ashore: from a deck they're used across the water. */
    private suspend fun ProtectedAccess.across(npc: Npc) {
        val boat = boats.boatAboard(player)
        val from = boat?.entity?.deckToRoot(player.coords) ?: player.coords
        if (distance(from, npc.coords) > DECK_REACH) {
            if (boat == null) {
                apRange(DECK_REACH)
            } else {
                mes(CANT_REACH)
            }
            return
        }
        collectData(npc)
    }

    /* Collect-data */

    private suspend fun ProtectedAccess.collectData(npc: Npc) {
        val spot = taskAt(npc.coords) ?: return
        val own = stationTask()
        if (FULL in inv && own == spot) {
            handIn(npc, spot)
            return
        }
        if (stat(Charting.SAILING) < LEVEL) {
            startDialogue(npc) { chatNpc(neutral, TOO_LOW) }
            return
        }
        if (FULL in inv || (EMPTY in inv && own != null && own != spot)) {
            startDialogue(npc) { chatNpc(neutral, if (own != null && own != spot) WRONG_TROLL else HAVE_ONE) }
            return
        }
        if (EMPTY in inv) {
            startDialogue(npc) { chatNpc(neutral, HAVE_ONE) }
            return
        }
        // Ours: a full inventory isn't captured; the troll keeps her station.
        if (inv.isFull()) {
            mes(NO_ROOM)
            return
        }
        SailingScript.leaveHelm(player, boats.boatAboard(player))
        invAdd(inv, EMPTY)
        setStationTask(spot)
        startDialogue(npc) {
            objbox(EMPTY, HANDED)
            chatNpc(neutral, TAKE_IT)
        }
    }

    private suspend fun ProtectedAccess.handIn(npc: Npc, spot: ChartingSpot) {
        SailingScript.leaveHelm(player, boats.boatAboard(player))
        invDel(inv, FULL, 1)
        setStationTask(null)
        with(Charting) { chart(spot, lines = emptyList()) }
        startDialogue(npc) {
            objbox(FULL, HANDED_BACK)
            chatNpc(neutral, TASTY)
        }
    }

    /* Take-reading */

    private suspend fun ProtectedAccess.takeReading(slot: Int) {
        if (inv[slot]?.id != EMPTY.asRSCM(RSCMType.OBJ)) {
            return
        }
        if (stat(Charting.SAILING) < LEVEL) {
            mes("You need a Sailing level of $LEVEL to take a weather reading.")
            return
        }
        val boat = boats.boatAboard(player)
        val here = boat?.entity?.deckToRoot(player.coords) ?: player.coords
        val spot = stationTask() ?: nearestTask(here) ?: return
        val calm = spot.data.location2 ?: return
        if (distance(calm, here) > SPOT_RANGE) {
            mes("The weather station reads that the wind is blowing toward the <col=3366ff>${windAt(spot, here)}</col>.")
            return
        }
        SailingScript.leaveHelm(player, boat)
        invReplace(inv, slot, 1, checkNotNull(ServerCacheManager.getItem(FULL.asRSCM(RSCMType.OBJ))))
        setStationTask(spot)
        delay(1)
        anim(SEQ_TROLL)
        objbox(FULL, FOUND)
    }

    /* The station's task */

    private fun spots(): List<ChartingSpot> = Charting.spotsOf(ChartingType.WeatherTroll)

    private fun ProtectedAccess.stationTask(): ChartingSpot? = spots().getOrNull(player.vars[STATION] - 1)

    private fun ProtectedAccess.setStationTask(spot: ChartingSpot?) {
        val value = if (spot == null) 0 else spots().indexOf(spot) + 1
        VarPlayerIntMapSetter.set(player, STATION, value)
    }

    private fun taskAt(at: CoordGrid): ChartingSpot? =
        spots().firstOrNull { spot -> spot.data.location?.let { distance(it, at) <= TROLL_RANGE } == true }

    /** A station with no troll of its own (one kept from before): the nearest task's. */
    private fun nearestTask(here: CoordGrid): ChartingSpot? =
        spots().filter { it.data.location2 != null }.minByOrNull { distance(checkNotNull(it.data.location2), here) }

    companion object {
        const val TROLL = "npc.sailing_charting_weather_troll"
        const val EMPTY = "obj.sailing_charting_weather_station_empty"
        const val FULL = "obj.sailing_charting_weather_station_full"
        const val SEQ_TROLL = "seq.human_sailing_charting_troll01"
        const val STATION = "varp.sailing_charting_weather_station"
        const val LEVEL = 57
        const val DECK_REACH = 12
        const val SPOT_RANGE = 5
        const val TROLL_RANGE = 4
        const val INWARD_DEGREES = 25.0
        val DIRECTIONS =
            listOf("east", "north east", "north", "north west", "west", "south west", "south", "south east")

        const val CANT_REACH = "I can't reach that!"
        const val HANDED = "The troll hands you a portable weather station."
        const val TAKE_IT =
            "You take my number getter! Find where windy no do the blowing, and it get numbers. Bring numbers back " +
                "to me! I try myself, but I just follow wind round in circles. Make sure you no do that!"
        const val HAVE_ONE = "You already have number getter. Go find where windys stop!"
        const val TOO_LOW = "You no good sail her. Windys topple you."
        const val WRONG_TROLL = "Number getter not for here. Dis one go over there."
        const val FOUND =
            "You find a spot where the winds have dropped. You fill the station's log and your charts with " +
                "interesting data. You should now return to Meaty Aura Logist where she gave you the weather station."
        const val HANDED_BACK =
            "You hand over the troll's weather station and she promptly consumes the log book full of data."
        const val TASTY = "Numbers so tasty. Weather here must be really good!"
        const val NO_ROOM = "You don't have enough inventory space."
        const val INSPECT =
            "This station can be used to record weather patterns. To find where to record the data, first use the " +
                "wind measurements to see which direction the wind is moving, then use those measurements to work " +
                "out where it isn't blowing."

        private fun distance(a: CoordGrid, b: CoordGrid): Int = max(abs(a.x - b.x), abs(a.z - b.z))

        /** Which way the wind blows at [at]: round the calm spot, bent in towards it, as one of 8. */
        fun windAt(spot: ChartingSpot, at: CoordGrid): String {
            val calm = checkNotNull(spot.data.location2)
            val dx = (at.x - calm.x).toDouble()
            val dz = (at.z - calm.z).toDouble()
            val clockwise = spot.data.clockwise != false
            val (tx, tz) = if (clockwise) dz to -dx else -dz to dx
            val degrees = Math.toDegrees(atan2(tz, tx)) + if (clockwise) -INWARD_DEGREES else INWARD_DEGREES
            return DIRECTIONS[((((degrees / 45).roundToInt()) % 8) + 8) % 8]
        }
    }
}
