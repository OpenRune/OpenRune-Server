package org.rsmod.content.areas.city.draynor

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DraynorVillageLocs : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(TRAPDOOR_OPEN) { climbDownTrapdoor(it.loc) }
        onOpLoc1(SEWER_LADDER) { climbUpSewerLadder(it.loc) }
    }

    private suspend fun ProtectedAccess.climbDownTrapdoor(trapdoor: BoundLocInfo) {
        arriveDelay()
        telejump(SEWER_LANDINGS[trapdoor.coords] ?: coords.translateZ(DUNGEON_OFFSET))
    }

    private suspend fun ProtectedAccess.climbUpSewerLadder(ladder: BoundLocInfo) {
        anim(CLIMB_SEQ)
        delay(1)
        mes("You climb up the ladder.")
        telejump(ladder.coords.translateZ(-DUNGEON_OFFSET))
    }

    private companion object {
        const val TRAPDOOR_OPEN = "loc.vampire_trap2"
        const val SEWER_LADDER = "loc.vampire_ladder"
        const val CLIMB_SEQ = "seq.human_reachforladder"
        const val DUNGEON_OFFSET = 6400

        val SEWER_LANDINGS =
            mapOf(CoordGrid(3118, 3244, 0) to CoordGrid(3118, 9644, 0))
    }
}
