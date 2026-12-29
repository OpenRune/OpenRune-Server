package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onAreaExit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

class PlunderRunScript
@Inject
constructor(
    private val runs: PlunderRuns,
    private val areas: AreaChecker,
    private val collision: CollisionFlagMap,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.ntk_tomb_door_exit") { askToLeave() }
        onOpLoc2("loc.ntk_tomb_door_exit") {
            arriveDelay()
            with(runs) { leave() }
        }
        onPlayerSoftTimer(PlunderRuns.TIMER) { runs.tick(player) }
        onPlayerQueue(PlunderRuns.TIME_UP_QUEUE) { timeUp() }
        onAreaExit(TOMB) { runs.end(player) }
        onPlayerLogout { runs.end(player) }
        onPlayerLogin { returnOutside(player) }
    }

    private suspend fun ProtectedAccess.askToLeave() {
        arriveDelay()
        val leaving = choice2("Yes.", true, "No.", false, title = "Leave the tomb?")
        if (leaving) with(runs) { leave() }
    }

    private suspend fun ProtectedAccess.timeUp() {
        if (!player.isPlundering) return
        with(runs) { leave() }
        player.plunderRoomNumber = PlunderRooms.first.number
        guardianSays("You've had your five minutes of plundering. Now be off with you!")
    }

    /** UNVERIFIED: logging out ends the run, so nobody may log back in between the rooms. */
    private fun returnOutside(player: Player) {
        if (areas.inArea(TOMB, player.coords)) {
            player.clearPlunder()
            PathingEntityCommon.telejump(player, collision, PlunderRooms.OUTSIDE)
        }
    }

    private companion object {
        const val TOMB = "area.pyramid_plunder"
    }
}
