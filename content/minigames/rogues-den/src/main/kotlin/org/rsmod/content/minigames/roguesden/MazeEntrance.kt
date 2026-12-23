package org.rsmod.content.minigames.roguesden

import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.player.disablePrayers
import org.rsmod.api.player.events.interact.HeldDropEvents
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.clearPositiveStatBoost
import org.rsmod.api.player.stat.prayerLvl
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onAreaExit
import org.rsmod.api.script.onDropTrigger
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.other.pets.PetFollowers
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class MazeEntrance
@Inject
constructor(
    private val maze: Maze,
    private val locRepo: LocRepository,
    private val followers: PetFollowers,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.roguesden_mazeentrance") { enter(it.loc) }
        onOpHeld1(JEWEL) { activateJewel() }
        onArea(AREA) { player.startMaze() }
        onAreaExit(AREA) { player.endMaze() }
        onDropTrigger(DROP_TRIGGER) { refuseDrop() }
        onEvent<HeldDropEvents.Drop> { if (player.isInMaze) player.watchDrops() }
    }

    private suspend fun ProtectedAccess.enter(entrance: BoundLocInfo) {
        if (coords != entrance.coords) {
            mes(constants.dm_default)
            return
        }
        val refusal = refusal()
        if (refusal != null) {
            startDialogue { chatNpcSpecific(BRIAN_NAME, BRIAN, confused, refusal) }
            return
        }
        player.agilityUsed = 0
        player.thievingUsed = 0
        player.disablePrayers()
        statSub("stat.prayer", player.prayerLvl, 0)
        player.clearPositiveStatBoost("stat.agility")
        player.clearPositiveStatBoost("stat.thieving")
        if (JEWEL !in inv) {
            invAdd(inv, JEWEL)
        }
        spam("$BRIAN_NAME gives you a jewel as you enter the maze.")
        soundSynth("synth.sliding_grate")
        locRepo.change(entrance, "loc.roguesden_obstacle_blocking_door_noentry", OPEN_TICKS)
        teleport(entrance.coords.translateZ(1), TeleportType.Exempt)
    }

    /** UNVERIFIED: only the line about items is recorded. */
    private fun ProtectedAccess.refusal(): String? =
        when {
            !player.mazeExplained ->
                "And where do you think you're going? A little too eager I think. Come and talk " +
                    "to me before you go wandering around in there."
            !player.worn.isEmpty() || inv.any { it != null && !it.isType(JEWEL) } ->
                "Tut tut tut, now you know you're not allowed to take anything except that jewel " +
                    "in with you."
            followers.hasFollower(player) ->
                "Sorry but I can't allow you to take your follower in there, never know what " +
                    "trouble they might cause."
            else -> null
        }

    private suspend fun ProtectedAccess.activateJewel() {
        var leaving = false
        startDialogue {
            if (!player.isInMaze) {
                chatNpcSpecific(
                    BRIAN_NAME, BRIAN, happy,
                    "You don't really need my help do you? You're not even in the maze yet!",
                )
                return@startDialogue
            }
            chatNpcSpecific(
                BRIAN_NAME, BRIAN, happy,
                "Want to come out then? Giving up are you? You know there's no time limit here.",
            )
            leaving = choice2("Yes I'd like to leave!", true, "No I'm fine thanks.", false)
            if (leaving) {
                chatPlayer(sad, "Yes I'd like to leave!")
                chatNpcSpecific(BRIAN_NAME, BRIAN, happy, "Right you are then, out you come.")
            } else {
                chatPlayer(neutral, "No I'm fine thanks.")
            }
        }
        if (leaving) {
            with(maze) { leave() }
        }
    }

    /** Only Hitpoints recover in the maze, and a boost lasts until the player is out. */
    private fun Player.startMaze() {
        softTimer(Maze.TRAP_TIMER, 1, afterInteractions = true)
        clearSoftTimer(REGEN_TIMER)
        clearSoftTimer(BOOST_TIMER)
        watchDrops()
    }

    private fun Player.endMaze() {
        clearSoftTimer(Maze.TRAP_TIMER)
        softTimer(REGEN_TIMER, constants.stat_regen_interval)
        softTimer(BOOST_TIMER, constants.stat_boost_restore_interval)
        if (dropTrigger == DROP_TRIGGER) {
            clearDropTrigger(DROP_TRIGGER)
        }
    }

    private fun Player.watchDrops() {
        if (dropTrigger == null) {
            dropTrigger(DROP_TRIGGER)
        }
    }

    /** UNVERIFIED: the text is the wiki's; no recording drops the jewel in the maze. */
    private fun HeldDropEvents.Trigger.refuseDrop() {
        if (player.isInMaze && obj.isType(JEWEL)) {
            player.mes("You don't want to lose that in here!")
            player.watchDrops()
        }
    }

    private companion object {
        const val AREA = "area.roguesden_maze"
        const val DROP_TRIGGER = "droptrigger.roguesden_jewel"
        const val REGEN_TIMER = "timer.stat_regen"
        const val BOOST_TIMER = "timer.stat_boost_restore"
        const val OPEN_TICKS = 2
    }
}
