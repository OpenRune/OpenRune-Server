package org.rsmod.content.skills.magic.utility

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Bones to Peaches is open to everyone; its unlock belongs to the Mage Training Arena. */
class BonesToFruitScript @Inject constructor(private val casts: SpellCasts) : PluginScript() {
    override fun ScriptContext.startup() {
        onIfOverlayButton("component.magic_spellbook:bones_bananas") {
            convert("obj.15_bones_bananas", "obj.banana")
        }
        onIfOverlayButton("component.magic_spellbook:bones_peaches") {
            convert("obj.60_bones_peaches", "obj.peach")
        }
    }

    private fun ProtectedAccess.convert(spellObj: String, fruit: String) {
        if (actionDelay > mapClock) {
            return
        }
        val spell = casts.find(spellObj)
        val held = BONES.filter { it in inv }
        if (held.isEmpty()) {
            mes("You aren't holding any bones!")
            return
        }
        if (!casts.takeRunes(player, spell)) {
            return
        }
        for (bones in held) {
            invReplace(inv, bones, inv.count(bones), fruit)
        }
        actionDelay = mapClock + 1
        anim("seq.human_castbonestobananas")
        spotanim("spotanim.bonestobananas_casting", height = SPOTANIM_HEIGHT)
        soundSynth("synth.bones_to_bananas_all")
        statAdvance("stat.magic", spell.castXp)
    }

    private companion object {
        const val SPOTANIM_HEIGHT = 92
        val BONES =
            listOf(
                "obj.bones",
                "obj.bones_burnt",
                "obj.bat_bones",
                "obj.big_bones",
                "obj.wolf_bones",
                "obj.tbwt_jogre_bones",
                "obj.mm_normal_monkey_bones",
            )
    }
}
