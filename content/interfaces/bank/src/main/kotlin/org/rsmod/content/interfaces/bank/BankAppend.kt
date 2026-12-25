package org.rsmod.content.interfaces.bank

import dev.openrune.types.ItemServerType
import org.rsmod.api.config.refs.params
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj
import org.rsmod.game.type.placeholder
import org.rsmod.game.type.uncert
import org.rsmod.objtx.Transaction

private var Player.bankMainTabSize by intVarBit("varbit.bank_tab_main")

/**
 * Moves the obj in [fromSlot] of [from] into the player's bank without needing protected access
 * to the bank interface. Stacks onto an existing entry or placeholder, otherwise takes the next
 * free slot at the end of the main tab. The move is one transaction; on `false` nothing moved.
 */
fun Player.bankAppend(from: Inventory, fromSlot: Int): Boolean {
    val obj = from[fromSlot] ?: return false
    return bankAppend(from, mapOf(fromSlot to obj.count))
}

/** Appends all requested slot quantities in one transaction, including notes and placeholders. */
fun Player.bankAppend(
    from: Inventory,
    quantities: Map<Int, Int>,
    beforeTransfer: Transaction<InvObj>.() -> Unit = {},
): Boolean {
    if (quantities.isEmpty()) return false
    val bank = invMap.getOrPut("inv.bank")
    val capacity = bankCapacity
    val destinations = mutableMapOf<Int, Int>()
    val slots = mutableMapOf<Int, Int>()
    var appended = 0
    for ((source, count) in quantities) {
        val obj = from[source] ?: return false
        if (count !in 1..obj.count) return false
        val type = uncert(getInvObj(obj))
        if (type.param(params.no_bank) != 0) return false
        slots[source] = destinations.getOrPut(type.id) {
            val slot = bankAppendSlot(bank, type, appended)
            if (slot == -1) return false
            if (bank[slot] == null) appended++
            slot
        }
    }

    val result =
        invTransaction(from, bank) {
            val fromInv = select(from)
            val bankInv = select(bank)
            beforeTransfer()
            for ((source, quantity) in quantities) {
                transfer {
                    this.from = fromInv
                    into = bankInv
                    fromSlot = source
                    intoSlot = slots.getValue(source)
                    intoCapacity = capacity
                    count = quantity
                    uncert = true
                    strict = true
                }
            }
        }
    if (!result.success) {
        return false
    }

    if (appended > 0) bankMainTabSize += appended
    return true
}

fun Player.bankAdd(type: ItemServerType, count: Int): Int {
    require(!type.isCert)
    val bank = invMap.getOrPut("inv.bank")
    val slot = bankAppendSlot(bank, type)
    if (slot == -1) return 0
    val appendsToMain = bank[slot] == null
    val added =
        invTransaction(bank) {
            val bankInv = select(bank)
            insert {
                into = bankInv
                obj = type.id
                this.count = count
                this.slot = slot
                capacity = bankCapacity
            }
        }.completed()
    if (added > 0 && appendsToMain) {
        bankMainTabSize += 1
    }
    return added
}

private fun Player.bankAppendSlot(bank: Inventory, type: ItemServerType, appended: Int = 0): Int {
    val placeholder = placeholder(type)
    val existing = bank.indexOfFirst { it?.id == type.id || it?.id == placeholder.id }
    if (existing != -1) return existing
    val mainFirst = BankTab.tabs.sumOf { vars[it.sizeVarBit] }
    val end = mainFirst + bankMainTabSize + appended
    return if (end < bankCapacity && bank[end] == null) end else -1
}
