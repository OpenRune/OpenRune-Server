package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.enums.EnumTypeMap
import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.invtx.InvCost
import org.rsmod.api.invtx.invConsume
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.IfScriptArgs
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onApNpc4
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfScriptTrigger
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc5
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.skills.sailing.Boat
import org.rsmod.content.skills.sailing.BoatFacilities
import org.rsmod.content.skills.sailing.BoatPart
import org.rsmod.content.skills.sailing.BoatPartXp
import org.rsmod.content.skills.sailing.BoatParts
import org.rsmod.content.skills.sailing.BoatPlacement
import org.rsmod.content.skills.sailing.BoatSelection
import org.rsmod.content.skills.sailing.BoatSelection.selectBoat
import org.rsmod.content.skills.sailing.BoatSelectionMode
import org.rsmod.content.skills.sailing.BoatSidepanel
import org.rsmod.content.skills.sailing.BoatType
import org.rsmod.content.skills.sailing.BuildCheat
import org.rsmod.content.skills.sailing.CargoHold
import org.rsmod.content.skills.sailing.DeckTile
import org.rsmod.content.skills.sailing.Facility
import org.rsmod.content.skills.sailing.LostSchematics
import org.rsmod.content.skills.sailing.PartOption
import org.rsmod.content.skills.sailing.PlayerBoats
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.SailingPort
import org.rsmod.content.skills.sailing.SailingPorts
import org.rsmod.content.skills.sailing.SailingQuests
import org.rsmod.content.skills.sailing.Shipwrights
import org.rsmod.content.skills.sailing.Shipwrights.cantHelpYet
import org.rsmod.content.skills.sailing.Shipwrights.noBoats
import org.rsmod.content.skills.sailing.Shipwrights.noPermission
import org.rsmod.content.skills.sailing.ShipyardEntrance
import org.rsmod.content.skills.sailing.boatRow
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

/**
 * The shipyard: a shipwright's Customise-boat takes the player there with the boat they choose,
 * where they board it by its gangplank and build or remove facilities on its hotspots (the
 * customisation interface, 939), with a saw and a hammer from the yard's crates; the portal takes
 * them back to the shipwright. Only its owner sees the boat there. Places, interface ids, varbits,
 * Construction XP is the Wiki's (Facilities).
 */
