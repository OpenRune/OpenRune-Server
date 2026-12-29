package org.rsmod.content.minigames.roguesden

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.game.loc.BoundLocInfo

private const val OPEN_SAFE = "loc.roguesden_walldecor_safe_open"
private const val OPEN_TICKS = 2

/** Safes hang on the wall of the tile that players crack them from. */
internal fun ProtectedAccess.faceSafe(safe: BoundLocInfo) {
    faceSquare(safe.coords.step(safe.angle))
}

/** Every attempt looks and sounds the same, and so does the safe opening in the end. */
internal fun ProtectedAccess.workOnSafe() {
    anim("seq.rogue_player_crack_safe_start")
    soundSynth("synth.safe_crack")
}

internal fun LocRepository.openSafe(safe: BoundLocInfo) {
    change(safe, OPEN_SAFE, OPEN_TICKS)
}
