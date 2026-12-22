package org.rsmod.content.minigames.fightcaves

import org.rsmod.map.CoordGrid

internal object FightCaves {
    const val FINAL_WAVE = 63
    const val COMPLETION_TOKKUL = 8032

    const val MASTER = "npc.tzhaar_fightcave_master"
    const val MASTER_NAME = "TzHaar-Mej-Jal"

    const val TOKKUL = "obj.tzhaar_token"
    const val FIRE_CAPE = "obj.tzhaar_cape_fire"

    const val HEAL_SYNTH = "synth.selfheal"
    const val HEAL_SEQ = "seq.lizard_cleric_heal"

    val OUTSIDE = CoordGrid(2438, 5170, 0)
    val DEATH_RESPAWN = CoordGrid(2437, 5172, 0)

    val HEALER_SPAWNS =
        listOf(
            CoordGrid(2379, 5072, 0),
            CoordGrid(2379, 5105, 0),
            CoordGrid(2403, 5072, 0),
            CoordGrid(2418, 5081, 0),
        )

    private val NORTH_WEST = CoordGrid(2378, 5106, 0)
    private val CENTRE = CoordGrid(2398, 5086, 0)
    private val SOUTH_EAST = CoordGrid(2418, 5081, 0)
    private val SOUTH_WEST = CoordGrid(2378, 5071, 0)
    private val SOUTH = CoordGrid(2403, 5071, 0)

    val ROTATION =
        listOf(
            NORTH_WEST, CENTRE, SOUTH_EAST, SOUTH_WEST, SOUTH,
            NORTH_WEST, CENTRE, SOUTH, SOUTH_EAST, SOUTH_WEST,
            CENTRE, NORTH_WEST, SOUTH_WEST, SOUTH_EAST, SOUTH,
        )

    fun spawnPoint(wave: Int, index: Int, rotation: Int): CoordGrid =
        ROTATION[(wave - 1 + index + rotation) % ROTATION.size]

    fun consolationTokkul(wave: Int): Int = if (wave < 2) 0 else wave * (wave + 1)
}
