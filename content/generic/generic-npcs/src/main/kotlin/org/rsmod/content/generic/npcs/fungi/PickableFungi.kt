package org.rsmod.content.generic.npcs.fungi

import jakarta.inject.Inject
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.generic.npcs.disguise.Disguise
import org.rsmod.content.generic.npcs.disguise.DisguisedNpcs
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PickableFungi
@Inject
constructor(
    private val disguises: DisguisedNpcs,
    private val aiPlayerInteractions: AiPlayerInteractions,
) : PluginScript() {
    override fun ScriptContext.startup() {
        with(disguises) {
            for (fungus in listOf(SMALL, LARGE, ANCIENT)) {
                bind(fungus)
            }
        }
        onOpNpc1("npc.slayer_mutated_zygomite_adolescent_cap_withop") { pick(it.npc, SMALL) }
        onOpNpc1("npc.slayer_mutated_zygomite_adult_cap_withop") { pick(it.npc, LARGE) }
        onOpNpc1("npc.fossil_zygomite_cap_withop") { pick(it.npc, ANCIENT) }
    }

    private suspend fun ProtectedAccess.pick(npc: Npc, fungus: Disguise) {
        anim("seq.human_fungicide_pick_zygomite")
        soundSynth("synth.pick")
        delay(1)
        if (!npc.isValidTarget() || !disguises.isDormant(npc)) {
            return
        }
        disguises.wake(npc, fungus)
        soundSynth("synth.zygo_grow")
        npc.opPlayer2(player, aiPlayerInteractions)
    }

    private companion object {
        val SMALL =
            zygomite(
                dormant = "npc.slayer_mutated_zygomite_adolescent_cap",
                awake = "npc.slayer_mutated_zygomite_adolescent",
            )
        val LARGE =
            zygomite(
                dormant = "npc.slayer_mutated_zygomite_adult_cap",
                awake = "npc.slayer_mutated_zygomite_adult",
            )
        val ANCIENT = zygomite(dormant = "npc.fossil_zygomite_cap", awake = "npc.fossil_zygomite")

        // UNVERIFIED: no recording shows one left alone, so when it goes back is a guess.
        fun zygomite(dormant: String, awake: String) =
            Disguise(
                dormant = dormant,
                awake = awake,
                reveal = "seq.zygomite_leap_out_npc",
                hide = "seq.zygomite_fade_out",
                provoked = true,
                wakeDelay = 2,
            )
    }
}
