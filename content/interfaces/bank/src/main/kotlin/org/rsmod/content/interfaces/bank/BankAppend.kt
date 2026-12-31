package org.rsmod.content.interfaces.bank

import dev.openrune.types.ItemServerType
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj
import org.rsmod.game.type.placeholder
import org.rsmod.game.type.uncert

private var Player.bankMainTabSize by intVarBit("varbit.bank_tab_main")

/**
 * Moves the obj in [fromSlot] of [from] into the player's bank without needing protected access
 * to the bank interface. Stacks onto an existing entry or placeholder, otherwise takes the next
 * free slot at the end of the main tab. The move is one transaction; on `false` nothing moved.
 */
fun Player.bankAppend(from: Inventory, fromSlot: Int, uncert: Boolean = false): Boolean {
    val obj = from[fromSlot] ?: return false
    val bank = invMap.getOrPut("inv.bank")
    val capacity = bankCapacity
    val type = getInvObj(obj)
    val slot = bankAppendSlot(bank, if (uncert) uncert(type) else type)
    if (slot == -1) return false
    val appendsToMain = bank[slot] == null

    val result =
        invTransaction(from, bank) {
            val fromInv = select(from)
            val bankInv = select(bank)
            transfer {
                this.from = fromInv
                this.into = bankInv
                this.fromSlot = fromSlot
                this.intoSlot = slot
                this.intoCapacity = capacity
                this.count = obj.count
                this.uncert = uncert
                this.strict = true
            }
        }
    if (!result.success) {
        return false
    }

    if (appendsToMain) {
        bankMainTabSize += 1
    }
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

private fun Player.bankAppendSlot(bank: Inventory, type: ItemServerType): Int {
    val placeholder = placeholder(type)
    val existing = bank.indexOfFirst { it?.id == type.id || it?.id == placeholder.id }
    if (existing != -1) return existing
    val mainFirst = BankTab.tabs.sumOf { vars[it.sizeVarBit] }
    val end = mainFirst + bankMainTabSize
    return if (end < bankCapacity && bank[end] == null) end else -1
}
