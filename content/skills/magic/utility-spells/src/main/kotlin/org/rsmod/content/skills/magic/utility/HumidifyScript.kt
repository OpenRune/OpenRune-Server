package org.rsmod.content.skills.magic.utility

import jakarta.inject.Inject
import org.rsmod.api.enums.NamedEnums.humidify_vessels
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.content.skills.farming.FarmingSaplings
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Fills everything in `enum.humidify_vessels`. Seedlings are not watered yet. */
class HumidifyScript @Inject constructor(private val casts: SpellCasts) : PluginScript() {
    override fun ScriptContext.startup() {
        onIfOverlayButton("component.magic_spellbook:humidify") { humidify() }
    }

    private suspend fun ProtectedAccess.humidify() {
        val spell = casts.find("obj.68_humidify")
        val vessels = humidify_vessels.filterValuesNotNull()
        if (vessels.keys.none { it.internalName in inv } && !FarmingSaplings.hasDry(player)) {
            mes("You have nothing in your inventory that this spell can humidify.")
            return
        }
        if (!casts.takeRunes(player, spell)) {
            return
        }
        anim("seq.dream_player_humidify_spell")
        spotanim("spotanim.dream_humidify_spell_spotanim")
        soundSynth("synth.lunar_humidify")
        delay(CAST_TICKS)
        for ((empty, filled) in vessels) {
            val count = inv.count(empty.internalName)
            if (count > 0) {
                invReplace(inv, empty.internalName, count, filled.internalName)
            }
        }
        FarmingSaplings.waterAll(player)
        statAdvance("stat.magic", spell.castXp)
    }

    private companion object {
        const val CAST_TICKS = 4
    }
}
