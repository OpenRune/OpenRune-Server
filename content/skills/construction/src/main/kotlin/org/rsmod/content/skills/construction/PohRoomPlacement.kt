package org.rsmod.content.skills.construction

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.ComponentType
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.enums.enum as cacheEnum
import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.LocCategoryEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.stat.baseConstructionLvl
import org.rsmod.api.player.stat.constructionLvl
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onCommand
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLocCategory5
import org.rsmod.api.table.PohRoomRow
import org.rsmod.content.skills.construction.PohInstance.Companion.GRID_SIZE
import org.rsmod.content.skills.construction.PohInstance.Companion.countRooms
import org.rsmod.content.skills.construction.PohInstance.Companion.countRoomsByType
import org.rsmod.content.skills.construction.PohInstance.Companion.forEachRoom
import org.rsmod.content.skills.construction.PohInstance.Companion.getRoom
import org.rsmod.content.skills.construction.PohInstance.Companion.hasAdjacentRoom
import org.rsmod.content.skills.construction.PohInstance.Companion.hasRoom
import org.rsmod.content.skills.construction.PohInstance.Companion.setRoomGrid
import org.rsmod.content.skills.construction.PohVars.pohBuildingMode
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PohRoomPlacement
@Inject
constructor(
    private val protectedAccess: ProtectedAccessLauncher,
    private val pohInstance: PohInstance,
    private val templates: PohTemplates,
    private val locRepo: LocRepository,
    private val roomRemoval: PohRoomRemoval,
) : PluginScript() {

    private val previewWall = "loc.poh_preview_wall".asRSCM(RSCMType.LOC)
    private val viewerSetRoom =
        "clientscript.[clientscript,poh_viewer_setroom]".asRSCM(RSCMType.CLIENTSCRIPT)
    private val viewerFinalise =
        "clientscript.[clientscript,script1382]".asRSCM(RSCMType.CLIENTSCRIPT)
    private val addRoomInit =
        "clientscript.[clientscript,poh_add_room_init]".asRSCM(RSCMType.CLIENTSCRIPT)
    private val buildHotspotCategory = "category.poh_build_hotspot".asRSCM(RSCMType.CATEGORY)
    private val doorHotspotCategory = "category.poh_door_hotspot".asRSCM(RSCMType.CATEGORY)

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

        for ((slot, component) in VIEWER_SLOTS) {
            onIfModalButton(component) { selectRoom(slot) }
        }

        onIfModalButton("component.poh_options:viewer") {
            if (!player.pohBuildingMode) {
                mes("You must be in building mode to use the viewer.")
                return@onIfModalButton
            }
            openViewer(reset = true)
        }

        onIfModalButton("component.poh_viewer:delete") { deleteSelectedRoom() }
        onIfModalButton("component.poh_viewer:move") { startMove() }
        onIfModalButton("component.poh_viewer:rotate") { startRotate() }
        onIfModalButton("component.poh_viewer:clockwise") {
            player.selectedRoomRotation = (player.selectedRoomRotation + 1) and 3
            syncViewerVars()
        }
        onIfModalButton("component.poh_viewer:anticlockwise") {
            player.selectedRoomRotation = (player.selectedRoomRotation + 3) and 3
            syncViewerVars()
        }
        onIfModalButton("component.poh_viewer:done") { commitOperation() }
        onIfModalButton("component.poh_viewer:cancel") { cancelOperation() }
        onIfModalButton("component.poh_viewer:map") { handleMapClick(it.comsub, it.op.slot) }
        onIfModalButton("component.poh_viewer:portal") { goToPortal() }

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
                protectedAccess.launch(player) {
                    with(roomRemoval) { removeRoom(cellX, cellZ, 1) }
                }
            }
        }

        onCommand("roomgrid") {
            desc = "Show current POH room grid"
            cheat {
                var count = 0
                forEachRoom(player) { level, cellX, cellZ, roomType, rotation ->
                    val roomRow = PohDefinitions.roomsByRoomType[roomType]
                    player.mes(
                        "  ($cellX,$cellZ,L$level): ${roomRow?.name ?: "?"} " +
                            "type=$roomType rot=$rotation",
                    )
                    count++
                }
                if (count == 0) player.mes("No rooms placed.")
                else player.mes("Total: $count rooms")
            }
        }
    }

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
            with(roomRemoval) { removeRoom(targetCellX, targetCellZ, level) }
            return
        }
        val oppositeDirection = (direction + 2) and 3
        openAddRoomInterface(
            targetCellX,
            targetCellZ,
            level,
            oppositeDirection,
            fromViewer = false,
        )
    }

    private suspend fun ProtectedAccess.openAddRoomInterface(
        cellX: Int,
        cellZ: Int,
        level: Int,
        requiredDoorDirection: Int,
        fromViewer: Boolean,
    ) {
        ifOpenMainModal("interface.poh_add_room")
        player.runClientScript(
            addRoomInit,
            "component.poh_add_room:list".asRSCM(RSCMType.COMPONENT),
            "component.poh_add_room:scrollbar".asRSCM(RSCMType.COMPONENT),
        )
        ifSetEvents("component.poh_add_room:list", 1..MAX_ROOM_TYPE, IfEvent.PauseButton)
        val input = pauseButton()
        val roomId = input.subcomponent
        val roomRow = PohDefinitions.roomsByRoomType[roomId]
        if (roomRow == null) {
            mes("Unknown room type.")
            reopenViewer(fromViewer)
            return
        }

        val existing = findUniqueRoom(player, roomRow)
        if (existing != null) {
            moveUniqueRoom(
                existing,
                roomRow,
                cellX,
                cellZ,
                level,
                requiredDoorDirection,
                fromViewer,
            )
            return
        }

        buildRefusal(player, roomRow, cellX, cellZ, level)?.let {
            mes(it)
            reopenViewer(fromViewer)
            return
        }

        val cost = roomRow.cost
        if (cost > 0 && inv.count("obj.coins") < cost) {
            mes("You need $cost coins to build that room.")
            reopenViewer(fromViewer)
            return
        }

        ifClose()
        val rotations =
            fittingRotations(player, roomRow, cellX, cellZ, level, requiredDoorDirection)
        val rotation =
            chooseRotation(rotations) { previewRoom(roomRow, cellX, cellZ, level, it) }
        if (rotation == null) {
            reopenViewer(fromViewer)
            return
        }
        if (!payForRoom(cost)) {
            reopenViewer(fromViewer)
            return
        }
        setRoomGrid(player, cellX, cellZ, level, roomRow.roomType, rotation)
        rebuildHouse()
        reopenViewer(fromViewer)
    }

    private suspend fun ProtectedAccess.moveUniqueRoom(
        existing: RoomRef,
        room: PohRoomRow,
        cellX: Int,
        cellZ: Int,
        level: Int,
        requiredDoorDirection: Int,
        fromViewer: Boolean,
    ) {
        val menagerie = room.roomType in PohDefinitions.MENAGERIE_ROOM_TYPES
        val move =
            choice2(
                if (menagerie) "Move your menagerie here." else "Move the room here.",
                true,
                "Cancel.",
                false,
                title =
                    if (menagerie) "You can only build one menagerie."
                    else "You can only build one of those rooms.",
            )
        if (!move) {
            ifClose()
            reopenViewer(fromViewer)
            return
        }

        ifClose()
        PohRoomMoves.refusal(player, existing, cellX, cellZ, level)?.let {
            mes(it)
            reopenViewer(fromViewer)
            return
        }
        houseSizeCheck(player, cellX, cellZ, PohRoomMoves.column(player, existing))?.let {
            mes(it)
            reopenViewer(fromViewer)
            return
        }
        val destType = if (fromViewer) existing.roomType else room.roomType
        val destRow = PohDefinitions.roomsByRoomType[destType] ?: room
        floorRestrictionError(level, destRow)?.let {
            mes(it)
            reopenViewer(fromViewer)
            return
        }
        val rotations =
            fittingRotations(player, destRow, cellX, cellZ, level, requiredDoorDirection)
        val rotation =
            chooseRotation(rotations) { previewRoom(destRow, cellX, cellZ, level, it) }
        if (rotation == null) {
            reopenViewer(fromViewer)
            return
        }
        if (!fromViewer && !payForRoom(room.cost)) {
            reopenViewer(fromViewer)
            return
        }
        PohRoomMoves.move(player, existing, cellX, cellZ, level, rotation)
        if (existing.roomType != destType) {
            remapFurniture(player, existing.roomType, destType, level, cellX, cellZ)
            setRoomGrid(player, cellX, cellZ, level, destType, rotation)
        }
        rebuildHouse()
        reopenViewer(fromViewer)
    }

    private fun remapFurniture(
        player: Player,
        fromType: Int,
        toType: Int,
        level: Int,
        cellX: Int,
        cellZ: Int,
    ) {
        val fromRow = PohDefinitions.roomsByRoomType[fromType] ?: return
        val toRow = PohDefinitions.roomsByRoomType[toType] ?: return
        val prefix = "${level}_${cellX}_${cellZ}_"
        val saved =
            PohBuildingMode.getSavedFurniture(player).filterKeys { it.startsWith(prefix) }
        val used = mutableSetOf<Int>()
        for ((key, furnitureId) in saved) {
            val oldIndex = key.removePrefix(prefix).toIntOrNull() ?: continue
            PohBuildingMode.removeFurniture(player, level, cellX, cellZ, oldIndex)
            val hotspotId = fromRow.hotspot.getOrNull(oldIndex)?.rowId
            val newIndex =
                toRow.hotspot
                    .withIndex()
                    .firstOrNull { (index, hotspot) ->
                        index !in used && hotspot.rowId == hotspotId
                    }
                    ?.index
            if (newIndex != null) {
                used += newIndex
                PohBuildingMode.saveFurniture(player, level, cellX, cellZ, newIndex, furnitureId)
            }
        }
    }

    /** Shows the room with [preview] for each rotation tried, and clears it however this ends. */
    private suspend fun ProtectedAccess.chooseRotation(
        rotations: List<Int>,
        preview: (Int) -> List<LocInfo>,
    ): Int? {
        var index = 0
        while (true) {
            val shown = preview(rotations[index])
            val step =
                try {
                    chooseRotationStep(canRotate = rotations.size > 1)
                } finally {
                    shown.forEach { locRepo.del(it, Int.MAX_VALUE) }
                }
            when (step) {
                RotationStep.Clockwise -> index = (index + 1) % rotations.size
                RotationStep.Anticlockwise -> index = (index + rotations.size - 1) % rotations.size
                RotationStep.Build -> return rotations[index]
                RotationStep.Cancel -> return null
            }
        }
    }

    private suspend fun ProtectedAccess.chooseRotationStep(canRotate: Boolean): RotationStep =
        if (canRotate) {
            choice4(
                "Rotate clockwise",
                RotationStep.Clockwise,
                "Rotate anticlockwise",
                RotationStep.Anticlockwise,
                "Build",
                RotationStep.Build,
                "Cancel",
                RotationStep.Cancel,
            )
        } else {
            choice2("Build", RotationStep.Build, "Cancel", RotationStep.Cancel)
        }

    private fun ProtectedAccess.previewRoom(
        room: PohRoomRow,
        cellX: Int,
        cellZ: Int,
        level: Int,
        rotation: Int,
    ): List<LocInfo> {
        val zone = pohInstance.cellZoneOf(player, level, cellX, cellZ) ?: return emptyList()
        return templates
            .locsIn(room, pohInstance.houseStyle(player), zone, rotation)
            .mapNotNull { loc ->
                when (ServerCacheManager.getObject(loc.id)?.category) {
                    buildHotspotCategory -> loc
                    doorHotspotCategory -> loc.copy(entity = loc.entity.copy(id = previewWall))
                    else -> null
                }
            }
            .filter { locRepo.add(it, Int.MAX_VALUE) }
    }

    /** Rotations that put a door on [requiredDirection], or on any neighbouring room. */
    private fun fittingRotations(
        player: Player,
        room: PohRoomRow,
        cellX: Int,
        cellZ: Int,
        level: Int,
        requiredDirection: Int,
    ): List<Int> {
        if (requiredDirection >= 0) {
            return ALL_ROTATIONS.filter { rotation ->
                room.doorSides.any { (it + rotation) and 3 == requiredDirection }
            }.ifEmpty { listOf(0) }
        }
        val adjacent =
            (0..3).filter { dir ->
                hasRoom(player, cellX + dirOffsetX(dir), cellZ + dirOffsetZ(dir), level)
            }
        if (adjacent.isEmpty()) return ALL_ROTATIONS
        return ALL_ROTATIONS.filter { rotation ->
            room.doorSides.any { (it + rotation) and 3 in adjacent }
        }.ifEmpty { listOf(0) }
    }

    private enum class RotationStep {
        Clockwise,
        Anticlockwise,
        Build,
        Cancel,
    }

    private suspend fun ProtectedAccess.openViewer(reset: Boolean) {
        if (reset) resetViewerVars()
        ifOpenMainModal("interface.poh_viewer")
        populateViewer(reset)
        ifSetEvents(
            "component.poh_viewer:map",
            0 until (MAX_YARD * MAX_YARD * MAX_LEVELS),
            IfEvent.Op1,
            IfEvent.Op6,
        )
    }

    private fun ProtectedAccess.populateViewer(reset: Boolean) {
        var slotIndex = 0
        var minX = GRID_SIZE; var maxX = 0; var minZ = GRID_SIZE; var maxZ = 0
        var maxLevel = 0
        forEachRoom(player) { level, cellX, cellZ, roomType, rotation ->
            val roomRow = PohDefinitions.roomsByRoomType[roomType] ?: return@forEachRoom
            val furnitureIndices = roomFurnitureIndices(player, level, cellX, cellZ, roomRow)
            val packed =
                PohFurniturePacking.packRoomData(
                    cellX + 1,
                    cellZ + 1,
                    level,
                    rotation,
                    roomType,
                    furnitureIndices,
                )
            player.runClientScript(
                viewerSetRoom,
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
            if (level > maxLevel) maxLevel = level
        }
        val gridLevel = if (reset) 1 else determineViewerLevel()

        player.runClientScript(
            viewerFinalise,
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
            selectedDoors = buildDoorMask(roomRow),
        )
    }

    private fun ProtectedAccess.resetViewerVars() =
        writeViewerVars(0, 0, 0, 0, rotating = false, adjacentDoors = 0, selectedDoors = 0)

    private fun ProtectedAccess.syncViewerVars() =
        writeViewerVars(
            rotation = player.selectedRoomRotation,
            destination = player.targetPosition,
            selectedRoom = player.selectedRoomIndex,
            roomType = player.selectedRoomId,
            rotating = player.rotatingRoom,
            adjacentDoors = player.externalDoorsFlag,
            selectedDoors = player.internalDoorsFlag,
        )

    private suspend fun ProtectedAccess.goToPortal() {
        if (!pohInstance.isOwner(player) || !pohInstance.isInHouse(player)) return
        val region = with(pohInstance) { player.pohRegion } ?: return
        ifClose()
        telejump(pohInstance.portalCoords(player, region))
    }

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

    private suspend fun ProtectedAccess.startMove() {
        if (player.selectedRoomIndex <= 0) { mes("Select a room first."); return }
        player.targetPosition = 1 + (MAX_LEVELS * MAX_YARD * MAX_YARD)
        syncViewerVars()
    }

    private suspend fun ProtectedAccess.startRotate() {
        val slot = player.selectedRoomIndex
        if (slot <= 0) return
        val room = findRoomBySlot(player, slot) ?: return
        player.targetPosition = packTarget(room.cellX, room.cellZ, room.level)
        player.rotatingRoom = true
        syncViewerVars()
    }

    private suspend fun ProtectedAccess.handleMapClick(comsub: Int, opId: Int) {
        val (x, z, level) = unpackTarget(comsub + 1)
        val gridX = x - 1
        val gridZ = z - 1
        if (gridX !in 0 until GRID_SIZE || gridZ !in 0 until GRID_SIZE) return

        when (opId) {
            1 -> {
                val moving =
                    findRoomBySlot(player, player.selectedRoomIndex)?.let {
                        PohRoomMoves.column(player, it)
                    } ?: emptyList()
                val sizeMsg = houseSizeCheck(player, gridX, gridZ, moving)
                if (sizeMsg != null) {
                    mes(sizeMsg)
                    openViewer(reset = true)
                    return
                }
                player.targetPosition = comsub + 1
                player.rotatingRoom = true
                player.externalDoorsFlag = calculateExternalDoors(player, gridX, gridZ, level)
                syncViewerVars()
            }
            6 -> {
                if (
                    !hasRoom(player, gridX, gridZ, level) &&
                        hasAdjacentRoom(player, gridX, gridZ, level)
                ) {
                    openAddRoomInterface(gridX, gridZ, level, -1, fromViewer = true)
                }
            }
        }
    }

    private suspend fun ProtectedAccess.deleteSelectedRoom() {
        val slot = player.selectedRoomIndex
        if (slot <= 0) { mes("Select a room first."); return }
        val room = findRoomBySlot(player, slot) ?: return

        if (with(roomRemoval) { removeRoom(room.cellX, room.cellZ, room.level) }) {
            openViewer(reset = true)
        }
    }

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
        syncViewerVars()
    }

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

            if (gridX !in 0 until GRID_SIZE || gridZ !in 0 until GRID_SIZE) {
                mes("You can't move a room there."); openViewer(reset = true); return
            }
            PohRoomMoves.refusal(player, room, gridX, gridZ, level)?.let {
                mes(it); openViewer(reset = true); return
            }

            val sizeMsg = houseSizeCheck(player, gridX, gridZ, PohRoomMoves.column(player, room))
            if (sizeMsg != null) { mes(sizeMsg); openViewer(reset = true); return }

            PohRoomMoves.move(player, room, gridX, gridZ, level, newRotation)
        } else {
            PohRoomMoves.rotate(player, room, newRotation)
        }

        rebuildHouse()
        openViewer(reset = false)
        findRoomBySlot(player, slot)?.let { viewRoom(slot, it) }
    }

    private suspend fun ProtectedAccess.commitNewRoom() {
        val roomRow = PohDefinitions.roomsByRoomType[player.selectedRoomId]
        if (roomRow == null) { mes("Unknown room type."); return }

        val (x, z, level) = unpackTarget(player.targetPosition)
        val gridX = x - 1
        val gridZ = z - 1

        buildRefusal(player, roomRow, gridX, gridZ, level)?.let {
            mes(it); openViewer(reset = true); return
        }
        if (!payForRoom(roomRow.cost)) { openViewer(reset = true); return }

        val rotation = player.selectedRoomRotation
        setRoomGrid(player, gridX, gridZ, level, roomRow.roomType, rotation)
        rebuildHouse()
        openViewer(reset = false)
    }

    private fun ProtectedAccess.payForRoom(cost: Int): Boolean {
        if (cost <= 0 || invDel(inv, "obj.coins", cost).success) return true
        mes("You need $cost coins to build that room.")
        return false
    }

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
        val result = IntArray(PohFurniturePacking.MAX_HOTSPOTS)
        val hotspotCount = minOf(roomRow.hotspot.size, result.size)
        for (h in 0 until hotspotCount) {
            val key = PohBuildingMode.furnitureKey(level, cellX, cellZ, h)
            val rowId = saved[key]?.let(PohStairs::menuRowOf) ?: continue
            val builddata = roomRow.hotspot.getOrNull(h)?.builddata ?: continue
            val idx = builddata.indexOfFirst { it.rowId == rowId }
            if (idx >= 0) result[h] = idx + 1
        }
        return result
    }

    private fun buildDoorMask(room: PohRoomRow): Int {
        var mask = 0
        for (side in room.doorSides) {
            mask = mask or dirToFlag(side)
        }
        return mask
    }

    private fun calculateExternalDoors(player: Player, cellX: Int, cellZ: Int, level: Int): Int {
        var mask = 0
        for (dir in 0..3) {
            val nx = cellX + dirOffsetX(dir)
            val nz = cellZ + dirOffsetZ(dir)
            val packed =
                if (nx in 0 until GRID_SIZE && nz in 0 until GRID_SIZE) {
                    getRoom(player, nx, nz, level)
                } else {
                    0
                }
            if (packed == 0) {
                if (level < 2) mask = mask or dirToFlag(dir)
                continue
            }
            val neighborType = packed shr 2
            val neighborRot = packed and 3
            val neighborRow = PohDefinitions.roomsByRoomType[neighborType] ?: continue
            val oppositeDir = (dir + 2) and 3
            val neighborRotatedDoors = neighborRow.doorSides.map { (it + neighborRot) and 3 }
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

    private suspend fun ProtectedAccess.reopenViewer(fromViewer: Boolean) {
        if (fromViewer) openViewer(reset = true)
    }

    companion object {

        private const val MAX_ROOM_TYPE = 29

        /** Rooms a house holds only once; the two menageries count as the same room. */
        private val SINGLE_ROOMS = listOf(setOf(24, 25), setOf(23), setOf(28), setOf(27))
        private val ALL_ROTATIONS = listOf(0, 1, 2, 3)

        internal fun findUniqueRoom(player: Player, room: PohRoomRow): RoomRef? {
            val group = SINGLE_ROOMS.firstOrNull { room.roomType in it } ?: return null
            var found: RoomRef? = null
            forEachRoom(player) { level, cellX, cellZ, roomType, rotation ->
                if (found == null && roomType in group) {
                    found = RoomRef(level, cellX, cellZ, roomType, rotation)
                }
            }
            return found
        }

        private const val UNDERGROUND_ONLY = 1
        private const val GROUND_ONLY = 2

        private const val UNSUPPORTED =
            "You can't build a room that would have no room to support it."

        private const val BASE_ROOM_LIMIT = 24
        private const val FIRST_BONUS_LEVEL = 26
        private const val BONUS_LEVEL_INTERVAL = 6
        private const val BONUS_LEVEL_STEPS = 12
        private const val LATE_BONUS_LEVEL_1 = 96
        private const val LATE_BONUS_LEVEL_2 = 99

        internal fun floorRestrictionError(level: Int, roomRow: PohRoomRow): String? {
            if (level == 0) {
                if (roomRow.floorRestriction != UNDERGROUND_ONLY) {
                    return "Only dungeon rooms can be built underground."
                }
                return null
            }
            if (roomRow.floorRestriction == UNDERGROUND_ONLY) {
                return "That room can only be built underground."
            }
            if (level != 1 && roomRow.floorRestriction == GROUND_ONLY) {
                return "That room can only be built on ground level."
            }
            return null
        }

        /** Why [room] can't be added there, or null when only its price is left to settle. */
        internal fun buildRefusal(
            player: Player,
            room: PohRoomRow,
            cellX: Int,
            cellZ: Int,
            level: Int,
        ): String? {
            val levelReq = room.levelRequirement.firstOrNull()?.t1 ?: 1
            val onlyOne = SINGLE_ROOMS.firstOrNull { room.roomType in it }.orEmpty()
            val supported = PohInstance.isIndoor(getRoom(player, cellX, cellZ, 1) shr 2)
            return when {
                hasRoom(player, cellX, cellZ, level) -> "There is already a room there."
                player.constructionLvl < levelReq ->
                    "You need a Construction level of $levelReq to build that room."
                countRooms(player) >= roomLimit(player.baseConstructionLvl) ->
                    "You can't build any more rooms at your Construction level."
                // UNVERIFIED: wording
                onlyOne.any { countRoomsByType(player, it) > 0 } ->
                    "You can only have one ${room.name} in your house."
                else ->
                    floorRestrictionError(level, room)
                        ?: UNSUPPORTED.takeIf { level == 2 && !supported }
                        ?: houseSizeCheck(player, cellX, cellZ)
            }
        }

        internal fun maxHouseSize(constructionLevel: Int): Int =
            when {
                constructionLevel >= 60 -> 7
                constructionLevel >= 45 -> 6
                constructionLevel >= 30 -> 5
                constructionLevel >= 15 -> 4
                else -> 3
            }

        internal fun houseSizeCheck(
            player: Player,
            cellX: Int,
            cellZ: Int,
            ignore: Collection<RoomRef> = emptyList(),
        ): String? {
            val ignored = ignore.map { Triple(it.cellX, it.cellZ, it.level) }.toSet()
            val columns = mutableSetOf(cellX)
            val rows = mutableSetOf(cellZ)
            forEachRoom(player) { level, x, z, _, _ ->
                if (Triple(x, z, level) in ignored) return@forEachRoom
                columns += x
                rows += z
            }
            val maxSize = maxHouseSize(player.baseConstructionLvl)
            return when {
                columns.max() - columns.min() >= maxSize ->
                    "Your house is already the maximum width."
                rows.max() - rows.min() >= maxSize ->
                    "Your house is already the maximum length."
                else -> null
            }
        }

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

        private const val MAX_YARD = 9
        private const val MAX_LEVELS = 3

        private val VIEWER_SLOTS: Map<Int, ComponentType> by lazy {
            cacheEnum<Int, ComponentType>("poh_viewer_room_slots")
                .backing
                .mapNotNull { (slot, component) ->
                    if (slot > 0 && component != null) slot to component else null
                }
                .toMap()
        }

        private const val NEW_ROOM_INDEX = 39
    }
}
