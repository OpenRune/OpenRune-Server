package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object HerbiboarLegsTable {
    const val FROM_LOC = 0
    const val TRAIL = 1
    const val DIR = 2
    const val TO_LOCS = 3
    const val END_TUNNEL = 4

    private const val A_MUSHROOM = "loc.hunting_trail_clue9_1"
    private const val A_PATCH = "loc.hunting_trail_clue10_5"
    private const val B_SEAWEED = "loc.hunting_trail_clue9_4"
    private const val C_MUSHROOM = "loc.hunting_trail_clue10_4"
    private const val C_PATCH = "loc.hunting_trail_clue9_0"
    private const val D_PATCH = "loc.hunting_trail_clue9_3"
    private const val D_SEAWEED = "loc.hunting_trail_clue11_0"
    private const val E_MUSHROOM = "loc.hunting_trail_clue9_6"
    private const val E_PATCH = "loc.hunting_trail_clue10_8"
    private const val F_MUSHROOM = "loc.hunting_trail_clue9_2"
    private const val F_PATCH = "loc.hunting_trail_clue10_1"
    private const val G_MUSHROOM = "loc.hunting_trail_clue9_8"
    private const val G_PATCH = "loc.hunting_trail_clue10_0"
    private const val H_SEAWEED_EAST = "loc.hunting_trail_clue9_9"
    private const val H_SEAWEED_WEST = "loc.hunting_trail_clue10_9"
    private const val I_MUSHROOM = "loc.hunting_trail_clue9_7"
    private const val I_PATCH = "loc.hunting_trail_clue10_6"
    private const val J_PATCH = "loc.hunting_trail_clue10_3"
    private const val K_PATCH = "loc.hunting_trail_clue10_2"
    private const val START_MIDDLE = "loc.hunting_trail_spawn_fossil1"
    private const val START_GHOST_MUSHROOM = "loc.hunting_trail_spawn_fossil2"
    private const val START_CAMP_ENTRANCE = "loc.hunting_trail_spawn_fossil3"
    private const val START_LEPRECHAUN = "loc.hunting_trail_spawn_fossil4"
    private const val START_DRIFTWOOD = "loc.hunting_trail_spawn_fossil5"

    private val AREA_A = listOf(A_MUSHROOM, A_PATCH)
    private val AREA_C = listOf(C_MUSHROOM, C_PATCH)
    private val AREA_D = listOf(D_PATCH, D_SEAWEED)
    private val AREA_E = listOf(E_MUSHROOM, E_PATCH)
    private val AREA_F = listOf(F_MUSHROOM, F_PATCH)
    private val AREA_G = listOf(G_MUSHROOM, G_PATCH)
    private val AREA_H = listOf(H_SEAWEED_EAST, H_SEAWEED_WEST)
    private val AREA_I = listOf(I_MUSHROOM, I_PATCH)

    private data class Leg(
        val row: String,
        val from: String,
        val trail: String,
        val dir: Int,
        val to: List<String>,
        val endTunnel: Int,
    )

    private val LEGS =
        listOf(
            Leg(
                "dbrow.herbiboar_leg_0",
                A_MUSHROOM,
                "varbit.hunting_trail_state9_5",
                1,
                listOf(B_SEAWEED),
                0,
            ),
            Leg(
                "dbrow.herbiboar_leg_1",
                A_MUSHROOM,
                "varbit.hunting_trail_state9_6",
                1,
                listOf(E_MUSHROOM),
                0,
            ),
            Leg(
                "dbrow.herbiboar_leg_2",
                A_PATCH,
                "varbit.hunting_trail_state9_1",
                2,
                emptyList(),
                8,
            ),
            Leg("dbrow.herbiboar_leg_3", B_SEAWEED, "varbit.hunting_trail_state9_4", 2, AREA_C, 5),
            Leg("dbrow.herbiboar_leg_4", B_SEAWEED, "varbit.hunting_trail_state9_5", 2, AREA_A, 0),
            Leg(
                "dbrow.herbiboar_leg_5",
                B_SEAWEED,
                "varbit.hunting_trail_state10_1",
                1,
                emptyList(),
                5,
            ),
            Leg("dbrow.herbiboar_leg_6", B_SEAWEED, "varbit.hunting_trail_state10_2", 1, AREA_D, 4),
            Leg(
                "dbrow.herbiboar_leg_7",
                C_MUSHROOM,
                "varbit.hunting_trail_state9_0",
                2,
                emptyList(),
                8,
            ),
            Leg(
                "dbrow.herbiboar_leg_8",
                C_PATCH,
                "varbit.hunting_trail_state9_3",
                1,
                listOf(D_PATCH),
                4,
            ),
            Leg(
                "dbrow.herbiboar_leg_9",
                C_PATCH,
                "varbit.hunting_trail_state9_4",
                1,
                listOf(B_SEAWEED),
                0,
            ),
            Leg(
                "dbrow.herbiboar_leg_10",
                D_PATCH,
                "varbit.hunting_trail_state9_9",
                1,
                listOf(H_SEAWEED_EAST),
                0,
            ),
            Leg("dbrow.herbiboar_leg_11", D_PATCH, "varbit.hunting_trail_state10_0", 1, AREA_G, 0),
            Leg("dbrow.herbiboar_leg_12", D_SEAWEED, "varbit.hunting_trail_state9_3", 2, AREA_C, 5),
            Leg(
                "dbrow.herbiboar_leg_13",
                D_SEAWEED,
                "varbit.hunting_trail_state10_2",
                2,
                listOf(B_SEAWEED),
                0,
            ),
            Leg(
                "dbrow.herbiboar_leg_14",
                E_MUSHROOM,
                "varbit.hunting_trail_state10_3",
                1,
                AREA_F,
                9,
            ),
            Leg(
                "dbrow.herbiboar_leg_15",
                E_MUSHROOM,
                "varbit.hunting_trail_state10_4",
                1,
                listOf(I_MUSHROOM),
                0,
            ),
            Leg("dbrow.herbiboar_leg_16", E_PATCH, "varbit.hunting_trail_state9_6", 2, AREA_A, 0),
            Leg(
                "dbrow.herbiboar_leg_17",
                F_MUSHROOM,
                "varbit.hunting_trail_state9_7",
                1,
                AREA_I,
                0,
            ),
            Leg(
                "dbrow.herbiboar_leg_18",
                F_MUSHROOM,
                "varbit.hunting_trail_state9_8",
                1,
                listOf(G_MUSHROOM),
                0,
            ),
            Leg(
                "dbrow.herbiboar_leg_19",
                F_MUSHROOM,
                "varbit.hunting_trail_state10_3",
                2,
                AREA_E,
                0,
            ),
            Leg(
                "dbrow.herbiboar_leg_20",
                F_PATCH,
                "varbit.hunting_trail_state9_2",
                2,
                emptyList(),
                8,
            ),
            Leg(
                "dbrow.herbiboar_leg_21",
                G_MUSHROOM,
                "varbit.hunting_trail_state10_0",
                2,
                AREA_D,
                4,
            ),
            Leg(
                "dbrow.herbiboar_leg_22",
                G_MUSHROOM,
                "varbit.hunting_trail_state10_7",
                1,
                emptyList(),
                3,
            ),
            Leg(
                "dbrow.herbiboar_leg_23",
                G_PATCH,
                "varbit.hunting_trail_state9_8",
                2,
                listOf(F_MUSHROOM),
                9,
            ),
            Leg(
                "dbrow.herbiboar_leg_24",
                H_SEAWEED_EAST,
                "varbit.hunting_trail_state10_8",
                1,
                listOf(J_PATCH),
                6,
            ),
            Leg(
                "dbrow.herbiboar_leg_25",
                H_SEAWEED_EAST,
                "varbit.hunting_trail_state10_9",
                1,
                emptyList(),
                7,
            ),
            Leg(
                "dbrow.herbiboar_leg_26",
                H_SEAWEED_WEST,
                "varbit.hunting_trail_state9_9",
                2,
                AREA_D,
                4,
            ),
            Leg(
                "dbrow.herbiboar_leg_27",
                H_SEAWEED_WEST,
                "varbit.hunting_trail_state11_0",
                1,
                AREA_G,
                0,
            ),
            Leg(
                "dbrow.herbiboar_leg_28",
                I_MUSHROOM,
                "varbit.hunting_trail_state10_5",
                1,
                listOf(K_PATCH),
                2,
            ),
            Leg(
                "dbrow.herbiboar_leg_29",
                I_MUSHROOM,
                "varbit.hunting_trail_state10_6",
                1,
                emptyList(),
                1,
            ),
            Leg("dbrow.herbiboar_leg_30", I_PATCH, "varbit.hunting_trail_state9_7", 2, AREA_F, 9),
            Leg("dbrow.herbiboar_leg_31", I_PATCH, "varbit.hunting_trail_state10_4", 2, AREA_E, 0),
            Leg("dbrow.herbiboar_leg_32", J_PATCH, "varbit.hunting_trail_state10_8", 2, AREA_H, 0),
            Leg("dbrow.herbiboar_leg_33", J_PATCH, "varbit.hunting_trail_state11_3", 1, AREA_D, 4),
            Leg(
                "dbrow.herbiboar_leg_34",
                K_PATCH,
                "varbit.hunting_trail_state10_5",
                2,
                listOf(I_PATCH),
                0,
            ),
            Leg(
                "dbrow.herbiboar_leg_35",
                K_PATCH,
                "varbit.hunting_trail_state11_1",
                1,
                emptyList(),
                1,
            ),
            Leg(
                "dbrow.herbiboar_leg_36",
                K_PATCH,
                "varbit.hunting_trail_state11_2",
                1,
                listOf(J_PATCH),
                6,
            ),
            Leg(
                "dbrow.herbiboar_leg_37",
                START_MIDDLE,
                "varbit.hunting_trail_state9_0",
                1,
                listOf(C_PATCH),
                5,
            ),
            Leg(
                "dbrow.herbiboar_leg_38",
                START_MIDDLE,
                "varbit.hunting_trail_state9_1",
                1,
                listOf(A_MUSHROOM),
                0,
            ),
            Leg(
                "dbrow.herbiboar_leg_39",
                START_MIDDLE,
                "varbit.hunting_trail_state9_2",
                1,
                listOf(F_MUSHROOM),
                9,
            ),
            Leg(
                "dbrow.herbiboar_leg_40",
                START_GHOST_MUSHROOM,
                "varbit.hunting_trail_state11_1",
                2,
                listOf(K_PATCH),
                2,
            ),
            Leg(
                "dbrow.herbiboar_leg_41",
                START_GHOST_MUSHROOM,
                "varbit.hunting_trail_state10_6",
                2,
                listOf(I_PATCH),
                0,
            ),
            Leg(
                "dbrow.herbiboar_leg_42",
                START_CAMP_ENTRANCE,
                "varbit.hunting_trail_state10_5",
                2,
                listOf(I_PATCH),
                0,
            ),
            Leg(
                "dbrow.herbiboar_leg_43",
                START_CAMP_ENTRANCE,
                "varbit.hunting_trail_state11_2",
                1,
                listOf(J_PATCH),
                6,
            ),
            Leg(
                "dbrow.herbiboar_leg_44",
                START_LEPRECHAUN,
                "varbit.hunting_trail_state10_7",
                2,
                AREA_G,
                0,
            ),
            Leg(
                "dbrow.herbiboar_leg_45",
                START_DRIFTWOOD,
                "varbit.hunting_trail_state10_9",
                2,
                listOf(H_SEAWEED_WEST),
                0,
            ),
            Leg(
                "dbrow.herbiboar_leg_46",
                C_MUSHROOM,
                "varbit.hunting_trail_state10_1",
                2,
                listOf(B_SEAWEED),
                0,
            ),
            Leg("dbrow.herbiboar_leg_47", G_PATCH, "varbit.hunting_trail_state11_0", 2, AREA_H, 0),
        )

    fun herbiboarLegs() =
        dbTable("dbtable.herbiboar_legs", serverOnly = true) {
            column("from_loc", FROM_LOC, VarType.LOC)
            column("trail", TRAIL, VarType.STRING)
            column("dir", DIR, VarType.INT)
            column("to_locs", TO_LOCS, VarType.LOC)
            column("end_tunnel", END_TUNNEL, VarType.INT)

            for (leg in LEGS) {
                row(leg.row) {
                    columnRSCM(FROM_LOC, leg.from)
                    column(TRAIL, leg.trail)
                    column(DIR, leg.dir)
                    if (leg.to.isNotEmpty()) columnRSCM(TO_LOCS, *leg.to.toTypedArray())
                    column(END_TUNNEL, leg.endTunnel)
                }
            }
        }
}

