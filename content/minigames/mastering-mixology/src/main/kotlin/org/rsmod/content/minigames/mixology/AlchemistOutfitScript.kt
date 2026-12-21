package org.rsmod.content.minigames.mixology

import dev.openrune.rscm.RSCM.asRSCM
import jakarta.inject.Inject
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld3
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class AlchemistOutfitScript @Inject constructor() : PluginScript() {
    override fun ScriptContext.startup() {
        for ((from, to) in VARIANT_PAIRS) {
            onOpHeld3(from) { change(it.slot, from.asRSCM(), to.asRSCM()) }
            onOpHeld3(to) { change(it.slot, to.asRSCM(), from.asRSCM()) }
        }
    }

    private fun ProtectedAccess.change(slot: Int, from: Int, to: Int) {
        if (inv[slot]?.id != from) return
        player.invTransaction(inv) {
            val target = select(inv)
            delete(target, from, 1, slot)
            add(target, to, 1, slot = slot)
        }
        soundSynth(CHANGE_SYNTH)
        if (from.isGoggles()) mes(GOGGLES_MESSAGE)
    }

    private companion object {
        const val CHANGE_SYNTH = "synth.equip_fun"
        const val GOGGLES_MESSAGE = "You adjust the style of your Prescription goggles."

        val VARIANT_PAIRS =
            listOf(
                "obj.mm_alchemist_hat" to "obj.mm_alchemist_hat_alt",
                "obj.mm_alchemist_body" to "obj.mm_alchemist_body_alt",
                "obj.mm_alchemist_legs" to "obj.mm_alchemist_legs_alt",
            )
    }
}

private fun Int.isGoggles(): Boolean =
    this == "obj.mm_alchemist_hat".asRSCM() || this == "obj.mm_alchemist_hat_alt".asRSCM()
