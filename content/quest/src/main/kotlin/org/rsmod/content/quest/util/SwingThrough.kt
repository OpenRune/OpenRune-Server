package org.rsmod.content.quest.util

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.content.generic.locs.doors.DoorTranslations
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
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
    locRepo.swing(door.coords, door.shape, door.angle, openLeaf, turns = 1)
    forcedWalk(across, 1)
}

/**
 * As [swingThrough], with the left leaf turned the other way so the pair folds apart. The leaf the
 * player clicked moves first.
 */
internal suspend fun ProtectedAccess.swingDoubleThrough(
    locRepo: LocRepository,
    left: LocInfo?,
    leftOpen: String,
    right: LocInfo?,
    rightOpen: String,
    leftClicked: Boolean,
    across: CoordGrid,
    sound: String,
) {
    soundSynth(sound)
    val leaves = listOf(Triple(left, leftOpen, 3), Triple(right, rightOpen, 1))
    for ((leaf, open, turns) in if (leftClicked) leaves else leaves.asReversed()) {
        leaf?.let { locRepo.swing(it.coords, it.shape, it.angle, open, turns) }
    }
    forcedWalk(across, 1)
}

private fun LocRepository.swing(
    coords: CoordGrid,
    shape: LocShape,
    angle: LocAngle,
    openLeaf: String,
    turns: Int,
) {
    add(coords, INVISIBLE_WALL, DOOR_OPEN_TICKS, angle, shape)
    val opened = DoorTranslations.translateOpen(coords, shape, angle)
    add(opened, openLeaf, DOOR_OPEN_TICKS, angle.turn(turns), shape)
}

private const val INVISIBLE_WALL = "loc.inviswall"
private const val DOOR_OPEN_TICKS = 2
