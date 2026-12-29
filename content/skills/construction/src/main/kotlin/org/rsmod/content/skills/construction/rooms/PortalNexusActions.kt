package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.hook.ItemTeleportCaster
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseMagicLvl
import org.rsmod.api.player.stopInvTransmit
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onIfModalDrag
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.skills.construction.NexusLayout
import org.rsmod.content.skills.construction.NexusTeleport
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.PohNexus
import org.rsmod.content.skills.construction.PohNexusTeleports
import org.rsmod.content.skills.construction.servants.ObjCount
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PortalNexusActions
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val playerList: PlayerList,
    private val routes: PortalRoutes,
    private val caster: ItemTeleportCaster,
) : PluginScript() {

    override fun ScriptContext.startup() {
        for ((nexus, tier) in NEXUS_TIERS) {
            val id = PohLocResolver.requireLocId(nexus, op = 3, action = "Configuration")
            onProtectedEvent<LocEvents.Op1>(id) { teleportByLeftClick(tier) }
            onProtectedEvent<LocEvents.Op2>(id) { openTeleportMenu(tier) }
            onProtectedEvent<LocEvents.Op3>(id) { configure(tier) }
        }
        for (target in SLOT_AREA) {
            onIfModalDrag(AVAILABLE, target) { addTeleport(it.selectedSlot) }
        }
        for (target in LIST_AREA) {
            onIfModalDrag(SLOTTED, target) { removeTeleport(it.selectedSlot) }
        }
        onIfModalDrag(SLOTTED, SLOTTED) { swapTeleports(it.selectedSlot, it.targetSlot) }
        onIfModalDrag(SLOTTED, "component.telenexus:click_layer") { setLeftClick(it.selectedSlot) }
        onIfModalButton("component.telenexus:click_text") { clearLeftClick() }
        onIfModalButton(LEFT_CLICK_VARIANTS) { chooseLeftClickVariant(it.comsub) }
        onIfModalButton("component.telenexus:telenexus_donebutton") { saveUnlessChargeable() }
        onIfModalButton("component.telenexus:telenexus_confirm") { payAndSave() }
        onIfClose("interface.telenexus") { player.stopInvTransmit(player.nexusCost) }
        onIfClose("interface.telenexus_teleport") { ClientScripts.chatDefaultRestoreInput(player) }
    }

    private fun ProtectedAccess.configure(tier: Int) {
        if (!pohInstance.isOwner(player)) {
            // UNVERIFIED: wording for guests
            mes("Only the house owner can do that.")
            return
        }
        PohNexus.showTier(player, tier)
        PohNexus.show(player, PohNexus.saved(player))
        showCost()
        ifOpenMainModal("interface.telenexus")
        ifSetEvents(AVAILABLE, LISTED_TELEPORTS, IfEvent.Depth5, IfEvent.DragTarget)
        ifSetEvents(SLOTTED, LISTED_TELEPORTS, IfEvent.Depth5, IfEvent.DragTarget)
        ifSetEvents(LEFT_CLICK_VARIANTS, 0..3, IfEvent.Op1)
        ifSetEvents(COST_ITEMS, player.nexusCost.indices, IfEvent.Op10)
        interfaceInvInit(
            player.nexusCost,
            COST_ITEMS,
            objRowCount = COST_ITEMS_PER_ROW,
            objColCount = COST_ROWS,
        )
    }

    private fun ProtectedAccess.addTeleport(row: Int?) {
        val teleport = row?.let(PohNexusTeleports::listedAt) ?: return refuse()
        val missing =
            routes.missingRequirement(player, teleport.destination, player.baseMagicLvl)
        if (missing != null) return refuse(missing)
        val capacity = PohNexus.shownCapacity(player)
        val changed = PohNexus.shown(player).add(teleport.id, capacity) ?: return refuse()
        if (!nexusCostOf(player, changed).all { held(player.inv, it.obj) >= it.count }) {
            return refuse(ITEMS_MISSING)
        }
        change(changed)
    }

    private fun ProtectedAccess.removeTeleport(slot: Int?) {
        val teleport = teleportIn(slot) ?: return refuse()
        change(PohNexus.shown(player).remove(teleport))
    }

    private fun ProtectedAccess.swapTeleports(slot: Int?, other: Int?) {
        if (slot == null || other == null) return refuse()
        change(PohNexus.shown(player).swap(slot - 1, other - 1) ?: return refuse())
    }

    private fun ProtectedAccess.setLeftClick(slot: Int?) {
        val teleport = teleportIn(slot) ?: return refuse()
        change(PohNexus.shown(player).copy(leftClick = teleport))
    }

    private fun ProtectedAccess.clearLeftClick() {
        change(PohNexus.shown(player).copy(leftClick = 0))
    }

    private fun ProtectedAccess.chooseLeftClickVariant(option: Int) {
        val shown = PohNexus.shown(player)
        val teleport = PohNexusTeleports[PohNexus.baseId(shown.leftClick)] ?: return refuse()
        if (option !in ALTERNATE_OPTIONS) {
            change(shown.copy(leftClick = teleport.id))
            return
        }
        if (teleport.destination.altCoords == null) return refuse()
        if (!routes.hasDiary(player, teleport.destination)) {
            return refuse(PortalRoutes.DIARY_MISSING)
        }
        change(shown.copy(leftClick = PohNexus.alternateId(teleport.id)))
    }

    private fun ProtectedAccess.teleportIn(slot: Int?): Int? =
        slot?.let { PohNexus.shown(player).slots.getOrNull(it - 1) }?.takeIf { it != 0 }

    private fun ProtectedAccess.change(layout: NexusLayout) {
        PohNexus.show(player, layout)
        showCost()
    }

    private fun ProtectedAccess.refuse(reason: String? = null) {
        reason?.let(::mes)
        PohNexus.resync(player)
    }

    /** The client asks for confirmation by itself when teleports came or went, so this waits. */
    private fun ProtectedAccess.saveUnlessChargeable() {
        val shown = PohNexus.shown(player)
        if (shown.teleports.toSet() != PohNexus.saved(player).teleports.toSet()) return
        PohNexus.save(player, shown)
        ifClose()
    }

    private fun ProtectedAccess.payAndSave() {
        val shown = PohNexus.shown(player)
        for (id in shown.addedTo(PohNexus.saved(player))) {
            val destination = checkNotNull(PohNexusTeleports[id]).destination
            val missing = routes.missingRequirement(player, destination, player.baseMagicLvl)
            if (missing != null) {
                mes(missing)
                return
            }
        }
        if (!buyShownTeleports(player, player.inv)) {
            mes(ITEMS_MISSING)
            return
        }
        ifClose()
    }

    /** The client reads this inventory to tell which further teleports are still affordable. */
    private fun ProtectedAccess.showCost() {
        val shown = player.nexusCost
        val cost = nexusCostOf(player, PohNexus.shown(player))
        for (slot in shown.indices) {
            shown[slot] = cost.getOrNull(slot)?.let { InvObj(it.type, it.count) }
        }
        invTransmit(shown)
    }

    private suspend fun ProtectedAccess.teleportByLeftClick(tier: Int) {
        val leftClick = houseLayout()?.leftClick ?: return
        val teleport = PohNexusTeleports[PohNexus.baseId(leftClick)]
        if (teleport == null) {
            openTeleportMenu(tier)
        } else {
            travel(teleport, PohNexus.isAlternate(leftClick))
        }
    }

    private suspend fun ProtectedAccess.openTeleportMenu(tier: Int) {
        val layout = houseLayout() ?: return
        val teleports = layout.teleports.mapNotNull(PohNexusTeleports::get)
        if (teleports.isEmpty()) {
            // UNVERIFIED: wording
            mes("The portal nexus has no teleports yet.")
            return
        }
        val alternates = teleports.filter { it.destination.altCoords != null }
        PohNexus.showTier(player, tier)
        PohNexus.show(player, layout)
        ifOpenMainModal("interface.telenexus_teleport")
        for (list in MAIN_LISTS) ifSetEvents(list, teleports.indices, IfEvent.PauseButton)
        for (list in ALTERNATE_LISTS) ifSetEvents(list, alternates.indices, IfEvent.PauseButton)
        // TODO(content): [system:scrying] The menu can also show a destination without going there.

        val picked = pauseButton()
        ifClose()
        when (picked.component) {
            in MAIN_LISTS -> teleports.getOrNull(picked.subcomponent)?.let { travel(it, false) }
            in ALTERNATE_LISTS ->
                alternates.getOrNull(picked.subcomponent)?.let { travel(it, true) }
        }
    }

    private suspend fun ProtectedAccess.travel(teleport: NexusTeleport, alternate: Boolean) {
        if (alternate && !routes.hasDiary(player, teleport.destination)) {
            mes(PortalRoutes.DIARY_MISSING)
            return
        }
        val landing = routes.landing(player, teleport.destination, alternate)
        with(caster) { cast(TeleportType.Standard, landing) }
    }

    private fun ProtectedAccess.houseLayout(): NexusLayout? =
        pohInstance.sessionOf(player)?.let { playerList[it.ownerSlot] }?.let(PohNexus::saved)

    private val ObjCount.type: ItemServerType
        get() = checkNotNull(ServerCacheManager.getItem(obj))

    private val Player.nexusCost: Inventory
        get() = invMap.getOrPut("inv.telenexus_cost")

    private companion object {
        const val AVAILABLE = "component.telenexus:non_slotted_list"
        const val SLOTTED = "component.telenexus:slotted_list"
        const val LEFT_CLICK_VARIANTS = "component.telenexus:radio_button_options"
        const val COST_ITEMS = "component.telenexus:confirm_details"
        const val COST_ITEMS_PER_ROW = 7
        const val COST_ROWS = 4

        // UNVERIFIED: wording
        const val ITEMS_MISSING = "You don't have everything needed to add that teleport."

        val SLOT_AREA =
            listOf("component.telenexus:list2", "component.telenexus:scrolling2", SLOTTED)
        val LIST_AREA =
            listOf("component.telenexus:list1", "component.telenexus:scrolling1", AVAILABLE)

        val LISTED_TELEPORTS = 1..41
        val ALTERNATE_OPTIONS = setOf(1, 3)

        val MAIN_LISTS =
            listOf(
                "component.telenexus_teleport:key_listeners",
                "component.telenexus_teleport:rows1",
            )
        val ALTERNATE_LISTS =
            listOf(
                "component.telenexus_teleport:extra_key_listeners",
                "component.telenexus_teleport:rows2",
            )

        val NEXUS_TIERS =
            listOf(
                "loc.poh_nexus_portal_1" to 1,
                "loc.poh_nexus_portal_2" to 2,
                "loc.poh_nexus_portal_3" to 3,
                "loc.poh_nexus_portal_league_5" to 3,
            )
    }
}