object HerbiboarHerbsTable {
    const val HERB = 0
    const val LOW = 1
    const val HIGH = 2
    const val ORDER = 3

    private data class Herb(
        val row: String,
        val order: Int,
        val obj: String,
        val low: Int,
        val high: Int,
    )

    private val HERBS =
        listOf(
            Herb("dbrow.herbiboar_herb_ranarr", 1, "obj.unidentified_ranarr", -10, 20),
            Herb("dbrow.herbiboar_herb_torstol", 2, "obj.unidentified_torstol", -70, 20),
            Herb("dbrow.herbiboar_herb_snapdragon", 3, "obj.unidentified_snapdragon", -60, 20),
            Herb("dbrow.herbiboar_herb_dwarf_weed", 4, "obj.unidentified_dwarf_weed", -50, 30),
            Herb("dbrow.herbiboar_herb_lantadyme", 5, "obj.unidentified_lantadyme", -30, 40),
            Herb("dbrow.herbiboar_herb_cadantine", 6, "obj.unidentified_cadantine", -10, 50),
            Herb("dbrow.herbiboar_herb_kwuarm", 7, "obj.unidentified_kwuarm", 10, 60),
            Herb("dbrow.herbiboar_herb_avantoe", 8, "obj.unidentified_avantoe", 20, 60),
            Herb("dbrow.herbiboar_herb_irit", 9, "obj.unidentified_irit", 30, 70),
            Herb("dbrow.herbiboar_herb_tarromin", 10, "obj.unidentified_tarromin", 70, -20),
            Herb("dbrow.herbiboar_herb_harralander", 11, "obj.unidentified_harralander", 100, -30),
            Herb("dbrow.herbiboar_herb_marentill", 12, "obj.unidentified_marentill", 170, -40),
            Herb("dbrow.herbiboar_herb_guam", 13, "obj.unidentified_guam", 256, 256),
        )

