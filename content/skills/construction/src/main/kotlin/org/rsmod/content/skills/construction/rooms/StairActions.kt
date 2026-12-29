package org.rsmod.content.skills.construction.rooms

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.or2.central.account.Rights
import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.table.FurnitureRow
import org.rsmod.api.table.PohRoomRow
import org.rsmod.content.skills.construction.PohBuildingMode
import org.rsmod.content.skills.construction.PohDefinitions
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.PohInstance.Companion.getRoom
import org.rsmod.content.skills.construction.PohInstance.Companion.hasRoom
import org.rsmod.content.skills.construction.PohRoomPlacement
import org.rsmod.content.skills.construction.PohRoomRemoval
import org.rsmod.content.skills.construction.PohStairs
import org.rsmod.content.skills.construction.PohVars.pohBuildingMode
import org.rsmod.content.skills.construction.RoomRef
import org.rsmod.content.skills.construction.servants.ObjCount
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Stairs and dungeon entrances lead between floors and can also add the room they reach. */
class StairActions
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val roomRemoval: PohRoomRemoval,
    private val playerList: PlayerList,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (stairs in STAIRS_UP) {
            val id = PohLocResolver.requireLocId(stairs, op = 1, action = "Climb up")
            onProtectedEvent<LocEvents.Op1>(id) { climb(it.loc.coords, goingUp = true) }
            onProtectedEvent<LocEvents.Op4>(id) { removeRoom(it.loc.coords, goingUp = true) }
        }
        for (stairs in STAIRS_DOWN) {
            val id = PohLocResolver.requireLocId(stairs, op = 1, action = "Climb down")
            onProtectedEvent<LocEvents.Op1>(id) { climb(it.loc.coords, goingUp = false) }
            onProtectedEvent<LocEvents.Op4>(id) { removeRoom(it.loc.coords, goingUp = false) }
        }
        for (stairs in SPIRAL_STAIRS) {
            val id = PohLocResolver.requireLocId(stairs, op = 1, action = "Climb")
            onProtectedEvent<LocEvents.Op1>(id) { climb(it.loc.coords, chooseUp()) }
            onProtectedEvent<LocEvents.Op2>(id) { climb(it.loc.coords, goingUp = true) }
            onProtectedEvent<LocEvents.Op3>(id) { climb(it.loc.coords, goingUp = false) }
            onProtectedEvent<LocEvents.Op4>(id) {
                removeRoom(it.loc.coords, goingUp = hasRoomAbove(it.loc.coords))
            }
        }
        val entrance = PohLocResolver.requireLocId(ENTRANCE, op = 1, action = "Enter dungeon")
        onProtectedEvent<LocEvents.Op1>(entrance) { enterDungeon(it.loc.coords) }
        onProtectedEvent<LocEvents.Op4>(entrance) { removeRoom(it.loc.coords, goingUp = false) }
    }

    private suspend fun ProtectedAccess.chooseUp(): Boolean =
        choice2(
            "Climb up.",
            true,
            "Climb down.",
            false,
            title = "Climb up or down the stairs?",
        )

    private suspend fun ProtectedAccess.climb(coords: CoordGrid, goingUp: Boolean) {
        val host = host(player) ?: return
        val from = roomAt(host, coords) ?: return
        val level = from.level + if (goingUp) 1 else -1
        if (level !in LEVELS) {
            mes("You can't go any further.")
            return
        }
        if (!PohStairs.connect(host, minOf(from.level, level), from.cellX, from.cellZ)) {
            if (!isBuilding(host)) {
                mes("These stairs don't lead anywhere.")
                return
            }
            if (!joinRooms(from, level)) return
        }
        telejump(CoordGrid(player.coords.x, player.coords.z, level))
    }

    private suspend fun ProtectedAccess.enterDungeon(coords: CoordGrid) {
        val host = host(player) ?: return
        val from = roomAt(host, coords) ?: return
        val connected = PohStairs.connect(host, DUNGEON, from.cellX, from.cellZ)
        if (!connected && !isBuilding(host)) {
            mes("The entrance doesn't lead anywhere.")
            return
        }
        if (!hasRoom(host, from.cellX, from.cellZ, DUNGEON)) {
            val room = chooseRoom(goingUp = false) ?: return
            if (!addRoom(from, DUNGEON, room, end = null)) return
        }
        telejump(CoordGrid(player.coords.x, player.coords.z, DUNGEON))
    }

    /** Builds what the stairs of [from] still lack on [level]: the other end, or a whole room. */
    private suspend fun ProtectedAccess.joinRooms(from: RoomRef, level: Int): Boolean {
        val goingUp = level > from.level
        val standing = getRoom(player, from.cellX, from.cellZ, level)
        if (standing == 0) {
            val room = chooseRoom(goingUp) ?: return false
            val end = PohStairs.missingEnd(player, from, room, goingUp) ?: return false
            return addRoom(from, level, room, end)
        }
        val room = PohDefinitions.roomsByRoomType[standing shr 2] ?: return false
        val end = PohStairs.missingEnd(player, from, room, goingUp)
        val taken = PohStairs.standing(player, level, from.cellX, from.cellZ) != null
        val aligned = room.isGarden || standing and 3 == from.rotation
        if (end == null || taken || !aligned) {
            // UNVERIFIED: wording
            mes("The room there doesn't line up with these stairs.")
            return false
        }
        if (!pay(end, coins = 0)) return false
        PohStairs.place(player, level, from.cellX, from.cellZ, end)
        with(pohInstance) { enterHouse(buildingMode = true) }
        return true
    }

    private suspend fun ProtectedAccess.chooseRoom(goingUp: Boolean): PohRoomRow? {
        val add =
            choice2(
                "Yes.",
                true,
                "No.",
                false,
                title = "Add a new room ${if (goingUp) "above" else "below"}?",
            )
        if (!add) return null
        val roomType =
            if (goingUp) {
                choice2("Skill hall", SKILL_HALL, "Quest hall", QUEST_HALL)
            } else {
                PohDefinitions.DUNGEON_STAIRS_ROOM_TYPE
            }
        return PohDefinitions.roomsByRoomType[roomType]
    }

    private suspend fun ProtectedAccess.addRoom(
        from: RoomRef,
        level: Int,
        room: PohRoomRow,
        end: FurnitureRow?,
    ): Boolean {
        val refusal =
            PohRoomPlacement.buildRefusal(player, room, from.cellX, from.cellZ, level)
        if (refusal != null) {
            mes(refusal)
            return false
        }
        if (!pay(end, room.cost)) return false
        PohInstance.setRoomGrid(
            player,
            from.cellX,
            from.cellZ,
            level,
            room.roomType,
            from.rotation,
        )
        if (end != null) PohStairs.place(player, level, from.cellX, from.cellZ, end)
        with(pohInstance) { enterHouse(buildingMode = true) }
        return true
    }

    /** Takes the materials for [end] and the [coins] for its room together, or neither. */
    private fun ProtectedAccess.pay(end: FurnitureRow?, coins: Int): Boolean {
        val isAdmin = player.modLevel.isAtLeast(Rights.ADMINISTRATOR)
        val materials = if (isAdmin) null else end
        if (materials != null) {
            PohBuildingMode.shortfall(inv, materials)?.let {
                mes(it)
                return false
            }
        }
        val cost = stairCost(materials, coins)
        if (cost.isEmpty() || takeAll(player, inv, cost)) return true
        mes("You need $coins coins to build that room.")
        return false
    }

    private suspend fun ProtectedAccess.removeRoom(coords: CoordGrid, goingUp: Boolean) {
        val from = roomAt(player, coords)
        if (from == null) {
            mes("You can only do this in building mode.")
            return
        }
        val level = from.level + if (goingUp) 1 else -1
        if (level !in LEVELS) {
            mes("There's no room there to remove.")
            return
        }
        with(roomRemoval) { removeRoom(from.cellX, from.cellZ, level) }
    }

    private fun ProtectedAccess.hasRoomAbove(coords: CoordGrid): Boolean {
        val from = roomAt(player, coords) ?: return true
        return hasRoom(player, from.cellX, from.cellZ, from.level + 1)
    }

    private fun ProtectedAccess.isBuilding(host: Player): Boolean =
        host === player && player.pohBuildingMode

    private fun host(player: Player): Player? =
        pohInstance.sessionOf(player)?.let { playerList[it.ownerSlot] }

    private fun roomAt(host: Player, coords: CoordGrid): RoomRef? =
        pohInstance.roomAt(host, coords)?.let {
            RoomRef(it.level, it.cellX, it.cellZ, it.row.roomType, it.rotation)
        }

    private val PohRoomRow.isGarden: Boolean
        get() =
            roomType == PohDefinitions.GARDEN_ROOM_TYPE ||
                roomType == PohDefinitions.FORMAL_GARDEN_ROOM_TYPE

    private companion object {
        const val ENTRANCE = "loc.poh_crude_garden_centrepiece5"
        const val DUNGEON = 0
        const val SKILL_HALL = 7
        const val QUEST_HALL = 9
        val LEVELS = 0..2

        val STAIRS_UP = listOf("loc.poh_stairs_3", "loc.poh_stairs_4", "loc.poh_stairs_5")
        val STAIRS_DOWN =
            listOf("loc.poh_stairstop_3", "loc.poh_stairstop_4", "loc.poh_stairstop_5")
        val SPIRAL_STAIRS = listOf("loc.poh_spiralstairs", "loc.poh_spiralstairs_2")
    }
}

/** Everything one end of a staircase and the room around it cost together. */
internal fun stairCost(end: FurnitureRow?, coins: Int): List<ObjCount> = buildList {
    end?.materialCost?.forEach { add(ObjCount(it.t0.id, it.t1)) }
    if (coins > 0) add(ObjCount(COINS, coins))
}

private val COINS: Int by lazy { "obj.coins".asRSCM(RSCMType.OBJ) }
