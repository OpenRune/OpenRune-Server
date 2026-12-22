package org.rsmod.content.travel.waterbirth

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The ladders and strange walls between the Lighthouse and the Waterbirth exit beneath it. */
class LighthouseBasementScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.horror_ladder_top2") { climb(NORTH_ROOM) }
        onOpLoc1("loc.horror_ladder_base2") { climb(WALL_ROOM) }
        onOpLoc1("loc.horror_ladder_base") { climb(LIGHTHOUSE) }
        onOpLoc1("loc.horror_far_left_door") { passWall(it.loc) }
        onOpLoc1("loc.horror_far_right_door") { passWall(it.loc) }
    }

    private suspend fun ProtectedAccess.climb(dest: CoordGrid) {
        arriveDelay()
        anim("seq.human_reachforladdertop")
        delay(1)
        telejump(dest)
    }

    private suspend fun ProtectedAccess.passWall(wall: BoundLocInfo) {
        arriveDelay()
        val z = if (coords.z >= WALL_Z) WALL_Z - 1 else WALL_Z
        teleport(CoordGrid(wall.coords.x, z, coords.level))
    }

    private companion object {
        private val NORTH_ROOM = CoordGrid(2515, 10008, 0)
        private val WALL_ROOM = CoordGrid(2515, 10005, 0)
        private val LIGHTHOUSE = CoordGrid(2510, 3644, 0)
        private const val WALL_Z = 10003
    }
}
