package org.rsmod.content.raids.tob.raid

import kotlin.math.min
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.utils.format.formatAmount
import org.rsmod.content.raids.tob.raid.TobRetrieval.Companion.FEE
import org.rsmod.content.raids.tob.raid.TobRetrieval.Companion.tobRetrieval
import org.rsmod.content.raids.tob.raid.TobRetrieval.Companion.tobRetrievalLocked
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TobRetrievalScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(CHEST) { claim() }
    }

    private suspend fun ProtectedAccess.claim() {
        val chest = player.tobRetrieval
        if (chest.isEmpty()) {
            mesbox("There is nothing for you to claim.")
            return
        }
        if (player.tobRetrievalLocked == 1) {
            val pay =
                choice2(
                    "Pay ${FEE.formatAmount} coins.",
                    true,
                    "No thanks.",
                    false,
                    title = "Unlock your items for ${FEE.formatAmount} coins?",
                )
            if (!pay || !unlock()) return
        }
        takeAll()
    }

    fun ProtectedAccess.unlock(): Boolean {
        val carried = invTotal(inv, COINS)
        val banked = invTotal(bank, COINS)
        if (FEE > carried.toLong() + banked) {
            mes("You need ${FEE.formatAmount} coins to unlock your items.")
            return false
        }
        val fromInv = min(FEE, carried)
        if (fromInv > 0) invDel(inv, COINS, fromInv)
        if (FEE > fromInv) invDel(bank, COINS, FEE - fromInv)
        player.tobRetrievalLocked = 0
        return true
    }

    fun ProtectedAccess.takeAll() {
        val chest = player.tobRetrieval
        for (slot in chest.indices) {
            val obj = chest[slot] ?: continue
            invMoveFromSlot(
                from = chest,
                into = inv,
                fromSlot = slot,
                count = obj.count,
                strict = false,
            )
        }
        invCompress(chest)
        if (chest.isNotEmpty()) {
            mes("Not enough space in your inventory to claim all of your items.")
            return
        }
        mes("You claim all of your items.")
    }

    private companion object {
        const val CHEST = "loc.tob_surface_gravestone_chest"
        const val COINS = "obj.coins"
    }
}
