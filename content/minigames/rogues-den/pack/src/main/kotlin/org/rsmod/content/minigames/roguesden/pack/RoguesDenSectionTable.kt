package org.rsmod.content.minigames.roguesden.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import org.rsmod.map.CoordGrid

/**
 * How much experience a player gets for every drained level when leaving the maze.
 *
 * The wiki gives 12 for the safes and "a fraction, depending on distance into the maze" for the
 * rest. UNVERIFIED: only sections 1, 5, 9 and 10 were recorded. The others are spaced evenly in
 * between, and the areas split the route to the safes into twelve parts of similar length.
 */
object RoguesDenSectionTable {
    const val COL_XP_TENTHS = 0
    const val COL_AREAS = 1

    fun sections(): DBTable =
        dbTable("dbtable.roguesden_section", serverOnly = true) {
            column("xp_tenths", COL_XP_TENTHS, VarType.INT)
            column("areas", COL_AREAS, VarType.COORDGRID)

            /** Each area is its south-western tile followed by its north-eastern tile. */
            fun section(row: String, xpTenths: Int, vararg areas: Pair<CoordGrid, CoordGrid>) =
                row(row) {
                    column(COL_XP_TENTHS, xpTenths)
                    column(
                        COL_AREAS,
                        *areas.flatMap { (from, to) -> listOf(from.packed, to.packed) }.toTypedArray(),
                    )
                }

            section(
                "dbrow.roguesden_section_0",
                xpTenths = 0,
                tile(3042, 4992) to tile(3071, 5008),
            )
            section(
                "dbrow.roguesden_section_1",
                xpTenths = 3,
                tile(2992, 4992) to tile(3041, 5007),
            )
            section(
                "dbrow.roguesden_section_2",
                xpTenths = 7,
                tile(2944, 4992) to tile(2991, 5015),
            )
            section(
                "dbrow.roguesden_section_3",
                xpTenths = 11,
                tile(2944, 5016) to tile(2967, 5047),
                tile(2968, 5016) to tile(2975, 5023),
                tile(2976, 5016) to tile(2991, 5017),
            )
            section(
                "dbrow.roguesden_section_4",
                xpTenths = 14,
                tile(2944, 5048) to tile(2959, 5087),
                tile(2960, 5048) to tile(2967, 5071),
            )
            section(
                "dbrow.roguesden_section_5",
                xpTenths = 18,
                tile(2960, 5072) to tile(2983, 5087),
                tile(2984, 5080) to tile(3007, 5087),
                tile(2944, 5088) to tile(3007, 5119),
            )
            section(
                "dbrow.roguesden_section_6",
                xpTenths = 31,
                tile(3024, 5072) to tile(3031, 5079),
                tile(3008, 5080) to tile(3031, 5119),
            )
            section(
                "dbrow.roguesden_section_7",
                xpTenths = 45,
                tile(3032, 5064) to tile(3071, 5119),
            )
            section(
                "dbrow.roguesden_section_8",
                xpTenths = 58,
                tile(3032, 5040) to tile(3071, 5063),
            )
            section(
                "dbrow.roguesden_section_9",
                xpTenths = 72,
                tile(3016, 5009) to tile(3071, 5039),
                tile(2992, 5032) to tile(3015, 5039),
            )
            section(
                "dbrow.roguesden_section_10",
                xpTenths = 100,
                tile(2992, 5008) to tile(3015, 5031),
                tile(2976, 5018) to tile(2991, 5023),
                tile(2984, 5040) to tile(3007, 5079),
            )
            section(
                "dbrow.roguesden_section_11",
                xpTenths = 110,
                tile(2968, 5024) to tile(2991, 5039),
                tile(2968, 5040) to tile(2983, 5071),
                tile(3008, 5054) to tile(3031, 5071),
                tile(3008, 5072) to tile(3023, 5079),
            )
            section(
                "dbrow.roguesden_section_12",
                xpTenths = 120,
                tile(3008, 5040) to tile(3031, 5053),
            )
        }

    private fun tile(x: Int, z: Int): CoordGrid = CoordGrid(x, z, level = 1)
}
