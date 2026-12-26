package org.rsmod.content.other.diaries.perks

import org.rsmod.api.player.events.skilling.SkillingProductPrepareEvent
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.script.onEvent
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SkillingPerksScript : PluginScript() {
    override fun ScriptContext.startup() {
        onEvent<SkillingProductPrepareEvent> { applyWoodcutting() }
    }

    private fun SkillingProductPrepareEvent.applyWoodcutting() {
        if (product.source !is SkillingProductSource.Woodcutting) {
            return
        }
        val player = product.player
        if (product.item == "obj.logs" && HEADGEAR.any { it in player.worn }) {
            product.count *= 2
        }
        val inSeers = player.coords.x in 2689..2750 && player.coords.z in 3456..3517
        if (
            product.item == "obj.maple_logs" &&
                inSeers &&
                player.vars["varbit.kandarin_medium_reward"] != 0
        ) {
            product.experience *= MAPLE_XP
        }
    }

    private companion object {
        const val MAPLE_XP = 1.1
        val HEADGEAR =
            listOf(
                "obj.seers_headband_easy",
                "obj.seers_headband_medium",
                "obj.seers_headband_hard",
                "obj.seers_headband_elite",
            )
    }
}
