package org.rsmod.content.areas.wilderness

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.area.checker.isInWilderness
import org.rsmod.api.player.ironman.isAnyIronman
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.startInvTransmit
import org.rsmod.api.player.stopInvTransmit
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.player.vars.resyncVar
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpObj3
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType
import org.rsmod.game.type.getInvObj
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private const val CHEST = "interface.wildy_loot_chest"
private const val VALUE_UPDATE = "clientscript.wildy_loot_value_update"
private var Player.pendingDestroyTab by intVarp("varp.if1")

internal fun LootKeys.transmitLootTab(player: Player, tab: LootTab) {
    if (!player.ui.containsModal(CHEST)) return
    if (player.pendingDestroyTab == tab.index) player.pendingDestroyTab = -1
    val contents = player.invMap.getValue(tab.inventory)
    player.startInvTransmit(contents)
    player.showLootValue(tab, value(contents))
}

private fun Player.showLootValue(tab: LootTab, value: Long) {
    val label = when {
        value >= 1_000_000 -> "${value / 1_000_000}M"
        value >= 1_000 -> "${value / 1_000}K"
        value > 0 -> value.toString()
        else -> ""
    }
    runClientScript(VALUE_UPDATE.asRSCM(RSCMType.CLIENTSCRIPT), tab.index, label)
    if (tab.index != lootTab) return
    runClientScript(
        "clientscript.[clientscript,stoneborder]".asRSCM(RSCMType.CLIENTSCRIPT),
        "component.wildy_loot_chest:frame".asRSCM(RSCMType.COMPONENT),
        "Loot keys (${"%,d".format(value)} gp)",
        0,
    )
}

