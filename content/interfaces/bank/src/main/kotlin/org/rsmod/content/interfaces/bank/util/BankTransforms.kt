package org.rsmod.content.interfaces.bank.util

import dev.openrune.types.ItemServerType
import org.rsmod.api.invtx.setAll
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.content.interfaces.bank.BankTab
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

object BankTransforms {
    fun transform(player: Player, bank: Inventory, slot: Int, result: ItemServerType): Boolean {
        val source = bank[slot] ?: return false
        if (source.id == result.id) return false
        val target =
            bank.objs.indices.firstOrNull {
                val obj = bank[it]
                it != slot &&
                    obj != null &&
                    (obj.id == result.id ||
                        (result.placeholderLink > 0 && obj.id == result.placeholderLink))
            }
        val next = bank.objs.copyOf()
        if (target != null) {
            val existing = checkNotNull(next[target])
            val count = source.count.toLong() + if (existing.id == result.id) existing.count else 0
            if (count > Int.MAX_VALUE) return false
            next[target] = InvObj(result, count.toInt())
            shrinkTab(player, slot)
            shiftLeft(next, slot)
        } else {
            shrinkTab(player, slot)
            shiftLeft(next, slot)
            val last = next.indexOfLast { it != null }
            next[last + 1] = InvObj(result, source.count)
        }
        bank.setAll(next.indices.map { it to next[it] })
        val customSlots = BankTab.tabs.sumOf { player.vars[it.sizeVarBit] }
        val mainSlots = bank.objs.indexOfLast { it != null } + 1 - customSlots
        VarPlayerIntMapSetter.set(player, BankTab.Main.sizeVarBit, mainSlots)
        return true
    }

    private fun shrinkTab(player: Player, slot: Int) {
        var end = 0
        for (tab in BankTab.tabs) {
            val size = player.vars[tab.sizeVarBit]
            end += size
            if (slot >= end) continue
            VarPlayerIntMapSetter.set(player, tab.sizeVarBit, size - 1)
            if (size == 1) {
                for (next in tab.index until BankTab.tabs.lastIndex) {
                    VarPlayerIntMapSetter.set(
                        player,
                        BankTab.tabs[next].sizeVarBit,
                        player.vars[BankTab.tabs[next + 1].sizeVarBit],
                    )
                }
                VarPlayerIntMapSetter.set(player, BankTab.tabs.last().sizeVarBit, 0)
                val selected = player.vars["varbit.bank_currenttab"]
                if (selected >= tab.varValue) {
                    VarPlayerIntMapSetter.set(
                        player,
                        "varbit.bank_currenttab",
                        if (selected == tab.varValue) 0 else selected - 1,
                    )
                }
            }
            break
        }
    }

    private fun shiftLeft(slots: Array<InvObj?>, slot: Int) {
        val last = slots.indexOfLast { it != null }
        for (next in slot until last) slots[next] = slots[next + 1]
        if (last >= 0) slots[last] = null
    }
}
