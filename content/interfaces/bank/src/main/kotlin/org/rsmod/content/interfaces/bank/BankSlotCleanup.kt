package org.rsmod.content.interfaces.bank

import kotlin.math.min
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.content.interfaces.bank.util.BankSlots
import org.rsmod.content.interfaces.bank.util.leftShift

/** Closes the gaps left in every tab when something outside the bank interface empties slots. */
fun ProtectedAccess.bankCloseGaps() {
    for (tab in BankTab.entries.reversed()) {
        notifySlotUpdate(tab)
    }
}

internal fun ProtectedAccess.notifySlotUpdate(slot: Int) {
    val tab = BankTab.forSlot(this, slot)
    checkNotNull(tab) { "`slot` was not associated with a valid bank tab: $slot" }
    notifySlotUpdate(tab)
}

internal fun ProtectedAccess.notifySlotUpdate(tab: BankTab) {
    val trailingNullCount = trimGapsAndReturnTrailingGaps(tab)
    if (trailingNullCount == 0) {
        return
    }

    tab.decreaseSize(this, trailingNullCount)

    if (tab.isEmpty(this) && !tab.isMainTab) {
        compactEmptyTabs(tab.index)
    }
}

internal fun ProtectedAccess.trimGapsAndReturnTrailingGaps(slotRange: IntRange): Int {
    // Note: `shiftLeadingGapsToTail` directly modifies `bank` obj array.
    val result = BankSlots.shiftLeadingGapsToTail(bank, slotRange)

    val trailingNullCount = result.trailingGaps
    if (trailingNullCount == 0) {
        return 0
    }

    val shiftStartSlot = min(bank.size - 1, slotRange.last + 1)
    val shiftToSlot = min(bank.size - 1, slotRange.last + 1 - trailingNullCount)

    // Set a "max shift slot" to avoid unnecessary shifting of slots beyond the last occupied
    // slot in bank inventory.
    val maxShiftSlot = min(bank.size, bank.lastOccupiedSlot() + trailingNullCount)

    val shiftQuery =
        player.invTransaction(bank) {
            val bankInv = select(bank)
            leftShift {
                this.from = bankInv
                this.startSlot = shiftStartSlot
                this.toSlot = shiftToSlot
                this.maxSlot = maxShiftSlot
            }
        }

    check(shiftQuery.success) {
        "Could not shift bank inventory: " +
            "startSlot=$shiftStartSlot, toSlot=$shiftToSlot, err=${shiftQuery.err}"
    }

    return trailingNullCount
}

internal fun ProtectedAccess.trimGapsAndReturnTrailingGaps(tab: BankTab): Int {
    val slots = tab.slotRange(this)
    return trimGapsAndReturnTrailingGaps(slots)
}

internal fun ProtectedAccess.compactEmptyTabs(startTabIndex: Int) {
    for (index in startTabIndex until BankTab.tabs.size) {
        val curr = BankTab.tabs[index]
        val next = BankTab.tabs.getOrNull(index + 1)
        val nextSize = next?.occupiedSpace(this) ?: 0
        vars[curr.sizeVarBit] = nextSize
    }

    val selected = selectedTab
    if (selected.isMainTab || selected.index < startTabIndex) {
        return
    }
    selectedTab =
        if (selected.index == startTabIndex) BankTab.Main else BankTab.tabs[selected.index - 1]
}
