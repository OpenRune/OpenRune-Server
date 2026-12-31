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
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onIfOpen
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.script.onProtectedEvent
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
            onProtectedEvent<LocEvents.Op1>(location.portal.id) { homePortal(location) }
            onProtectedEvent<LocEvents.Op2>(location.portal.id) { enterFromPortal(location) }
            onProtectedEvent<LocEvents.Op3>(location.portal.id) {
                enterFromPortalBuildMode(location)
            }
            onProtectedEvent<LocEvents.Op4>(location.portal.id) { visitFromPortal(location) }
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
        onIfModalButton("component.poh_options:expel_guests") { expelGuests() }
        onIfModalButton("component.poh_options:build_mode_on") { setBuildMode(true) }
        onIfModalButton("component.poh_options:build_mode_off") { setBuildMode(false) }
        onIfModalButton("component.poh_options:tele_on") { player.pohTeleOutside = false }
        onIfModalButton("component.poh_options:tele_off") { player.pohTeleOutside = true }
        onIfModalButton("component.poh_options:default_build_mode_on") {
            player.pohDefaultBuildMode = true
        }
        onIfModalButton("component.poh_options:default_build_mode_off") {
            player.pohDefaultBuildMode = false
        }
        for (component in DOORS_CLOSED_COMPONENTS) {
            onIfModalButton(component) { setDoorsOption(DOORS_CLOSED) }
        }
        for (component in DOORS_OPEN_COMPONENTS) {
            onIfModalButton(component) { setDoorsOption(DOORS_OPEN) }
        }
        for (component in DOORS_NONE_COMPONENTS) {
            onIfModalButton(component) { setDoorsOption(DOORS_NONE) }
        }
        onIfModalButton("component.poh_options:leave_house") {
            if (!pohInstance.isInHouse(player)) {
                mes("You aren't in a house.")
                return@onIfModalButton
            }
            with(pohInstance) { leaveHouse() }
        }
        onIfModalButton("component.poh_options:call_servant") {
            if (!pohInstance.isOwner(player) || !pohInstance.isInHouse(player)) {
                mes("You're not in a house. You can't call your servant from here.")
                return@onIfModalButton
            }
            if (servantNpc.getState(player) == null) {
                mes("You don't have a servant.")
                return@onIfModalButton
            }
            servantNpc.checkReturn(player)
            val state = servantNpc.getState(player) ?: return@onIfModalButton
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
            servantNpc.despawnServant(player)
            val (session, guests) = pohInstance.endHosting(player) ?: return@onEvent
            guests.forEach { it.strongQueue(EXPEL_QUEUE, 1, session) }
        }
    }

    private suspend fun ProtectedAccess.setBuildMode(enabled: Boolean) {
        val refusal = if (enabled) pohInstance.buildingModeRefusal(player) else null
        if (refusal != null) {
            mes(refusal)
            ifClose()
            return
        }
        player.pohBuildingMode = enabled
        mes("Building mode is now ${if (enabled) "on" else "off"}.")
        ifClose()
        if (pohInstance.isOwner(player) && pohInstance.isInHouse(player)) {
            with(pohInstance) { enterHouse(buildingMode = enabled) }
        }
    }

    private suspend fun ProtectedAccess.setDoorsOption(option: Int) {
        if (player.pohDoorsOption == option) return
        player.pohDoorsOption = option
        val alone = pohInstance.isOwner(player) && !pohInstance.hasGuests(player)
        if (alone && pohInstance.isInHouse(player)) {
            with(pohInstance) { enterHouse(buildingMode = player.pohBuildingMode) }
        }
    }

    private suspend fun ProtectedAccess.expelGuests() {
        val session = pohInstance.hostSession(player)
        if (session == null) {
            mes("You aren't in your house.")
            return
        }
        if (!pohInstance.hasGuests(player)) {
            mes("There are no guests in your house.")
            return
        }

        val guests = session.occupants - player.uid
        for (guest in guests.mapNotNull { it.resolve(playerList) }) {
            guest.strongQueue(EXPEL_QUEUE, 1, session)
        }
    }

    private suspend fun ProtectedAccess.homePortal(portal: ConstructionHouseLocationRow? = null) {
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
            1 -> enterFromPortal(portal)
            2 -> enterFromPortalBuildMode(portal)
            3 -> visitFromPortal(portal)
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
    }
}
