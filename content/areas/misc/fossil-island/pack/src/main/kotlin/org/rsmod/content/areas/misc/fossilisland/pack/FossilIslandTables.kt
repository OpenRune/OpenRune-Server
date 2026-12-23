package org.rsmod.content.areas.misc.fossilisland.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object FossilIslandTables {
    private const val SMALL = 0
    private const val MEDIUM = 1
    private const val LARGE = 2
    private const val RARE = 3
    private const val PLANT = 4

    private const val FOSSIL_OBJ = 0
    private const val FOSSIL_SIZE = 1
    private const val FOSSIL_STORAGE_SLOT = 2
    private const val FOSSIL_STORAGE_VARBIT = 3
    private const val FOSSIL_IDENTIFIED = 4

    private const val SIZE_ID = 0
    private const val SIZE_NAME = 1
    private const val SIZE_NUMULITES = 2
    private const val SIZE_BONE = 3
    private const val SIZE_BONE_XP = 4
    private const val SIZE_POOL_VARBIT = 5
    private const val SIZE_LOST_VARBIT = 6

    private const val BUILDING_LOC = 0
    private const val BUILDING_VARBIT = 1
    private const val BUILDING_LEVEL = 2
    private const val BUILDING_XP = 3
    private const val BUILDING_NAILS = 4
    private const val BUILDING_TOOL = 5
    private const val BUILDING_MATERIALS = 6
    private const val BUILDING_COUNTS = 7

    /** The storage slots are the keys of the client's own list, enum 1782. */
    fun fossils() =
        dbTable("dbtable.fossil_island_fossil", serverOnly = true) {
            column("fossil", FOSSIL_OBJ, VarType.OBJ)
            column("size", FOSSIL_SIZE, VarType.INT)
            column("storage_slot", FOSSIL_STORAGE_SLOT, VarType.INT)
            column("storage_varbit", FOSSIL_STORAGE_VARBIT, VarType.STRING)
            column("identified", FOSSIL_IDENTIFIED, VarType.BOOLEAN)

            fun fossil(row: String, slot: Int, size: Int, obj: String, storage: String) {
                row(row) {
                    columnRSCM(FOSSIL_OBJ, obj)
                    column(FOSSIL_SIZE, size)
                    column(FOSSIL_STORAGE_SLOT, slot)
                    column(FOSSIL_STORAGE_VARBIT, storage)
                    column(FOSSIL_IDENTIFIED, slot < FIRST_UNIDENTIFIED_SLOT)
                }
            }

            fossil(
                "dbrow.fossil_island_fossil_small_1",
                slot = 0,
                size = SMALL,
                obj = "obj.fossil_small_1",
                storage = "varbit.fossil_storage_small_1",
            )
            fossil(
                "dbrow.fossil_island_fossil_small_2",
                slot = 1,
                size = SMALL,
                obj = "obj.fossil_small_2",
                storage = "varbit.fossil_storage_small_2",
            )
            fossil(
                "dbrow.fossil_island_fossil_small_3",
                slot = 2,
                size = SMALL,
                obj = "obj.fossil_small_3",
                storage = "varbit.fossil_storage_small_3",
            )
            fossil(
                "dbrow.fossil_island_fossil_small_4",
                slot = 3,
                size = SMALL,
                obj = "obj.fossil_small_4",
                storage = "varbit.fossil_storage_small_4",
            )
            fossil(
                "dbrow.fossil_island_fossil_small_5",
                slot = 4,
                size = SMALL,
                obj = "obj.fossil_small_5",
                storage = "varbit.fossil_storage_small_5",
            )
            fossil(
                "dbrow.fossil_island_fossil_medium_1",
                slot = 5,
                size = MEDIUM,
                obj = "obj.fossil_medium_1",
                storage = "varbit.fossil_storage_medium_1",
            )
            fossil(
                "dbrow.fossil_island_fossil_medium_2",
                slot = 6,
                size = MEDIUM,
                obj = "obj.fossil_medium_2",
                storage = "varbit.fossil_storage_medium_2",
            )
            fossil(
                "dbrow.fossil_island_fossil_medium_3",
                slot = 7,
                size = MEDIUM,
                obj = "obj.fossil_medium_3",
                storage = "varbit.fossil_storage_medium_3",
            )
            fossil(
                "dbrow.fossil_island_fossil_medium_4",
                slot = 8,
                size = MEDIUM,
                obj = "obj.fossil_medium_4",
                storage = "varbit.fossil_storage_medium_4",
            )
            fossil(
                "dbrow.fossil_island_fossil_medium_5",
                slot = 9,
                size = MEDIUM,
                obj = "obj.fossil_medium_5",
                storage = "varbit.fossil_storage_medium_5",
            )
            fossil(
                "dbrow.fossil_island_fossil_large_1",
                slot = 10,
                size = LARGE,
                obj = "obj.fossil_large_1",
                storage = "varbit.fossil_storage_large_1",
            )
            fossil(
                "dbrow.fossil_island_fossil_large_2",
                slot = 11,
                size = LARGE,
                obj = "obj.fossil_large_2",
                storage = "varbit.fossil_storage_large_2",
            )
            fossil(
                "dbrow.fossil_island_fossil_large_3",
                slot = 12,
                size = LARGE,
                obj = "obj.fossil_large_3",
                storage = "varbit.fossil_storage_large_3",
            )
            fossil(
                "dbrow.fossil_island_fossil_large_4",
                slot = 13,
                size = LARGE,
                obj = "obj.fossil_large_4",
                storage = "varbit.fossil_storage_large_4",
            )
            fossil(
                "dbrow.fossil_island_fossil_large_5",
                slot = 14,
                size = LARGE,
                obj = "obj.fossil_large_5",
                storage = "varbit.fossil_storage_large_5",
            )
            fossil(
                "dbrow.fossil_island_fossil_plant_1",
                slot = 15,
                size = PLANT,
                obj = "obj.fossil_plant_1",
                storage = "varbit.fossil_storage_plant_1",
            )
            fossil(
                "dbrow.fossil_island_fossil_plant_2",
                slot = 16,
                size = PLANT,
                obj = "obj.fossil_plant_2",
                storage = "varbit.fossil_storage_plant_2",
            )
            fossil(
                "dbrow.fossil_island_fossil_plant_3",
                slot = 17,
                size = PLANT,
                obj = "obj.fossil_plant_3",
                storage = "varbit.fossil_storage_plant_3",
            )
            fossil(
                "dbrow.fossil_island_fossil_plant_4",
                slot = 18,
                size = PLANT,
                obj = "obj.fossil_plant_4",
                storage = "varbit.fossil_storage_plant_4",
            )
            fossil(
                "dbrow.fossil_island_fossil_plant_5",
                slot = 19,
                size = PLANT,
                obj = "obj.fossil_plant_5",
                storage = "varbit.fossil_storage_plant_5",
            )
            fossil(
                "dbrow.fossil_island_fossil_rare_1",
                slot = 20,
                size = RARE,
                obj = "obj.fossil_rare_1",
                storage = "varbit.fossil_storage_rare_1",
            )
            fossil(
                "dbrow.fossil_island_fossil_rare_2",
                slot = 21,
                size = RARE,
                obj = "obj.fossil_rare_2",
                storage = "varbit.fossil_storage_rare_2",
            )
            fossil(
                "dbrow.fossil_island_fossil_rare_3",
                slot = 22,
                size = RARE,
                obj = "obj.fossil_rare_3",
                storage = "varbit.fossil_storage_rare_3",
            )
            fossil(
                "dbrow.fossil_island_fossil_rare_4",
                slot = 23,
                size = RARE,
                obj = "obj.fossil_rare_4",
                storage = "varbit.fossil_storage_rare_4",
            )
            fossil(
                "dbrow.fossil_island_fossil_rare_5",
                slot = 24,
                size = RARE,
                obj = "obj.fossil_rare_5",
                storage = "varbit.fossil_storage_rare_5",
            )
            fossil(
                "dbrow.fossil_island_fossil_rare_6",
                slot = 25,
                size = RARE,
                obj = "obj.fossil_rare_6",
                storage = "varbit.fossil_storage_rare_6",
            )
            fossil(
                "dbrow.fossil_island_fossil_small_unid",
                slot = 26,
                size = SMALL,
                obj = "obj.fossil_small_unid",
                storage = "varbit.fossil_storage_small_unid",
            )
            fossil(
                "dbrow.fossil_island_fossil_medium_unid",
                slot = 27,
                size = MEDIUM,
                obj = "obj.fossil_medium_unid",
                storage = "varbit.fossil_storage_medium_unid",
            )
            fossil(
                "dbrow.fossil_island_fossil_large_unid",
                slot = 28,
                size = LARGE,
                obj = "obj.fossil_large_unid",
                storage = "varbit.fossil_storage_large_unid",
            )
            fossil(
                "dbrow.fossil_island_fossil_rare_unid",
                slot = 29,
                size = RARE,
                obj = "obj.fossil_rare_unid",
                storage = "varbit.fossil_storage_rare_unid",
            )
        }

    fun sizes() =
        dbTable("dbtable.fossil_island_fossil_size", serverOnly = true) {
            column("size", SIZE_ID, VarType.INT)
            column("name", SIZE_NAME, VarType.STRING)
            column("numulites", SIZE_NUMULITES, VarType.INT)
            column("bone", SIZE_BONE, VarType.OBJ)
            column("bone_xp", SIZE_BONE_XP, VarType.INT)
            column("pool_varbit", SIZE_POOL_VARBIT, VarType.STRING)
            column("lost_varbit", SIZE_LOST_VARBIT, VarType.STRING)

            row("dbrow.fossil_island_size_small") {
                column(SIZE_ID, SMALL)
                column(SIZE_NAME, "Small")
                column(SIZE_NUMULITES, 100)
                columnRSCM(SIZE_BONE, "obj.fossil_enriched_bone_small")
                column(SIZE_BONE_XP, 500)
                column(SIZE_POOL_VARBIT, "varbit.fossil_pool_small")
                column(SIZE_LOST_VARBIT, "varbit.fossil_pool_degraded_small")
            }
            row("dbrow.fossil_island_size_medium") {
                column(SIZE_ID, MEDIUM)
                column(SIZE_NAME, "Medium")
                column(SIZE_NUMULITES, 200)
                columnRSCM(SIZE_BONE, "obj.fossil_enriched_bone_medium")
                column(SIZE_BONE_XP, 1000)
                column(SIZE_POOL_VARBIT, "varbit.fossil_pool_medium")
                column(SIZE_LOST_VARBIT, "varbit.fossil_pool_degraded_medium")
            }
            row("dbrow.fossil_island_size_large") {
                column(SIZE_ID, LARGE)
                column(SIZE_NAME, "Large")
                column(SIZE_NUMULITES, 300)
                columnRSCM(SIZE_BONE, "obj.fossil_enriched_bone_large")
                column(SIZE_BONE_XP, 1500)
                column(SIZE_POOL_VARBIT, "varbit.fossil_pool_large")
                column(SIZE_LOST_VARBIT, "varbit.fossil_pool_degraded_large")
            }
            row("dbrow.fossil_island_size_rare") {
                column(SIZE_ID, RARE)
                column(SIZE_NAME, "Rare")
                column(SIZE_NUMULITES, 500)
                columnRSCM(SIZE_BONE, "obj.fossil_enriched_bone_rare")
                column(SIZE_BONE_XP, 2500)
                column(SIZE_POOL_VARBIT, "varbit.fossil_pool_rare")
                column(SIZE_LOST_VARBIT, "varbit.fossil_pool_degraded_rare")
            }
            row("dbrow.fossil_island_size_plant") {
                column(SIZE_ID, PLANT)
                column(SIZE_NAME, "Plant")
                column(SIZE_NUMULITES, 200)
            }
        }

    /** Everything takes a hammer as well; the nails can be of any one metal. */
    fun buildings() =
        dbTable("dbtable.museum_camp_building", serverOnly = true) {
            column("loc", BUILDING_LOC, VarType.LOC)
            column("built_varbit", BUILDING_VARBIT, VarType.STRING)
            column("level", BUILDING_LEVEL, VarType.INT)
            column("xp", BUILDING_XP, VarType.INT)
            column("nails", BUILDING_NAILS, VarType.INT)
            column("tool", BUILDING_TOOL, VarType.OBJ)
            column("materials", BUILDING_MATERIALS, VarType.OBJ)
            column("counts", BUILDING_COUNTS, VarType.INT)

            row("dbrow.museum_camp_cleaning_bench") {
                columnRSCM(BUILDING_LOC, "loc.fossil_cleaning_bench_notbuilt")
                column(BUILDING_VARBIT, "varbit.fossil_bench")
                column(BUILDING_LEVEL, 5)
                column(BUILDING_XP, 100)
                column(BUILDING_NAILS, 5)
                columnRSCM(BUILDING_MATERIALS, "obj.woodplank")
                column(BUILDING_COUNTS, 5)
            }
            row("dbrow.museum_camp_bank_chest") {
                columnRSCM(BUILDING_LOC, "loc.fossil_bank_chest_notbuilt")
                column(BUILDING_VARBIT, "varbit.fossil_bank")
                column(BUILDING_LEVEL, 21)
                column(BUILDING_XP, 250)
                column(BUILDING_NAILS, 5)
                columnRSCM(BUILDING_MATERIALS, "obj.plank_oak", "obj.iron_bar")
                column(BUILDING_COUNTS, 2, 1)
            }
            row("dbrow.museum_camp_well") {
                columnRSCM(BUILDING_LOC, "loc.fossil_well_notbuilt")
                column(BUILDING_VARBIT, "varbit.fossil_well")
                column(BUILDING_LEVEL, 22)
                column(BUILDING_XP, 500)
                column(BUILDING_NAILS, 5)
                columnRSCM(BUILDING_MATERIALS, "obj.plank_oak", "obj.rope", "obj.bucket_empty")
                column(BUILDING_COUNTS, 2, 1, 1)
            }
            row("dbrow.museum_camp_range") {
                columnRSCM(BUILDING_LOC, "loc.fossil_range_notbuilt")
                column(BUILDING_VARBIT, "varbit.fossil_range")
                column(BUILDING_LEVEL, 24)
                column(BUILDING_XP, 800)
                column(BUILDING_NAILS, 0)
                columnRSCM(BUILDING_TOOL, "obj.tinderbox")
                columnRSCM(BUILDING_MATERIALS, "obj.softclay", "obj.iron_bar", "obj.logs")
                column(BUILDING_COUNTS, 3, 1, 2)
            }
            row("dbrow.museum_camp_spinning_wheel") {
                columnRSCM(BUILDING_LOC, "loc.fossil_spinning_wheel_notbuilt")
                column(BUILDING_VARBIT, "varbit.fossil_spinning_wheel")
                column(BUILDING_LEVEL, 28)
                column(BUILDING_XP, 1000)
                column(BUILDING_NAILS, 5)
                columnRSCM(BUILDING_MATERIALS, "obj.plank_oak")
                column(BUILDING_COUNTS, 4)
            }
            row("dbrow.museum_camp_loom") {
                columnRSCM(BUILDING_LOC, "loc.fossil_loom_notbuilt")
                column(BUILDING_VARBIT, "varbit.fossil_loom")
                column(BUILDING_LEVEL, 29)
                column(BUILDING_XP, 1000)
                column(BUILDING_NAILS, 5)
                columnRSCM(BUILDING_MATERIALS, "obj.plank_oak", "obj.rope")
                column(BUILDING_COUNTS, 2, 1)
            }
        }

    private const val FIRST_UNIDENTIFIED_SLOT = 26
}
