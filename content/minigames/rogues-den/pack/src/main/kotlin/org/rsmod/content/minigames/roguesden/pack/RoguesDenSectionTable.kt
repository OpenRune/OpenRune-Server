package org.rsmod.content.minigames.roguesden.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import org.rsmod.map.CoordGrid

/**
 * How much experience a player gets for every drained level when leaving the maze.
 *
 * UNVERIFIED: the wiki gives 12 for the safes and only "a fraction, depending on distance into the
 * maze" before them. The areas split the route to the safes into twelve parts of similar length.
 */
object RoguesDenSectionTable {
    const val COL_EXPERIENCE = 0
    const val COL_AREAS = 1

    fun sections(): DBTable =
        dbTable("dbtable.roguesden_section", serverOnly = true) {
            column("experience", COL_EXPERIENCE, VarType.INT)
            column("areas", COL_AREAS, VarType.COORDGRID)

            /** Each area is its south-western tile followed by its north-eastern tile. */
            fun section(row: String, experience: Int, vararg areas: Pair<CoordGrid, CoordGrid>) =
                row(row) {
                    column(COL_EXPERIENCE, experience)
                    column(
                        COL_AREAS,
                        *areas.flatMap { (from, to) -> listOf(from.packed, to.packed) }.toTypedArray(),
                    )
                }

            section(
                "dbrow.roguesden_section_0",
                experience = 0,
                tile(3042, 4992) to tile(3071, 5008),
            )
            section(
                "dbrow.roguesden_section_1",
                experience = 1,
                tile(2992, 4992) to tile(3041, 5007),
            )
            section(
                "dbrow.roguesden_section_2",
                experience = 2,
                tile(2944, 4992) to tile(2991, 5015),
            )
            section(
                "dbrow.roguesden_section_3",
                experience = 3,
                tile(2944, 5016) to tile(2967, 5047),
                tile(2968, 5016) to tile(2975, 5023),
                tile(2976, 5016) to tile(2991, 5017),
            )
            section(
                "dbrow.roguesden_section_4",
                experience = 4,
                tile(2944, 5048) to tile(2959, 5087),
                tile(2960, 5048) to tile(2967, 5071),
            )
            section(
                "dbrow.roguesden_section_5",
                experience = 5,
                tile(2960, 5072) to tile(2983, 5087),
                tile(2984, 5080) to tile(3007, 5087),
                tile(2944, 5088) to tile(3007, 5119),
            )
            section(
                "dbrow.roguesden_section_6",
                experience = 6,
                tile(3024, 5072) to tile(3031, 5079),
                tile(3008, 5080) to tile(3031, 5119),
            )
            section(
                "dbrow.roguesden_section_7",
                experience = 7,
                tile(3032, 5064) to tile(3071, 5119),
            )
            section(
                "dbrow.roguesden_section_8",
                experience = 8,
                tile(3032, 5040) to tile(3071, 5063),
            )
            section(
                "dbrow.roguesden_section_9",
                experience = 9,
                tile(3016, 5009) to tile(3071, 5039),
                tile(2992, 5032) to tile(3015, 5039),
            )
            section(
                "dbrow.roguesden_section_10",
                experience = 10,
                tile(2992, 5008) to tile(3015, 5031),
                tile(2976, 5018) to tile(2991, 5023),
                tile(2984, 5040) to tile(3007, 5079),
            )
            section(
                "dbrow.roguesden_section_11",
                experience = 11,
                tile(2968, 5024) to tile(2991, 5039),
                tile(2968, 5040) to tile(2983, 5071),
                tile(3008, 5054) to tile(3031, 5071),
                tile(3008, 5072) to tile(3023, 5079),
            )
            section(
                "dbrow.roguesden_section_12",
                experience = 12,
                tile(3008, 5040) to tile(3031, 5053),
            )
        }

    private fun tile(x: Int, z: Int): CoordGrid = CoordGrid(x, z, level = 1)
}
