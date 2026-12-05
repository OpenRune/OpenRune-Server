package org.rsmod.content.skills.farming

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class FarmingGuildLadderScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.kebos_farming_guild_redwood_ladder_bottom") {
            climb("seq.human_reachforladder", it.loc.coords.translate(towardsTree(it.loc), 0, 1))
        }
        // UNVERIFIED: climb-down landing tile and animation (guess)
        onOpLoc1("loc.kebos_farming_guild_redwood_ladder_top") {
            climb("seq.human_pickupfloor", it.loc.coords.translate(-towardsTree(it.loc), 0, -1))
        }
    }

    private suspend fun ProtectedAccess.climb(seq: String, dest: CoordGrid) {
        anim(seq)
        delay(1)
        telejump(dest)
    }

    // The ladders hang on the tree's east and west sides; the platform is the tile on the tree's side.
    private fun towardsTree(ladder: BoundLocInfo): Int = if (ladder.angle == LocAngle.South) -1 else 1
}
