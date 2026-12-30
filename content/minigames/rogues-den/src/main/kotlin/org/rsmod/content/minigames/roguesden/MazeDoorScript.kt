package org.rsmod.content.minigames.roguesden

import jakarta.inject.Inject
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class MazeDoorScript @Inject constructor(private val doors: MazeDoors) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.roguesden_obstacle_blocking_door_enter") { openGrill(it.loc) }
        onOpLoc1("loc.roguesden_passage_across") { crawl(it.loc) }
        onOpLoc1("loc.roguesden_obstacle_door") { pickLock(it.loc) }
    }

    private suspend fun ProtectedAccess.openGrill(grill: BoundLocInfo) {
        arriveDelay()
        if (grill.isBefore(coords)) {
            mes(WONT_OPEN)
            return
        }
        doors.passGrill(this, grill)
    }

    private suspend fun ProtectedAccess.crawl(passage: BoundLocInfo) {
        arriveDelay()
        telejump(passage.coords.step(passage.angle.opposite, PASSAGE_TILES), TeleportType.Exempt)
    }

    // UNVERIFIED: the wiki has the level and what the lock costs, but not the messages, how long
    // it takes or whether it can fail.
    private suspend fun ProtectedAccess.pickLock(door: BoundLocInfo) {
        arriveDelay()
        if (door.isBefore(coords)) {
            mes(WONT_OPEN)
            return
        }
        if (statBase(THIEVING) < LOCK_LEVEL) {
            mes("You need a Thieving level of $LOCK_LEVEL to pick this lock.")
            return
        }
        faceLoc(door)
        mes("You attempt to pick the lock.")
        anim("seq.human_picklock_chest")
        soundSynth("synth.rt_picklock")
        delay(LOCK_TICKS)
        if (!spendLevels(THIEVING, LOCK_COST)) {
            mes("You don't have enough Thieving skill left!")
            return
        }
        mes("You manage to pick the lock.")
        val inside = door.coords
        doors.passDoor(
            access = this,
            door = door,
            openLoc = "loc.roguesden_obstacle_door_inactive",
            from = inside,
            to = inside.step(door.angle),
        )
    }

    companion object {
        /** UNVERIFIED for grills and locked doors: the wiki has it for the gallery doors. */
        internal const val WONT_OPEN = "The door won't open!"

        private const val PASSAGE_TILES = 3
        private const val LOCK_LEVEL = 80
        private const val LOCK_COST = 10
        private const val LOCK_TICKS = 3
    }
}
