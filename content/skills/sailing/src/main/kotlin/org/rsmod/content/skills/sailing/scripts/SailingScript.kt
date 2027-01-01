package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import net.rsprot.protocol.game.outgoing.camera.CamTargetV3
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.events.WorldEntityEvents
import org.rsmod.api.player.output.Camera
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.output.MiscOutput
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc4
import org.rsmod.api.script.onOpLoc5
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.skills.sailing.Boat
import org.rsmod.content.skills.sailing.BoatAnchor
import org.rsmod.content.skills.sailing.BoatAtSea
import org.rsmod.content.skills.sailing.BoatBoarded
import org.rsmod.content.skills.sailing.BoatDeck
import org.rsmod.content.skills.sailing.BoatFacilities
import org.rsmod.content.skills.sailing.BoatFacilityButton
import org.rsmod.content.skills.sailing.BoatHeading
import org.rsmod.content.skills.sailing.BoatLeft
import org.rsmod.content.skills.sailing.BoatLeftReason
import org.rsmod.content.skills.sailing.BoatMoveMode
import org.rsmod.content.skills.sailing.BoatNames
import org.rsmod.content.skills.sailing.BoatParts
import org.rsmod.content.skills.sailing.BoatSelection.selectBoat
import org.rsmod.content.skills.sailing.BoatSelectionMode
import org.rsmod.content.skills.sailing.BoatSidepanel
import org.rsmod.content.skills.sailing.BoatType
import org.rsmod.content.skills.sailing.CargoHold
import org.rsmod.content.skills.sailing.KegBonuses
import org.rsmod.content.skills.sailing.LostSchematics
import org.rsmod.content.skills.sailing.OwnedBoat
import org.rsmod.content.skills.sailing.PlayerBoats
import org.rsmod.content.skills.sailing.SailButtons
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.SailingPort
import org.rsmod.content.skills.sailing.SailingPorts
import org.rsmod.content.skills.sailing.Tool
import org.rsmod.content.skills.sailing.WindCatcher
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.content.skills.sailing.varbit
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.map.Direction
import org.rsmod.game.worldentity.WorldEntity
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

/**
 * Boarding and leaving a boat at a port's gangplank or mooring point, docking at a buoy, steering
 *.
 */
