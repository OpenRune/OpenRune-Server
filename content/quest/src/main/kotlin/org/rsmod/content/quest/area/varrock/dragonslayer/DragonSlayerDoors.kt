package org.rsmod.content.quest.area.varrock.dragonslayer

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

/**
 * Walks the player through a one-way quest door the way Jagex does it: the wall becomes an
 * invisible wall and the open leaf stands on the tile across the wall, turned a quarter clockwise.
 */
internal suspend fun ProtectedAccess.swingThrough(
    locRepo: LocRepository,
    door: BoundLocInfo,
    openLeaf: String,
    across: CoordGrid,
    sound: String,
) {
    soundSynth(sound)
    locRepo.change(door, INVISIBLE_WALL, DOOR_OPEN_TICKS)
    locRepo.add(
        door.coords.leafTile(door.angle),
        openLeaf,
        DOOR_OPEN_TICKS,
        door.angle.turn(1),
        LocShape.WallStraight,
    )
    forcedWalk(across, 1)
}

private fun CoordGrid.leafTile(angle: LocAngle): CoordGrid =
    when (angle) {
        LocAngle.West -> translateX(-1)
        LocAngle.North -> translateZ(1)
        LocAngle.East -> translateX(1)
        LocAngle.South -> translateZ(-1)
    }

private const val INVISIBLE_WALL = "loc.inviswall"
private const val DOOR_OPEN_TICKS = 2
