package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.magic.MagicSpell
import org.rsmod.api.combat.commons.magic.Spellbook
import org.rsmod.api.death.PlayerRespawnPoint
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.magicLvl
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.api.spells.runes.combo.ComboRuneRepository
import org.rsmod.api.table.FurnitureRow
import org.rsmod.api.table.construction.ConstructionPortalDestinationRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.construction.PohBuildingMode
import org.rsmod.content.skills.construction.PohBuiltLocs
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
    private val spells: MagicSpellRegistry,
    private val combos: ComboRuneRepository,
    private val respawnPoint: PlayerRespawnPoint,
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
        val session = pohInstance.sessionOf(player) ?: return
        if (session.ownerSlot != player.slotId) {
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
        val spell = destination.requireSpell()
        if (!canDirect(destination, spell)) return

        val cost = portalPayment(player.inv, runesFor(destination, spell), combos.comboRunes)
        if (cost == null || !takeAll(player, player.inv, cost)) {
            mesbox(RUNES_MISSING)
            return
        }
        PohPortalDestinations.set(player, key, destination)
        showPortal(room, hotspot)
        if (spell != null) {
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

    private fun ProtectedAccess.canDirect(
        destination: ConstructionPortalDestinationRow,
        spell: MagicSpell?,
    ): Boolean {
        val quest = destination.quest
        if (quest != null && !QuestRequirements.hasCompleted(player, quest)) {
            // UNVERIFIED: wording
            mes("You haven't completed the quest needed to teleport there.")
            return false
        }
        if (spell?.spellbook == Spellbook.Arceuus && !hasArceuusSpellbook()) {
            // UNVERIFIED: wording
            mes("You need to unlock the Arceuus spellbook to direct a portal there.")
            return false
        }
        if (spell != null && player.magicLvl < spell.levelReq) {
            // UNVERIFIED: wording
            mes("You need a Magic level of ${spell.levelReq} to direct a portal there.")
            return false
        }
        return true
    }

    // Tyss, who grants the unlock, is not in the game yet; the house altars switch without it.
    private fun ProtectedAccess.hasArceuusSpellbook(): Boolean =
        player.vars["varbit.arceuus_spellbook_unlocked"] != 0 ||
            player.vars["varbit.spellbook"] == Spellbook.Arceuus.varValue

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
                .firstOrNull { PohBuildingMode.getMarkerToHotspotIndex()[it.id] == hotspot }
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
        val landing =
            if (alternate) {
                destination.altCoords ?: return
            } else {
                PohPortalDestinations.landing(player, destination, respawnPoint)
            }
        teleport(landing)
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
        val varbit = destination.altDiary?.let(ServerCacheManager::getVarbit) ?: return true
        if (player.vars[varbit] != 0) return true
        // UNVERIFIED: wording
        mes("You haven't completed the achievement diary needed to use that destination.")
        return false
    }

    private fun ConstructionPortalDestinationRow.requireSpell(): MagicSpell? =
        spell?.let { obj ->
            checkNotNull(spells.getObjSpell(obj)) { "Portal destination '$name' has no spell." }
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