class SailingScript
@Inject
constructor(
    private val boats: SailingBoats,
    private val eventBus: EventBus,
    private val players: PlayerList,
    private val collision: CollisionFlagMap,
    private val launcher: ProtectedAccessLauncher,
) : PluginScript() {
    override fun ScriptContext.startup() {
        // Reads their cache data now, so that missing data stops the boot.
        listOf(BoatDeck, BoatFacilities, BoatNames, BoatSidepanel, CargoHold, KegBonuses, LostSchematics, Tool)

        onEvent<GameLifecycle.StartCycle> { leftByTeleport() }
        // boat this tick, rather than a tick later.
        onEvent<GameLifecycle.LateCycle> { boats.tick() }

        for (embark in EMBARK_LOCS) {
            onOpLoc1(embark) { board(it.loc.id) }
        }
        for (disembark in DISEMBARK_LOCS) {
            onOpLoc1(disembark) { disembark(it.loc.id) }
        }
        for (port in SailingPorts.all) {
            onOpLoc1(port.buoyLoc) { dockAtBuoy(port) }
        }

        // Every helm and sail cloth a boat's parts can put on its deck works the same.
        for (helm in BoatType.entries.flatMap(BoatParts::helmLocs).toSet()) {
            onOpLoc1("${helm}_idle") { navigate() }
            onOpLoc1("${helm}_in_use") { stopNavigating() }
            onOpLoc4("${helm}_idle") { escape() }
            onOpLoc4("${helm}_in_use") { escape() }
        }
        for (cloth in BoatType.entries.flatMap(BoatParts::sailCloths).toSet()) {
            onOpLoc2(cloth) { setSailsByHand(BoatMoveMode.Full) }
            onOpLoc5(cloth) { setSailsByHand(BoatMoveMode.Stopped) }
        }
        onIfOverlayButton(SAIL_BUTTONS) { sailButton(it.comsub) }

        onEvent<WorldEntityEvents.SetHeading> { steer(player, BoatHeading.packedToAngle(heading)) }
        onEvent<WorldEntityEvents.RootClick> { steerToward(player, coords) }
        onPlayerLogout { abandon(player) }
        onPlayerLogin { relogin(player) }
    }

    /* Gangplanks and mooring points */

    private suspend fun ProtectedAccess.board(gangplank: Int) {
        val port = portAt(gangplank) ?: return
        if (player.worldEntity != null) {
            mes("You're already on a boat.")
            return
        }
        val owned = boatToBoard(port) ?: return
        val facilityLocs = BoatFacilities.deckLocs(player, owned.slot, owned.type)
        val look = BoatParts.look(player, owned.slot, owned.type)
        val boat = boats.spawn(player, owned.slot, owned.type, port.mooring(owned.type), facilityLocs, look = look)
        if (boat == null) {
            mes("Your boat can't be launched right now. Please try again shortly.")
            return
        }
        boat.dockedAt = port
        boat.motion.anchored = BoatAnchor.holds(player, owned.slot, owned.type)
        BoatDeck.setClothOps(boat, set = false)
        player.worldEntity = boat.entity
        telejump(boat.deck(owned.type.boardingTile))
        sendBoarded(boat)
        soundSynth(BOARD_SOUND)
        spam("You board your boat.")
        eventBus.publish(BoatBoarded(player, boat))
    }

    /**
     * The boat to board here: with more than one boat the player picks it on the boat selection
     * interface, as in OSRS; with one, it is that boat if it's moored here.
     */
    private suspend fun ProtectedAccess.boatToBoard(port: SailingPort): OwnedBoat? {
        if (PlayerBoats.all(player).size > 1) {
            val slot = selectBoat(BoatSelectionMode.Board, port) ?: return null
            val chosen = PlayerBoats.get(player, slot)
            if (chosen != null && chosen.isLost) {
                mesbox(LOST_AT_SEA)
                return null
            }
            if (chosen == null || chosen.portId != port.portId || player.worldEntity != null) {
                mesbox("You can't choose that boat at the moment.")
                return null
            }
            return chosen
        }
        val here = PlayerBoats.at(player, port).firstOrNull()
        if (here != null) {
            return here
        }
        if (PlayerBoats.all(player).any { it.isLost }) {
            mesbox(LOST_AT_SEA)
            return null
        }
        val elsewhere = PlayerBoats.all(player).firstNotNullOfOrNull { it.port }
        if (elsewhere != null) {
            mesbox("You cannot board your boat as it is currently docked at ${elsewhere.theName}.")
        } else {
            mesbox("There isn't a boat here for you to board.")
        }
        return null
    }

    private suspend fun ProtectedAccess.disembark(gangplank: Int) {
        val port = portAt(gangplank) ?: return
        val boat = ownBoatAboard() ?: return
        if (!boat.isNear(port)) {
            mesbox("The boat isn't close enough for you to be able to disembark here.")
            return
        }
        val docked = boat.dockedAt == port
        if (!docked && !meetsLevel(port, "disembark")) {
            return
        }
        leaveBoat(boat, port)
        spam(if (docked) "You disembark at ${port.theName}." else "You dock the boat at ${port.theName} and disembark.")
        soundSynth(BOARD_SOUND)
    }

    private suspend fun ProtectedAccess.dockAtBuoy(port: SailingPort) {
        val boat = ownBoatAboard() ?: return
        if (boat.dockedAt == port) {
            mes("Your boat is already docked at ${port.theName}.")
            return
        }
        if (!boat.isNear(port.buoy)) {
            mesbox("The boat isn't close enough for you to be able to dock here.")
            return
        }
        if (!meetsLevel(port, "dock")) {
            return
        }
        if (boat.helmPlayer != null) {
            releaseHelm(boat.helmPlayer!!, boat, stop = true)
        }
        boats.moor(boat, port.mooring(boat.type))
        boat.dockedAt = port
        PlayerBoats.setPort(player, boat.slot, port)
        player.setVarbit(MOVE_MODE, MOVE_MODE_MOORED)
        mes("You dock the boat at ${port.theName}. You will return here if you have to abandon your boat for any reason.")
        soundSynth(DOCK_SOUND)
    }

    private fun ProtectedAccess.leaveBoat(
        boat: Boat,
        port: SailingPort,
        reason: BoatLeftReason = BoatLeftReason.Disembarked,
    ) {
        boat.helmPlayer?.let { releaseHelm(it, boat, stop = true) }
        PlayerBoats.setPort(player, boat.slot, port)
        boats.despawn(boat)
        player.worldEntity = null
        telejump(port.landing)
        sendLeft(player)
        eventBus.publish(BoatLeft(player, boat, reason))
    }

    private fun ProtectedAccess.meetsLevel(port: SailingPort, verb: String): Boolean {
        // A mooring point's level can't be boosted.
        val level = if (port.mooringPoint) statBase(SAILING) else stat(SAILING)
        if (level >= port.level) {
            return true
        }
        mesboxNp("You need a Sailing level of ${port.level} to $verb here.")
        return false
    }

    /** The player's own boat under them, at a port or at sea (not one shown in the shipyard). */
    private fun ProtectedAccess.ownBoatAboard(): Boat? {
        val boat = boats.boatAboard(player) ?: return null
        return boat.takeIf { it.owner === player && !it.inShipyard }
    }

    private fun portAt(gangplank: Int): SailingPort? {
        val name = ServerCacheManager.getObject(gangplank)?.internalName ?: return null
        return SailingPorts.byGangplank(name)
    }

    private fun Boat.isNear(port: SailingPort): Boolean =
        isNear(if (port.mooringPoint) port.gangplank else port.landing)

    private fun Boat.isNear(tile: CoordGrid): Boolean {
        val dx = kotlin.math.abs(motion.tileX - tile.x)
        val dz = kotlin.math.abs(motion.tileZ - tile.z)
        return maxOf(dx, dz) <= MOORED_RANGE
    }

    /* The helm */

    private fun ProtectedAccess.navigate() {
        val boat = boats.boatAboard(player) ?: return
        if (boat.inShipyard) {
            return
        }
        if (boat.owner !== player) {
            mes("Only the boat's owner can steer it.")
            return
        }
        if (boat.helmPlayer === player) {
            return
        }
        telejump(boat.deck(boat.type.helmStand))
        // The helmsman faces the bow (South on the deck), regardless of where they telejumped from.
        faceDirection(Direction.South)
        boat.helmPlayer = player
        boat.motion.heading = boat.motion.angle
        player.setVarbit(LOCKED_IN, HELM_LOCKED_IN)
        // Taking the helm of a boat at rest: the next heading set may raise the sails.
        if (player.varbit(MOVE_MODE) == BoatMoveMode.Stopped.varValue) {
            player.setVarbit(MOVE_MODE, MOVE_MODE_MOORED)
        }
        MiscOutput.setInteractionMode(player, DEFAULT_WORLD, TILE_HEADING, ENTITIES_ALL)
        MiscOutput.setInteractionMode(player, boat.entity.index, TILE_WALK, ENTITIES_ALL)
        Camera.camTarget(player, CamTargetV3.WorldEntityTarget(boat.entity.index))
        ClientScripts.toplevelSidebuttonSwitch(player, COMBAT_SIDE)
        soundSynth(helmSound(boat.type, enter = true))
        player.setVarbit(PLAYER_AT_HELM, 1)
        player.setVarbit(HELM_STATUS, HELM_NAVIGATING)
        // The helm's animations by the boat's size, on the helmsman and the helm.
        boat.helmTicks = 0
        anim(BoatDeck.playerHelmSeq(boat.type, "active01"))
        BoatDeck.animate(boat, BoatDeck.helmSeq(boat.type, "active01")) { BoatDeck.isHelm(boat, it) }
    }

    private fun ProtectedAccess.stopNavigating() {
        val boat = boats.boatAboard(player) ?: return
        if (boat.helmPlayer !== player) {
            return
        }
        val stop = player.varbit(KEEP_SAILING) == 0
        releaseHelm(player, boat, stop)
    }

    /**
     * Escape. Moored at a port, it is the gangplank's way off. At sea it sinks the boat, so it
     * warns first (live's message box, broken where live breaks it) and asks; the boat is then lost
     * at sea, the player is taken back to the port it last docked at, and the hold loses what a
     */
    private suspend fun ProtectedAccess.escape() {
        val boat = ownBoatAboard() ?: return
        val port = PlayerBoats.get(player, boat.slot)?.port ?: return
        val moored = boat.dockedAt
        if (moored != null) {
            leaveBoat(boat, moored)
            return
        }
        var escape = false
        startDialogue {
            mesbox(ESCAPE_WARNING)
            escape =
                choice2("Yes, escape from it.", true, "No, stay on the boat.", false, title = ESCAPE_QUESTION)
        }
        if (!escape || ownBoatAboard() !== boat) {
            return
        }
        val hold = CargoHold.inventory(player, boat.slot)
        val cargoLost = CargoHold.loseCargo(hold, player)
        leaveBoat(boat, port, BoatLeftReason.Lost)
        PlayerBoats.markLost(player, boat.slot)
        mes(if (cargoLost) "$ABANDONED The contents of your cargo hold are lost with it." else ABANDONED)
    }

    /**
     * A teleport off a deck (a spell, a tablet, a dev jump) sends the boat back to the port it last
     * set sail from, its cargo lost if it was at sea, and puts anyone else aboard ashore there. A
     * guest who teleports away just leaves the boat. The shipyard's own visit handling sees to a
     * boat being customised there.
     */
    private fun leftByTeleport() {
        for (player in players.filterNotNull()) {
            val departed = player.departedWorldEntities.toMutableList()
            player.departedWorldEntities.clear()
            player.worldEntity?.takeUnless { it.containsDeck(player.coords) || it in departed }?.let(departed::add)
            for (entity in departed) {
                leftByTeleport(player, entity)
            }
            if (departed.isEmpty()) {
                arrivedByJump(player)
            }
        }
    }

    /** A dev jump from the shore onto a boat: the sidepanel for that boat, as boarding sends it. */
    private fun arrivedByJump(player: Player) {
        if (player.vars[BOARDED] != 0) {
            return
        }
        val aboard = boats.boatAboard(player) ?: return
        if (aboard.inShipyard || !aboard.entity.containsDeck(player.coords)) {
            return
        }
        showDeckPanel(player, aboard)
    }

    private fun leftByTeleport(player: Player, entity: WorldEntity) {
        val boat = boats.boatOf(player)?.takeIf { it.entity === entity }
        if (boat == null || boat.inShipyard) {
            if (boat == null) {
                leave(player, entity)
            }
            return
        }
        val port = PlayerBoats.get(player, boat.slot)?.port
        if (boat.dockedAt == null) {
            CargoHold.loseCargo(CargoHold.inventory(player, boat.slot), player)
        }
        boat.helmPlayer?.let { releaseHelm(it, boat, stop = true) }
        val aboard = players.filterNotNull().filter { it !== player && it.worldEntity === entity }
        boats.despawn(boat)
        leave(player, entity)
        for (other in aboard) {
            if (port != null) {
                PathingEntityCommon.telejump(other, collision, port.landing)
            }
            leave(other, entity)
        }
        eventBus.publish(BoatLeft(player, boat, BoatLeftReason.Teleported))
    }

    /**
     * [player] is off [entity]. A jump onto another deck keeps them on that one, with its boat's
     * sidepanel in place of the one they left.
     */
    private fun leave(player: Player, entity: WorldEntity) {
        if (player.worldEntity === entity) {
            player.worldEntity = null
        }
        if (player.worldEntity == null) {
            sendLeft(player)
            return
        }
        val aboard = boats.boatAboard(player) ?: return
        showDeckPanel(player, aboard)
    }

    /**
     * The sidepanel for [boat], which [player] now stands on: the boarded one for its owner, the
     * guest one for anyone else, without the catcher of a boat they left or a boat of theirs that
     * is no longer out.
     */
    private fun showDeckPanel(player: Player, boat: Boat) {
        launcher.launch(player) {
            if (boat.owner === player) {
                sendBoarded(boat)
                return@launch
            }
            WindCatcher.left(player)
            BoatSidepanel.sendGuest(this, boat, eventBus)
            if (boats.boatOf(player) == null) {
                player.setVarbit(BOAT_SPAWNED, 0)
            }
        }
    }

    /**
     * Logging out aboard keeps the boat where it is: it's saved, and the player logs back in on
     * its deck (see [relogin]). Until then they stand at the boat's port, should it not come back.
     */
    private fun abandon(player: Player) {
        val boat = boats.boatOf(player) ?: return
        val port = PlayerBoats.get(player, boat.slot)?.port
        if (!boat.inShipyard && player.deckEntity === boat.entity) {
            BoatAtSea.save(player, boat)
        }
        BoatSidepanel.clearAboard(player)
        WindCatcher.left(player)
        boat.helmPlayer = null
        boats.despawn(boat)
        player.worldEntity = null
        val back = if (boat.inShipyard) boat.shipyardReturn else port?.landing
        if (back != null) {
            player.coords = back
        }
        if (!boat.inShipyard) {
            val reason =
                if (player.logoutByButton) BoatLeftReason.LoggedOut else BoatLeftReason.Disconnected
            eventBus.publish(BoatLeft(player, boat, reason))
        }
    }

    /** Back on the deck of the boat [player] logged out aboard, in the same spot, as in OSRS. */
    private fun relogin(player: Player) {
        val saved = BoatAtSea.take(player)
        val owned = saved?.let { PlayerBoats.get(player, it.slot) }?.takeUnless { it.isLost }
        val back =
            saved != null && owned != null && launcher.launch(player) { reboard(owned, saved) }
        // An account saved aboard with no boat to go back to stands ashore.
        if (!back && (player.varbit(BOARDED) != 0 || player.coords.x >= 12800)) {
            BoatSidepanel.clearAboard(player)
            WindCatcher.left(player)
            val fallback =
                SailingPorts.byPortId(player.varbit("varbit.sailing_boarded_boat_last_dock"))?.landing
                    ?: SailingPorts.all.first().landing
            player.coords = fallback
            launcher.launch(player) { telejump(fallback) }
        }
    }

    private suspend fun ProtectedAccess.reboard(owned: OwnedBoat, saved: BoatAtSea.Saved) {
        // A tick on, once the gameframe is in place for the sidepanel.
        delay(1)
        if (player.worldEntity != null || boats.boatOf(player) != null) {
            return
        }
        val facilityLocs = BoatFacilities.deckLocs(player, owned.slot, owned.type)
        val look = BoatParts.look(player, owned.slot, owned.type)
        val boat = boats.spawn(player, owned.slot, owned.type, saved.placement, facilityLocs, look = look)
        if (boat == null) {
            BoatSidepanel.clearAboard(player)
            WindCatcher.left(player)
            return
        }
        if (saved.moored) {
            boat.dockedAt = owned.port
        }
        boat.motion.anchored = BoatAnchor.holds(player, owned.slot, owned.type)
        BoatDeck.setClothOps(boat, set = false)
        player.worldEntity = boat.entity
        telejump(boat.deck(owned.type.boardingTile))
        sendBoarded(boat)
        eventBus.publish(BoatBoarded(player, boat))
    }

    /* Sails */

    private fun ProtectedAccess.setSailsByHand(mode: BoatMoveMode) {
        val boat = boats.boatAboard(player) ?: return
        if (boat.helmPlayer == null) {
            mes("You or a crewmate must be navigating at the helm to adjust the sails.")
            return
        }
        if (boat.motion.moveMode == mode) {
            return
        }
        setMoveMode(player, boat, mode)
    }

    private fun ProtectedAccess.sailButton(slot: Int) {
        val boat = boats.boatAboard(player) ?: return
        // The wind catcher's row: its "Release wind mote".
        if (WindCatcher.isReleaseButton(boat, slot)) {
            WindCatcher.release(player, boat)
            return
        }
        if (slot !in SAIL_BUTTON_SLOTS) {
            eventBus.publish(BoatFacilityButton(player, boat, slot))
            return
        }
        if (boat.helmPlayer == null) {
            mes("You or a crewmate must be navigating at the helm to adjust the sails.")
            return
        }
        val next = SailButtons.next(slot, boat.motion.moveMode) ?: return
        setMoveMode(player, boat, next)
    }

    /* Steering */

    private fun steer(player: Player, angle: Int) {
        val boat = boats.boatAboard(player) ?: return
        if (boat.helmPlayer !== player) {
            return
        }
        boat.motion.heading = BoatHeading.normalize(angle)
        raiseSailForHeading(player, boat)
    }

    private fun steerToward(player: Player, coords: CoordGrid) {
        val boat = boats.boatAboard(player) ?: return
        if (boat.helmPlayer !== player) {
            return
        }
        val dx = coords.x - boat.motion.tileX
        val dz = coords.z - boat.motion.tileZ
        if (dx == 0 && dz == 0) {
            return
        }
        boat.motion.heading = BoatHeading.snapToHelm(BoatHeading.fromDelta(dx, dz))
        raiseSailForHeading(player, boat)
    }

    /**
     * The All Settings option "Start the boat when setting a heading": "First
     * time only", the default, raises full sail on the first heading after taking the helm of a
     * boat at rest; "Always" raises it whenever the sails are down; "Never" only turns the boat.
     */
    private fun raiseSailForHeading(player: Player, boat: Boat) {
        val moveMode = player.varbit(MOVE_MODE)
        val start =
            when (player.varbit(START_BOAT_WHEN_SETTING_HEADING)) {
                START_ALWAYS -> moveMode == MOVE_MODE_MOORED || moveMode == BoatMoveMode.Stopped.varValue
                START_NEVER -> false
                else -> moveMode == MOVE_MODE_MOORED
            }
        if (start) {
            setMoveMode(player, boat, BoatMoveMode.Full)
        }
    }

    /* The sidepanel */

    private fun ProtectedAccess.sendBoarded(boat: Boat) {
        BoatSidepanel.sendBoarded(this, boat, eventBus)
        WindCatcher.boarded(player, boat)
    }

    private fun sendLeft(player: Player) {
        BoatSidepanel.sendLeft(player, eventBus)
        WindCatcher.left(player)
    }

    internal companion object {
        private const val BOAT_SPAWNED = "varbit.sailing_boat_spawned"

        /**
         * Lets go of the helm for another action (a charting spot, the spyglass), as letting go of
         * it does: true when [player] was at it, as live then answers the action a tick later.
         */
        fun leaveHelm(player: Player, boat: Boat?): Boolean {
            if (boat == null || boat.helmPlayer !== player) {
                return false
            }
            releaseHelm(player, boat, stop = player.vars[KEEP_SAILING] == 0)
            return true
        }

        /**
         * Using a facility on the deck (cannon, net, hook, cargo hold) lets go of the helm first, as
         * live; only the wind catcher, the crystal extractor and the sails are worked from it.
         */
        suspend fun ProtectedAccess.leaveHelmFor(boat: Boat?) {
            if (leaveHelm(player, boat)) {
                delay(1)
            }
        }

        internal fun releaseHelm(player: Player, boat: Boat, stop: Boolean) {
            boat.helmPlayer = null
            if (stop) {
                setMoveMode(player, boat, BoatMoveMode.Stopped)
            }
            player.setVarbit(LOCKED_IN, 0)
            MiscOutput.resetInteractionMode(player, boat.entity.index)
            MiscOutput.setInteractionMode(player, DEFAULT_WORLD, TILE_WALK, ENTITIES_ALL)
            Camera.camTarget(player, CamTargetV3.PlayerCamTarget(player.slotId))
            player.setVarbit(PLAYER_AT_HELM, 0)
            player.setVarbit(HELM_STATUS, HELM_FREE)
            player.resetAnim()
            BoatDeck.animate(boat, BoatDeck.helmSeq(boat.type, "inactive01")) { BoatDeck.isHelm(boat, it) }
            player.soundSynth(helmSound(boat.type, enter = false))
        }

        internal fun setMoveMode(player: Player, boat: Boat, mode: BoatMoveMode) {
            val previous = boat.motion.moveMode
            boat.motion.moveMode = mode
            if (mode != BoatMoveMode.Stopped) {
                // Setting sail leaves the dock; the port stays the boat's return point.
                boat.dockedAt = null
            }
            player.setVarbit(MOVE_MODE, mode.varValue)
            if (mode == BoatMoveMode.Full || mode == BoatMoveMode.Half) {
                TrimScript.startWind(boat)
            }
            BoatDeck.setClothOps(boat, mode != BoatMoveMode.Stopped, TrimScript.canTrim(boat))
            BoatDeck.animateSails(boat, BoatDeck.sailState(previous), BoatDeck.sailState(mode))
            val sound = SailButtons.sound(previous, mode)
            if (sound != null) {
                player.soundSynth(sound)
            }
        }

        internal fun helmSound(type: BoatType, enter: Boolean): String =
            when (type) {
                BoatType.Raft -> if (enter) "synth.sailing_kandarin_raft_tiller_01" else "synth.sailing_kandarin_raft_tiller_02"
                else -> if (enter) "synth.sailing_boat_tiller_01" else "synth.sailing_boat_tiller_02"
            }

        const val SAILING = "stat.sailing"
        const val MOORED_RANGE = 15

        val EMBARK_LOCS = listOf("loc.sailing_gangplank_embark", "loc.sailing_mooring_embark")
        val DISEMBARK_LOCS = listOf("loc.sailing_gangplank_disembark", "loc.sailing_mooring_disembark")

        const val BOARD_SOUND = "synth.sailing_disembarking_01"

        const val LOST_AT_SEA =
            "You cannot board your boat as it is lost at sea. You'll need to speak to a shipwright to " +
                "recover it. To find a shipwright, just look for the relevant icon on your map."
        const val ESCAPE_WARNING =
            "Escaping your boat while out at sea will result in it being lost. If this<br>happens, " +
                "retrieving it will incur a gold fee and any cargo on board<br>will be lost."
        const val ESCAPE_QUESTION = "Accept that your boat will be lost at sea?"
        const val ABANDONED = "You abandon your boat, resulting in it becoming lost at sea."
        const val DOCK_SOUND = "synth.collect_good_tear"

        const val SAIL_BUTTONS = "component.sailing_sidepanel:facilities_content_clicklayer"
        val SAIL_BUTTON_SLOTS = 0..2
        const val COMBAT_SIDE = 0

        const val LOCKED_IN = "varbit.sailing_boat_facility_lockedin"
        const val HELM_LOCKED_IN = 3
        const val MOVE_MODE = "varbit.sailing_sidepanel_boat_move_mode"
        private const val BOARDED = "varbit.sailing_boarded_boat"
        const val MOVE_MODE_MOORED = 4
        const val START_BOAT_WHEN_SETTING_HEADING = "varbit.sailing_start_boat_when_setting_heading"
        const val START_ALWAYS = 1
        const val START_NEVER = 2

        /** How far ahead of the helm the helmsman looks. */
        const val BOW_AHEAD = 3
        const val HELM_STATUS = "varbit.sailing_sidepanel_helm_status"
        const val HELM_FREE = 1
        const val HELM_NAVIGATING = 2
        const val PLAYER_AT_HELM = "varbit.sailing_sidepanel_player_at_helm"
        const val KEEP_SAILING = "varbit.keep_sailing_boat_when_leaving_helm"

        const val DEFAULT_WORLD = -2
        const val TILE_WALK = 1
        const val TILE_HEADING = 2
        const val ENTITIES_ALL = 1
    }
}
