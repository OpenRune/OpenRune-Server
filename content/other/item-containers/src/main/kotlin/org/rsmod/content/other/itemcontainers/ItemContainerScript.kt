package org.rsmod.content.other.itemcontainers

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeldU
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ItemContainerScript : PluginScript() {
    override fun ScriptContext.startup() {
        for (container in ItemContainers.all) {
            val closed = container.closed
            onOpHeld1(closed) { fillContainer(container) }
            onOpHeld2(closed) { swapContainer(it.slot, closed, container.open) }
            onOpHeld3(closed) { checkContainer(container) }
            onOpHeld4(closed) { emptyContainer(container) }

            val open = container.open
            onOpHeld1(open) { fillContainer(container) }
            onOpHeld2(open) { swapContainer(it.slot, open, container.closed) }
            onOpHeld3(open) { checkContainer(container) }
            onOpHeld4(open) { emptyContainer(container) }

            for (slot in container.slots) {
                onOpHeldU(slot.obj, container.closed) { fillContainer(container, listOf(slot)) }
                onOpHeldU(slot.obj, container.open) { fillContainer(container, listOf(slot)) }
            }
        }
        onOpHeldU(SPIDER_SILK, HERB_SACK) {
            lineHerbSack(it.secondSlot, HERB_SACK, HERB_SACK_SILK)
        }
        onOpHeldU(SPIDER_SILK, HERB_SACK_OPEN) {
            lineHerbSack(it.secondSlot, HERB_SACK_OPEN, HERB_SACK_SILK_OPEN)
        }
    }

    private fun ProtectedAccess.swapContainer(slot: Int, from: String, into: String) {
        if (inv[slot]?.id != from.asRSCM(RSCMType.OBJ)) {
            return
        }
        val type = ServerCacheManager.getItem(into.asRSCM(RSCMType.OBJ)) ?: return
        invReplaceSlot(inv, slot, 1, type)
    }

    private fun ProtectedAccess.lineHerbSack(sackSlot: Int, sack: String, result: String) {
        if (inv[sackSlot]?.id != sack.asRSCM(RSCMType.OBJ)) {
            return
        }
        val lined =
            player.invTransaction(inv) {
                val target = select(inv)
                delete(target, SPIDER_SILK.asRSCM(RSCMType.OBJ), count = 1)
                delete(target, sack.asRSCM(RSCMType.OBJ), count = 1, slot = sackSlot)
                add(target, result.asRSCM(RSCMType.OBJ), count = 1, slot = sackSlot)
            }
        if (lined.success) {
            mes("You line your herb sack with the pristine spider silk.")
        }
    }

    private companion object {
        const val SPIDER_SILK = "obj.slayer_spider_silk"
        const val HERB_SACK = "obj.slayer_herb_sack"
        const val HERB_SACK_OPEN = "obj.slayer_herb_sack_open"
        const val HERB_SACK_SILK = "obj.slayer_herb_sack_silk"
        const val HERB_SACK_SILK_OPEN = "obj.slayer_herb_sack_silk_open"
    }
}
