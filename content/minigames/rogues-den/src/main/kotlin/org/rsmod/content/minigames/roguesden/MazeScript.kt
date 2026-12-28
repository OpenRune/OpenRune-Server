package org.rsmod.content.minigames.roguesden

import jakarta.inject.Inject
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onAreaExit
import org.rsmod.api.script.onDropTrigger
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class MazeScript
@Inject
constructor(private val exit: MazeExit, private val hazards: MazeHazards) : PluginScript() {
    override fun ScriptContext.startup() {
        onArea(MAZE) {
            player.startMazeTimers()
            player.watchDrops()
        }
        onAreaExit(MAZE) {
            // Logging out also leaves the area, but the player carries on from the same spot.
            if (!RoguesDen.inMaze(coords)) {
                player.leaveMaze()
                player.allowDrops()
            }
        }
        onPlayerSoftTimer(MAZE_TIMER) {
            player.watchDrops()
            hazards.check(player)
        }
        onDropTrigger(MAZE_DROP) {
            if (obj.isType(RoguesDen.JEWEL)) {
                player.mes("You don't want to lose that in here!")
                player.watchDrops()
            }
        }
        onOpHeld1(RoguesDen.JEWEL) { activateJewel() }
    }

    private suspend fun ProtectedAccess.activateJewel() {
        if (!RoguesDen.inMaze(coords)) {
            startDialogue {
                brian(
                    neutral,
                    "You don't really need my help do you? You're not even in the maze yet!",
                )
            }
            return
        }
        var leaving = false
        startDialogue {
            brian(
                happy,
                "Want to come out then? Giving up are you? You know there's no time limit here.",
            )
            leaving = choice2("Yes I'd like to leave!", true, "No I'm fine thanks.", false)
            if (leaving) {
                chatPlayer(sad, "Yes I'd like to leave!")
                brian(happy, "Right you are then, out you come.")
            } else {
                chatPlayer(neutral, "No I'm fine thanks.")
            }
        }
        if (leaving) {
            exit.returnToLobby(this)
        }
    }

    /** A drop clears the trigger, so the maze keeps setting it. */
    private fun Player.watchDrops() {
        if (dropTrigger == null) {
            dropTrigger(MAZE_DROP)
        }
    }

    private fun Player.allowDrops() {
        if (dropTrigger == MAZE_DROP) {
            clearDropTrigger(MAZE_DROP)
        }
    }

    private companion object {
        const val MAZE = "area.roguesden_maze"
        const val MAZE_DROP = "droptrigger.roguesden_maze"
    }
}
