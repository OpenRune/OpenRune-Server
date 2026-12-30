package org.rsmod.content.skills.construction.rooms

import dev.openrune.types.ItemServerType
import org.rsmod.api.enums.PohEnums
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.table.construction.ConstructionDispenserRow
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Kitchen shelves, larders and tool racks, which never run out. */
class DispenserActions : PluginScript() {
    override fun ScriptContext.startup() {
        for (row in ConstructionDispenserRow.all()) {
            for (item in row.items) check(labelOf(item).isNotEmpty()) { "No label: ${item.name}" }
            for (unit in row.units) {
                val id = PohLocResolver.requireLocId(unit, op = 1, action = "Take items")
                onProtectedEvent<LocEvents.Op1>(id) { dispense(row) }
            }
        }
    }

    private suspend fun ProtectedAccess.dispense(row: ConstructionDispenserRow) {
        val item = chooseItem(row.items) ?: return
        if (inv.freeSpace() < 1) {
            mes("You need some more free inventory space to take this.")
            return
        }
        val amount =
            if (row.asksAmount) countDialog("How many would you like to take?") else 1
        val taken = minOf(amount, inv.freeSpace())
        if (taken > 0) player.invAdd(inv, item.internalName, taken)
    }

    private suspend fun ProtectedAccess.chooseItem(items: List<ItemServerType>): ItemServerType? {
        if (items.size <= MAX_CHOICES) return items.getOrNull(choose(items.map(::labelOf)))
        val pages = items.chunked(MAX_CHOICES - 1)
        var page = 0
        while (true) {
            val turn = if (page == 0) "Next selection." else "Previous selection."
            val picked = choose(pages[page].map(::labelOf) + turn)
            pages[page].getOrNull(picked)?.let { return it }
            page = 1 - page
        }
    }

    private fun labelOf(item: ItemServerType): String =
        PohEnums.poh_dispenser_labels[item].orEmpty()

    private suspend fun ProtectedAccess.choose(l: List<String>): Int =
        when (l.size) {
            1 -> 0
            2 -> choice2(l[0], 0, l[1], 1, TITLE)
            3 -> choice3(l[0], 0, l[1], 1, l[2], 2, TITLE)
            4 -> choice4(l[0], 0, l[1], 1, l[2], 2, l[3], 3, TITLE)
            else -> choice5(l[0], 0, l[1], 1, l[2], 2, l[3], 3, l[4], 4, TITLE)
        }

    private companion object {
        const val MAX_CHOICES = 5
        const val TITLE = "What would you like to take?"
    }
}
