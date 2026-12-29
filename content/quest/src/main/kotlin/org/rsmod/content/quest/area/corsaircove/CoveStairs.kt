package org.rsmod.content.quest.area.corsaircove

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The crew's huts, where the free tile nearest to the stairs is boxed in behind them. */
class CoveStairs : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.ds2_corsair_cove_stairs") { climb(top(it.loc)) }
        onOpLoc1("loc.ds2_corsair_cove_stairs_down") { climb(foot(it.loc)) }
    }

    private suspend fun ProtectedAccess.climb(landing: CoordGrid) {
        arriveDelay()
        telejump(landing)
    }

    private fun top(stairs: BoundLocInfo): CoordGrid =
        when (stairs.angle) {
            LocAngle.West -> stairs.coords.translate(0, -1, 1)
            LocAngle.North -> stairs.coords.translate(-1, 0, 1)
            LocAngle.East -> stairs.coords.translate(0, 2, 1)
            LocAngle.South -> stairs.coords.translate(2, 0, 1)
        }

    private fun foot(stairs: BoundLocInfo): CoordGrid =
        when (stairs.angle) {
            LocAngle.West -> stairs.coords.translate(0, -2, -1)
            LocAngle.North -> stairs.coords.translate(-2, 0, -1)
            LocAngle.East -> stairs.coords.translate(0, 2, -1)
            LocAngle.South -> stairs.coords.translate(2, 0, -1)
        }
}