class ShipyardScript
@Inject
constructor(
    private val boats: SailingBoats,
    private val collision: CollisionFlagMap,
    private val eventBus: EventBus,
    private val entrance: ShipyardEntrance,
) : PluginScript() {
    private val visits = HashMap<Player, Visit>()

    /** A player in the shipyard: the boat slot they're customising and its shown boat. */
    private class Visit(val slot: Int, val type: BoatType, val from: CoordGrid, var boat: Boat) {
        /** The hotspot the customisation interface is open on. */
        var hotspot: Int? = null
    }

    /**
     * Build's trigger, from the cache's script 8834: the option's db row and a 0 it always sends
     * after it (its signature is "ii").
     */
    internal data class BuildArgs(val row: Int, val unused: Int) : IfScriptArgs

    private lateinit var assistanceFees: EnumTypeMap<Int, Int>

    override fun ScriptContext.startup() {
        assistanceFees = EnumTypeMap(checkNotNull(ServerCacheManager.getEnum(ASSISTANCE_FEES)))
        entrance.customise = { port -> chooseAndEnter(port) }
        for (port in SailingPorts.shipwrights) {
            val npc = port.shipwright ?: continue
            onOpNpc4(npc) { customise(it.npc, port) }
            onApNpc4(npc) {
                if (isWithinDistance(it.npc, ACROSS_RANGE)) customise(it.npc, port) else apRange(ACROSS_RANGE)
            }
        }
        onOpLoc1(GANGPLANK_BOARD) { boardBoat() }
        onOpLoc1(GANGPLANK_DISEMBARK) { disembarkBoat() }
        onOpLoc1(PORTAL) { exit() }
        onOpLoc1(SAW_CRATE) { takeTool(SAW, "saw") }
        onOpLoc1(HAMMER_CRATE) { takeTool(HAMMER, "hammer") }
        onOpLoc1(SCHEMATICS) { openSchematics() }

        for (placeholder in BoatType.entries.flatMap { it.placeholders }.toSet()) {
            onOpLoc1(placeholder) { openHotspot(it.loc.coords) }
        }
        val facilityLocs =
            BoatType.entries
                .flatMap { type -> BoatFacilities.hotspots(type).flatMap { it.allowed } }
                .flatMap { it.locs }
                .toSet()
        for (loc in facilityLocs) {
            onOpLoc5(checkNotNull(ServerCacheManager.getObject(loc))) { modify(it.loc.coords) }
        }

        onIfScriptTrigger<BuildArgs>(OPTIONS) { build(it.row) }
        onIfClose(CUSTOMISATION) { customisationClosed(player) }
        onIfClose(BoatSelection.INTERFACE) { BoatSelection.reset(player) }
        onPlayerLogout { forget(player) }
        onEvent<GameLifecycle.StartCycle> { endStrayVisits() }
    }

    /* Getting there and back */

    /** Customise-boat: choose a boat moored at this port, then go to the shipyard with it. */
    private suspend fun ProtectedAccess.customise(npc: Npc, port: SailingPort) {
        if (!Shipwrights.hasCompletedPandemonium(player)) {
            startDialogue(npc) { cantHelpYet() }
            return
        }
        if (!Shipwrights.mayUseDocks(this, port)) {
            startDialogue(npc) { noPermission(port, "customise") }
            return
        }
        if (!Shipwrights.ownsBoats(player)) {
            startDialogue(npc) { noBoats() }
            return
        }
        chooseAndEnter(port)
    }

    /** The boat selection, then the shipyard with the chosen boat. */
    private suspend fun ProtectedAccess.chooseAndEnter(port: SailingPort) {
        if (player in visits || player.worldEntity != null) {
            return
        }
        val slot = selectBoat(BoatSelectionMode.Customise, port) ?: return
        val owned = PlayerBoats.get(player, slot)
        if (owned == null || owned.portId != port.portId || boats.boatOf(player) != null) {
            mes("You can't choose that boat at the moment.")
            return
        }
        val from = player.coords
        fadeOut()
        if (!enter(owned.slot, owned.type, from)) {
            fadeIn()
            mes("You can't choose that boat at the moment.")
            return
        }
        fadeIn()
    }

    /** Puts the player in the shipyard with the boat in [slot] shown, its empty hotspots too. */
    private fun ProtectedAccess.enter(slot: Int, type: BoatType, from: CoordGrid): Boolean {
        val boat = showBoat(slot, type, from) ?: return false
        visits[player] = Visit(slot, type, from, boat)
        telejump(ARRIVAL)
        BoatSidepanel.sendShipyard(this, boat, eventBus)
        return true
    }

    /** Shows the boat in [slot] at the yard's berth, built from its parts, its empty hotspots too. */
    private fun ProtectedAccess.showBoat(slot: Int, type: BoatType, from: CoordGrid): Boat? {
        val locs = BoatFacilities.deckLocs(player, slot, type, shipyard = true)
        val look = BoatParts.look(player, slot, type)
        val boat = boats.spawn(player, slot, type, BOAT_PLACEMENT, locs, ownerOnly = true, look = look) ?: return null
        boat.inShipyard = true
        boat.shipyardReturn = from
        return boat
    }

    /** The portal's Exit: back beside where the player stood with the shipwright. */
    private suspend fun ProtectedAccess.exit() {
        val visit = visits[player]
        val back = visit?.from?.let(::besideOrAt) ?: fallbackReturn()
        fadeOut()
        if (visit != null) {
            endVisit(player, visit)
        }
        telejump(back)
        fadeIn()
    }

    /** Where a player in the shipyard with no visit (one saved there) is taken. */
    private fun fallbackReturn(): CoordGrid = checkNotNull(SailingPorts.byShipwright(FALLBACK_SHIPWRIGHT)).landing

    /** A tile next to [origin], or [origin] itself, chosen at random among the open ones. */
    private fun besideOrAt(origin: CoordGrid): CoordGrid {
        val open =
            (-1..1).flatMap { dx -> (-1..1).map { dz -> origin.translate(dx, dz) } }.filter { tile ->
                collision[tile.x, tile.z, tile.level] and CollisionFlag.BLOCK_WALK == 0
            }
        return open.randomOrNull() ?: origin
    }

    /** Ends a visit: the shown boat goes, and the sidepanel stops describing it. */
    private fun endVisit(player: Player, visit: Visit) {
        visits.remove(player)
        if (player.worldEntity === visit.boat.entity) {
            player.worldEntity = null
        }
        if (visit.boat in boats.all) {
            boats.despawn(visit.boat)
        }
        BoatSidepanel.sendLeftShipyard(player, eventBus)
    }

    /** A logout forgets the visit; the boat's own logout handling puts the player back. */
    private fun forget(player: Player) {
        visits.remove(player)
    }

    /** Any move out of the shipyard (a teleport) ends the visit. */
    private fun endStrayVisits() {
        if (visits.isEmpty()) {
            return
        }
        for ((player, visit) in visits.entries.toList()) {
            // Aboard is on the deck itself: a teleport off it leaves the entity set till now.
            if (player.worldEntity === visit.boat.entity && visit.boat.entity.containsDeck(player.coords)) {
                continue
            }
            if (!inShipyard(player.coords)) {
                endVisit(player, visit)
            }
        }
    }

    private fun inShipyard(coords: CoordGrid): Boolean =
        coords.x in SHIPYARD_MIN_X..SHIPYARD_MAX_X && coords.z in SHIPYARD_MIN_Z..SHIPYARD_MAX_Z

    private suspend fun ProtectedAccess.fadeOut() {
        fadeOverlay(0, 255, 0, 0, FADE_DURATION)
        delay(1)
    }

    private suspend fun ProtectedAccess.fadeIn() {
        delay(1)
        fadeOverlay(0, 0, 0, 255, FADE_DURATION)
        closeFadeOverlay()
    }

    /* The boat's gangplank */

    private fun ProtectedAccess.boardBoat() {
        val visit = visits[player] ?: return
        if (player.worldEntity != null) {
            return
        }
        player.worldEntity = visit.boat.entity
        telejump(visit.boat.deck(visit.type.boardingTile))
        VarPlayerIntMapSetter.set(player, ON_PLAYER_BOAT, 1)
    }

    private fun ProtectedAccess.disembarkBoat() {
        val visit = aboard() ?: return
        player.worldEntity = null
        telejump(LANDING)
        VarPlayerIntMapSetter.set(player, ON_PLAYER_BOAT, 0)
        visit.hotspot = null
    }

    /** The visit of a player standing on its boat's deck. */
    private fun ProtectedAccess.aboard(): Visit? {
        val visit = visits[player] ?: return null
        return visit.takeIf { player.worldEntity === it.boat.entity }
    }

    /* The tool crates */

    /** A crate's Take-from: a tick after reaching it, the tool and an item box. */
    private suspend fun ProtectedAccess.takeTool(obj: String, name: String) {
        delay(1)
        if (inv.isFull()) {
            mes("You don't have enough inventory space.")
            return
        }
        invAdd(inv, obj, 1)
        soundSynth(TOOL_SOUND)
        startDialogue { objbox(obj, "You take a $name from the crate.") }
    }

    /* Facilities */

    /** A Facility hotspot's Build: what can be built there. */
    private fun ProtectedAccess.openHotspot(coords: CoordGrid) {
        val visit = aboard() ?: return
        val hotspot = hotspotAt(visit, coords) ?: return
        openCustomisation(visit, hotspot)
    }

    private fun hotspotAt(visit: Visit, coords: CoordGrid): Int? {
        val tile = DeckTile(coords.x - visit.boat.deckBase.x, coords.z - visit.boat.deckBase.z)
        return BoatFacilities.hotspotAt(visit.type, tile)?.id
    }

    /**
     * Opens the customisation interface on a hotspot: as captured, the init script runs before
     * and after the option events are set, and the options take op 1 and the script trigger
     * Build sends (without it the client waits on its spinner).
     */
    private fun ProtectedAccess.openCustomisation(visit: Visit, hotspot: Int?) {
        visit.hotspot = hotspot
        if (hotspot != null) {
            VarPlayerIntMapSetter.set(player, CUSTOMISATION_HOTSPOT, hotspot)
        } else {
            // The parts open sets no mode (live leaves it at 0), so clear a facility mode left set.
            VarPlayerIntMapSetter.set(player, CUSTOMISATION_TYPE, 0)
            VarPlayerIntMapSetter.set(player, CUSTOMISATION_HOTSPOT, 0)
        }
        VarPlayerIntMapSetter.set(player, CUSTOMISATION_BOAT, visit.type.boatRow)
        if (hotspot != null) {
            VarPlayerIntMapSetter.set(player, CUSTOMISATION_TYPE, CUSTOMISATION_TYPE_FACILITY)
        }
        VarPlayerIntMapSetter.set(player, CUSTOMISATION_SLOT, visit.slot)
        ifOpenMainModal(CUSTOMISATION, colour = -1, transparency = -3)
        runClientScript(CUSTOMISATION_INIT)
        val slots = if (hotspot != null) BoatFacilities.optionSlots(visit.type, hotspot) else PART_OPTION_SLOTS
        ifSetEvents(OPTIONS, 0..slots, IfEvent.Op1, IfEvent.ScriptTrigger)
        runClientScript(CUSTOMISATION_INIT)
    }

    /* Core boat parts */

    /** The boat schematics' Modify: the customisation interface for the boat's parts. */
    private fun ProtectedAccess.openSchematics() {
        val visit = visits[player] ?: return
        openCustomisation(visit, null)
    }

    /**
     * A Build in the parts customisation: the option's part on the boat. As captured, the screen
     * fades while workers swap the part, the boat is rebuilt with it, and the XP and the message
     * come once it fades back in. The old part isn't refunded.
     */
    private suspend fun ProtectedAccess.buildPart(visit: Visit, row: Int) {
        val option = BoatParts.option(visit.type, row)
        if (option == null || !mayBuild(option.questRow, option.otherStat, schematicVarbit(option))) {
            refreshCustomisation()
            return
        }
        if (BoatParts.hasBuilt(player, visit.slot, visit.type, option)) {
            mes("Your boat already has that.")
            refreshCustomisation()
            return
        }
        val assistanceFee =
            assistanceFee(option.sailingLevel, option.constructionLevel, option.constructionCoinsAlternative)
        if (assistanceFee == null) {
            refreshCustomisation()
            return
        }
        val kept = option.materials.filter { (obj, _) -> obj in BoatParts.KEPT_MATERIALS }
        if (kept.any { (obj, count) -> held(obj) < count } && !BuildCheat.isOn(player)) {
            mes("You don't have the materials needed to build that.")
            refreshCustomisation()
            return
        }
        if (!payForBuild(assistanceFee, option.materials - kept.toSet())) {
            refreshCustomisation()
            return
        }
        BoatParts.build(player, visit.slot, option)
        ifClose()
        val xp = BoatPartXp.of(visit.type, option)
        fadeOverlay(0, 255, 0, 0, FADE_DURATION)
        delay(1)
        rebuild(visit)
        soundSynth(SWAP_SOUND)
        soundSynth(SWAP_AFTER_SOUND, delay = SWAP_AFTER_DELAY)
        delay(REBUILD_FADE_TICKS - 1)
        fadeOverlay(0, 0, 0, 255, FADE_DURATION)
        closeFadeOverlay()
        if (xp > 0.0) {
            statAdvance(CONSTRUCTION, xp)
        }
        startDialogue { mesbox("With the help of some workers, you swap out the ${option.part.swapName} your boat.") }
    }

    /** The boat shown again with its new part; whoever stood on its deck stands there still. */
    private fun ProtectedAccess.rebuild(visit: Visit) {
        val old = visit.boat
        val aboard = player.worldEntity === old.entity
        val tile = DeckTile(player.coords.x - old.deckBase.x, player.coords.z - old.deckBase.z)
        if (aboard) {
            player.worldEntity = null
        }
        boats.despawn(old)
        val boat = showBoat(visit.slot, visit.type, visit.from)
        if (boat == null) {
            endVisit(player, visit)
            telejump(LANDING)
            return
        }
        visit.boat = boat
        if (aboard) {
            player.worldEntity = boat.entity
            telejump(boat.deck(tile))
        }
        BoatSidepanel.sendShipyard(this, boat, eventBus)
    }

    /** The lost schematic a part needs read, where it needs one (a rosewood hull, a dragon keel). */
    private fun schematicVarbit(option: PartOption): String? =
        LostSchematics.forRow(option.row)?.varbit
            ?: "varbit.lost_schematic_eternal_brazier".takeIf { option.part == BoatPart.Brazier }

    /** The customisation gone by any route: as captured, what opening it set is reset. */
    private fun customisationClosed(player: Player) {
        VarPlayerIntMapSetter.set(player, CUSTOMISATION_TYPE, 0)
        VarPlayerIntMapSetter.set(player, CUSTOMISATION_HOTSPOT, 0)
        VarPlayerIntMapSetter.set(player, CUSTOMISATION_SLOT, 0)
        VarPlayerIntMapSetter.set(player, CUSTOMISATION_BOAT, -1)
        visits[player]?.hotspot = null
    }

    /** A Build in the customisation interface: the option's facility on the open hotspot. */
    private suspend fun ProtectedAccess.build(row: Int) {
        if (!player.ui.containsModal(CUSTOMISATION)) {
            return
        }
        val parts = visits[player]?.takeIf { it.hotspot == null }
        if (parts != null) {
            buildPart(parts, row)
            return
        }
        val visit = aboard()
        val hotspot = visit?.hotspot
        if (visit == null || hotspot == null) {
            refreshCustomisation()
            return
        }
        val facility = BoatFacilities.hotspots(visit.type)[hotspot].allowed.firstOrNull { it.row == row }
        if (facility == null) {
            refreshCustomisation()
            return
        }
        if (!hasTool(SAWS) || !hasTool(HAMMERS)) {
            ifClose()
            startDialogue { doubleobjbox(SAW, HAMMER, NEED_TOOLS) }
            delay(1)
            if (aboard() === visit) {
                openCustomisation(visit, hotspot)
            }
            return
        }
        if (!mayBuild(facility.questRow, facility.otherStat, BoatFacilities.schematicVarbit(facility))) {
            refreshCustomisation()
            return
        }
        if (BoatFacilities.builtAt(player, visit.slot, visit.type, hotspot) == facility) {
            mes("Your boat already has that.")
            refreshCustomisation()
            return
        }
        val assistanceFee =
            assistanceFee(facility.sailingLevel, facility.constructionLevel, facility.constructionCoinsAlternative)
        if (assistanceFee == null) {
            refreshCustomisation()
            return
        }
        val kept = facility.materials.filter { (obj, _) -> obj == CAPTURED_WIND_MOTE }
        if (kept.any { (obj, count) -> held(obj) < count } && !BuildCheat.isOn(player)) {
            mes("You don't have the materials needed to build that.")
            refreshCustomisation()
            return
        }
        if (!cargoFits(visit, hotspot, facility)) {
            refreshCustomisation()
            return
        }
        if (!payForBuild(assistanceFee, facility.materials - kept.toSet())) {
            refreshCustomisation()
            return
        }
        BoatFacilities.build(player, visit.slot, visit.type, hotspot, facility)
        ifClose()
        if (assistanceFee == 0) {
            FACILITY_XP[facility.name]?.let { statAdvance(CONSTRUCTION, it.toDouble()) }
        }
        anim(BUILD_SEQ)
        soundSynth(BUILD_SOUND)
        showHotspot(visit, hotspot)
    }

    /**
     * The shipwright's fee for building something that needs [constructionLevel] Construction: 0
     * when the player's own level does, the fee when [coinsAlternative] lets them pay instead, and
     * null (with the reason given) when they can't build it. As in the client, both levels count
     * boosts, and Construction counts three more with the crystal saw.
     */
    private fun ProtectedAccess.assistanceFee(sailingLevel: Int, constructionLevel: Int, coinsAlternative: Boolean): Int? {
        val sawBoost = if (inv.count(CRYSTAL_SAW) > 0 || worn.count(CRYSTAL_SAW) > 0) CRYSTAL_SAW_BOOST else 0
        val construction = stat(CONSTRUCTION) + sawBoost
        val fee = if (construction >= constructionLevel || !coinsAlternative) 0 else assistanceFees[constructionLevel]
        if (stat(SAILING) < sailingLevel || (construction < constructionLevel && (fee == null || fee == 0))) {
            mes(
                "You need a Sailing level of $sailingLevel and a Construction level of " +
                    "$constructionLevel to build that."
            )
            return null
        }
        return fee
    }

    /**
     * Takes the [fee] and the [materials] in one go, so a build never takes the coins without the
     * materials or the other way round. Says what's missing and takes nothing when the player is
     * short of any of it.
     */
    private fun ProtectedAccess.payForBuild(fee: Int, materials: List<Pair<Int, Int>>): Boolean {
        if (BuildCheat.isOn(player)) {
            return true
        }
        if (fee > 0 && inv.count("obj.coins") < fee) {
            mes("You need ${"%,d".format(fee)} coins to pay the shipwright to build that.")
            return false
        }
        val costs = materials.map { (obj, count) -> InvCost(obj, count) }
        val withFee = if (fee > 0) costs + InvCost(COINS.asRSCM(RSCMType.OBJ), fee) else costs
        if (player.invConsume(inv, withFee).failure) {
            mes("You don't have the materials needed to build that.")
            return false
        }
        return true
    }

    /** Schematics, quests and other stats the client shows a facility locked behind. */
    private fun ProtectedAccess.mayBuild(questRow: Int?, otherStat: Pair<Int, Int>?, schematic: String?): Boolean {
        if (schematic != null && player.vars[schematic] < 1 && !BuildCheat.isOn(player)) {
            mes(LostSchematics.NOT_READ)
            return false
        }
        val quest = questRow?.let { RSCM.getReverseMapping(RSCMType.DBROW, it).removePrefix("dbrow.") }
        if (quest != null && !SailingQuests.completed(player, quest)) {
            return false
        }
        val (stat, level) = otherStat ?: return true
        return statBase(RSCM.getReverseMapping(RSCMType.STAT, stat)) >= level
    }

    /** Redraws the open customisation after a refused Build, clearing Build's spinner. */
    private fun ProtectedAccess.refreshCustomisation() {
        runClientScript(CUSTOMISATION_INIT)
    }

    private fun ProtectedAccess.held(objId: Int): Int =
        inv.indices.sumOf { slot -> inv[slot]?.takeIf { it.id == objId }?.count ?: 0 }

    private fun ProtectedAccess.hasTool(tools: List<String>): Boolean =
        BuildCheat.isOn(player) || tools.any { inv.count(it) > 0 || worn.count(it) > 0 }

    /**
     * Whether the hold's cargo still fits once [hotspot] holds [facility] (null: removed). A
     * smaller hold takes the cargo into its own slots; with more than that, the player is told to
     * empty it first.
     */
    private fun ProtectedAccess.cargoFits(visit: Visit, hotspot: Int, facility: Facility?): Boolean {
        val capacity = BoatFacilities.cargoCapacityWith(player, visit.slot, visit.type, hotspot, facility)
        val hold = CargoHold.inventory(player, visit.slot)
        if (!CargoHold.fitInto(hold, capacity)) {
            mes("You'll need to empty your cargo hold first.")
            return false
        }
        return true
    }

    /** Puts a hotspot's loc (its facility, or the placeholder) on the shown boat. */
    private fun showHotspot(visit: Visit, hotspot: Int) {
        val spot = BoatFacilities.hotspots(visit.type)[hotspot]
        val spec = BoatFacilities.hotspotLoc(visit.boat.owner, visit.slot, visit.type, hotspot, shipyard = true)
        boats.setDeckLoc(visit.boat, spot.tile.x, spot.tile.z, visit.type.deckLevel, spec)
        BoatSidepanel.sendHotspots(visit.boat.owner, visit.slot, visit.type)
    }

    /** A built facility's Modify, aboard in the shipyard: remove it, replace it, or leave it. */
    private suspend fun ProtectedAccess.modify(coords: CoordGrid) {
        val visit = aboard() ?: return
        val hotspot = hotspotAt(visit, coords) ?: return
        if (BoatFacilities.builtAt(player, visit.slot, visit.type, hotspot) == null) {
            return
        }
        var choice = Modify.Nothing
        startDialogue {
            choice =
                choice3(
                    "Completely remove it.",
                    Modify.Remove,
                    "Replace it.",
                    Modify.Replace,
                    "Do nothing.",
                    Modify.Nothing,
                    title = "How would you like to modify this facility?",
                )
            if (choice == Modify.Remove && !choice2("Yes.", true, "No.", false, title = "Really remove it?")) {
                choice = Modify.Nothing
            }
        }
        if (aboard() !== visit) {
            return
        }
        when (choice) {
            Modify.Remove -> remove(visit, hotspot)
            Modify.Replace -> openCustomisation(visit, hotspot)
            Modify.Nothing -> Unit
        }
    }

    private fun ProtectedAccess.remove(visit: Visit, hotspot: Int) {
        if (!cargoFits(visit, hotspot, null)) {
            return
        }
        BoatFacilities.build(player, visit.slot, visit.type, hotspot, null)
        anim(REMOVE_SEQ)
        soundSynth(REMOVE_SOUND)
        showHotspot(visit, hotspot)
    }

    private enum class Modify {
        Remove,
        Replace,
        Nothing,
    }

    private companion object {
        const val ACROSS_RANGE = 2
        const val ASSISTANCE_FEES = "enum.sailing_shipyard_assistance_fees"
        const val FALLBACK_SHIPWRIGHT = "npc.sailing_shipwright_port_sarim"

        /** Where the player and their boat stand in the shipyard (map square 32, 42), as captured. */
        val ARRIVAL = CoordGrid(2084, 2730, 0)
        val LANDING = CoordGrid(2086, 2724, 0)
        val BOAT_PLACEMENT = BoatPlacement(fineX = 2091 * 128 + 64, fineZ = 2724 * 128, level = 0, angle = 1536)
        const val SHIPYARD_MIN_X = 2048
        const val SHIPYARD_MAX_X = 2111
        const val SHIPYARD_MIN_Z = 2688
        const val SHIPYARD_MAX_Z = 2751
        const val FADE_DURATION = 15

        const val GANGPLANK_BOARD = "loc.sailing_gangplank_shipyard_board"
        const val GANGPLANK_DISEMBARK = "loc.sailing_gangplank_shipyard_disembark"
        const val PORTAL = "loc.sailing_shipyard_portal_exit"
        const val SAW_CRATE = "loc.crate_saws"
        const val HAMMER_CRATE = "loc.crate_hammers"
        const val SCHEMATICS = "loc.sailing_shipyard_schematics"

        /** The parts customisation's option events, as captured. */
        const val PART_OPTION_SLOTS = 50

        /** Ticks from a part swap's fade out to its fade in, as captured. */
        const val REBUILD_FADE_TICKS = 4
        const val SWAP_SOUND = "synth.hammering_3"
        const val SWAP_AFTER_SOUND = "synth.hammering_2"
        const val SWAP_AFTER_DELAY = 15
        const val ON_PLAYER_BOAT = "varbit.sailing_player_is_on_player_boat"

        const val SAW = "obj.poh_saw"
        const val HAMMER = "obj.hammer"
        val SAWS = listOf(SAW, "obj.wearable_saw", "obj.wearable_saw_offhand", "obj.eyeglo_crystal_saw")
        val HAMMERS = listOf(HAMMER, "obj.imcando_hammer", "obj.imcando_hammer_offhand")
        const val TOOL_SOUND = "synth.pick2"
        const val NEED_TOOLS = "You need a saw and a hammer in order to build a<br>facility."

        const val CUSTOMISATION = "interface.sailing_customisation"
        const val OPTIONS = "component.sailing_customisation:facility_click_layer"
        const val CUSTOMISATION_INIT = 8809
        const val CUSTOMISATION_BOAT = "varp.sailing_boat_customisation_boat"
        const val CUSTOMISATION_TYPE = "varbit.sailing_boat_customisation_type"
        const val CUSTOMISATION_HOTSPOT = "varbit.sailing_boat_customisation_hotspot_id"
        const val CUSTOMISATION_SLOT = "varbit.sailing_boat_customisation_boat_slot"
        const val CUSTOMISATION_TYPE_FACILITY = 1

        const val SAILING = "stat.sailing"
        const val CONSTRUCTION = "stat.construction"

        /** Needed to build a wind or gale catcher, and kept (Wiki). */
        const val CAPTURED_WIND_MOTE = 31745
        const val BUILD_SEQ = "seq.human_poh_build"
        const val BUILD_SOUND = "synth.poh_build_wood"
        const val REMOVE_SEQ = "seq.human_throw_away"
        const val REMOVE_SOUND = "synth.sailing_remove_customisation_01"

        /** Construction XP for building each facility, by its cache name (Wiki: Facilities). */
        val FACILITY_XP: Map<String, Int> =
            mapOf(
                "Bronze cannon" to 157,
                "Iron cannon" to 328,
                "Steel cannon" to 526,
                "Mithril cannon" to 816,
                "Adamant cannon" to 986,
                "Rune cannon" to 1359,
                "Dragon cannon" to 1586,
                "Bronze salvaging hook" to 151,
                "Iron salvaging hook" to 312,
                "Steel salvaging hook" to 499,
                "Mithril salvaging hook" to 769,
                "Adamant salvaging hook" to 919,
                "Rune salvaging hook" to 1233,
                "Dragon salvaging hook" to 1537,
                "Rope trawling net" to 458,
                "Linen trawling net" to 783,
                "Hemp trawling net" to 1003,
                "Cotton trawling net" to 1289,
                "Cargo hold" to 232,
                "Oak cargo hold" to 491,
                "Teak cargo hold" to 738,
                "Mahogany cargo hold" to 1153,
                "Camphor cargo hold" to 1326,
                "Ironwood cargo hold" to 1492,
                "Rosewood cargo hold" to 1634,
                "Range" to 90,
                "Keg" to 313,
                "Inoculation station" to 765,
                "Salvaging station" to 366,
                "Chum station" to 1522,
                "Bosun's workbench" to 1003,
                "Advanced chum station" to 1738,
                "Chum spreader" to 2028,
                "Wind catcher" to 741,
                "Crystal extractor" to 3066,
                "Gale catcher" to 1517,
                "Anchor" to 176,
                "Ballistic attractor" to 2141,
                "Teleport focus" to 2154,
                "Fathom stone" to 1652,
                "Greater teleport focus" to 3582,
                "Fathom pearl" to 2307,
            )

        const val COINS = "obj.coins"
        const val CRYSTAL_SAW = "obj.eyeglo_crystal_saw"
        const val CRYSTAL_SAW_BOOST = 3
    }
}
