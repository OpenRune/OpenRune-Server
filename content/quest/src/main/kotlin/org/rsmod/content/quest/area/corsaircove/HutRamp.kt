package org.rsmod.content.quest.area.corsaircove

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The ramp up to Ithoi's hut, which leads into the fight once Captain Tock wants him dead. */
class HutRamp
@Inject
constructor(private val scenes: CurseScenes, private val fight: IthoiFight) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.ds2_corsair_cove_stairs_ramp") { climb() }
    }

    private suspend fun ProtectedAccess.climb() {
        arriveDelay()
        when {
            scenes[player] != null -> with(scenes) { leave(BOTTOM) }
            player.coords.level == TOP.level -> telejump(BOTTOM)
            player.curseStage == CurseStage.KILL_ORDERED -> with(fight) { enterFight() }
            else -> telejump(TOP)
        }
        if (player.coords == BOTTOM) {
            faceSquare(AWAY_FROM_HUT)
        } else if (player.coords == TOP) {
            faceSquare(INTO_HUT)
        }
    }

    companion object {
        val TOP = CoordGrid(2529, 2835, 1)
        val BOTTOM = CoordGrid(2532, 2833)

        private val INTO_HUT = CoordGrid(2529, 2840, 1)
        private val AWAY_FROM_HUT = CoordGrid(2537, 2833)
    }
}