    fun herbiboarHerbs() =
        dbTable("dbtable.herbiboar_herbs", serverOnly = true) {
            column("herb", HERB, VarType.OBJ)
            column("low", LOW, VarType.INT)
            column("high", HIGH, VarType.INT)
            column("order", ORDER, VarType.INT)

            for ((row, order, obj, low, high) in HERBS) {
                row(row) {
                    columnRSCM(HERB, obj)
                    column(LOW, low)
                    column(HIGH, high)
                    column(ORDER, order)
                }
            }
        }
}

object HerbiboarFossilsTable {
    const val FOSSIL = 0
    const val WEIGHT = 1
    const val MIN = 2
    const val MAX = 3

    private data class Fossil(
        val row: String,
        val obj: String,
        val weight: Int,
        val min: Int,
        val max: Int,
    )

    private val FOSSILS =
        listOf(
            Fossil("dbrow.herbiboar_fossil_numulite", "obj.fossil_numulite", 1260, 5, 24),
            Fossil("dbrow.herbiboar_fossil_small_unid", "obj.fossil_small_unid", 70, 1, 1),
            Fossil("dbrow.herbiboar_fossil_medium_unid", "obj.fossil_medium_unid", 35, 1, 1),
            Fossil("dbrow.herbiboar_fossil_large_unid", "obj.fossil_large_unid", 28, 1, 1),
            Fossil("dbrow.herbiboar_fossil_rare_unid", "obj.fossil_rare_unid", 7, 1, 1),
        )

    fun herbiboarFossils() =
        dbTable("dbtable.herbiboar_fossils", serverOnly = true) {
            column("fossil", FOSSIL, VarType.OBJ)
            column("weight", WEIGHT, VarType.INT)
            column("min", MIN, VarType.INT)
            column("max", MAX, VarType.INT)

            for (fossil in FOSSILS) {
                row(fossil.row) {
                    columnRSCM(FOSSIL, fossil.obj)
                    column(WEIGHT, fossil.weight)
                    column(MIN, fossil.min)
                    column(MAX, fossil.max)
                }
            }
        }
}
