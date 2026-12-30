package org.rsmod.content.areas.misc.tutorialisland.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import dev.openrune.pack.columnCoord
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid

object TutorialNpcPlacementsTable {
    const val NPC = 0
    const val COORDS = 1
    const val FACING = 2
    const val WANDER = 3
    const val WANDER_UNSET = -1

    fun table() =
        dbTable("dbtable.tutorial_npc_placements", serverOnly = true) {
            column("npc", NPC, VarType.NPC)
            column("coords", COORDS, VarType.COORDGRID)
            column("facing", FACING, VarType.INT)
            column("wander", WANDER, VarType.INT)

            fun spawn(
                row: String,
                npc: String,
                x: Int,
                z: Int,
                facing: Direction,
                wander: Int = WANDER_UNSET,
            ) {
                row(row) {
                    columnRSCM(NPC, npc)
                    columnCoord(COORDS, CoordGrid(x, z, 0))
                    column(FACING, facing.id)
                    column(WANDER, wander)
                }
            }

            spawn(
                "dbrow.tutorial_npc_placement_fishing_spot_1",
                "npc.0_48_48_newbiefishing",
                3099,
                3090,
                Direction.South,
            )
            spawn(
                "dbrow.tutorial_npc_placement_fishing_spot_2",
                "npc.0_48_48_newbiefishing",
                3101,
                3092,
                Direction.South,
            )
            spawn(
                "dbrow.tutorial_npc_placement_fishing_spot_3",
                "npc.0_48_48_newbiefishing",
                3103,
                3092,
                Direction.South,
            )
            spawn(
                "dbrow.tutorial_npc_placement_basics_instructor",
                "npc.newbie_basics_instructor",
                3095,
                3107,
                Direction.SouthEast,
                2,
            )
            spawn(
                "dbrow.tutorial_npc_placement_survival_instructor",
                "npc.newbie_survival_instructor",
                3103,
                3095,
                Direction.South,
                2,
            )
            spawn(
                "dbrow.tutorial_npc_placement_cook_instructor",
                "npc.newbie_cook_instructor",
                3075,
                3085,
                Direction.East,
                2,
            )
            spawn(
                "dbrow.tutorial_npc_placement_quest_instructor",
                "npc.newbie_quest_instructor",
                3087,
                3123,
                Direction.North,
                0,
            )
            spawn(
                "dbrow.tutorial_npc_placement_mining_instructor",
                "npc.newbie_mining_instructor",
                3081,
                9504,
                Direction.West,
                2,
            )
            spawn(
                "dbrow.tutorial_npc_placement_combat_instructor",
                "npc.newbie_combat_instructor",
                3106,
                9509,
                Direction.North,
                2,
            )
            spawn(
                "dbrow.tutorial_npc_placement_account_instructor",
                "npc.newbie_account_instructor",
                3127,
                3124,
                Direction.South,
                1,
            )
            spawn(
                "dbrow.tutorial_npc_placement_magic_instructor",
                "npc.newbie_magic_instructor",
                3141,
                3088,
                Direction.West,
                1,
            )
            spawn(
                "dbrow.tutorial_npc_placement_brother_brace",
                "npc.brother_noob",
                3125,
                3106,
                Direction.East,
                2,
            )
            spawn(
                "dbrow.tutorial_npc_placement_ironman_tutor",
                "npc.ironman_tutor_2",
                3131,
                3086,
                Direction.NorthWest,
                1,
            )
            spawn(
                "dbrow.tutorial_npc_placement_ironman_tutor_visible",
                "npc.ironman_tutor_2_visible",
                3131,
                3086,
                Direction.NorthWest,
                1,
            )
            spawn(
                "dbrow.tutorial_npc_placement_noobbanker_1",
                "npc.noobbanker",
                3120,
                3125,
                Direction.South,
                0,
            )
            spawn(
                "dbrow.tutorial_npc_placement_noobbanker_2",
                "npc.noobbanker",
                3122,
                3125,
                Direction.SouthEast,
                0,
            )
            spawn(
                "dbrow.tutorial_npc_placement_giant_rat_1",
                "npc.newbiegiantrat",
                3098,
                9519,
                Direction.South,
            )
            spawn(
                "dbrow.tutorial_npc_placement_giant_rat_2",
                "npc.newbiegiantrat",
                3099,
                9514,
                Direction.North,
            )
            spawn(
                "dbrow.tutorial_npc_placement_giant_rat_3",
                "npc.newbiegiantrat",
                3100,
                9517,
                Direction.West,
            )
            spawn(
                "dbrow.tutorial_npc_placement_giant_rat_4",
                "npc.newbiegiantrat",
                3100,
                9521,
                Direction.East,
            )
            spawn(
                "dbrow.tutorial_npc_placement_giant_rat_5",
                "npc.newbiegiantrat",
                3102,
                9513,
                Direction.East,
            )
            spawn(
                "dbrow.tutorial_npc_placement_giant_rat_6",
                "npc.newbiegiantrat",
                3103,
                9518,
                Direction.North,
            )
            spawn(
                "dbrow.tutorial_npc_placement_giant_rat_7",
                "npc.newbiegiantrat",
                3103,
                9521,
                Direction.South,
            )
            spawn(
                "dbrow.tutorial_npc_placement_giant_rat_8",
                "npc.newbiegiantrat",
                3104,
                9512,
                Direction.North,
            )
            spawn(
                "dbrow.tutorial_npc_placement_giant_rat_9",
                "npc.newbiegiantrat",
                3105,
                9514,
                Direction.East,
            )
            spawn(
                "dbrow.tutorial_npc_placement_giant_rat_10",
                "npc.newbiegiantrat",
                3105,
                9518,
                Direction.East,
            )
            spawn(
                "dbrow.tutorial_npc_placement_giant_rat_11",
                "npc.newbiegiantrat",
                3107,
                9516,
                Direction.South,
            )
            spawn(
                "dbrow.tutorial_npc_placement_giant_rat_12",
                "npc.newbiegiantrat",
                3107,
                9521,
                Direction.East,
            )
            spawn(
                "dbrow.tutorial_npc_placement_giant_rat_13",
                "npc.newbiegiantrat",
                3109,
                9518,
                Direction.East,
            )
            spawn(
                "dbrow.tutorial_npc_placement_chicken_1",
                "npc.newbiechicken",
                3138,
                3093,
                Direction.West,
            )
            spawn(
                "dbrow.tutorial_npc_placement_chicken_2",
                "npc.newbiechicken",
                3138,
                3095,
                Direction.South,
            )
            spawn(
                "dbrow.tutorial_npc_placement_chicken_3",
                "npc.newbiechicken",
                3140,
                3093,
                Direction.East,
            )
            spawn(
                "dbrow.tutorial_npc_placement_chicken_4",
                "npc.newbiechicken",
                3140,
                3094,
                Direction.South,
            )
            spawn(
                "dbrow.tutorial_npc_placement_chicken_5",
                "npc.newbiechicken",
                3140,
                3096,
                Direction.North,
            )
            spawn(
                "dbrow.tutorial_npc_placement_butterfly_1",
                "npc.butterfly",
                3082,
                3077,
                Direction.South,
            )
            spawn(
                "dbrow.tutorial_npc_placement_butterfly_2",
                "npc.butterfly",
                3092,
                3082,
                Direction.East,
            )
            spawn(
                "dbrow.tutorial_npc_placement_butterfly_3",
                "npc.butterfly",
                3109,
                3090,
                Direction.NorthEast,
            )
            spawn(
                "dbrow.tutorial_npc_placement_butterfly_4",
                "npc.butterfly",
                3112,
                3093,
                Direction.East,
            )
            spawn(
                "dbrow.tutorial_npc_placement_butterfly2_1",
                "npc.butterfly2",
                3125,
                3084,
                Direction.SouthWest,
            )
            spawn(
                "dbrow.tutorial_npc_placement_butterfly_bluemorpo_1",
                "npc.butterfly_bluemorpo",
                3093,
                3086,
                Direction.North,
            )
            spawn(
                "dbrow.tutorial_npc_placement_butterfly_bluemorpo_2",
                "npc.butterfly_bluemorpo",
                3097,
                3085,
                Direction.West,
            )
            spawn(
                "dbrow.tutorial_npc_placement_butterfly_bluemorpo_3",
                "npc.butterfly_bluemorpo",
                3129,
                3091,
                Direction.South,
            )
            spawn(
                "dbrow.tutorial_npc_placement_butterfly_bluemorpo_4",
                "npc.butterfly_bluemorpo",
                3135,
                3084,
                Direction.North,
            )
        }
}
