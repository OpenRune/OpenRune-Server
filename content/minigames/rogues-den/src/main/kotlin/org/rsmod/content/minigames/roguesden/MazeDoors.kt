package org.rsmod.content.minigames.roguesden

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

/** The doors of the maze only let players through in one direction. */
@Singleton
class MazeDoors
@Inject
constructor(private val locRepo: LocRepository, private val worldRepo: WorldRepository) {
    /** Lifts [grill] for the player, who has to stand on the side that it opens to. */
    suspend fun passGrill(access: ProtectedAccess, grill: BoundLocInfo): Unit =
        with(access) {
            locRepo.change(grill, "loc.roguesden_obstacle_blocking_door_noentry", OPEN_TICKS)
            soundSynth("synth.sliding_grate")
            cross(grill.coords, grill.coords.step(grill.angle))
            faceLoc(grill)
        }

    /** Leads the player from [from] to [to] through a [door] that swings open for a moment. */
    suspend fun passDoor(
        access: ProtectedAccess,
        door: BoundLocInfo,
        openLoc: String,
        from: CoordGrid,
        to: CoordGrid,
    ): Unit =
        with(access) {
            val openCoords = door.coords.step(door.angle)
            locRepo.del(door, OPEN_TICKS)
            locRepo.add(openCoords, openLoc, OPEN_TICKS, door.turnAngle(), door.shape)
            soundSynth("synth.big_wooden_door_open")
            cross(from, to)
        }

    /** Has a [door] with a puzzle let the player through, which it does without swinging open. */
    suspend fun passPuzzleDoor(access: ProtectedAccess, door: BoundLocInfo): Unit =
        with(access) {
            anim("seq.roguesden_player_enchant_door")
            soundSynth("synth.rogue_magic_door")
            locAnim(worldRepo, door, "seq.rogue_magic_door")
            delay(OPEN_TICKS)
            cross(door.coords, door.coords.step(door.angle))
        }

    /** A wall can also be reached from beside it, which takes a step in front of the door first. */
    private suspend fun ProtectedAccess.cross(from: CoordGrid, to: CoordGrid) {
        if (coords == from) {
            forcedWalk(to, crossTiles = 1)
        } else {
            forcedWalk(listOf(from, to), crossTiles = 2)
        }
    }

    private companion object {
        const val OPEN_TICKS = 2
    }
}
