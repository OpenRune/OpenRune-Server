package org.rsmod.content.skills.woodcutting.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.InvScope
import dev.openrune.types.ItemServerType
import org.rsmod.api.config.refs.params
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.back
import org.rsmod.api.player.events.PlayerSkillAttemptEvent
import org.rsmod.api.player.events.interact.HeldBanksideEvents
import org.rsmod.api.player.events.interact.HeldDropEvents
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.events.skilling.SkillingProductPrepareEvent
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpHeldSubOp
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpWorn2
import org.rsmod.api.script.onOpWorn3
import org.rsmod.api.script.onOpWorn4
import org.rsmod.api.script.onOpWornSubOp
import org.rsmod.content.interfaces.bank.BankEmptyContainers
import org.rsmod.content.interfaces.bank.bankAppend
import org.rsmod.content.skills.woodcutting.forestry.ForestryKit
import org.rsmod.content.skills.woodcutting.forestry.ForestryKit.BASKET_CLOSED
import org.rsmod.content.skills.woodcutting.forestry.ForestryKit.BASKET_OPEN
import org.rsmod.content.skills.woodcutting.forestry.ForestryKit.KIT
import org.rsmod.content.skills.woodcutting.forestry.openForestryKit
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.treeLogs
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.HeldOp
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.isAnyType
import org.rsmod.game.inv.isType
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class LogBasketScript : PluginScript() {
    override fun ScriptContext.startup() {
        for (basket in listOf(CLOSED, OPEN)) {
            onOpHeldU(basket, HARNESS) { assemble(it) }
            onOpHeldU(basket, KIT) { assemble(it) }
            onOpHeld1(basket) { fill(inv, it.slot, it.obj) }
            onOpHeld3(basket) { checkContents(inv, it.slot, it.obj) }
            onOpHeld4(basket) { toggle(inv, it.slot, it.obj) }
            onOpHeldSubOp(basket) {
                if (it.op == HeldOp.Op3 && it.subop == 0) empty(inv, it.slot, it.obj)
            }
            onOpWorn2(basket) { fill(worn, it.slot, it.obj) }
            onOpWorn3(basket) { checkContents(worn, it.slot, it.obj) }
            onOpWorn4(basket) { toggle(worn, it.slot, it.obj) }
            onOpWornSubOp(basket) {
                if (it.op == 3 && it.subop == 0) empty(worn, it.slot, it.obj)
            }
        }
        onOpHeldU(KIT, HARNESS) { assemble(it) }
        for (basket in listOf(BASKET_CLOSED, BASKET_OPEN)) {
            onOpHeld1(basket) { chooseFill(inv, it.slot, it.obj) }
            onOpHeld3(basket) { chooseView(inv, it.slot, it.obj) }
            onOpHeld4(basket) {
                if (inv[it.slot] != it.obj) return@onOpHeld4
                val open = it.obj.isType(BASKET_OPEN)
                if (choice2(if (open) "Close" else "Open", true, "Dismantle", false)) {
                    toggle(inv, it.slot, it.obj)
                } else {
                    dismantle(it.slot, it.obj)
                }
            }
            onOpHeldSubOp(basket) {
                when (it.op) {
                    HeldOp.Op1 -> fillChoice(inv, it.slot, it.obj, it.subop)
                    HeldOp.Op3 -> viewChoice(inv, it.slot, it.obj, it.subop)
                    HeldOp.Op4 -> when (it.subop) {
                        0 -> toggle(inv, it.slot, it.obj)
                        1 -> dismantle(it.slot, it.obj)
                    }
                    else -> Unit
                }
            }
            onOpWorn2(basket) { chooseFill(worn, it.slot, it.obj) }
            onOpWorn3(basket) { chooseView(worn, it.slot, it.obj) }
            onOpWorn4(basket) { toggle(worn, it.slot, it.obj) }
            onOpWornSubOp(basket) {
                when (it.op) {
                    2 -> fillChoice(worn, it.slot, it.obj, it.subop)
                    3 -> viewChoice(worn, it.slot, it.obj, it.subop)
                }
            }
        }
        for (basket in listOf(CLOSED, OPEN, BASKET_CLOSED, BASKET_OPEN)) {
            onOpHeld5(basket) { destroy(it) }
            onEvent<HeldBanksideEvents.Type>(basket.asRSCM(RSCMType.OBJ)) {
                if (player.inv[slot].isType(type)) player.bankLogs()
            }
        }

        onEvent<BankEmptyContainers> {
            if (player.back.isBasket() || player.inv.any { it.isBasket() }) {
                player.bankLogs()
            }
        }
        onEvent<PlayerSkillAttemptEvent> {
            if (stat != WOODCUTTING || !needsSpace || !player.inv.isFull()) return@onEvent
            val tree = subject ?: return@onEvent
            if (!player.collecting() || player.invMap[STORE]?.isFull() == true) return@onEvent
            val type = ServerCacheManager.getObject(tree.asRSCM(RSCMType.LOC)) ?: return@onEvent
            if (type.hasParam(params.skill_productitem) && type.treeLogs.isLog()) needsSpace = false
        }
        onEvent<SkillingProductPrepareEvent> {
            val source = product.source as? SkillingProductSource.Woodcutting ?: return@onEvent
            if (product.skill != WOODCUTTING || product.isBonus || product.cancelled) return@onEvent
            if (product.destination != null || product.byproducts.isNotEmpty()) return@onEvent
            if (!source.productType.isLog() || product.item != source.productType.internalName) {
                return@onEvent
            }
            if (!player.collecting()) return@onEvent
            val store = player.invMap.getOrPut(STORE)
            if (product.count in 1..store.freeSpace()) product.destination = store
        }
    }

    private fun Player.collecting(): Boolean =
        members && (back.isAnyType(OPEN, BASKET_OPEN) || inv.any { it.isAnyType(OPEN, BASKET_OPEN) })

    private fun InvObj?.isBasket(): Boolean = isAnyType(OPEN, CLOSED, BASKET_OPEN, BASKET_CLOSED)

    private fun ProtectedAccess.assemble(event: HeldUEvents.Type) {
        if (!inv[event.firstSlot].isType(event.first) || !inv[event.secondSlot].isType(event.second)) {
            return mes("You no longer have those items.")
        }
        val basketSlot = if (event.first.internalName == KIT) {
            inv.indexOfFirst { it.isAnyType(OPEN, CLOSED) }
        } else {
            event.firstSlot
        }
        val kitSlot = when {
            event.first.internalName == KIT -> event.firstSlot
            event.second.internalName == KIT -> event.secondSlot
            else -> inv.indexOfFirst { it.isType(KIT) }
        }
        val harnessSlot = if (event.second.internalName == HARNESS) {
            event.secondSlot
        } else {
            inv.indexOfFirst { it.isType(HARNESS) }
        }
        if (basketSlot < 0 || kitSlot < 0 || harnessSlot < 0) {
            return mes("You need a log basket, a forestry kit and a sturdy harness.")
        }
        val basket = inv.getValue(basketSlot)
        val combined = if (basket.isType(OPEN)) BASKET_OPEN else BASKET_CLOSED
        val result = player.invTransaction(inv) {
            val target = select(inv)
            delete(target, basket.id, 1, basketSlot)
            delete(target, KIT.asRSCM(), 1, kitSlot)
            delete(target, HARNESS.asRSCM(), 1, harnessSlot)
            add(target, combined.asRSCM(), 1, slot = basketSlot)
        }
        if (result.failure) return mes("You couldn't assemble the forestry basket.")
        mes("You attach your log basket to the forestry kit.")
    }

    private fun ProtectedAccess.dismantle(slot: Int, basket: InvObj) {
        if (inv[slot] != basket) return
        val separate = if (basket.isType(BASKET_OPEN)) OPEN else CLOSED
        val result = player.invTransaction(inv) {
            val target = select(inv)
            delete(target, basket.id, 1, slot)
            add(target, separate.asRSCM(), 1, slot = slot)
            add(target, KIT.asRSCM(), 1)
            add(target, HARNESS.asRSCM(), 1)
        }
        if (result.failure) return mes("You need two free inventory spaces to separate the basket.")
        mes("You separate the log basket, forestry kit and harness.")
    }

    private suspend fun ProtectedAccess.chooseFill(from: Inventory, slot: Int, basket: InvObj) {
        if (from[slot] != basket) return
        val choice = choice2("Forestry kit", 0, "Log basket", 1, "Fill which container?")
        fillChoice(from, slot, basket, choice)
    }

    private fun ProtectedAccess.fillChoice(from: Inventory, slot: Int, basket: InvObj, choice: Int) {
        if (from[slot] != basket) return
        when (choice) {
            0 -> ForestryKit.fill(player)
            1 -> fill(from, slot, basket)
        }
    }

    private suspend fun ProtectedAccess.chooseView(from: Inventory, slot: Int, basket: InvObj) {
        if (from[slot] != basket) return
        val kit = choice2("Forestry kit", true, "Log basket", false, "View which container?")
        if (from[slot] != basket) return
        if (kit) openForestryKit() else checkContents(from, slot, basket)
    }

    private fun ProtectedAccess.viewChoice(from: Inventory, slot: Int, basket: InvObj, choice: Int) {
        if (from[slot] != basket) return
        when (choice) {
            0 -> openForestryKit()
            1 -> empty(from, slot, basket)
        }
    }

    private fun ItemServerType.isLog(): Boolean =
        isCategoryType("category.log_basket_logs") && !isCert && !isPlaceholder && !isStackable

    private fun ProtectedAccess.toggle(from: Inventory, slot: Int, basket: InvObj) {
        if (from[slot] != basket) return
        val opening = basket.isAnyType(CLOSED, BASKET_CLOSED)
        val replacement = when {
            basket.isType(BASKET_OPEN) -> BASKET_CLOSED
            basket.isType(BASKET_CLOSED) -> BASKET_OPEN
            opening -> OPEN
            else -> CLOSED
        }
        val type = checkNotNull(ServerCacheManager.getItem(replacement.asRSCM(RSCMType.OBJ)))
        if (invReplaceSlot(from, slot, 1, type, basket.vars).success) {
            if (from === worn) rebuildAppearance()
            mes(if (opening) "You open the log basket." else "You close the log basket.")
        }
    }

    private fun ProtectedAccess.fill(from: Inventory, slot: Int, basket: InvObj) {
        if (from[slot] != basket) return
        val store = player.invMap.getOrPut(STORE)
        if (store.isFull()) return mes(FULL)
        val keep = inv.mapSlots { _, obj ->
            obj != null && (obj.count != 1 || !getInvObj(obj).isLog())
        }
        val moved = invMoveInv(inv, store, keepSlots = keep).completed()
        if (moved == 0) mes("You don't have any logs to put in the basket.")
        else if (store.isFull()) mes(FULL)
    }

    private suspend fun ProtectedAccess.checkContents(from: Inventory, slot: Int, basket: InvObj) {
        if (from[slot] != basket) return
        val store = player.invMap[STORE]
        if (store == null || store.isEmpty()) return mes(EMPTY)
        val counts = store.filterNotNull().groupingBy { getInvObj(it).name }.eachCount()
        for ((name, count) in counts) mes("$name: $count")
        if (choice2("Yes", true, "No", false, "Empty the log basket into your inventory?")) {
            empty(from, slot, basket)
        }
    }

    private fun ProtectedAccess.empty(from: Inventory, slot: Int, basket: InvObj) {
        if (from[slot] != basket) return
        val store = player.invMap[STORE]
        if (store == null || store.isEmpty()) return mes(EMPTY)
        invMoveInv(store, inv)
        if (store.isNotEmpty()) mes("You don't have enough inventory space to empty the basket.")
    }

    private fun Player.bankLogs() {
        val store = invMap[STORE]
        if (store == null || store.isEmpty()) return mes(EMPTY)
        for (slot in store.indices) {
            if (store[slot] != null) bankAppend(store, slot)
        }
        if (store.isNotEmpty()) mes("You don't have enough space in your bank account.")
    }

    private suspend fun ProtectedAccess.destroy(event: HeldObjEvents.Op5) {
        val slot = event.slot
        val basket = event.obj
        if (inv[slot] != basket) return
        val store = player.invMap[STORE]
        val contents = store?.filterNotNull().orEmpty()
        val another = player.hasOtherBasket(slot)
        val combined = ForestryKit.isKit(basket)
        val lastKit = combined && !ForestryKit.hasOtherKit(player, slot)
        val supplies = if (lastKit) player.invMap[ForestryKit.INVENTORY]?.filterNotNull() else null
        val text = when {
            combined -> "Any supplies or logs without another matching container will be lost."
            contents.isEmpty() -> "You may purchase another basket from the Friendly Forester."
            another -> "Your items will be transferred to your other basket."
            else -> "The log basket and its contents will be lost."
        }
        val name = event.type.internalName
        if (!confirmDestroy(name, 1, event.type.param(params.destroy_note_title), text)) return
        if (inv[slot] != basket || player.hasOtherBasket(slot) != another ||
            (combined && !ForestryKit.hasOtherKit(player, slot)) != lastKit ||
            (lastKit && player.invMap[ForestryKit.INVENTORY]?.filterNotNull() != supplies) ||
            player.invMap[STORE]?.filterNotNull().orEmpty() != contents
        ) {
            return mes("Your basket has changed. Please try again.")
        }
        if (!invDel(inv, name, slot = slot, ignoreVirtualStorage = true).success) return
        if (!another) store?.fillNulls()
        publish(HeldDropEvents.Destroy(player, slot, basket, name))
    }

    private fun Player.hasOtherBasket(exceptSlot: Int): Boolean =
        invMap.values.any { inventory ->
            inventory.type.scope == InvScope.Perm &&
                inventory.internalName != "inv.gravestone_layout" &&
                inventory.internalName != "inv.collection_transmit" &&
                inventory.indices.any { slot ->
                    (inventory !== inv || slot != exceptSlot) && inventory[slot].isBasket()
                }
        }

    private companion object {
        const val CLOSED = "obj.log_basket_closed"
        const val OPEN = "obj.log_basket_open"
        const val HARNESS = "obj.forestry_sturdy_harness"
        const val STORE = "inv.log_basket"
        const val WOODCUTTING = "stat.woodcutting"
        const val FULL = "Your log basket is full."
        const val EMPTY = "Your log basket is empty."
    }
}
