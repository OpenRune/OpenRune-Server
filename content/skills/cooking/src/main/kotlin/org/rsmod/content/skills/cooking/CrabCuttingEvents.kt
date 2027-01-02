package org.rsmod.content.skills.cooking

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.cookingLvl
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.table.cooking.CookingCrabCutsRow
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class CrabCuttingEvents : PluginScript() {
    override fun ScriptContext.startup() {
        for (crab in CookingCrabCutsRow.all()) {
            onOpHeldU(KNIFE, crab.input.internalName) { cut(crab) }
        }
        onPlayerQueueWithArgs<CookingCrabCutsRow>(CUT_QUEUE) { cut(it.args) }
    }

    private fun ProtectedAccess.cut(crab: CookingCrabCutsRow) {
        if (KNIFE !in inv) return
        val level = crab.statReq.first().t1
        if (player.cookingLvl < level) {
            // UNVERIFIED: refusal wording (the line of cooking)
            mes("You need a Cooking level of $level to cut ${crab.input.name}.")
            return
        }
        val raw = crab.input.internalName
        // UNVERIFIED: cutting has no animation and no sound (guess)
        if (invReplace(inv, raw, 1, crab.output.internalName).failure) return
        TrainingXpSource.note(player, "cooking:${crab.output.internalName}")
        statAdvance("stat.cooking", crab.xp.toDouble())
        // UNVERIFIED: message wording (guess)
        spam("You cut the ${crab.input.name.lowercase()}.")
        if (raw in inv) weakQueue(CUT_QUEUE, CUT_TICKS, crab)
    }

    private companion object {
        const val KNIFE = "obj.knife"
        const val CUT_QUEUE = "queue.cooking_cut_crab"
        const val CUT_TICKS = 3
    }
}
