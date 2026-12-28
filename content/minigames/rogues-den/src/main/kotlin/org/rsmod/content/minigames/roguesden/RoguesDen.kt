package org.rsmod.content.minigames.roguesden

import org.rsmod.map.CoordGrid

const val THIEVING = "stat.thieving"
const val AGILITY = "stat.agility"

object RoguesDen {
    const val JEWEL = "obj.roguesden_gem"
    const val FLASH_POWDER = "obj.roguesden_flash_powder"

    /** The Thieving and Agility level that Brian and Martin ask for. Boosts don't count. */
    const val LEVEL = 50

    // UNVERIFIED: the wiki only says that players return to the lobby.
    val LOBBY = CoordGrid(3056, 4988, level = 1)

    val TILES =
        listOf(
            "obj.roguesden_puzzle_mosaic_tile1",
            "obj.roguesden_puzzle_mosaic_tile2",
            "obj.roguesden_puzzle_mosaic_tile3",
            "obj.roguesden_puzzle_mosaic_tile4",
        )

    fun inMaze(coords: CoordGrid): Boolean =
        coords.level in 1..2 && coords.x in 2944..3071 && coords.z in 4992..5119
}
