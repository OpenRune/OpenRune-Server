package org.rsmod.content.skills.construction.rooms

import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.PohRoomRemoval
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DungeonActions @Inject constructor(
    private val pohInstance: PohInstance,
    private val locRepo: LocRepository,
    private val roomRemoval: PohRoomRemoval,
) : PluginScript() {

    private var ladderIds = emptySet<Int>()
    private var trapdoorClosedIds = emptySet<Int>()
    private var trapdoorOpenIds = emptySet<Int>()
    private val closedToOpenName = HashMap<Int, String>()
    private val openToClosedName = HashMap<Int, String>()

    override fun ScriptContext.startup() {
        val closed = mutableSetOf<Int>()
        val open = mutableSetOf<Int>()
        val ladders = mutableSetOf<Int>()
        for (pair in TRAPDOOR_PAIRS) {
            val closedId = PohLocResolver.requireLocId(pair.closed, op = 1, action = "Open trapdoor")
            val openId = PohLocResolver.requireLocId(pair.open, op = 1, action = "Use trapdoor")
            closed += closedId
            open += openId
            closedToOpenName[closedId] = pair.open
            openToClosedName[openId] = pair.closed
        }
        for (name in LADDERS) ladders += PohLocResolver.requireLocId(name, op = 1, action = "Climb ladder")
        trapdoorClosedIds = closed
        trapdoorOpenIds = open
        ladderIds = ladders

        for (closedId in closed) {
            onProtectedEvent<LocEvents.Op1>(closedId) { openTrapdoor(it.loc) }
            onProtectedEvent<LocEvents.Op4>(closedId) { removeRoom(it.loc.coords, it.loc.coords.level - 1) }
        }
        for (openId in open) {
            onProtectedEvent<LocEvents.Op1>(openId) { trapdoorGoDown(it.loc.coords) }
            onProtectedEvent<LocEvents.Op2>(openId) { closeTrapdoor(it.loc) }
            onProtectedEvent<LocEvents.Op4>(openId) { removeRoom(it.loc.coords, it.loc.coords.level - 1) }
        }
        for (ladderId in ladders) {
            onProtectedEvent<LocEvents.Op1>(ladderId) { climbLadder(it.loc.coords) }
            onProtectedEvent<LocEvents.Op4>(ladderId) { removeRoom(it.loc.coords, it.loc.coords.level) }
        }

        for (locName in LEVERS) {
            PohLocResolver.requireLocId(locName, op = 1, action = "Pull lever").let { id ->
                onProtectedEvent<LocEvents.Op1>(id) { mes("You pull the lever.") }
            }
        }
    }

    private suspend fun ProtectedAccess.climbLadder(coords: CoordGrid) {
        val destLevel = coords.level + 1
        if (destLevel > 2) {
            mes("You can't go up there, there's no trapdoor.")
            return
        }
        val trapdoor = locRepo.findAll(CoordGrid(coords.x, coords.z, destLevel))
            .firstOrNull { it.id in trapdoorClosedIds || it.id in trapdoorOpenIds }
        if (trapdoor == null) {
            mes("You can't go up there, there's no trapdoor.")
            return
        }
        if (trapdoor.id in trapdoorClosedIds) {
            closedToOpenName[trapdoor.id]?.let { swap(trapdoor, it) }
        }
        anim("seq.human_reachforladder")
        delay(1)
        telejump(CoordGrid(coords.x, coords.z, destLevel))
    }

    private suspend fun ProtectedAccess.trapdoorGoDown(coords: CoordGrid) {
        val destLevel = coords.level - 1
        if (destLevel < 0) {
            mes("You can't go down there, there's no ladder.")
            return
        }
        val ladder = locRepo.findAll(CoordGrid(coords.x, coords.z, destLevel))
            .firstOrNull { it.id in ladderIds }
        if (ladder == null) {
            mes("You can't go down there, there's no ladder.")
            return
        }
        anim("seq.human_pickupfloor")
        delay(1)
        telejump(CoordGrid(coords.x, coords.z, destLevel))
    }

    private suspend fun ProtectedAccess.openTrapdoor(loc: BoundLocInfo) {
        val openName = closedToOpenName[loc.id] ?: return
        anim("seq.human_pickupfloor")
        delay(1)
        swap(loc, openName)
    }

    private suspend fun ProtectedAccess.closeTrapdoor(loc: BoundLocInfo) {
        val closedName = openToClosedName[loc.id] ?: return
        anim("seq.human_pickupfloor")
        delay(1)
        swap(loc, closedName)
    }

    private fun swap(loc: BoundLocInfo, newLocName: String) {
        locRepo.del(loc, Int.MAX_VALUE)
        @Suppress("DEPRECATION")
        locRepo.add(loc.coords, newLocName, Int.MAX_VALUE, loc.angle, loc.shape)
    }

    private fun swap(loc: LocInfo, newLocName: String) {
        locRepo.del(loc, Int.MAX_VALUE)
        @Suppress("DEPRECATION")
        locRepo.add(loc.coords, newLocName, Int.MAX_VALUE, loc.angle, loc.shape)
    }

    private suspend fun ProtectedAccess.removeRoom(coords: CoordGrid, targetLevel: Int) {
        val room = pohInstance.roomAt(player, coords) ?: return
        with(roomRemoval) { removeRoom(room.cellX, room.cellZ, targetLevel) }
    }

    private data class TrapdoorPair(val closed: String, val open: String)

    private companion object {
        private val TRAPDOOR_PAIRS = listOf(
            TrapdoorPair("loc.poh_trapdoor_oak_7", "loc.poh_trapdoor_oak_open_7"),
            TrapdoorPair("loc.poh_trapdoor_teak_7", "loc.poh_trapdoor_teak_open_7"),
            TrapdoorPair("loc.poh_trapdoor_mag_7", "loc.poh_trapdoor_mag_open_7"),
        )

        private val LADDERS = listOf(
            "loc.poh_dungeon_ladder_oak",
            "loc.poh_dungeon_ladder_teak",
            "loc.poh_dungeon_ladder_mag",
        )

        private val LEVERS = listOf(
            "loc.poh_lever_oak_4",
            "loc.poh_lever_teak_4",
            "loc.poh_lever_mag_4",
        )
    }
}
