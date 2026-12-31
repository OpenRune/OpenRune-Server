package org.rsmod.content.skills.hunter

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal var Player.jarGeneratorUsed by intVarp("varp.ii_jar_generator_used")

class JarGeneratorScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(JAR_GENERATOR) { makeJar(it.slot, ImplingScript.IMPLING_JAR, IMPLING_JAR_CHARGES) }
        onOpHeld3(JAR_GENERATOR) { makeJar(it.slot, BUTTERFLY_JAR, BUTTERFLY_JAR_CHARGES) }
        onOpHeld4(JAR_GENERATOR) { check() }
    }

    private fun ProtectedAccess.makeJar(slot: Int, jar: String, charges: Int) {
        val generator = JAR_GENERATOR.asRSCM(RSCMType.OBJ)
        if (inv[slot]?.id != generator) return
        val used = player.jarGeneratorUsed + charges
        if (used > MAX_CHARGES) {
            // UNVERIFIED: the words (no source has them)
            mes("Your jar generator doesn't have enough charges left to make that.")
            return
        }
        val made =
            player.invTransaction(inv) {
                val target = select(inv)
                if (used == MAX_CHARGES) delete(target, generator, 1, slot)
                add(target, jar.asRSCM(RSCMType.OBJ), 1)
            }
        if (made.failure) {
            // UNVERIFIED: the words (guess: Elnock's)
            mes("You don't have enough inventory space to do that.")
            return
        }
        player.jarGeneratorUsed = if (used == MAX_CHARGES) 0 else used
        // UNVERIFIED: that both jars have this animation and spotanim (guess; the recordings are of other players)
        anim("seq.ii_player_use_jar_maker")
        spotanim("spotanim.ii_jar_maker_spotanim")
        // UNVERIFIED: the sound (guess by name; the recordings are of other players)
        soundSynth("synth.ii_jar_generator")
        // UNVERIFIED: the words (no source has them)
        if (used == MAX_CHARGES) mes("Your jar generator runs out of charges and disappears.")
    }

    private fun ProtectedAccess.check() {
        // UNVERIFIED: the words (no source has them)
        mes("Your jar generator has ${MAX_CHARGES - player.jarGeneratorUsed}% charge remaining.")
    }

    internal companion object {
        const val JAR_GENERATOR = "obj.ii_jar_generator"
        const val BUTTERFLY_JAR = "obj.butterfly_jar"
        const val MAX_CHARGES = 100
        const val IMPLING_JAR_CHARGES = 3
        const val BUTTERFLY_JAR_CHARGES = 1
    }
}
