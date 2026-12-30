package org.rsmod.api.combat.commons.fx

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.SequenceServerType
import dev.openrune.types.aconverted.SynthType
import org.rsmod.api.combat.commons.CombatStance
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.game.type.getOrNull

/** Swings the wielded weapon, or a fist, outside of combat. */
public fun ProtectedAccess.playMeleeSwing() {
    val stance = CombatStance[player.vars["varp.com_mode"]]
    val fx = MeleeAnimationAndSound.from(stance)
    val weapon = getOrNull(player.righthand)
    val seq = weapon?.paramOrNull(fx.animParam) ?: SequenceServerType(fx.defaultAnim.asRSCM())
    val synth = weapon?.paramOrNull(fx.soundParam) ?: SynthType(fx.defaultSound.asRSCM())
    anim(RSCM.getReverseMapping(RSCMType.SEQ, seq.id))
    player.soundSynth(synth)
}
