package org.rsmod.content.skills.magic.utility

import jakarta.inject.Inject
import org.rsmod.api.invtx.invExchange
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.table.SawmillPlanksRow
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PlankMakeScript @Inject constructor(private val casts: SpellCasts) : PluginScript() {
    override fun ScriptContext.startup() {
        val spell = casts.find(SPELL)
        with(casts) {
            onCastOnItem(spell) { _, item ->
                val plank = SawmillPlanksRow.all().firstOrNull { it.logs.id == item.id }
                if (plank == null) {
                    mes("You can't make planks out of that.")
                } else if (actionDelay <= mapClock) {
                    makePlank(plank, FIRST_REPEAT_TICKS)
                }
            }
        }
        onPlayerQueueWithArgs<SawmillPlanksRow>(QUEUE) {
            if (it.args.logs.internalName in inv) {
                makePlank(it.args, REPEAT_TICKS)
            }
        }
    }

    private fun ProtectedAccess.makePlank(plank: SawmillPlanksRow, nextCast: Int) {
        val spell = casts.find(SPELL)
        val fee = plank.price * FEE_PERCENT / 100
        if (inv.count(COINS) < fee) {
            mes("You need $fee coins to cast this spell on those logs.")
            return
        }
        if (!casts.takeRunes(player, spell)) {
            return
        }
        val costs = mapOf(plank.logs.internalName to 1, COINS to fee)
        if (!player.invExchange(costs, plank.plank.internalName)) {
            return
        }
        actionDelay = mapClock + CAST_TICKS
        anim("seq.dream_player_make_plank_spell")
        spotanim("spotanim.dream_plank_make_spell_spotanim")
        soundSynth("synth.lunar_make_plank")
        statAdvance("stat.magic", spell.castXp)
        weakQueue(QUEUE, nextCast, plank)
    }

    private companion object {
        const val SPELL = "obj.86_plank_make"
        const val QUEUE = "queue.plank_make"
        const val COINS = "obj.coins"
        const val FEE_PERCENT = 70
        const val CAST_TICKS = 3
        const val FIRST_REPEAT_TICKS = 5
        const val REPEAT_TICKS = 6
    }
}