class LootChestScript @Inject internal constructor(
    private val keys: LootKeys,
    private val drops: LootKeyDrops,
    private val areas: AreaChecker,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (tab in LOOT_TABS) {
            onOpObj3(tab.key) { drops.take(player, it.obj) }
            onOpHeld2(tab.key) { mes("This loot key is worth ${player.displayValue(tab)} gp.") }
            onOpHeld5(tab.key) { destroyKey(tab, it.slot) }
        }
        for (chest in CHESTS) {
            onOpLoc1(chest) { openChest(it.loc.coords) }
            for (tab in LOOT_TABS) {
                onOpLocU(chest, tab.key) {
                    if (inv[it.invSlot].isType(tab.key)) openChest(it.loc.coords, tab)
                }
            }
        }
        onIfClose(CHEST) {
            player.pendingDestroyTab = -1
            player.chestHasLoot = false
            for (tab in LOOT_TABS) {
                player.invMap[tab.inventory]?.let { player.stopInvTransmit(it) }
            }
        }
        onIfModalButton(TABS) { switchTab(it.comsub) }
        onIfModalButton(ITEMS) { itemAction(it) }
        onIfModalButton(ITEM) { player.lootNotes = false }
        onIfModalButton(NOTE) { player.lootNotes = true }
        onIfModalButton(INVENTORY) { withdraw(bank = false) }
        onIfModalButton(BANK) { withdraw(bank = true) }
        onIfModalButton(DESTROY) { player.pendingDestroyTab = player.lootTab }
        onIfModalButton(DESTROY_CANCEL) { player.pendingDestroyTab = -1 }
        onIfModalButton(DESTROY_CONFIRM) {
            val confirmed = player.pendingDestroyTab == player.lootTab
            player.pendingDestroyTab = -1
            if (confirmed && keys.destroyLoot(player)) refresh()
        }
    }

    private fun Player.displayValue(tab: LootTab): String {
        val contents = invMap[tab.inventory] ?: return "0"
        return "%,d".format(keys.value(contents))
    }

    private suspend fun ProtectedAccess.destroyKey(tab: LootTab, slot: Int) {
        val key = inv[slot]
        if (!key.isType(tab.key)) return
        val contents = tab.contents(player)
        if (contents == null) {
            mes("This key has no loot.")
            return
        }
        val dangerous = player.coords.isInWilderness(areas)
        if (dangerous && keys.value(contents) > LootKeys.DESTROY_LIMIT) {
            mes("The loot is worth too much for you to destroy it here. Go somewhere safe first.")
            return
        }
        val warning = "This will also destroy ${player.displayValue(tab)} gp worth of loot."
        if (!confirmDestroy(tab.key.internalName, 1, "Destroy this loot key?", warning)) return
        if (dangerous) delay(1)
        if (inv[slot] !== key || !keys.destroyKey(player, tab, slot, player.coords.isInWilderness(areas))) {
            mes("You can no longer destroy that loot key.")
        }
    }

    private suspend fun ProtectedAccess.openChest(coords: CoordGrid, requested: LootTab? = null) {
        val held = LOOT_TABS.filter { it.contents(player) != null }
        if (held.isEmpty()) {
            if (areas.inArea("area.ferox_enclave", coords)) {
                startDialogue {
                    val hint = if (player.keysUnlocked) "" else " Talk to me to unlock them."
                    chatNpcSpecific("Skully", SKULLY, neutral, "You haven't got any loot keys.$hint")
                }
            } else {
                mes(
                    "You do not currently have any Wilderness Loot Keys. " +
                        "For more information, speak to Skully in the Ferox Enclave.",
                )
            }
            return
        }
        val selected = requested ?: held.firstOrNull { it.index == player.lootTab } ?: held.first()
        if (!keys.open(player, selected)) {
            mes("You no longer have that loot key or its contents.")
            return
        }
        ifOpenMainModal(CHEST)
        player.pendingDestroyTab = -1
        player.chestHasLoot = true
        for (tab in held) keys.transmitLootTab(player, tab)
        ifSetEvents(TABS, LOOT_TABS.indices, IfEvent.Op1)
        val slots = 0 until LOOT_TABS.size * TAB_SIZE
        if (player.isAnyIronman) {
            ifSetEvents(ITEMS, slots, IfEvent.Op10)
            ifSetHide("component.wildy_loot_chest:withdraw_as", true)
            ifSetHide(ITEM, true)
            ifSetHide(NOTE, true)
            ifSetHide("component.wildy_loot_chest:withdrawinv_layer", true)
            ifSetHide("component.wildy_loot_chest:withdrawbank_layer", true)
        } else {
            ifSetEvents(
                ITEMS, slots,
                IfEvent.Op1, IfEvent.Op2, IfEvent.Op3, IfEvent.Op4, IfEvent.Op5,
                IfEvent.Op6, IfEvent.Op7, IfEvent.Op8, IfEvent.Op9, IfEvent.Op10,
            )
        }
        for (button in listOf(ITEM, NOTE, INVENTORY, BANK, DESTROY, DESTROY_CONFIRM, DESTROY_CANCEL)) {
            ifSetEvents(button, -1..-1, IfEvent.Op1)
        }
    }

    private fun ProtectedAccess.switchTab(index: Int) {
        player.pendingDestroyTab = -1
        val tab = LOOT_TABS.getOrNull(index)
        if (tab == null || !keys.open(player, tab)) {
            player.resyncVar("varp.deadman_loot")
        } else {
            refresh()
        }
    }

    private fun ProtectedAccess.refresh() {
        val tab = LOOT_TABS[player.lootTab]
        val contents = tab.contents(player)
        if (contents == null && LOOT_TABS.none { it.contents(player) != null }) {
            ifClose()
            return
        }
        player.showLootValue(tab, contents?.let(keys::value) ?: 0L)
    }

    private suspend fun ProtectedAccess.itemAction(button: IfModalButton) {
        if (player.pendingDestroyTab != -1) return
        val tab = LOOT_TABS[player.lootTab]
        val slot = button.comsub - tab.index * TAB_SIZE
        val contents = tab.contents(player) ?: return
        val item = contents[slot] ?: return
        if (button.obj?.id != item.id) return
        if (button.op == IfButtonOp.Op10) {
            mes(getInvObj(item).examine)
            return
        }
        if (player.isAnyIronman) {
            mes("You can only preview the loot or destroy the key.")
            return
        }
        val count = when (button.op) {
            IfButtonOp.Op1 -> 1
            IfButtonOp.Op2 -> 5
            IfButtonOp.Op3 -> 10
            IfButtonOp.Op4, IfButtonOp.Op6, IfButtonOp.Op8 -> countDialog()
            IfButtonOp.Op5, IfButtonOp.Op7, IfButtonOp.Op9 -> item.count
            else -> return
        }
        if (count <= 0 || tab.index != player.lootTab || contents[slot] !== item) return
        when (button.op) {
            IfButtonOp.Op6, IfButtonOp.Op7 -> withdraw(true, slot, count)
            IfButtonOp.Op8, IfButtonOp.Op9 -> {
                val amount = minOf(count, item.count)
                if (!choice2("Destroy $amount x ${getInvObj(item).name}.", true, "Cancel.", false)) return
                if (tab.index != player.lootTab || contents[slot] !== item) return
                if (keys.destroyLoot(player, slot, amount)) refresh()
            }
            else -> withdraw(false, slot, count)
        }
    }

    private fun ProtectedAccess.withdraw(bank: Boolean, slot: Int? = null, count: Int = Int.MAX_VALUE) {
        if (player.pendingDestroyTab != -1) return
        if (player.isAnyIronman) {
            mes("Iron players cannot claim another player's loot.")
        } else if (!keys.withdraw(player, bank, slot, count)) {
            when {
                bank -> mes("You can't bank all of those items.")
                player.lootNotes -> mes("You can't take all of those as notes. Check your space or try items.")
                else -> mes("You don't have enough inventory space.")
            }
        } else {
            refresh()
        }
    }

    private companion object {
        val CHESTS = listOf(
            "loc.wildy_hub_loot_chest_multi", "loc.wildy_hub_loot_chest_multi_shifted",
            "loc.wildy_hub_loot_chest_multi_small",
            "loc.wildy_hub_loot_chest_closed", "loc.wildy_hub_loot_chest_open",
            "loc.wildy_hub_loot_chest_closed_shifted", "loc.wildy_hub_loot_chest_open_shifted",
            "loc.wildy_hub_loot_chest_closed_small", "loc.wildy_hub_loot_chest_open_small",
        )
        const val TABS = "component.wildy_loot_chest:tabs"
        const val ITEMS = "component.wildy_loot_chest:items"
        const val ITEM = "component.wildy_loot_chest:withdrawitem"
        const val NOTE = "component.wildy_loot_chest:withdrawnote"
        const val INVENTORY = "component.wildy_loot_chest:withdrawinv"
        const val BANK = "component.wildy_loot_chest:withdrawbank"
        const val DESTROY = "component.wildy_loot_chest:destroy"
        const val DESTROY_CONFIRM = "component.wildy_loot_chest:destroy_confirm"
        const val DESTROY_CANCEL = "component.wildy_loot_chest:destroy_cancel"
    }
}
