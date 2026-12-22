package org.rsmod.content.skills.construction

import com.github.michaelbull.logging.InlineLogger
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.EnumHelper
import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.LocCategoryEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.stat.baseConstructionLvl
import org.rsmod.api.player.stat.constructionLvl
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onCommand
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onIfOpen
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.api.script.onOpLocCategory5
import org.rsmod.api.table.PohRoomRow
import org.rsmod.content.skills.construction.PohInstance.Companion.GRID_SIZE
import org.rsmod.content.skills.construction.PohInstance.Companion.countRooms
import org.rsmod.content.skills.construction.PohInstance.Companion.countRoomsByType
import org.rsmod.content.skills.construction.PohInstance.Companion.forEachRoom
import org.rsmod.content.skills.construction.PohInstance.Companion.getRoom
import org.rsmod.content.skills.construction.PohInstance.Companion.hasAdjacentRoom
import org.rsmod.content.skills.construction.PohInstance.Companion.hasRoom
import org.rsmod.content.skills.construction.PohInstance.Companion.clearRoomCell
import org.rsmod.content.skills.construction.PohInstance.Companion.removeRoomFromGrid
import org.rsmod.content.skills.construction.PohInstance.Companion.setRoomGrid
import org.rsmod.content.skills.construction.PohVars.pohBuildingMode
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PohRoomPlacement
@Inject
constructor(
    private val protectedAccess: ProtectedAccessLauncher,
    private val pohInstance: PohInstance,
) : PluginScript() {

    private val logger = InlineLogger()

    private var Player.selectedRoomIndex: Int by intVarBit("varbit.poh_viewer_selectedroom")
    private var Player.targetPosition: Int by intVarBit("varbit.poh_viewer_destination")
    private var Player.selectedRoomRotation: Int by intVarBit("varbit.poh_viewer_rot")
    private var Player.rotatingRoom: Boolean by boolVarBit("varbit.poh_viewer_enable_rot")
    private var Player.selectedRoomId: Int by intVarBit("varbit.poh_viewer_type")
    private var Player.internalDoorsFlag: Int by intVarBit("varbit.poh_viewer_selecteddoors")
    private var Player.externalDoorsFlag: Int by intVarBit("varbit.poh_viewer_adjacentdoors")

    override fun ScriptContext.startup() {
        onOpLocCategory5("category.poh_door_hotspot") { handleDoorClick(it) }

        onCommand("viewer") {
            desc = "Open POH house viewer"
            cheat {
                if (!pohInstance.isInHouse(player)) {
                    player.mes("You must be inside your house to use the viewer.")
                    return@cheat
                }
                if (!with(PohVars) { player.pohBuildingMode }) {
                    player.mes("You must be in building mode to use the viewer.")
                    return@cheat
                }
                protectedAccess.launch(player) { openViewer(reset = true) }
            }
        }

        // The side-panel buttons and the 38 room slots carry `op1=*` in `poh_viewer.if3`, so the
        // live server arms nothing but the map grid when the viewer opens.

        for (slot in viewerRoomSlots()) {
            onIfModalButton(viewerSlotComponent(slot)) { selectRoom(slot) }
        }

        onIfOverlayButton("component.poh_options:viewer") {
            if (!player.pohBuildingMode) {
                mes("You must be in building mode to use the viewer.")
                return@onIfOverlayButton
            }
            openViewer(reset = true)
        }

        onIfModalButton("component.poh_viewer:delete") { deleteSelectedRoom() }
        onIfModalButton("component.poh_viewer:move") { startMove() }
        onIfModalButton("component.poh_viewer:rotate") { startRotate() }
        onIfModalButton("component.poh_viewer:clockwise") {
            player.selectedRoomRotation = (player.selectedRoomRotation + 1) and 3
        }
        onIfModalButton("component.poh_viewer:anticlockwise") {
            player.selectedRoomRotation = (player.selectedRoomRotation + 3) and 3
        }
        onIfModalButton("component.poh_viewer:done") { commitOperation() }
        onIfModalButton("component.poh_viewer:cancel") { cancelOperation() }
        onIfModalButton("component.poh_viewer:map") { handleMapClick(it.comsub, it.op.slot) }

        onCommand("delroom") {
            desc = "Delete room at grid position (::delroom x z)"
            cheat {
                if (!pohInstance.isInHouse(player)) {
                    player.mes("You must be inside your house.")
                    return@cheat
                }
                val cellX = args.getOrNull(0)?.toIntOrNull()
                val cellZ = args.getOrNull(1)?.toIntOrNull()
                if (cellX == null || cellZ == null) {
                    player.mes("Usage: ::delroom x z")
                    return@cheat
                }
                protectedAccess.launch(player) { deleteRoom(cellX, cellZ, 1) }
            }
        }

        onCommand("roomgrid") {
            desc = "Show current POH room grid"
            cheat {
                var count = 0
                forEachRoom(player) { level, cellX, cellZ, roomType, rotation ->
                    val roomRow = PohDefinitions.roomsByRoomType[roomType]
                    player.mes("  ($cellX,$cellZ,L$level): ${roomRow?.name ?: "?"} type=$roomType rot=$rotation")
                    count++
                }
                if (count == 0) player.mes("No rooms placed.")
                else player.mes("Total: $count rooms")
            }
        }
    }

    // --- Door click to add room ---

    private suspend fun ProtectedAccess.handleDoorClick(event: LocCategoryEvents.Op5) {
        if (!player.pohBuildingMode) return
        val region = with(pohInstance) { player.pohRegion } ?: return
        val locX = event.loc.coords.x
        val locZ = event.loc.coords.z
        val cellX = (locX - region.southWest.x) / 8 - PohInstance.REGION_OFFSET
        val cellZ = (locZ - region.southWest.z) / 8 - PohInstance.REGION_OFFSET
        val tileX = (locX - region.southWest.x) % 8
        val tileZ = (locZ - region.southWest.z) % 8

        val direction = when {
            tileZ <= 0 -> 2; tileZ >= 7 -> 0; tileX <= 0 -> 3; tileX >= 7 -> 1; else -> return
        }
        val level = event.loc.coords.level
        val targetCellX = cellX + dirOffsetX(direction)
        val targetCellZ = cellZ + dirOffsetZ(direction)
        if (targetCellX !in 0 until GRID_SIZE || targetCellZ !in 0 until GRID_SIZE) {
            mes("You can't build a room there."); return
        }
        if (hasRoom(player, targetCellX, targetCellZ, level)) {
            mes("There is already a room there."); return
        }
        val oppositeDirection = (direction + 2) and 3
        openAddRoomInterface(targetCellX, targetCellZ, level, oppositeDirection)
    }

    // --- Add room interface ---

    private suspend fun ProtectedAccess.openAddRoomInterface(
        cellX: Int, cellZ: Int, level: Int, requiredDoorDirection: Int,
    ) {
        ifOpenMainModal("interface.poh_add_room")
        player.runClientScript(
            CS2_ADD_ROOM_INIT,
            dev.openrune.rscm.RSCM.getRSCM("component.poh_add_room:list"),
            dev.openrune.rscm.RSCM.getRSCM("component.poh_add_room:scrollbar"),
        )
        ifSetEvents("component.poh_add_room:list", 1..MAX_ROOM_TYPE, IfEvent.PauseButton)
        val input = pauseButton()
        val roomId = input.subcomponent
        val roomRow = PohDefinitions.roomsByRoomType[roomId]
        if (roomRow == null) { mes("Unknown room type."); return }

        val levelReq = roomRow.levelRequirement.firstOrNull()?.t1 ?: 1
        if (player.constructionLvl < levelReq) {
            mes("You need a Construction level of $levelReq to build that room."); return
        }

        if (countRooms(player) >= roomLimit(player.baseConstructionLvl)) {
            mes("You can't build any more rooms at your Construction level."); return
        }

        floorRestrictionError(level, roomRow)?.let { mes(it); return }

        if (level == 2) {
            if (!hasRoom(player, cellX, cellZ, 1)) {
                mes("You can't build a room that would have no room to support it."); return
            }
            val belowPacked = getRoom(player, cellX, cellZ, 1)
            if (belowPacked != 0) {
                val belowType = belowPacked shr 2
                val belowRow = PohDefinitions.roomsByRoomType[belowType]
                if (belowRow?.hasRoof != null && belowRow.hasRoof != 0) {
                    // has roof = supports upper floor
                } else {
                    mes("You can't build a room that would have no room to support it."); return
                }
            }
        }

        val sizeMsg = houseSizeCheck(cellX, cellZ, level)
        if (sizeMsg != null) { mes(sizeMsg); return }

        val cost = roomRow.cost
        if (cost > 0 && inv.count("obj.coins") < cost) {
            mes("You need $cost coins to build that room."); return
        }

        val doorRotation =
            if (requiredDoorDirection >= 0) calculateRotation(roomRow, requiredDoorDirection) else 0
        val rotation = chooseRotation(doorRotation) ?: return
        if (cost > 0) {
            if (inv.count("obj.coins") < cost) { mes("You need $cost coins to build that room."); return }
            invDel(inv, "obj.coins", cost)
        }
        setRoomGrid(player, cellX, cellZ, level, roomRow.roomType, rotation)
        rebuildHouse()
    }

    /**
     * Rotation is settled before the room exists: the client never renders a preview, so each
     * rotate is just a turn of the pending angle and only Build pays for and places the room.
     * Returns null when the player cancels, which must leave the house untouched and unbilled.
     */
    private suspend fun ProtectedAccess.chooseRotation(startRotation: Int): Int? {
        var rotation = startRotation
        while (true) {
            val choice =
                choice4(
                    "Rotate clockwise",
                    1,
                    "Rotate anticlockwise",
                    2,
                    "Build",
                    3,
                    "Cancel",
                    4,
                )
            when (choice) {
                1 -> rotation = (rotation + 1) and 3
                2 -> rotation = (rotation + 3) and 3
                3 -> return rotation
                else -> return null
            }
        }
    }

    private fun calculateRotation(room: PohRoomRow, requiredDirection: Int): Int {
        for (rot in 0..3) {
            val rotatedDoors = room.doorLocations.map { (it + rot) and 3 }
            if (requiredDirection in rotatedDoors) return rot
        }
        return 0
    }

    // --- Viewer ---

    private suspend fun ProtectedAccess.openViewer(reset: Boolean) {
        if (reset) resetViewerVars()
        ifOpenMainModal("interface.poh_viewer")
        populateViewer(reset)
        ifSetEvents("component.poh_viewer:map", 0 until (MAX_YARD * MAX_YARD * MAX_LEVELS), IfEvent.Op1, IfEvent.Op6)
    }

    private fun ProtectedAccess.populateViewer(reset: Boolean) {
        var slotIndex = 0
        var minX = GRID_SIZE; var maxX = 0; var minZ = GRID_SIZE; var maxZ = 0
        var minLevel = 2; var maxLevel = 0
        forEachRoom(player) { level, cellX, cellZ, roomType, rotation ->
            val roomRow = PohDefinitions.roomsByRoomType[roomType] ?: return@forEachRoom
            val furnitureIndices = roomFurnitureIndices(player, level, cellX, cellZ, roomRow)
            val packed =
                PohFurniturePacking.packRoomData(cellX + 1, cellZ + 1, level, rotation, roomType, furnitureIndices)
            player.runClientScript(
                CS2_VIEWER_SETROOM,
                slotIndex + 1,
                roomRow.rowId,
                0,
                packed[0],
                packed[1],
                packed[2],
            )
            slotIndex++
            if (cellX < minX) minX = cellX
            if (cellX > maxX) maxX = cellX
            if (cellZ < minZ) minZ = cellZ
            if (cellZ > maxZ) maxZ = cellZ
            if (level < minLevel) minLevel = level
            if (level > maxLevel) maxLevel = level
        }
        val gridLevel = if (reset) 1 else determineViewerLevel()
        // `[proc,poh_viewer_setlevel]` reads the level out of these two coords: the Dungeon button
        // needs the low one at 0 to stay clickable, and Upstairs only lights up once the high one
        // reaches 2, so the top must be the highest level actually holding a room.
        player.runClientScript(
            CS2_VIEWER_FINALISE,
            slotIndex,
            CoordGrid(minX + 1, minZ + 1, 0).packed,
            CoordGrid(maxX + 1, maxZ + 1, maxLevel).packed,
            gridLevel,
        )
    }

    private fun ProtectedAccess.determineViewerLevel(): Int {
        if (player.targetPosition == 0) {
            val room = findRoomBySlot(player, player.selectedRoomIndex)
            return room?.level ?: 1
        }
        val (_, _, level) = unpackTarget(player.targetPosition)
        return level
    }

    // --- Room selection ---

    private suspend fun ProtectedAccess.selectRoom(slot: Int) {
        val room = findRoomBySlot(player, slot) ?: return
        viewRoom(slot, room)
    }

    private fun ProtectedAccess.viewRoom(slot: Int, room: RoomRef) {
        val roomRow = PohDefinitions.roomsByRoomType[room.roomType] ?: return
        writeViewerVars(
            rotation = room.rotation,
            destination = 0,
            selectedRoom = slot,
            roomType = room.roomType,
            rotating = false,
            adjacentDoors = calculateExternalDoors(player, room.cellX, room.cellZ, room.level),
            selectedDoors = buildDoorMask(roomRow, room.rotation),
        )
    }

    private fun ProtectedAccess.resetViewerVars() =
        writeViewerVars(0, 0, 0, 0, rotating = false, adjacentDoors = 0, selectedDoors = 0)

    /**
     * All seven viewer varbits share `varp.poh_debug` with the building-mode flag, and the live
     * server rewrites every one of them on each viewer action in this exact order, so a client
     * watching `{poh_debug}` sees the same sequence of transmits it would from Jagex.
     */
    private fun ProtectedAccess.writeViewerVars(
        rotation: Int,
        destination: Int,
        selectedRoom: Int,
        roomType: Int,
        rotating: Boolean,
        adjacentDoors: Int,
        selectedDoors: Int,
    ) {
        player.selectedRoomRotation = rotation
        player.targetPosition = destination
        player.selectedRoomIndex = selectedRoom
        player.selectedRoomId = roomType
        player.rotatingRoom = rotating
        player.externalDoorsFlag = adjacentDoors
        player.internalDoorsFlag = selectedDoors
    }

    // --- Move ---

    private suspend fun ProtectedAccess.startMove() {
        if (player.selectedRoomIndex <= 0) { mes("Select a room first."); return }
        player.targetPosition = 1 + (MAX_LEVELS * MAX_YARD * MAX_YARD)
    }

    // --- Rotate ---

    private suspend fun ProtectedAccess.startRotate() {
        val slot = player.selectedRoomIndex
        if (slot <= 0) return
        val room = findRoomBySlot(player, slot) ?: return
        player.targetPosition = packTarget(room.cellX, room.cellZ, room.level)
        player.rotatingRoom = true
    }

    // --- Map click ---

    private suspend fun ProtectedAccess.handleMapClick(comsub: Int, opId: Int) {
        val (x, z, level) = unpackTarget(comsub + 1)
        val gridX = x - 1
        val gridZ = z - 1
        if (gridX !in 0 until GRID_SIZE || gridZ !in 0 until GRID_SIZE) return

        when (opId) {
            1 -> {
                val sizeMsg = houseSizeCheck(gridX, gridZ, level)
                if (sizeMsg != null) {
                    mes(sizeMsg)
                    openViewer(reset = true)
                    return
                }
                player.targetPosition = comsub + 1
                player.rotatingRoom = true
                player.externalDoorsFlag = calculateExternalDoors(player, gridX, gridZ, level)
            }
            6 -> {
                if (!hasRoom(player, gridX, gridZ, level) && hasAdjacentRoom(player, gridX, gridZ, level)) {
                    openAddRoomInterface(gridX, gridZ, level, -1)
                }
            }
        }
    }

    // --- Delete ---

    private suspend fun ProtectedAccess.deleteSelectedRoom() {
        val slot = player.selectedRoomIndex
        if (slot <= 0) { mes("Select a room first."); return }
        val room = findRoomBySlot(player, slot) ?: return

        if (!canDeleteRoom(room)) return

        deleteRoom(room.cellX, room.cellZ, room.level)
    }

    private suspend fun ProtectedAccess.canDeleteRoom(room: RoomRef): Boolean {
        val roomRow = PohDefinitions.roomsByRoomType[room.roomType]
        val roomName = roomRow?.name ?: "Unknown"
        if (roomName.equals("Garden", ignoreCase = true) && countRoomsByType(player, room.roomType) <= 1) {
            mes("You can't remove your last garden.")
            return false
        }

        if (room.level == 1 && hasRoom(player, room.cellX, room.cellZ, room.level + 1)) {
            if (!stairsConnectUpward(player, room.level, room.cellX, room.cellZ)) {
                mes("That room is supporting something else, so it can't be removed.")
                return false
            }
        }

        return true
    }

    private suspend fun ProtectedAccess.deleteRoom(cellX: Int, cellZ: Int, level: Int) {
        val packed = getRoom(player, cellX, cellZ, level)
        if (packed == 0) return
        val roomType = packed shr 2
        val roomRow = PohDefinitions.roomsByRoomType[roomType]
        val roomName = roomRow?.name ?: "Unknown"

        val isGarden = roomRow?.roomType == PohDefinitions.GARDEN_ROOM_TYPE
        if (isGarden && countRoomsByType(player, roomType) <= 1) {
            mes("You can't remove your last garden."); return
        }

        val confirmed = choice2(
            choice1 = "Yes", result1 = true,
            choice2 = "No", result2 = false,
            title = "Remove the ${roomName.lowercase()}?",
        )
        if (!confirmed) return

        removeStairColumn(cellX, cellZ, level, roomType)
        removeRoomFromGrid(player, cellX, cellZ, level)
        mes("You remove the ${roomName.lowercase()}.")
        rebuildHouse()
    }

    private fun ProtectedAccess.removeStairColumn(cellX: Int, cellZ: Int, level: Int, roomType: Int) {
        for (h in 0 until PohFurniturePacking.MAX_HOTSPOTS) {
            PohBuildingMode.removeStairOverlay(player, level, cellX, cellZ, h)
        }
        val aboveLevel = level + 1
        if (aboveLevel <= 2 &&
            stairsConnectUpward(player, level, cellX, cellZ) &&
            hasRoom(player, cellX, cellZ, aboveLevel)
        ) {
            val abovePacked = getRoom(player, cellX, cellZ, aboveLevel)
            if (abovePacked != 0 && PohDefinitions.isStairDownRoom(abovePacked shr 2)) {
                for (h in 0 until PohFurniturePacking.MAX_HOTSPOTS) {
                    PohBuildingMode.removeStairOverlay(player, aboveLevel, cellX, cellZ, h)
                }
                removeRoomFromGrid(player, cellX, cellZ, aboveLevel)
            }
        }
        if (PohDefinitions.isStairDownRoom(roomType)) {
            val belowLevel = level - 1
            if (belowLevel >= 0) {
                for (h in 0 until PohFurniturePacking.MAX_HOTSPOTS) {
                    PohBuildingMode.removeStairOverlay(player, belowLevel, cellX, cellZ, h)
                }
            }
        }
    }

    // --- Cancel ---

    private suspend fun ProtectedAccess.cancelOperation() {
        player.rotatingRoom = false
        player.targetPosition = 0
        val slot = player.selectedRoomIndex
        if (slot > 0) {
            val room = findRoomBySlot(player, slot)
            if (room != null) player.selectedRoomRotation = room.rotation
        } else {
            player.selectedRoomId = 0
        }
    }

    // --- Commit ---

    private suspend fun ProtectedAccess.commitOperation() {
        val slot = player.selectedRoomIndex
        if (slot <= 0) return

        if (slot == NEW_ROOM_INDEX) return commitNewRoom()

        val room = findRoomBySlot(player, slot) ?: return
        val dest = player.targetPosition
        val newRotation = player.selectedRoomRotation
        if (dest <= 0) return

        val (x, z, level) = unpackTarget(dest)
        val gridX = x - 1
        val gridZ = z - 1
        val onlyRotating = gridX == room.cellX && gridZ == room.cellZ && level == room.level

        if (!onlyRotating) {
            // Validate destination
            if (gridX !in 0 until GRID_SIZE || gridZ !in 0 until GRID_SIZE) {
                mes("You can't move a room there."); openViewer(reset = true); return
            }
            if (hasRoom(player, gridX, gridZ, level)) {
                mes("There is already a room there."); openViewer(reset = true); return
            }

            val roomRow = PohDefinitions.roomsByRoomType[room.roomType]
            if (roomRow != null) {
                floorRestrictionError(level, roomRow)?.let { mes(it); openViewer(reset = true); return }
            }

            // Upper floor needs support
            if (level == 2) {
                if (!hasRoom(player, gridX, gridZ, 1)) {
                    mes("This room requires a supporting room below."); openViewer(reset = true); return
                }
            }

            // Can't move above self
            if (level == 2 && gridX == room.cellX && gridZ == room.cellZ && room.level == 1) {
                mes("You can't move it above itself. It would fall down."); openViewer(reset = true); return
            }

            // Check if supporting a room above
            if (room.level == 1 && hasRoom(player, room.cellX, room.cellZ, room.level + 1)) {
                if (!stairsConnectUpward(player, room.level, room.cellX, room.cellZ)) {
                    mes("That room is supporting something else, so it can't be moved.")
                    openViewer(reset = true); return
                }
            }

            // House size check
            val sizeMsg = houseSizeCheck(gridX, gridZ, level)
            if (sizeMsg != null) { mes(sizeMsg); openViewer(reset = true); return }

            // Move linked rooms (column move)
            moveRoomColumn(room, gridX, gridZ, level, newRotation)
        } else {
            setRoomGrid(player, room.cellX, room.cellZ, room.level, room.roomType, newRotation)
        }

        rebuildHouse()
    }

    private fun ProtectedAccess.moveRoomColumn(
        room: RoomRef, destX: Int, destZ: Int, destLevel: Int, newRotation: Int,
    ) {
        // Find linked rooms above/below via staircases
        val linkedBelow = findLinkedRoom(player, room.cellX, room.cellZ, room.level - 1, room)
        val linkedAbove = findLinkedRoom(player, room.cellX, room.cellZ, room.level + 1, room)

        // Move main room
        clearRoomCell(player, room.cellX, room.cellZ, room.level)
        setRoomGrid(player, destX, destZ, destLevel, room.roomType, newRotation)
        migrateRoomContents(room.level, room.cellX, room.cellZ, destLevel, destX, destZ)

        // Move linked below
        if (linkedBelow != null) {
            clearRoomCell(player, linkedBelow.cellX, linkedBelow.cellZ, linkedBelow.level)
            setRoomGrid(player, destX, destZ, destLevel - 1, linkedBelow.roomType, newRotation)
            migrateRoomContents(linkedBelow.level, linkedBelow.cellX, linkedBelow.cellZ, destLevel - 1, destX, destZ)
        }

        // Move linked above
        if (linkedAbove != null) {
            clearRoomCell(player, linkedAbove.cellX, linkedAbove.cellZ, linkedAbove.level)
            setRoomGrid(player, destX, destZ, destLevel + 1, linkedAbove.roomType, newRotation)
            migrateRoomContents(linkedAbove.level, linkedAbove.cellX, linkedAbove.cellZ, destLevel + 1, destX, destZ)
        }
    }

    /**
     * Carries a relocated room's built furniture and stair overlays to its new cell. Both are
     * keyed by cell, so without this the room arrives empty.
     */
    private fun ProtectedAccess.migrateRoomContents(
        fromLevel: Int, fromX: Int, fromZ: Int, toLevel: Int, toX: Int, toZ: Int,
    ) {
        if (fromLevel == toLevel && fromX == toX && fromZ == toZ) return
        val prefix = "${fromLevel}_${fromX}_${fromZ}_"

        val furniture = PohBuildingMode.getSavedFurniture(player).filterKeys { it.startsWith(prefix) }
        for ((key, rowId) in furniture) {
            val h = key.removePrefix(prefix).toIntOrNull() ?: continue
            PohBuildingMode.removeFurniture(player, fromLevel, fromX, fromZ, h)
            PohBuildingMode.saveFurniture(player, toLevel, toX, toZ, h, rowId)
        }

        val overlays = PohBuildingMode.getStairOverlays(player).filterKeys { it.startsWith(prefix) }
        for ((key, rowId) in overlays) {
            val h = key.removePrefix(prefix).toIntOrNull() ?: continue
            PohBuildingMode.removeStairOverlay(player, fromLevel, fromX, fromZ, h)
            PohBuildingMode.saveStairOverlay(player, toLevel, toX, toZ, h, rowId)
        }
    }

    private fun findLinkedRoom(player: Player, cellX: Int, cellZ: Int, level: Int, from: RoomRef): RoomRef? {
        if (level < 0 || level >= 3) return null
        val packed = getRoom(player, cellX, cellZ, level)
        if (packed == 0) return null
        val lowerLevel = minOf(level, from.level)
        if (!stairsConnectUpward(player, lowerLevel, cellX, cellZ)) return null
        return RoomRef(level, cellX, cellZ, packed shr 2, packed and 3)
    }

    private fun stairsConnectUpward(player: Player, lowerLevel: Int, cellX: Int, cellZ: Int): Boolean {
        val prefix = "${lowerLevel}_${cellX}_${cellZ}_"
        val hasOverlay = PohBuildingMode.getStairOverlays(player).keys.any { it.startsWith(prefix) }
        if (!hasOverlay) return false
        val packed = getRoom(player, cellX, cellZ, lowerLevel)
        if (packed == 0) return false
        return !PohDefinitions.isStairDownRoom(packed shr 2)
    }

    private suspend fun ProtectedAccess.commitNewRoom() {
        val roomRow = PohDefinitions.roomsByRoomType[player.selectedRoomId]
        if (roomRow == null) { mes("Unknown room type."); return }

        val levelReq = roomRow.levelRequirement.firstOrNull()?.t1 ?: 1
        if (player.constructionLvl < levelReq) {
            mes("You need a Construction level of $levelReq to build that room.")
            openViewer(reset = true); return
        }

        val (x, z, level) = unpackTarget(player.targetPosition)
        val gridX = x - 1
        val gridZ = z - 1

        floorRestrictionError(level, roomRow)?.let { mes(it); openViewer(reset = true); return }
        if (level == 2) {
            if (!hasRoom(player, gridX, gridZ, 1)) {
                mes("You can't build a room that would have no room to support it.")
                openViewer(reset = true); return
            }
        }

        val sizeMsg = houseSizeCheck(gridX, gridZ, level)
        if (sizeMsg != null) { mes(sizeMsg); openViewer(reset = true); return }

        val cost = roomRow.cost
        if (cost > 0) {
            if (inv.count("obj.coins") < cost) {
                mes("You need $cost coins to build that room."); openViewer(reset = true); return
            }
            invDel(inv, "obj.coins", cost)
        }

        val rotation = player.selectedRoomRotation
        setRoomGrid(player, gridX, gridZ, level, roomRow.roomType, rotation)
        rebuildHouse()
    }

    // --- House size validation ---

    private fun ProtectedAccess.houseSizeCheck(cellX: Int, cellZ: Int, level: Int): String? {
        val maxDim = maximumHouseDimensions()
        var minX = cellX; var maxX = cellX; var minZ = cellZ; var maxZ = cellZ
        forEachRoom(player) { _, cx, cz, _, _ ->
            if (cx < minX) minX = cx
            if (cx > maxX) maxX = cx
            if (cz < minZ) minZ = cz
            if (cz > maxZ) maxZ = cz
        }
        if (maxX - minX + 1 > maxDim) return "Your house is already the maximum width."
        if (maxZ - minZ + 1 > maxDim) return "Your house is already the maximum length."
        return null
    }

    private fun maximumHouseDimensions(): Int = 7

    private fun isUndergroundRoom(roomRow: PohRoomRow): Boolean {
        val name = roomRow.name.lowercase()
        return name.contains("dungeon") || name.contains("oubliette") || name.contains("treasure")
    }

    private fun floorRestrictionError(level: Int, roomRow: PohRoomRow): String? {
        if (level == 0) {
            if (!isUndergroundRoom(roomRow)) return "Only dungeon rooms can be built underground."
            return null
        }
        if (isUndergroundRoom(roomRow)) return "That room can only be built underground."
        if (level != 1 && roomRow.floorRestriction == 2) return "That room can only be built on ground level."
        return null
    }

    // --- Helpers ---

    private data class RoomRef(val level: Int, val cellX: Int, val cellZ: Int, val roomType: Int, val rotation: Int)

    private fun findRoomBySlot(player: Player, slot: Int): RoomRef? {
        var idx = 0
        var result: RoomRef? = null
        forEachRoom(player) { level, cellX, cellZ, roomType, rotation ->
            idx++
            if (idx == slot && result == null) {
                result = RoomRef(level, cellX, cellZ, roomType, rotation)
            }
        }
        return result
    }

    private fun packTarget(cellX: Int, cellZ: Int, level: Int): Int {
        return 1 + level * MAX_YARD * MAX_YARD + (cellZ + 1) * MAX_YARD + (cellX + 1)
    }

    private fun unpackTarget(value: Int): Triple<Int, Int, Int> {
        val v = value - 1
        val level = v / (MAX_YARD * MAX_YARD)
        val remainder = v % (MAX_YARD * MAX_YARD)
        val z = remainder / MAX_YARD
        val x = remainder % MAX_YARD
        return Triple(x, z, level)
    }

    private fun roomFurnitureIndices(
        player: Player,
        level: Int,
        cellX: Int,
        cellZ: Int,
        roomRow: PohRoomRow,
    ): IntArray {
        val saved = PohBuildingMode.getSavedFurniture(player)
        val overlays = PohBuildingMode.getStairOverlays(player)
        val result = IntArray(PohFurniturePacking.MAX_HOTSPOTS)
        val hotspotCount = minOf(roomRow.hotspot.size, result.size)
        for (h in 0 until hotspotCount) {
            val key = PohBuildingMode.furnitureKey(level, cellX, cellZ, h)
            val rowId = saved[key] ?: overlays[key] ?: continue
            val builddata = roomRow.hotspot.getOrNull(h)?.builddata ?: continue
            val idx = builddata.indexOfFirst { it.rowId == rowId }
            if (idx >= 0) result[h] = idx + 1
        }
        return result
    }

    private fun buildDoorMask(room: PohRoomRow, rotation: Int = 0): Int {
        var mask = 0
        for (side in room.doorLocations) {
            val rotated = (side + rotation) and 3
            mask = mask or dirToFlag(rotated)
        }
        return mask
    }

    private fun calculateExternalDoors(player: Player, cellX: Int, cellZ: Int, level: Int): Int {
        var mask = 0
        for (dir in 0..3) {
            val nx = cellX + dirOffsetX(dir)
            val nz = cellZ + dirOffsetZ(dir)
            if (nx !in 0 until GRID_SIZE || nz !in 0 until GRID_SIZE) continue
            val packed = getRoom(player, nx, nz, level)
            if (packed == 0) {
                if (level < 2) mask = mask or dirToFlag(dir)
                continue
            }
            val neighborType = packed shr 2
            val neighborRot = packed and 3
            val neighborRow = PohDefinitions.roomsByRoomType[neighborType] ?: continue
            val oppositeDir = (dir + 2) and 3
            val neighborRotatedDoors = neighborRow.doorLocations.map { (it + neighborRot) and 3 }
            if (oppositeDir in neighborRotatedDoors) mask = mask or dirToFlag(dir)
        }
        return mask
    }

    private fun dirToFlag(dir: Int): Int = when (dir) {
        0 -> 0x1; 1 -> 0x2; 2 -> 0x4; 3 -> 0x8; else -> 0
    }
    private fun dirOffsetX(dir: Int): Int = when (dir) {
        1 -> 1; 3 -> -1; else -> 0
    }
    private fun dirOffsetZ(dir: Int): Int = when (dir) {
        0 -> 1; 2 -> -1; else -> 0
    }

    private suspend fun ProtectedAccess.rebuildHouse() {
        with(pohInstance) { enterHouse(buildingMode = true) }
    }

    companion object {
        /**
         * The highest room type `[clientscript,poh_add_room_init]` puts in the list, and so the
         * last subcomponent the client can resume on. The list itself is built client-side from
         * `poh_room:button`, so the server only has to arm the range.
         */
        private const val MAX_ROOM_TYPE = 29

        private const val BASE_ROOM_LIMIT = 24
        private const val FIRST_BONUS_LEVEL = 26
        private const val BONUS_LEVEL_INTERVAL = 6
        private const val BONUS_LEVEL_STEPS = 12
        private const val LATE_BONUS_LEVEL_1 = 96
        private const val LATE_BONUS_LEVEL_2 = 99

        /**
         * Total rooms a house may hold, gardens included. 24 up to level 25, then one more at 26
         * and every sixth level through 92, plus one each at 96 and 99 — topping out at 38.
         */
        internal fun roomLimit(constructionLevel: Int): Int {
            var limit = BASE_ROOM_LIMIT
            if (constructionLevel >= FIRST_BONUS_LEVEL) {
                val steps = (constructionLevel - FIRST_BONUS_LEVEL) / BONUS_LEVEL_INTERVAL + 1
                limit += steps.coerceAtMost(BONUS_LEVEL_STEPS)
            }
            if (constructionLevel >= LATE_BONUS_LEVEL_1) limit++
            if (constructionLevel >= LATE_BONUS_LEVEL_2) limit++
            return limit
        }

        private val CS2_VIEWER_SETROOM: Int by lazy {
            "clientscript.[clientscript,poh_viewer_setroom]".asRSCM(RSCMType.CLIENTSCRIPT)
        }
        private val CS2_VIEWER_FINALISE: Int by lazy {
            "clientscript.[clientscript,poh_viewer_finalise]".asRSCM(RSCMType.CLIENTSCRIPT)
        }
        private val CS2_ADD_ROOM_INIT: Int by lazy {
            "clientscript.[clientscript,poh_add_room_init]".asRSCM(RSCMType.CLIENTSCRIPT)
        }
        private const val MAX_YARD = 9
        private const val MAX_LEVELS = 3
        /**
         * The viewer's room button slots, from the slot-to-component map the client itself reads
         * (`enum.poh_viewer_room_slots`). Slot `-1` is the preview pane rather than a room, so it
         * is dropped; the rest are the 1-based slots the house's rooms are listed into.
         */
        private fun viewerRoomSlots(): List<Int> =
            EnumHelper.of(VIEWER_ROOM_SLOTS_ENUM)
                .enum
                .values
                .keys
                .mapNotNull { (it as? Number)?.toInt() }
                .filter { it > 0 }
                .sorted()

        /**
         * The enum's own component names are not in the component gameval table, so the slot's
         * button is named from the slot number the way the interface lays them out.
         */
        private fun viewerSlotComponent(slot: Int): String =
            "component.poh_viewer:${slot.toString().padStart(2, '0')}"

        private val VIEWER_ROOM_SLOTS_ENUM: Int by lazy {
            "enum.poh_viewer_room_slots".asRSCM(RSCMType.ENUM)
        }

        private val MAX_ROOM_SLOTS: Int by lazy { viewerRoomSlots().size }
        private const val NEW_ROOM_INDEX = 39
    }
}
