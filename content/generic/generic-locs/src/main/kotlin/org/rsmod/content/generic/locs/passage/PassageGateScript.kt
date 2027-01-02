package org.rsmod.content.generic.locs.passage

import dev.openrune.types.ObjectServerType
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Large doors that open for one crossing, such as the Grand Tree's: opening a leaf walks the player
 * through its inner lane to the far side before it shuts again.
 */
class PassageGateScript @Inject constructor(private val locRepo: LocRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        for (leaf in LEAVES) {
            onOpLoc1(leaf.closed) { passThrough(it.loc, it.type, leaf) }
        }
    }

    private suspend fun ProtectedAccess.passThrough(
        loc: BoundLocInfo,
        type: ObjectServerType,
        leaf: Leaf,
    ) {
        val near = coords.copy(x = loc.coords.x + leaf.lane)
        val dest =
            PassageCrossing.across(near, loc.coords, type.width, type.length, loc.angleId)
                ?: return
        if (coords != near) {
            walk(near)
            delay(1)
        }
        locRepo.change(loc, leaf.open, OPEN_TICKS)
        soundSynth("synth.door_open")
        delay(1)
        if (coords != near) return
        forcedWalk(dest, near.chebyshevDistance(dest))
    }

    private class Leaf(val closed: String, val open: String, val lane: Int)

    private companion object {
        // A timed loc is gone one tick before its duration is up.
        const val OPEN_TICKS = 6

        val LEAVES =
            listOf(
                Leaf("loc.treedoorl", "loc.treedoorl_open", lane = 1),
                Leaf("loc.treedoorr", "loc.treedoorr_open", lane = 0),
            )
    }
}
