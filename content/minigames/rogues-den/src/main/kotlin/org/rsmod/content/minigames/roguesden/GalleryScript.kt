package org.rsmod.content.minigames.roguesden

import jakarta.inject.Inject
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Behind each door is a single tile, from where a passageway leads up to the gallery.
 *
 * UNVERIFIED: the wiki has the messages and what leads where, but not how long the doors stay open,
 * where players arrive upstairs or whether they still get their experience.
 */
class GalleryScript
@Inject
constructor(
    private val doors: MazeDoors,
    private val sections: MazeSections,
    private val exit: MazeExit,
    private val locRepo: LocRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for ((coords, angle) in SUNKEN_LADDERS) {
            locRepo.add(coords, LADDER, Int.MAX_VALUE, angle, LocShape.CentrepieceStraight)
        }
        onOpLoc1("loc.roguesden_gallery_door") { open(it.loc) }
        onOpLoc1("loc.roguesden_passage_up") { goUp(it.loc) }
        onOpLoc1(LADDER) { exit.returnToLobby(this) }
        onOpLoc2(LADDER) { climbDown(it.loc) }
    }

    private suspend fun ProtectedAccess.open(door: BoundLocInfo) {
        arriveDelay()
        if (!door.isBefore(coords)) {
            mes(MazeDoorScript.WONT_OPEN)
            return
        }
        var entering = false
        startDialogue {
            mesbox(
                "This leads to the viewing gallery. You can leave the viewing area again by going " +
                    "down the ladder."
            )
            entering = choice2("Yes.", true, "No.", false, "Are you sure you want to enter?")
        }
        if (!entering) return
        sections.enterGallery(player)
        doors.passDoor(
            access = this,
            door = door,
            openLoc = "loc.roguesden_gallery_door_inactive",
            from = door.coords.step(door.angle),
            to = door.coords,
        )
    }

    private suspend fun ProtectedAccess.goUp(passage: BoundLocInfo) {
        arriveDelay()
        val behindLadder = passage.coords.step(passage.angle.opposite, 2)
        telejump(behindLadder.copy(level = GALLERY_LEVEL), TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.climbDown(ladder: BoundLocInfo) {
        arriveDelay()
        anim("seq.human_reachforladdertop")
        delay(1)
        val behindDoor = ladder.coords.step(ladder.angle, 2)
        telejump(behindDoor.copy(level = MAZE_LEVEL), TeleportType.Exempt)
    }

    internal companion object {
        private const val LADDER = "loc.roguesden_passage_down"
        private const val MAZE_LEVEL = 1
        private const val GALLERY_LEVEL = 2

        /**
         * The map links the tiles of these ladders to the level below, which puts them out of reach
         * for everyone in the gallery. They get a second ladder on the level that players are on.
         */
        // UNVERIFIED: how players get down there otherwise.
        val SUNKEN_LADDERS =
            mapOf(
                CoordGrid(2968, 5009, GALLERY_LEVEL) to LocAngle.South,
                CoordGrid(2987, 5035, GALLERY_LEVEL) to LocAngle.West,
                CoordGrid(3015, 5037, GALLERY_LEVEL) to LocAngle.North,
                CoordGrid(3029, 5040, GALLERY_LEVEL) to LocAngle.North,
                CoordGrid(3034, 5007, GALLERY_LEVEL) to LocAngle.South,
                CoordGrid(3057, 5005, GALLERY_LEVEL) to LocAngle.South,
            )
    }
}
