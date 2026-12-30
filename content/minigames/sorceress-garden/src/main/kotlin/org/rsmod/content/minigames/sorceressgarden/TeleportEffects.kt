package org.rsmod.content.minigames.sorceressgarden

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

private const val FADE_CYCLES = 50

/** Returns the client cycles that the curse needs to reach the [target]. */
internal fun WorldRepository.curse(caster: Npc, target: Player, flight: String): Int {
    val curse = SpotanimType("spotanim.curse_travel".asRSCM(RSCMType.SPOTANIM))
    val impact = projAnim(caster, target, curse, flight).clientCycles
    target.spotanim("spotanim.curse_impact", delay = impact, height = 124)
    return impact
}

/** Turns the screen black for someone who is about to be teleported out of a garden. */
internal fun ProtectedAccess.fadeOut() {
    fadeOverlay(
        startColour = 0,
        startTransparency = 255,
        endColour = 0,
        endTransparency = 0,
        clientDuration = FADE_CYCLES,
    )
}

internal fun ProtectedAccess.fadeIn() {
    fadeOverlay(
        startColour = 0,
        startTransparency = 0,
        endColour = 0,
        endTransparency = 255,
        clientDuration = FADE_CYCLES,
    )
    closeFadeOverlay()
}
