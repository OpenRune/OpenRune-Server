package org.rsmod.content.skills.magic.spell.attacks.standard

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.combat.manager.MagicRuneManager
import org.rsmod.api.combat.manager.MagicRuneManager.Companion.isFailure
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerTimer
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Strengthens god spells for as long as the charge lasts, which only runs down while online. */
class ChargeSpell
@Inject
constructor(private val spells: MagicSpellRegistry, private val runes: MagicRuneManager) :
    PluginScript() {
    private var Player.charge by intVarp("varp.magearena_charge")

    override fun ScriptContext.startup() {
        onIfOverlayButton("component.magic_spellbook:charge") { cast() }
        onPlayerTimer(CHARGE_TIMER) { runDown() }
        onPlayerLogin { if (player.charge > 0) player.timer(CHARGE_TIMER, TICKS_PER_CHARGE) }
    }

    private fun ProtectedAccess.cast() {
        if (player.charge > RECAST_BELOW) {
            // UNVERIFIED: the wiki gives the one minute limit, but no recording shows the refusal.
            mes("You can't recast that yet, your current Charge is too strong.")
            return
        }
        val spell = ServerCacheManager.getItem("obj.80_charge")?.let(spells::getObjSpell) ?: return
        if (runes.attemptCast(player, spell).isFailure()) return
        statAdvance("stat.magic", spell.castXp)
        anim("seq.human_casting")
        spotanim("spotanim.teleport_casting", delay = 32, height = 128)
        soundSynth("synth.charge")
        player.charge = FULL_CHARGE
        timer(CHARGE_TIMER, TICKS_PER_CHARGE)
        mes("<col=ef1020>You feel charged with magic power.</col>")
    }

    private fun ProtectedAccess.runDown() {
        player.charge--
        if (player.charge > 0) return
        clearTimer(CHARGE_TIMER)
        soundSynth("synth.charge_gone")
        mes("<col=ef1020>Your magical charge fades away.</col>")
    }

    private companion object {
        const val CHARGE_TIMER = "timer.magical_charge"
        const val TICKS_PER_CHARGE = 2
        const val FULL_CHARGE = 350
        const val RECAST_BELOW = 300
    }
}
