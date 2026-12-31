package org.rsmod.content.minigames.roguesden

import jakarta.inject.Inject
import org.rsmod.api.enums.NamedEnums.roguesden_gallery_ladders
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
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
        for ((coords, angleId) in roguesden_gallery_ladders) {
            val angle = LocAngle[checkNotNull(angleId)]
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

    private companion object {
        const val LADDER = "loc.roguesden_passage_down"
        const val MAZE_LEVEL = 1
        const val GALLERY_LEVEL = 2
    }
}
