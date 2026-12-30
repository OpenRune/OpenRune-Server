package org.rsmod.content.generic.locs.doors

import dev.openrune.types.aconverted.SynthType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

/**
 * Walks the player through a door the way Jagex does it: the wall becomes an invisible wall and
 * the open leaf stands on the tile across the wall, turned a quarter clockwise. A player who
 * clicked the door from the tile beside it steps in front of it first.
 */
public suspend fun ProtectedAccess.swingThrough(
    locRepo: LocRepository,
    door: BoundLocInfo,
    openLeaf: String,
    sound: String,
    openTicks: Int = DOOR_OPEN_TICKS,
) {
    swingThrough(locRepo, door, openLeaf, openTicks) { soundSynth(sound) }
}

public suspend fun ProtectedAccess.swingThrough(
    locRepo: LocRepository,
    door: BoundLocInfo,
    openLeaf: String,
    sound: SynthType,
    openTicks: Int = DOOR_OPEN_TICKS,
) {
    swingThrough(locRepo, door, openLeaf, openTicks) { soundSynth(sound) }
}

private suspend fun ProtectedAccess.swingThrough(
    locRepo: LocRepository,
    door: BoundLocInfo,
    openLeaf: String,
    openTicks: Int,
    playSound: ProtectedAccess.() -> Unit,
) {
    swingDoorThrough(door) {
        playSound()
        locRepo.swing(
            door.coords,
            door.shape,
            door.angle,
            openLeaf,
            turns = 1,
            openTicks = openTicks,
        )
    }
}

/**
 * As [swingThrough], with the left leaf turned the other way so the pair folds apart. The player
 * goes through the [clicked] leaf, which also moves first.
 *
 * [openTicks] counts the opening cycle, so the default returns the leaves the tick after they
 * swung; a gate the player should still see open on arrival needs the crossing plus a tail.
 */
public suspend fun ProtectedAccess.swingDoubleThrough(
    locRepo: LocRepository,
    left: LocInfo?,
    leftOpen: String,
    right: LocInfo?,
    rightOpen: String,
    clicked: BoundLocInfo,
    sound: String,
    openTicks: Int = DOOR_OPEN_TICKS,
) {
    swingDoorThrough(clicked) {
        soundSynth(sound)
        val leaves = listOf(Triple(left, leftOpen, 3), Triple(right, rightOpen, 1))
        val leftClicked = left?.coords == clicked.coords
        for ((leaf, open, turns) in if (leftClicked) leaves else leaves.asReversed()) {
            leaf?.let { locRepo.swing(it.coords, it.shape, it.angle, open, turns, openTicks) }
        }
    }
}

internal suspend fun ProtectedAccess.swingDoorThrough(
    clicked: BoundLocInfo,
    onOpen: () -> Unit,
) {
    val (near, far) = doorCrossing(coords, clicked.coords, clicked.shape, clicked.angle)
    stepInFront(near)
    onOpen()
    forcedWalk(far, 1)
}

/** The tile in front of the door on the side of [from], then the tile across the wall. */
public fun doorCrossing(
    from: CoordGrid,
    door: CoordGrid,
    shape: LocShape,
    angle: LocAngle,
): Pair<CoordGrid, CoordGrid> {
    val beyond = DoorTranslations.translateOpen(door, shape, angle)
    val towardsBeyond =
        (from.x - door.x) * (beyond.x - door.x) + (from.z - door.z) * (beyond.z - door.z)
    return if (towardsBeyond > 0) beyond to door else door to beyond
}

private suspend fun ProtectedAccess.stepInFront(near: CoordGrid) {
    if (coords != near) forcedWalk(near, 1)
}

private fun LocRepository.swing(
    coords: CoordGrid,
    shape: LocShape,
    angle: LocAngle,
    openLeaf: String,
    turns: Int,
    openTicks: Int = DOOR_OPEN_TICKS,
) {
    add(coords, INVISIBLE_WALL, openTicks, angle, shape)
    val opened = DoorTranslations.translateOpen(coords, shape, angle)
    add(opened, openLeaf, openTicks, angle.turn(turns), shape)
}

private const val INVISIBLE_WALL = "loc.inviswall"
private const val DOOR_OPEN_TICKS = 2
