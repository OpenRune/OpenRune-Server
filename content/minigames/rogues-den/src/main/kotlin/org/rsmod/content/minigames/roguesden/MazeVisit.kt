package org.rsmod.content.minigames.roguesden

import dev.openrune.types.MesAnimType
import org.rsmod.api.config.constants
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.disablePrayers
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statRestoreAll
import org.rsmod.api.player.stat.statSub
import org.rsmod.game.entity.Player

internal const val MAZE_TIMER = "timer.roguesden_maze"

private const val PRAYER = "stat.prayer"
private const val STAT_REGEN = "timer.stat_regen"
private const val BOOST_RESTORE = "timer.stat_boost_restore"

/** What the door does to a player: no Prayer points, and no Thieving or Agility boosts. */
internal fun Player.prepareForMaze() {
    disablePrayers()
    statSub(PRAYER, stat(PRAYER), percent = 0)
    statRestoreAll(listOf(THIEVING, AGILITY))
}

/** Nothing but Hitpoints recovers in the maze, and boosts last until the player leaves it. */
internal fun Player.startMazeTimers() {
    clearSoftTimer(STAT_REGEN)
    clearSoftTimer(BOOST_RESTORE)
    softTimer(MAZE_TIMER, 1, afterInteractions = true)
}

/** Obstacles and traps use up levels, and nobody gets past them without enough of those. */
internal fun ProtectedAccess.spendLevels(stat: String, levels: Int): Boolean {
    if (stat(stat) < levels) return false
    statSub(stat, levels, percent = 0)
    return true
}

/** Undoes everything the maze did to a player. Safe to repeat. */
internal fun Player.leaveMaze() {
    clearSoftTimer(MAZE_TIMER)
    softTimer(STAT_REGEN, constants.stat_regen_interval)
    softTimer(BOOST_RESTORE, constants.stat_boost_restore_interval)
    statRestoreAll(listOf(PRAYER, THIEVING, AGILITY))
    inGallery = false
    for (obj in RoguesDen.TILES + RoguesDen.JEWEL + RoguesDen.FLASH_POWDER) {
        val count = inv.count(obj)
        if (count > 0) {
            invDel(inv, obj, count)
        }
    }
}

/** Brian also speaks to players who are nowhere near him. */
internal suspend fun Dialogue.brian(mesanim: MesAnimType, text: String) {
    chatNpcSpecific("Brian O'Richard", BRIAN, mesanim, text)
}
