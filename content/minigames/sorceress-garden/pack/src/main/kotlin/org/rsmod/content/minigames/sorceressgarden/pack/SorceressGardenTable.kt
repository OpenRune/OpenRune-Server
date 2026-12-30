package org.rsmod.content.minigames.sorceressgarden.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import dev.openrune.pack.columnCoord
import org.rsmod.map.CoordGrid

object SorceressGardenTable {
    private const val GATE = 0
    private const val LEVEL = 1
    private const val LANDING = 2
    private const val ELEMENTALS = 3
    private const val TREE = 4
    private const val TREE_XP = 5
    private const val HERBS = 6
    private const val FRUIT = 7
    private const val JUICE = 8
    private const val JUICE_FRUITS = 9
    private const val JUICE_XP = 10
    private const val SOUTH_WEST = 11
    private const val NORTH_EAST = 12

    // UNVERIFIED: the landing tiles were only seen on a Leagues world.
    fun gardens() =
        dbTable("dbtable.sorceress_garden", serverOnly = true) {
            column("gate", GATE, VarType.LOC)
            column("level", LEVEL, VarType.INT)
            column("landing", LANDING, VarType.COORDGRID)
            column("elementals", ELEMENTALS, VarType.NPC)
            column("tree", TREE, VarType.LOC)
            column("tree_xp", TREE_XP, VarType.INT)
            column("herbs", HERBS, VarType.LOC)
            column("fruit", FRUIT, VarType.OBJ)
            column("juice", JUICE, VarType.OBJ)
            column("juice_fruits", JUICE_FRUITS, VarType.INT)
            column("juice_xp", JUICE_XP, VarType.INT)
            column("south_west", SOUTH_WEST, VarType.COORDGRID)
            column("north_east", NORTH_EAST, VarType.COORDGRID)

            row("dbrow.sorceress_garden_winter") {
                columnRSCM(GATE, "loc.100_osman_door_winter")
                column(LEVEL, 1)
                columnCoord(LANDING, CoordGrid(2905, 5470))
                columnRSCM(
                    ELEMENTALS,
                    "npc.100_osman_winter_elemental_1",
                    "npc.100_osman_winter_elemental_2",
                    "npc.100_osman_winter_elemental_3",
                    "npc.100_osman_winter_elemental_4",
                    "npc.100_osman_winter_elemental_5",
                    "npc.100_osman_winter_elemental_6",
                )
                columnRSCM(TREE, "loc.100_osman_pomy_tree_winter")
                column(TREE_XP, 30)
                columnRSCM(HERBS, "loc.osman_herb_patch_winter")
                columnRSCM(FRUIT, "obj.osman_squirk_winter")
                columnRSCM(JUICE, "obj.osman_squirk_j_winter")
                column(JUICE_FRUITS, 5)
                column(JUICE_XP, 350)
                columnCoord(SOUTH_WEST, CoordGrid(2888, 5466))
                columnCoord(NORTH_EAST, CoordGrid(2902, 5485))
            }

            row("dbrow.sorceress_garden_spring") {
                columnRSCM(GATE, "loc.100_osman_door_spring")
                column(LEVEL, 25)
                columnCoord(LANDING, CoordGrid(2918, 5473))
                columnRSCM(
                    ELEMENTALS,
                    "npc.100_osman_spring_elemental_1",
                    "npc.100_osman_spring_elemental_2",
                    "npc.100_osman_spring_elemental_3",
                    "npc.100_osman_spring_elemental_4",
                    "npc.100_osman_spring_elemental_5",
                    "npc.100_osman_spring_elemental_6",
                    "npc.100_osman_spring_elemental_7",
                    "npc.100_osman_spring_elemental_8",
                )
                columnRSCM(TREE, "loc.100_osman_pomy_tree_spring")
                column(TREE_XP, 40)
                columnRSCM(HERBS, "loc.osman_herb_patch_spring")
                columnRSCM(FRUIT, "obj.osman_squirk_spring")
                columnRSCM(JUICE, "obj.osman_squirk_j_spring")
                column(JUICE_FRUITS, 4)
                column(JUICE_XP, 1350)
                columnCoord(SOUTH_WEST, CoordGrid(2921, 5458))
                columnCoord(NORTH_EAST, CoordGrid(2935, 5477))
            }

            row("dbrow.sorceress_garden_autumn") {
                columnRSCM(GATE, "loc.100_osman_door_autumn")
                column(LEVEL, 45)
                columnCoord(LANDING, CoordGrid(2913, 5465))
                columnRSCM(
                    ELEMENTALS,
                    "npc.100_osman_autumn_elemental_1",
                    "npc.100_osman_autumn_elemental_2",
                    "npc.100_osman_autumn_elemental_3",
                    "npc.100_osman_autumn_elemental_4",
                    "npc.100_osman_autumn_elemental_5",
                    "npc.100_osman_autumn_elemental_6",
                )
                columnRSCM(TREE, "loc.100_osman_pomy_tree_autumn")
                column(TREE_XP, 50)
                columnRSCM(HERBS, "loc.osman_herb_patch_autumn")
                columnRSCM(FRUIT, "obj.osman_squirk_autumn")
                columnRSCM(JUICE, "obj.osman_squirk_j_autumn")
                column(JUICE_FRUITS, 3)
                column(JUICE_XP, 2350)
                columnCoord(SOUTH_WEST, CoordGrid(2898, 5448))
                columnCoord(NORTH_EAST, CoordGrid(2917, 5462))
            }

            row("dbrow.sorceress_garden_summer") {
                columnRSCM(GATE, "loc.100_osman_door_summer")
                column(LEVEL, 65)
                columnCoord(LANDING, CoordGrid(2910, 5478))
                columnRSCM(
                    ELEMENTALS,
                    "npc.100_osman_summer_elemental_1",
                    "npc.100_osman_summer_elemental_2",
                    "npc.100_osman_summer_elemental_3",
                    "npc.100_osman_summer_elemental_4",
                    "npc.100_osman_summer_elemental_5",
                    "npc.100_osman_summer_elemental_6",
                )
                columnRSCM(TREE, "loc.100_osman_pomy_tree_summer")
                column(TREE_XP, 60)
                columnRSCM(HERBS, "loc.osman_herb_patch_summer")
                columnRSCM(FRUIT, "obj.osman_squirk_summer")
                columnRSCM(JUICE, "obj.osman_squirk_j_summer")
                column(JUICE_FRUITS, 2)
                column(JUICE_XP, 3000)
                columnCoord(SOUTH_WEST, CoordGrid(2906, 5481))
                columnCoord(NORTH_EAST, CoordGrid(2925, 5495))
            }
        }
}
