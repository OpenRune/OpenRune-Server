package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.hook.ItemTeleportCaster
import org.rsmod.api.player.hook.TeleportStyle
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.table.TeleportJewelleryDestinationsRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.construction.AmuletSpot
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.PohMountedAmulet
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class MountedAmuletActions
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val locRepo: LocRepository,
    private val caster: ItemTeleportCaster,
) : PluginScript() {

    override fun ScriptContext.startup() {
        for (amulet in PohMountedAmulet.entries) {
            for (loc in amulet.locs) {
                val id = PohLocResolver.requireLocId(loc, op = 2, action = "Teleport menu")
                onProtectedEvent<LocEvents.Op2>(id) {
                    chooseSpot(amulet)?.let { spot -> teleport(amulet, spot) }
                }
                onProtectedEvent<LocEvents.Op3>(id) { chooseLeftClick(amulet, it.loc) }
            }
            for (spot in amulet.spots) {
                val id = PohLocResolver.requireLocId(spot.loc, op = 1, action = "Teleport")
                onProtectedEvent<LocEvents.Op1>(id) { teleport(amulet, spot) }
            }
        }
    }

    private suspend fun ProtectedAccess.chooseLeftClick(
        amulet: PohMountedAmulet,
        loc: BoundLocInfo,
    ) {
        if (!pohInstance.isOwner(player)) {
            // UNVERIFIED: wording for guests
            mes("Only the house owner can do that.")
            return
        }
        val spot = chooseSpot(amulet) ?: return
        amulet.setLeftClick(player, spot)
        locRepo.change(loc, spot.loc, Int.MAX_VALUE)
    }

    private suspend fun ProtectedAccess.chooseSpot(amulet: PohMountedAmulet): AmuletSpot? {
        val labels =
            amulet.spots.map {
                val label = it.destination.label
                if (isUnlocked(it.destination)) label else "<str>$label</str>"
            }
        // UNVERIFIED: menu title
        val picked = menu("Select a destination", hotkeys = true, choices = labels + "Cancel")
        ifClose()
        return amulet.spots.getOrNull(picked)
    }

    private suspend fun ProtectedAccess.teleport(amulet: PohMountedAmulet, spot: AmuletSpot) {
        if (!isUnlocked(spot.destination)) {
            mesbox("You have not yet unlocked that destination.")
            return
        }
        val style =
            when (amulet) {
                PohMountedAmulet.XericsTalisman -> TeleportStyle.Xeric
                PohMountedAmulet.DigsitePendant -> TeleportStyle.Standard
            }
        with(caster) { cast(TeleportType.Standard, spot.destination.coords, style) }
    }

    private fun ProtectedAccess.isUnlocked(destination: TeleportJewelleryDestinationsRow): Boolean {
        val quest = destination.quest
        if (quest != null && !QuestRequirements.hasCompleted(player, quest)) return false
        val varbit = destination.unlockVarbit?.let(ServerCacheManager::getVarbit) ?: return true
        return player.vars[varbit] != 0
    }
}
