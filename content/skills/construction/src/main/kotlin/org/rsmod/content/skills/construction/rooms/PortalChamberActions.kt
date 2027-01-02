package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.magic.MagicSpell
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.magicLvl
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.spells.runes.combo.ComboRuneRepository
import org.rsmod.api.table.FurnitureRow
import org.rsmod.api.table.construction.ConstructionPortalDestinationRow
import org.rsmod.content.skills.construction.PohBuildingMode
import org.rsmod.content.skills.construction.PohBuiltLocs
import org.rsmod.content.skills.construction.PohDefinitions
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.PohPortalDestinations
import org.rsmod.content.skills.construction.PohPortalDestinations.PORTAL_HOTSPOTS
import org.rsmod.content.skills.construction.PohTemplates
import org.rsmod.content.skills.construction.servants.ObjCount
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PortalChamberActions
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val templates: PohTemplates,
    private val locRepo: LocRepository,
    private val routes: PortalRoutes,
    private val combos: ComboRuneRepository,
) : PluginScript() {

    override fun ScriptContext.startup() {
        for (focus in FOCUS_LOCS) {
            val id = PohLocResolver.requireLocId(focus, op = 1, action = "Direct portal")
            onProtectedEvent<LocEvents.Op1>(id) { directPortal(it.loc) }
        }
        for (destination in PohPortalDestinations.all) {
            for (portal in destination.portals()) {
                val id = PohLocResolver.requireLocId(portal, op = 1, action = "Enter portal")
                onProtectedEvent<LocEvents.Op1>(id) { enter(destination, usesAlt(destination)) }
                if (destination.altCoords != null) {
                    onProtectedEvent<LocEvents.Op2>(id) { enter(destination, !usesAlt(destination)) }
                    onProtectedEvent<LocEvents.Op3>(id) { toggleDefault(destination) }
                }
            }
        }
    }

    private suspend fun ProtectedAccess.directPortal(focus: BoundLocInfo) {
        if (!pohInstance.isOwner(player)) {
            // UNVERIFIED: wording for guests
            mes("Only the house owner can direct the portals.")
            return
        }
        val room = pohInstance.roomAt(player, focus.coords) ?: return
        mesbox(RUNES_NEEDED)
        val hotspot = choosePortal(room) ?: return
        val picked =
            menu(
                "Select a destination",
                hotkeys = true,
                choices = PohPortalDestinations.all.map { it.name } + "Cancel",
            )
        val destination = PohPortalDestinations.all.getOrNull(picked) ?: return
        val key = room.furnitureKey(hotspot)
        if (PohPortalDestinations.get(player, key)?.rowId == destination.rowId) {
            // UNVERIFIED: wording
            mes("That portal already leads to ${destination.name}.")
            return
        }
        val missing = routes.missingRequirement(player, destination, player.magicLvl)
        if (missing != null) {
            mes(missing)
            return
        }
        val spell = routes.spellOf(destination)

        val cost = portalPayment(player.inv, runesFor(destination, spell), combos.comboRunes)
        if (cost == null || !takeAll(player, player.inv, cost)) {
            mesbox(RUNES_MISSING)
            return
        }
        PohPortalDestinations.set(player, key, destination)
        showPortal(room, hotspot)
        if (spell != null) {
            TrainingXpSource.note(player, "spell:${spell.obj.internalName}")
            statAdvance("stat.magic", spell.castXp * XP_CASTS)
        }
    }

    private suspend fun ProtectedAccess.choosePortal(room: PohInstance.PlacedRoom): Int? {
        val furniture = PohBuildingMode.getSavedFurniture(player)
        val labels =
            PORTAL_HOTSPOTS.mapIndexed { index, hotspot ->
                val key = room.furnitureKey(hotspot)
                val label =
                    if (key in furniture) {
                        PohPortalDestinations.get(player, key)?.name ?: "Nowhere"
                    } else {
                        "<str>No portal frame</str>"
                    }
                "${index + 1}: $label"
            }
        val index =
            choice4(
                labels[0],
                0,
                labels[1],
                1,
                labels[2],
                2,
                "Cancel",
                -1,
                title = "Redirect which portal?",
            )
        return PORTAL_HOTSPOTS.getOrNull(index)?.takeIf { room.furnitureKey(it) in furniture }
    }

    private fun runesFor(
        destination: ConstructionPortalDestinationRow,
        spell: MagicSpell?,
    ): List<ObjCount> {
        if (spell == null) {
            return destination.material.zip(destination.materialCount) { obj, count ->
                ObjCount(obj.id, count)
            }
        }
        return spell.objReqs
            .filter { it.wornSlot == null }
            .map { ObjCount(it.obj.id, it.count * CASTINGS) }
    }

    private fun ProtectedAccess.showPortal(room: PohInstance.PlacedRoom, hotspot: Int) {
        val key = room.furnitureKey(hotspot)
        val furniture = PohBuildingMode.getSavedFurniture(player)[key] ?: return
        val portal = PohBuiltLocs.resolve(player, key, FurnitureRow.getRow(furniture)) ?: return
        val marker =
            templates
                .locsIn(room.row, pohInstance.houseStyle(player), room.zone, room.rotation)
                .firstOrNull { PohDefinitions.hotspotMarkers[it.id] == hotspot }
                ?: return
        val standing =
            locRepo.findAll(ZoneKey.from(marker.coords)).firstOrNull {
                it.coords == marker.coords && it.layer == marker.layer
            } ?: return
        locRepo.change(standing, portal, Int.MAX_VALUE)
    }

    private fun ProtectedAccess.enter(
        destination: ConstructionPortalDestinationRow,
        alternate: Boolean,
    ) {
        if (alternate && !hasDiary(destination)) return
        teleport(routes.landing(player, destination, alternate))
    }

    private fun ProtectedAccess.toggleDefault(destination: ConstructionPortalDestinationRow) {
        if (!hasDiary(destination)) return
        val varbit = destination.altSelected?.let(ServerCacheManager::getVarbit) ?: return
        val alternate = !usesAlt(destination)
        vars[varbit] = if (alternate) 1 else 0
        // UNVERIFIED: wording
        val name = if (alternate) destination.altName else destination.name
        mes("The portal's default destination is now $name.")
    }

    private fun ProtectedAccess.usesAlt(destination: ConstructionPortalDestinationRow): Boolean {
        val varbit = destination.altSelected?.let(ServerCacheManager::getVarbit) ?: return false
        return player.vars[varbit] != 0
    }

    private fun ProtectedAccess.hasDiary(destination: ConstructionPortalDestinationRow): Boolean {
        if (routes.hasDiary(player, destination)) return true
        mes(PortalRoutes.DIARY_MISSING)
        return false
    }

    private fun ConstructionPortalDestinationRow.portals(): List<String> =
        listOf(teakGameval, mahoganyGameval, marbleGameval, leagueGameval)

    private companion object {
        const val CASTINGS = 100
        const val XP_CASTS = 5

        // UNVERIFIED: the text since combination runes became accepted
        const val RUNES_NEEDED =
            "To direct a portal you need enough runes for <col=800000>100<col=000000> castings of " +
                "that <col=000000>teleport spell. (Runes in pouches and staffs cannot be used.)"
        const val RUNES_MISSING =
            "You do not have enough runes. To create a portal you need enough runes for " +
                "<col=800000>100<col=000000> castings of that teleport spell. (Runes in pouches " +
                "and staffs cannot be used.)"

        val FOCUS_LOCS =
            listOf(
                "loc.poh_teleport_centrepiece",
                "loc.poh_teleport_centrepiece_grand",
                "loc.poh_scrying_pool",
            )
    }
}
