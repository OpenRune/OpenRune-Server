package org.rsmod.content.skills.woodcutting.forestry

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.interf.IfButtonOp
import org.rsmod.api.config.refs.params
import org.rsmod.api.invtx.invTransfer
import org.rsmod.api.player.back
import org.rsmod.api.player.events.interact.HeldBanksideEvents
import org.rsmod.api.player.events.interact.HeldDropEvents
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.events.skilling.SkillingProductPrepareEvent
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.output.objExamine
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.startInvTransmit
import org.rsmod.api.player.stopInvTransmit
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onIfModalDrag
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpWorn2
import org.rsmod.api.script.onOpWorn3
import org.rsmod.content.skills.woodcutting.forestry.ForestryKit.BASKET_CLOSED
import org.rsmod.content.skills.woodcutting.forestry.ForestryKit.BASKET_OPEN
import org.rsmod.content.skills.woodcutting.forestry.ForestryKit.INVENTORY
import org.rsmod.content.skills.woodcutting.forestry.ForestryKit.ITEMS
import org.rsmod.content.skills.woodcutting.forestry.ForestryKit.KIT
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private const val MAIN = "interface.forestry_kit_main"
private const val SIDE = "interface.forestry_kit_side"
private const val LIST = "component.forestry_kit_main:list"
private const val BAG = "component.forestry_kit_side:items"
private const val SELECTED = "varbit.forestry_kit_selected_item"
private const val QUANTITY = "varbit.forestry_kit_selectedquantity"
private const val CHILDREN_PER_ITEM = 12

fun ProtectedAccess.openForestryKit() {
    if (!ForestryKit.hasAccess(player)) return
    vars[SELECTED] = 0
    ifOpenMainSidePair(MAIN, SIDE)
    player.startInvTransmit(player.invMap.getOrPut(INVENTORY))
    // Only the first child of each 12-component panel owns the list operations.
    for (index in ITEMS.keys) {
        val child = (index - 1) * CHILDREN_PER_ITEM
        ifSetEvents(
            LIST, child..child, IfEvent.Op1, IfEvent.Op2, IfEvent.Op3,
            IfEvent.Op4, IfEvent.Op5, IfEvent.Op6, IfEvent.Op10,
        )
    }
    ifSetEvents(
        BAG, inv.indices, IfEvent.Op1, IfEvent.Op2, IfEvent.Op3, IfEvent.Op4,
        IfEvent.Op5, IfEvent.Op10, IfEvent.Depth1, IfEvent.DragTarget,
    )
}

class ForestryKitScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(KIT) {
            if (it.inventory === inv && inv[it.slot] === it.obj) openForestryKit()
        }
        onOpHeld3(KIT) {
            if (it.inventory === inv && inv[it.slot] === it.obj) ForestryKit.fill(player)
        }
        onOpHeld5(KIT) { destroyKit(it) }
        onOpWorn2(KIT) { if (player.back === it.obj) openForestryKit() }
        onOpWorn3(KIT) { if (player.back === it.obj) ForestryKit.fill(player) }
        for (container in listOf(KIT, BASKET_CLOSED, BASKET_OPEN)) {
            for (item in ITEMS.values) {
                onOpHeldU(container, item) {
                    val source = inv[it.secondSlot] ?: return@onOpHeldU
                    if (!inv[it.firstSlot].isType(container) || !source.isType(item)) return@onOpHeldU
                    val kit = player.invMap.getOrPut(INVENTORY)
                    val result = player.invTransfer(inv, it.secondSlot, source.count, kit)
                    if (result.failure) mes(ForestryKit.noSpace(deposit = true))
                }
            }
        }
        onEvent<HeldDropEvents.Destroy> {
            if (type != KIT && ForestryKit.isKit(obj) && !ForestryKit.hasOtherKit(player)) {
                player.invMap[INVENTORY]?.fillNulls()
            }
        }
        onEvent<HeldBanksideEvents.Type>(KIT.asRSCM()) {
            if (player.ui.containsModal("interface.bankmain") && player.inv[slot].isType(KIT)) {
                ForestryKit.empty(player)
            }
        }
        onEvent<SkillingProductPrepareEvent> {
            if (product.source is SkillingProductSource.Woodcutting &&
                product.skill == "stat.woodcutting" && !product.cancelled &&
                product.destination == null && product.byproducts.isEmpty()
            ) {
                product.destination = ForestryKit.leafDestination(player, product.item)
            }
        }

        onIfClose(MAIN) { player.invMap[INVENTORY]?.let(player::stopInvTransmit) }
        onIfModalButton(LIST) { if (canUseKit()) listOp(it) }
        onIfModalButton(BAG) { if (canUseKit()) inventoryOp(it) }
        onIfModalDrag(BAG) {
            val from = it.selectedSlot ?: return@onIfModalDrag
            val into = it.targetSlot ?: return@onIfModalDrag
            if (canUseKit() && from != into && into in inv.indices &&
                it.selectedObj != null && inv[from]?.id == it.selectedObj &&
                inv[into]?.id == it.targetObj
            ) {
                invMoveToSlot(inv, inv, from, into)
            }
        }
        button("component.forestry_kit_main:fill") { ForestryKit.fill(player) }
        button("component.forestry_kit_main:empty") { ForestryKit.empty(player) }
        button("component.forestry_kit_main:1") { withdraw(vars[SELECTED], Quantity.One) }
        button("component.forestry_kit_main:5") { withdraw(vars[SELECTED], Quantity.Five) }
        button("component.forestry_kit_main:x") { withdraw(vars[SELECTED], Quantity.X) }
        button("component.forestry_kit_main:all") { withdraw(vars[SELECTED], Quantity.All) }
    }

    private suspend fun ProtectedAccess.destroyKit(event: HeldObjEvents.Op5) {
        if (event.inventory !== inv || inv[event.slot] !== event.obj) return
        val keepContents = ForestryKit.hasOtherKit(player, event.slot)
        val contents = player.invMap[INVENTORY]?.filterNotNull()
        val header = event.type.param(params.destroy_note_title)
        val text = when {
            contents.isNullOrEmpty() -> "You can get another kit from the Friendly Forester."
            keepContents -> "Your other Forestry kit will keep these items."
            else -> event.type.param(params.destroy_note_desc)
        }
        if (!confirmDestroy(KIT, 1, header, text)) return
        if (contents != player.invMap[INVENTORY]?.filterNotNull() ||
            !ForestryKit.destroy(player, event.slot, event.obj, keepContents)
        ) {
            mes("Your Forestry kit has changed. Please try again.")
            return
        }
        publish(HeldDropEvents.Destroy(player, event.slot, event.obj, KIT))
    }

    private fun ScriptContext.button(component: String, action: suspend ProtectedAccess.() -> Unit) {
        onIfModalButton(component) {
            if (it.op == IfButtonOp.Op1 && it.comsub == -1 && canUseKit()) action()
        }
    }

    private fun ProtectedAccess.canUseKit(): Boolean =
        player.ui.containsModal(MAIN) && player.ui.containsModal(SIDE) && ForestryKit.hasAccess(player)

    private suspend fun ProtectedAccess.listOp(event: IfModalButton) {
        if (event.comsub < 0 || event.comsub % CHILDREN_PER_ITEM != 0) return
        val index = event.comsub / CHILDREN_PER_ITEM + 1
        val item = ITEMS[index] ?: return
        val clicked = event.obj
        if (clicked != null && clicked.id != item.id) return
        when (event.op) {
            IfButtonOp.Op1 -> vars[SELECTED] = if (vars[SELECTED] == index) 0 else index
            IfButtonOp.Op10 -> player.objExamine(item, 1, 0)
            else -> withdraw(index, quantity(event.op.ordinal) ?: return)
        }
    }

    private suspend fun ProtectedAccess.withdraw(index: Int, quantity: Quantity) {
        val item = ITEMS[index] ?: return
        val kit = player.invMap[INVENTORY] ?: return
        val slot = kit.indexOfFirst { it.isType(item) }
        move(slot, item, quantity, deposit = false)
    }

    private suspend fun ProtectedAccess.inventoryOp(event: IfModalButton) {
        val item = event.obj ?: return
        val obj = inv[event.comsub] ?: return
        if (!obj.isType(item)) return
        if (event.op == IfButtonOp.Op10) {
            objExamine(inv, event.comsub)
            return
        }
        if (!ForestryKit.accepts(obj)) {
            mes("You can't store that in your Forestry kit.")
            return
        }
        move(event.comsub, item, quantity(event.op.ordinal + 1) ?: return, deposit = true)
    }

    private suspend fun ProtectedAccess.move(
        slot: Int,
        item: ItemServerType,
        quantity: Quantity,
        deposit: Boolean,
    ) {
        val kit = player.invMap[INVENTORY] ?: return
        val from = if (deposit) inv else kit
        val into = if (deposit) kit else inv
        val source = from[slot] ?: return
        if (!source.isType(item)) return
        val requested = when (quantity) {
            Quantity.One -> 1
            Quantity.Five -> 5
            Quantity.All -> source.count
            Quantity.X -> countDialog()
        }
        if (requested <= 0 || !canUseKit() || from[slot] !== source ||
            player.invMap[INVENTORY] !== kit
        ) return
        val result = player.invTransfer(from, slot, minOf(requested, source.count), into)
        if (result.failure) mes(ForestryKit.noSpace(deposit))
    }

    private fun ProtectedAccess.quantity(op: Int): Quantity? =
        when (op) {
            1 -> when (vars[QUANTITY]) {
                1 -> Quantity.Five
                2 -> Quantity.All
                3 -> Quantity.X
                else -> Quantity.One
            }
            2 -> Quantity.One
            3 -> Quantity.Five
            4 -> Quantity.X
            5 -> Quantity.All
            else -> null
        }

    private enum class Quantity { One, Five, X, All }
}
