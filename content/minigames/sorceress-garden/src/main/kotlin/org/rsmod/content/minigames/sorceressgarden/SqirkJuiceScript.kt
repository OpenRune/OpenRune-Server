package org.rsmod.content.minigames.sorceressgarden

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.InvCost
import org.rsmod.api.invtx.invConsumeAndAdd
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.table.SorceressGardenRow
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SqirkJuiceScript : PluginScript() {
    override fun ScriptContext.startup() {
        for (garden in SorceressGardenRow.all()) {
            onOpHeldU("obj.pestle_and_mortar", garden.fruit.internalName) {
                if (hasIngredients(garden)) squeeze(garden, glasses = 1)
            }
        }
        onPlayerQueueWithArgs<Squeeze>(SQUEEZE_QUEUE) { squeeze(it.args.garden, it.args.glasses) }
    }

    private suspend fun ProtectedAccess.hasIngredients(garden: SorceressGardenRow): Boolean {
        if (canSqueeze(garden)) return true
        startDialogue { if (BEER_GLASS in player.inv) needFruits(garden) else needGlass() }
        return false
    }

    // UNVERIFIED: the wording, and that this comes before the refusal for too few fruits.
    private suspend fun Dialogue.needGlass() {
        chatPlayer(
            neutral,
            "I should get an empty beer glass to hold the juice before I squeeze the fruit.",
        )
    }

    // UNVERIFIED: only seen on a Leagues world.
    private suspend fun Dialogue.needFruits(garden: SorceressGardenRow) {
        chatPlayer(
            neutral,
            "I think I should wait until I have enough fruit to make a full glass.",
        )
        objbox(
            garden.fruit.internalName,
            zoom = 400,
            "You need ${garden.juiceFruits} sq'irks to fill a glass of juice.",
        )
    }

    private fun ProtectedAccess.canSqueeze(garden: SorceressGardenRow): Boolean =
        BEER_GLASS in inv && inv.count(garden.fruit.internalName) >= garden.juiceFruits

    /** The second glass follows after a tick, the third one after two, and any other after three. */
    private fun ProtectedAccess.queueSqueeze(garden: SorceressGardenRow, glasses: Int) {
        val ticks = minOf(glasses - 1, MAX_TICKS)
        // The queue already counts the tick that it is added on.
        weakQueue(SQUEEZE_QUEUE, ticks + 1, Squeeze(garden, glasses))
    }

    private fun ProtectedAccess.squeeze(garden: SorceressGardenRow, glasses: Int) {
        val fruits = InvCost(garden.fruit.id, garden.juiceFruits)
        val glass = InvCost(BEER_GLASS.asRSCM(RSCMType.OBJ), 1)
        val squeezed =
            player.invConsumeAndAdd(inv, listOf(fruits, glass), garden.juice.id, count = 1)
        if (squeezed.failure) return
        anim("seq.human_herbing_grind")
        soundSynth("synth.grind")
        soundSynth("synth.osman_drips")
        mes("You squeeze ${garden.juiceFruits} sq'irks into an empty glass.", ChatType.Spam)
        TrainingXpSource.note(player, "cooking:sqirk_juice")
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
