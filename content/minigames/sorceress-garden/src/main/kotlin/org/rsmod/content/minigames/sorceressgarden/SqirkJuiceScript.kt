package org.rsmod.content.minigames.sorceressgarden

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.InvCost
import org.rsmod.api.invtx.invConsumeAndAdd
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.table.SorceressGardenRow
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SqirkJuiceScript : PluginScript() {
    override fun ScriptContext.startup() {
        for (garden in SorceressGardenRow.all()) {
            onOpHeldU("obj.pestle_and_mortar", garden.fruit.internalName) {
                if (hasIngredients(garden)) queueSqueeze(garden, glasses = 1)
            }
        }
        onPlayerQueueWithArgs<Squeeze>(SQUEEZE_QUEUE) { squeeze(it.args.garden, it.args.glasses) }
    }

    // UNVERIFIED: both refusals and their order.
    private suspend fun ProtectedAccess.hasIngredients(garden: SorceressGardenRow): Boolean {
        val refusal =
            when {
                canSqueeze(garden) -> return true
                BEER_GLASS !in inv ->
                    "I should get an empty beer glass to hold the juice before I squeeze the fruit."
                else -> "I think I should wait till I have enough fruits to make a full glass."
            }
        startDialogue { chatPlayer(quiz, refusal) }
        return false
    }

    private fun ProtectedAccess.canSqueeze(garden: SorceressGardenRow): Boolean =
        BEER_GLASS in inv && inv.count(garden.fruit.internalName) >= garden.juiceFruits

    /** The first glass takes a tick, the second one two, and every other one three. */
    private fun ProtectedAccess.queueSqueeze(garden: SorceressGardenRow, glasses: Int) {
        weakQueue(SQUEEZE_QUEUE, minOf(glasses, MAX_TICKS), Squeeze(garden, glasses))
    }

    private fun ProtectedAccess.squeeze(garden: SorceressGardenRow, glasses: Int) {
        val fruits = InvCost(garden.fruit.id, garden.juiceFruits)
        val glass = InvCost(BEER_GLASS.asRSCM(RSCMType.OBJ), 1)
        val squeezed =
            player.invConsumeAndAdd(inv, listOf(fruits, glass), garden.juice.id, count = 1)
        if (squeezed.failure) return
        anim("seq.human_herbing_grind")
        mes("You squeeze ${garden.juiceFruits} sq'irks into an empty glass.")
        statAdvance("stat.cooking", SQUEEZE_XP)
        if (canSqueeze(garden)) queueSqueeze(garden, glasses + 1)
    }

    private data class Squeeze(val garden: SorceressGardenRow, val glasses: Int)

    private companion object {
        const val SQUEEZE_QUEUE = "queue.sorceress_garden_squeeze"
        const val BEER_GLASS = "obj.beer_glass"
        const val SQUEEZE_XP = 5.0
        const val MAX_TICKS = 3
    }
}
