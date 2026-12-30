package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.constants.ConstantProvider
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import org.rsmod.map.CoordGrid

object ImplingSpawnTable {
    const val IMPLINGS = 0
    const val PRECURSOR = 1
    const val SPOTS = 0

    private fun weights(vararg entries: Pair<String, Int>) =
        entries.flatMap { (type, weight) -> listOf(ConstantProvider.getMapping(type), weight) }

    private val GIELINOR =
        listOf(
            CoordGrid(1254, 3559, 0),
            CoordGrid(1275, 3749, 0),
            CoordGrid(1705, 3479, 0),
            CoordGrid(2203, 3236, 0),
            CoordGrid(2331, 3639, 0),
            CoordGrid(2394, 3512, 0),
            CoordGrid(2459, 3418, 0),
            CoordGrid(2584, 2972, 0),
            CoordGrid(2592, 3252, 0),
            CoordGrid(2739, 3342, 0),
            CoordGrid(2841, 2928, 0),
            CoordGrid(2849, 3033, 0),
            CoordGrid(3018, 3523, 0),
            CoordGrid(3020, 3424, 0),
            CoordGrid(3143, 3231, 0),
            CoordGrid(3239, 3283, 0),
            CoordGrid(3292, 3265, 0),
            CoordGrid(3356, 3013, 0),
            CoordGrid(3408, 3125, 0),
            CoordGrid(3441, 3351, 0),
            CoordGrid(3454, 3486, 0),
            CoordGrid(3548, 3528, 0),
            CoordGrid(3677, 3321, 0),
            CoordGrid(2982, 3276, 0),
            CoordGrid(3169, 3001, 0),
            CoordGrid(2904, 3489, 0),
            CoordGrid(2646, 3421, 0),
            CoordGrid(2654, 3609, 0),
            CoordGrid(1616, 3701, 0),
            CoordGrid(3135, 3378, 0),
            CoordGrid(2727, 3768, 0),
            CoordGrid(2814, 3512, 0),
            CoordGrid(2470, 3217, 0),
            CoordGrid(2740, 3535, 0),
            CoordGrid(1600, 3837, 0),
            CoordGrid(2843, 3161, 0),
            CoordGrid(1525, 3520, 0),
            CoordGrid(3730, 3016, 0),
            CoordGrid(3765, 3798, 0),
            CoordGrid(2198, 2963, 0),
            CoordGrid(2526, 3101, 0),
            CoordGrid(2500, 2875, 0),
            CoordGrid(1328, 2971, 0),
            CoordGrid(1453, 3130, 0),
            CoordGrid(1721, 3001, 0),
            CoordGrid(1617, 3182, 0),
            CoordGrid(1288, 3168, 0),
            CoordGrid(1455, 3319, 0),
            CoordGrid(3160, 2488, 0),
        )

    private val PRIFDDINAS =
        listOf(
            CoordGrid(3290, 6117, 0),
            CoordGrid(3307, 6041, 0),
            CoordGrid(3210, 6110, 0),
            CoordGrid(3213, 6049, 0),
            CoordGrid(3237, 6102, 0),
            CoordGrid(3308, 6117, 0),
            CoordGrid(3240, 6046, 0),
            CoordGrid(3214, 6113, 0),
            CoordGrid(3290, 6049, 0),
            CoordGrid(3234, 6072, 0),
            CoordGrid(3240, 6120, 0),
            CoordGrid(3234, 6129, 0),
        )

    fun spawnTables() =
        dbTable("dbtable.impling_spawn_tables", serverOnly = true) {
            column("implings", IMPLINGS, VarType.NPC, VarType.INT)
            column("precursor", PRECURSOR, VarType.NPC)

            row("dbrow.impling_spawn_low") {
                column(
                    IMPLINGS,
                    weights(
                        "npc.ii_impling_type_1" to 20,
                        "npc.ii_impling_type_2" to 20,
                        "npc.ii_impling_type_3" to 20,
                        "npc.ii_impling_type_4" to 20,
                        "npc.ii_impling_type_5" to 10,
                        "npc.ii_impling_type_6" to 10,
                    ),
                )
                columnRSCM(PRECURSOR, "npc.ii_common_impling_precursor")
            }
            row("dbrow.impling_spawn_mid") {
                column(
                    IMPLINGS,
                    weights(
                        "npc.ii_impling_type_3" to 10,
                        "npc.ii_impling_type_4" to 10,
                        "npc.ii_impling_type_5" to 20,
                        "npc.ii_impling_type_6" to 37,
                        "npc.ii_impling_type_7" to 20,
                        "npc.ii_impling_type_8" to 2,
                        "npc.ii_impling_type_9" to 1,
                    ),
                )
                columnRSCM(PRECURSOR, "npc.ii_uncommon_impling_precursor")
            }
            row("dbrow.impling_spawn_high") {
                column(
                    IMPLINGS,
                    weights(
                        "npc.ii_impling_type_7" to 10,
                        "npc.ii_impling_type_8" to 50,
                        "npc.ii_impling_type_9" to 30,
                        "npc.ii_impling_type_10" to 10,
                        "npc.ii_impling_type_11" to 1,
                    ),
                )
                columnRSCM(PRECURSOR, "npc.ii_rare_impling_precursor")
            }
            row("dbrow.impling_spawn_high_puro_puro") {
                column(
                    IMPLINGS,
                    weights(
                        "npc.ii_impling_type_7_maze" to 150,
                        "npc.ii_impling_type_8_maze" to 114,
                        "npc.ii_impling_type_9_maze" to 27,
                        "npc.ii_impling_type_10_maze" to 9,
                        "npc.ii_impling_type_11_maze" to 1,
                    ),
                )
                columnRSCM(PRECURSOR, "npc.ii_rare_impling_precursor_maze")
            }
        }

    fun spawnPoints() =
        dbTable("dbtable.impling_spawn_points", serverOnly = true) {
            column("spots", SPOTS, VarType.COORDGRID)

            row("dbrow.impling_points_gielinor") { column(SPOTS, GIELINOR.map { it.packed }) }
            row("dbrow.impling_points_prifddinas") { column(SPOTS, PRIFDDINAS.map { it.packed }) }
        }
}
