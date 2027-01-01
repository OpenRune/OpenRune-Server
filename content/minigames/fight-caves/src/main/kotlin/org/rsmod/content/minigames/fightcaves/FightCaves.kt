package org.rsmod.content.minigames.fightcaves

import org.rsmod.api.enums.FightCavesEnums.fight_caves_death_exits
import org.rsmod.api.enums.FightCavesEnums.fight_caves_exits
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

    private val NORTH_WEST = CoordGrid(2378, 5106, 0)
    private val CENTRE = CoordGrid(2398, 5086, 0)
    private val SOUTH_EAST = CoordGrid(2418, 5081, 0)
    private val SOUTH_WEST = CoordGrid(2378, 5071, 0)
    private val SOUTH = CoordGrid(2403, 5071, 0)

    val RESUME_POINT = CoordGrid(2400, 5088, 0)

    val EXITS: List<CoordGrid> = fight_caves_exits.backing.values.filterNotNull()
    val DEATH_EXITS: List<CoordGrid> = fight_caves_death_exits.backing.values.filterNotNull()

    val HEALER_SPAWNS = listOf(NORTH_WEST, SOUTH_EAST, SOUTH_WEST, SOUTH)

    private val SPAWN_CYCLE =
        listOf(
            SOUTH_EAST, SOUTH_WEST, CENTRE, NORTH_WEST, SOUTH_WEST,
            SOUTH_EAST, SOUTH, NORTH_WEST, CENTRE, SOUTH_EAST,
            SOUTH_WEST, SOUTH, NORTH_WEST, CENTRE, SOUTH,
        )

    /**
     * Where in the spawn cycle a run entered during [epochMinute] starts. The rotation moves on
     * each minute in a 16 minute loop over 15 rotations, so one of them lasts two.
     */
    fun rotationAt(epochMinute: Long): Int = ((epochMinute % 16 + 12) % SPAWN_CYCLE.size).toInt()

    fun spawnPoint(wave: Int, index: Int, rotation: Int): CoordGrid =
        SPAWN_CYCLE[(wave - 1 + index + rotation) % SPAWN_CYCLE.size]

    fun consolationTokkul(completedWaves: Int): Int = completedWaves * (completedWaves + 1)
}
