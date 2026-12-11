package org.rsmod.content.generic.locs.ladders

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class RedwoodLadderScript : PluginScript() {
    override fun ScriptContext.startup() {
        for (bottom in BOTTOMS) {
            onOpLoc1(bottom) {
                climb("seq.human_reachforladder", it.loc.coords.translate(towardsTree(it.loc), 0, 1))
            }
        }
        // UNVERIFIED: climb-down landing tile and animation (guess)
        for (top in TOPS) {
            onOpLoc1(top) {
                climb("seq.human_pickupfloor", it.loc.coords.translate(-towardsTree(it.loc), 0, -1))
            }
        }
    }

    private suspend fun ProtectedAccess.climb(seq: String, dest: CoordGrid) {
        anim(seq)
        delay(1)
        telejump(dest)
    }

    // The ladders hang on the tree's east and west sides; the platform is the tile on the tree's side.
    private fun towardsTree(ladder: BoundLocInfo): Int = if (ladder.angle == LocAngle.South) -1 else 1

    private companion object {
        val BOTTOMS =
            listOf("loc.kebos_farming_guild_redwood_ladder_bottom", "loc.wcguild_redwood_ropebottom")
        val TOPS = listOf("loc.kebos_farming_guild_redwood_ladder_top", "loc.wcguild_redwood_ropetop")
    }
}
