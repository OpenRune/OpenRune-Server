package org.rsmod.content.interfaces.bank

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit

var ProtectedAccess.slotLocksDisabled by boolVarBit("varbit.bank_side_slot_ignoreinvlocks")
var ProtectedAccess.slotLockOpVisible by boolVarBit("varbit.bank_side_slot_showop")
private var ProtectedAccess.slotLockBits by intVarBit("varbit.bank_side_slot_overview")

/** Whether the client currently shows `Lock-slot` in place of `Examine` on inventory items. */
val ProtectedAccess.slotLockOpReplacesExamine: Boolean
    get() = !slotLocksDisabled && slotLockOpVisible

fun ProtectedAccess.lockedInvSlots(): Set<Int> {
    if (slotLocksDisabled) {
        return emptySet()
    }
    val bits = slotLockBits
    return inv.indices.filterTo(hashSetOf()) { bits and (1 shl it) != 0 }
}

fun ProtectedAccess.toggleSlotLock(slot: Int) {
    if (slotLocksDisabled || slot !in inv.indices) {
        return
    }
    slotLockBits = slotLockBits xor (1 shl slot)
}
