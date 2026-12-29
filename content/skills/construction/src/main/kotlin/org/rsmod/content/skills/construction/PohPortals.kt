package org.rsmod.content.skills.construction

import com.github.michaelbull.logging.InlineLogger
import jakarta.inject.Inject
import org.rsmod.api.instances.InstanceAttributes
import org.rsmod.api.player.events.PlayerMovementEvent
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.ui.ifSetText
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.script.onCommand
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onIfOpen
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.table.FurnitureRow
import org.rsmod.api.table.construction.ConstructionHouseLocationRow
import org.rsmod.content.skills.construction.PohInstance.Companion.hasAnyRoom
import org.rsmod.content.skills.construction.PohVars.pohBuildingMode
import org.rsmod.content.skills.construction.PohVars.pohDefaultBuildMode
import org.rsmod.content.skills.construction.PohVars.pohDoorsOption
import org.rsmod.content.skills.construction.PohVars.pohTeleOutside
import org.rsmod.content.skills.construction.rooms.PohLocResolver
import org.rsmod.content.skills.construction.servants.ServantNpc
import org.rsmod.content.skills.construction.servants.ServantState
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PohPortals
@Inject
constructor(
    private val protectedAccess: ProtectedAccessLauncher,
    private val pohInstance: PohInstance,
    private val servantNpc: ServantNpc,
    private val playerList: PlayerList,
) : PluginScript() {
    private val logger = InlineLogger()
    override fun ScriptContext.startup() {
        onCommand("poh") {
            desc = "Enter your POH (construction test)"
            cheat {
                protectedAccess.launch(player) {
                    with(pohInstance) {
                        enterHouse(buildingMode = false)
                    }
                }
            }
        }

        onCommand("pohbuild") {
            desc = "Enter your POH in building mode"
            cheat {
                protectedAccess.launch(player) {
                    with(pohInstance) {
                        enterHouse(buildingMode = true)
                    }
                }
            }
        }

        onCommand("pohleave") {
            desc = "Leave your POH (construction test)"
            cheat {
                protectedAccess.launch(player) {
                    with(pohInstance) {
                        leaveHouse()
                    }
                }
            }
        }

        onCommand("buildmode") {
            desc = "Toggle POH building mode"
            cheat {
                val newMode = !with(PohVars) { player.pohBuildingMode }
                protectedAccess.launch(player) {
                    with(pohInstance) {
                        enterHouse(buildingMode = newMode)
                    }
                    mes("Building mode: ${if (newMode) "ON" else "OFF"}")
                }
            }
        }

        onCommand("resethouse") {
            desc = "Reset POH data"
            cheat {
                player.attr.remove(PohInstance.POH_ROOMS_ATTR)
                player.attr.remove(PohBuildingMode.POH_FURNITURE_ATTR)
                player.attr.remove(PohBuildingMode.POH_STAIR_OVERLAY_ATTR)
                player.attr.remove(PohPortalDestinations.ATTR)
                player.attr.remove(ServantState.ATTR)
                servantNpc.fireServant(player)
                player.mes("House data cleared. Buy a new house from the estate agent.")
            }
        }

        onCommand("pohrooms") {
            desc = "List all POH rooms and their source offsets"
            cheat {
                val rooms = PohDefinitions.rooms
                player.mes("Found ${rooms.size} POH rooms:")
                for (room in rooms) {
                    val offset = room.sourceOffset
                    player.mes("  ${room.name}: type=${room.roomType}, sourceOffset=$offset")
                }
            }
        }

        onCommand("portal") {
            desc = "Enter your POH via portal"
            cheat {
                if (!hasAnyRoom(player)) {
                    player.mes("You don't own a house. Speak to an estate agent to buy one.")
                    return@cheat
                }
                protectedAccess.launch(player) {
                    with(pohInstance) {
                        enterHouse(buildingMode = false)
                    }
                }
            }
        }

        onCommand("visit") {
            desc = "Visit a friend's POH (test)"
            cheat {
                val name = args.joinToString(" ").trim()
                val host = playerList.firstOrNull { it.displayName.equals(name, ignoreCase = true) }
                if (host == null) {
                    player.mes("Could not find a player named '$name'.")
                    return@cheat
                }
                protectedAccess.launch(player) {
                    with(pohInstance) {
                        visitHouse(host)
                    }
                }
            }
        }

        onOpLoc1("loc.poh_exit_portal") {
            if (pohInstance.isInHouse(player)) {
                with(pohInstance) { leaveHouse() }
            } else {
                homePortal()
            }
        }

        for (location in PohHouseLocations.all) {
            onProtectedEvent<LocEvents.Op1>(location.portal.id) { enterFromPortal(location) }
            onProtectedEvent<LocEvents.Op2>(location.portal.id) { visitFromPortal(location) }
            onProtectedEvent<LocEvents.Op3>(location.portal.id) {
                enterFromPortalBuildMode(location)
            }
        }

        onPlayerQueueWithArgs<HouseSession>(EXPEL_QUEUE) {
            if (pohInstance.sessionOf(player) === it.args) {
                with(pohInstance) { leaveHouse() }
            }
        }

        onEvent<PlayerMovementEvent.CoordsMovedEvent> {
            if (pohInstance.sessionOf(player) != null && !pohInstance.isInHouse(player)) {
                pohInstance.leaveByTeleport(player)
            }
        }

        onIfOpen("interface.poh_options") {
            player.ifSetText(
                "component.poh_options:roomcount",
                "Number of rooms: ${PohInstance.countRooms(player)}",
            )
        }
        onIfOverlayButton("component.poh_options:expel_guests") { expelGuests() }
        onIfOverlayButton("component.poh_options:build_mode_on") { setBuildMode(true) }
        onIfOverlayButton("component.poh_options:build_mode_off") { setBuildMode(false) }
        onIfOverlayButton("component.poh_options:tele_on") { player.pohTeleOutside = false }
        onIfOverlayButton("component.poh_options:tele_off") { player.pohTeleOutside = true }
        onIfOverlayButton("component.poh_options:default_build_mode_on") {
            player.pohDefaultBuildMode = true
        }
        onIfOverlayButton("component.poh_options:default_build_mode_off") {
            player.pohDefaultBuildMode = false
        }
        for (component in DOORS_CLOSED_COMPONENTS) {
            onIfOverlayButton(component) { setDoorsOption(DOORS_CLOSED) }
        }
        for (component in DOORS_OPEN_COMPONENTS) {
            onIfOverlayButton(component) { setDoorsOption(DOORS_OPEN) }
        }
        for (component in DOORS_NONE_COMPONENTS) {
            onIfOverlayButton(component) { setDoorsOption(DOORS_NONE) }
        }
        onIfOverlayButton("component.poh_options:leave_house") {
            if (!pohInstance.isInHouse(player)) {
                mes("You aren't in a house.")
                return@onIfOverlayButton
            }
            with(pohInstance) { leaveHouse() }
        }
        onIfOverlayButton("component.poh_options:call_servant") {
            if (!inOwnHouse()) return@onIfOverlayButton
            if (servantNpc.getState(player) == null) {
                mes("You don't have a servant.")
                return@onIfOverlayButton
            }
            servantNpc.checkReturn(player)
            val state = servantNpc.getState(player) ?: return@onIfOverlayButton
            if (state.phase == ServantState.Phase.Fetching) {
                mes("Your servant is on a trip.")
            } else {
                servantNpc.callToPlayer(player)
                mes("Your servant arrives.")
            }
        }

        for (bellPull in BELL_PULLS) {
            val bellPullId = PohLocResolver.requireLocId(bellPull, op = 1, action = "Ring bell-pull")
            onProtectedEvent<LocEvents.Op1>(bellPullId) {
                if (servantNpc.getState(player) == null) {
                    mes("You don't have a servant.")
                    return@onProtectedEvent
                }
                servantNpc.checkReturn(player)
                val state = servantNpc.getState(player) ?: return@onProtectedEvent
                if (state.phase == ServantState.Phase.Fetching) {
                    mes("Your servant is on a trip.")
                } else {
                    servantNpc.callToPlayer(player)
                    mes("Your servant arrives.")
                }
            }
        }

        for (stairs in POH_STAIRS_UP) {
            val locId = PohLocResolver.requireLocId(stairs, op = 1, action = "Climb up")
            onProtectedEvent<LocEvents.Op1>(locId) { pohClimb(it.loc.coords, 1) }
        }
        for (stairs in POH_STAIRS_DOWN) {
            val locId = PohLocResolver.requireLocId(stairs, op = 1, action = "Climb down")
            onProtectedEvent<LocEvents.Op1>(locId) { pohClimb(it.loc.coords, -1) }
        }
        for (stairs in POH_STAIRS_OPTION) {
            val locId = PohLocResolver.requireLocId(stairs, op = 1, action = "Climb")
            onProtectedEvent<LocEvents.Op1>(locId) { pohStairOption(it.loc.coords) }
            onProtectedEvent<LocEvents.Op2>(locId) { pohClimb(it.loc.coords, 1) }
            onProtectedEvent<LocEvents.Op3>(locId) { pohClimb(it.loc.coords, -1) }
        }
        for (stairs in POH_STAIRS_UP + POH_STAIRS_DOWN + POH_STAIRS_OPTION) {
            val locId = PohLocResolver.requireLocId(stairs)
            onProtectedEvent<LocEvents.Op4>(locId) { removeRoomAbove(it.loc.coords) }
        }

        onEvent<SessionStateEvent.Initialize> {

            if (RegionRegistry.inWorkingArea(player.coords) && pohInstance.hasEntryCoord(player)) {
                player.coords = pohInstance.exitCoords(player)
            }
            pohInstance.clearRegion(player)
            servantNpc.despawnServant(player)
        }

        onEvent<SessionStateEvent.Logout> {
            if (pohInstance.isInHouse(player)) {
                val exit = pohInstance.exitCoords(player)
                player.attr[InstanceAttributes.LOGIN_EXIT_COORD] = exit.packed
            }
            pohInstance.clearRegion(player)
            servantNpc.despawnServant(player)
        }
    }

    private suspend fun ProtectedAccess.pohStairOption(coords: CoordGrid) {
        val direction = choice2(
            "Climb up.", 1,
            "Climb down.", -1,
            title = "Climb up or down the stairs?",
        )
        pohClimb(coords, direction)
    }

    private suspend fun ProtectedAccess.pohClimb(coords: CoordGrid, levelDelta: Int) {
        val destLevel = coords.level + levelDelta
        if (destLevel < 0 || destLevel > 2) {
            mes("You can't go any further.")
            return
        }

        val region = with(pohInstance) { player.pohRegion } ?: return
        val cellX = (coords.x - region.southWest.x) / 8 - PohInstance.REGION_OFFSET
        val cellZ = (coords.z - region.southWest.z) / 8 - PohInstance.REGION_OFFSET

        if (PohInstance.hasRoom(player, cellX, cellZ, destLevel)) {
            telejump(CoordGrid(coords.x, coords.z, destLevel))
            return
        }

        if (!player.pohBuildingMode) {
            mes("These stairs don't lead anywhere.")
            return
        }

        val goingUp = levelDelta > 0
        val addRoom = choice2(
            "Yes.", true,
            "No.", false,
            title = "Add a new room ${if (goingUp) "above" else "below"}?",
        )
        if (!addRoom) return

        val roomOptions = mutableListOf<Pair<String, String>>()
        if (destLevel == 0) {
            roomOptions.add("Dungeon stairs" to "dungeon stairs")
        } else {
            roomOptions.add("Skill hall" to "skill hall")
            roomOptions.add("Quest hall" to "quest hall")
        }

        val selectedName = when (roomOptions.size) {
            1 -> roomOptions[0].second
            2 -> choice2(roomOptions[0].first, roomOptions[0].second, roomOptions[1].first, roomOptions[1].second)
            3 -> choice3(roomOptions[0].first, roomOptions[0].second, roomOptions[1].first, roomOptions[1].second, roomOptions[2].first, roomOptions[2].second)
            else -> return
        }

        val pairedRoom = PohDefinitions.rooms.firstOrNull { room ->
            room.name.equals(selectedName, ignoreCase = true) &&
                (if (goingUp) room.roomObj.internalName.endsWith("a") else !room.roomObj.internalName.endsWith("a"))
        } ?: PohDefinitions.rooms.firstOrNull { it.name.equals(selectedName, ignoreCase = true) } ?: return

        val currentPacked = PohInstance.getRoom(player, cellX, cellZ, coords.level)
        val currentRotation = if (currentPacked != 0) currentPacked and 3 else 0

        PohInstance.setRoomGrid(player, cellX, cellZ, destLevel, pairedRoom.roomType, currentRotation)

        val saved = PohBuildingMode.getSavedFurniture(player)
        val stairKey = "${coords.level}_${cellX}_${cellZ}_0"
        val sourceRowId = saved[stairKey]
        if (sourceRowId != null) {
            val pairedRowId = findPairedStairRowId(sourceRowId, goingUp)
            PohBuildingMode.saveFurniture(player, destLevel, cellX, cellZ, 0, pairedRowId)
        }

        with(pohInstance) { enterHouse(buildingMode = player.pohBuildingMode) }
    }

    private fun findPairedStairRowId(sourceRowId: Int, goingUp: Boolean): Int {
        val source = runCatching { FurnitureRow.getRow(sourceRowId) }.getOrNull() ?: return sourceRowId
        val sourceObj = source.modelObj.internalName
        val base = sourceObj.removeSuffix("_up").removeSuffix("_down")
        val pairedObj = base + if (goingUp) "_down" else "_up"
        return FurnitureRow.all().firstOrNull { it.modelObj.internalName == pairedObj }?.rowId ?: sourceRowId
    }

    private suspend fun ProtectedAccess.removeRoomAbove(coords: CoordGrid) {
        if (!player.pohBuildingMode) {
            mes("You need to be in building mode to do that.")
            return
        }
        val above = coords.level + 1
        if (above > 2) {
            mes("You cannot remove a room supporting another room.")
            return
        }
        val region = with(pohInstance) { player.pohRegion } ?: return
        val cellX = (coords.x - region.southWest.x) / 8 - PohInstance.REGION_OFFSET
        val cellZ = (coords.z - region.southWest.z) / 8 - PohInstance.REGION_OFFSET
        if (!PohInstance.hasRoom(player, cellX, cellZ, above)) {
            mes("There's no room above to remove.")
            return
        }
        val confirm =
            choice2("Yes, remove it.", true, "No, don't remove it.", false, title = "Remove the room above?")
        if (!confirm) return
        PohInstance.removeRoomFromGrid(player, cellX, cellZ, above)
        with(pohInstance) { enterHouse(buildingMode = player.pohBuildingMode) }
    }

    private fun ProtectedAccess.inOwnHouse(): Boolean {
        val session = pohInstance.hostSession(player.slotId)
        if (session == null || !pohInstance.isInHouse(player)) {
            mes("You aren't in your house.")
            return false
        }
        return true
    }

    private suspend fun ProtectedAccess.setBuildMode(enabled: Boolean) {
        player.pohBuildingMode = enabled
        if (pohInstance.hostSession(player.slotId) != null && pohInstance.isInHouse(player)) {
            with(pohInstance) { enterHouse(buildingMode = enabled) }
        }
    }

    private suspend fun ProtectedAccess.setDoorsOption(option: Int) {
        if (player.pohDoorsOption == option) return
        player.pohDoorsOption = option
        if (pohInstance.hostSession(player.slotId) != null && pohInstance.isInHouse(player)) {
            with(pohInstance) { enterHouse(buildingMode = player.pohBuildingMode) }
        }
    }

    private suspend fun ProtectedAccess.expelGuests() {
        val session = pohInstance.hostSession(player.slotId)
        if (session == null) {
            mes("You aren't in your house.")
            return
        }
        val guestSlots = session.occupants.filter { it != player.slotId }
        if (guestSlots.isEmpty()) {
            mes("There are no guests in your house.")
            return
        }

        for (guest in guestSlots.mapNotNull { playerList[it] }) {
            guest.strongQueue(EXPEL_QUEUE, 1, session)
        }
    }

    private suspend fun ProtectedAccess.homePortal() {
        when (
            choice4(
                "Go to your house",
                1,
                "Go to your house (building mode)",
                2,
                "Go to a friend's house",
                3,
                "Cancel",
                4,
            )
        ) {
            1 -> enterFromPortal()
            2 -> enterFromPortalBuildMode()
            3 -> visitFromPortal()
        }
    }

    private suspend fun ProtectedAccess.enterFromPortal(
        portal: ConstructionHouseLocationRow? = null
    ) {
        if (!canEnterOwnHouse(portal)) return
        with(pohInstance) {
            enterHouse(buildingMode = player.pohDefaultBuildMode)
        }
    }

    private suspend fun ProtectedAccess.enterFromPortalBuildMode(
        portal: ConstructionHouseLocationRow? = null
    ) {
        if (!canEnterOwnHouse(portal)) return
        with(pohInstance) {
            enterHouse(buildingMode = true)
        }
    }

    private fun ProtectedAccess.canEnterOwnHouse(portal: ConstructionHouseLocationRow?): Boolean {
        if (!hasAnyRoom(player)) {
            mes("You don't own a house. Speak to an estate agent to purchase one.")
            return false
        }
        val location = pohInstance.houseLocation(player)
        if (portal != null && location != portal.locationId) {
            mes("Your house is in ${PohHouseLocations.name(location)}.")
            return false
        }
        return true
    }

    private suspend fun ProtectedAccess.visitFromPortal(
        portal: ConstructionHouseLocationRow? = null
    ) {
        val name = stringDialog("Enter the name of the house owner:")
        if (name.isBlank()) {
            return
        }
        val host = playerList.firstOrNull { it.displayName.equals(name, ignoreCase = true) }
        if (host == null) {
            mes("Could not find a player with that name.")
            return
        }
        val location = pohInstance.houseLocation(host)
        if (portal != null && location != portal.locationId) {
            mes("Their house is in ${PohHouseLocations.name(location)}.")
            return
        }
        with(pohInstance) {
            visitHouse(host)
        }
    }

    internal companion object {
        private const val EXPEL_QUEUE = "queue.poh_expelled"

        private val BELL_PULLS =
            listOf("loc.poh_bellpull_1", "loc.poh_bellpull_2", "loc.poh_bellpull_3")

        const val DOORS_CLOSED = 0
        const val DOORS_OPEN = 1
        const val DOORS_NONE = 2

        private val DOORS_CLOSED_COMPONENTS =
            listOf("component.poh_options:icon_doors_closed", "component.poh_options:doors_closed")
        private val DOORS_OPEN_COMPONENTS =
            listOf("component.poh_options:icon_doors_open", "component.poh_options:doors_open")
        private val DOORS_NONE_COMPONENTS =
            listOf("component.poh_options:icon_doors_none", "component.poh_options:doors_none")

        private val POH_STAIRS_UP =
            listOf("loc.poh_stairs_3", "loc.poh_stairs_4", "loc.poh_stairs_5")
        private val POH_STAIRS_DOWN =
            listOf("loc.poh_stairstop_3", "loc.poh_stairstop_4", "loc.poh_stairstop_5")
        private val POH_STAIRS_OPTION = listOf("loc.poh_spiralstairs", "loc.poh_spiralstairs_2")
    }
}
