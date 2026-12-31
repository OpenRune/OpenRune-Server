package org.rsmod.content.minigames.tearsofguthix

import org.rsmod.game.loc.LocAngle
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid

internal enum class Tears(val right: String, val left: String) {
    Blue("loc.tog_weeping_wall_good_r", "loc.tog_weeping_wall_good_l"),
    Green("loc.tog_weeping_wall_bad_r", "loc.tog_weeping_wall_bad_l"),
    None("loc.tog_weeping_wall_off_r", "loc.tog_weeping_wall_off_l"),
}

/** A wall that tears can run down, [facing] being the way a player looks who collects from it. */
internal class WeepingWall(
    val coords: CoordGrid,
    val angle: LocAngle,
    val facing: Direction,
    private val left: Boolean,
) {
    val standsAt: CoordGrid = coords.translate(-facing.xOff, -facing.zOff)

    fun loc(tears: Tears): String = if (left) tears.left else tears.right
}

internal val WALLS: List<WeepingWall> =
    listOf(
        WeepingWall(CoordGrid(3257, 9514, 2), LocAngle.North, Direction.South, left = false),
        WeepingWall(CoordGrid(3258, 9514, 2), LocAngle.North, Direction.South, left = true),
        WeepingWall(CoordGrid(3259, 9514, 2), LocAngle.North, Direction.South, left = false),
        WeepingWall(CoordGrid(3257, 9520, 2), LocAngle.South, Direction.North, left = true),
        WeepingWall(CoordGrid(3258, 9520, 2), LocAngle.South, Direction.North, left = false),
        WeepingWall(CoordGrid(3259, 9520, 2), LocAngle.South, Direction.North, left = true),
        WeepingWall(CoordGrid(3261, 9516, 2), LocAngle.West, Direction.East, left = false),
        WeepingWall(CoordGrid(3261, 9517, 2), LocAngle.West, Direction.East, left = true),
        WeepingWall(CoordGrid(3261, 9518, 2), LocAngle.West, Direction.East, left = false),
    )

/** Whether these coords are in the chasm around the cave. */
internal val CoordGrid.inChasm: Boolean
    get() = level == 2 && x in 3200..3263 && z in 9472..9535
