package org.rsmod.content.minigames.mahoganyhomes.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object MahoganyHomesTables {
    private const val TIER_ID = 0
    private const val TIER_NAME = 1
    private const val TIER_LEVEL = 2
    private const val TIER_PLANK = 3
    private const val TIER_FURNITURE = 4
    private const val TIER_BUILD_XP = 5
    private const val TIER_REPAIR_XP = 6
    private const val TIER_COMPLETION_XP = 7
    private const val TIER_POINTS = 8

    private const val SUPPLY_OBJ = 0
    private const val SUPPLY_ROLLS = 1

    fun tiers() =
        dbTable("dbtable.mahogany_homes_tier", serverOnly = true) {
            column("id", TIER_ID, VarType.INT)
            column("name", TIER_NAME, VarType.STRING)
            column("level", TIER_LEVEL, VarType.INT)
            column("plank", TIER_PLANK, VarType.OBJ)
            column("furniture", TIER_FURNITURE, VarType.STRING)
            column("build_xp_tenths", TIER_BUILD_XP, VarType.INT)
            column("repair_xp_tenths", TIER_REPAIR_XP, VarType.INT)
            column("completion_xp", TIER_COMPLETION_XP, VarType.INT)
            column("points", TIER_POINTS, VarType.INT)

            fun tier(
                row: String,
                id: Int,
                name: String,
                level: Int,
                plank: String,
                furniture: String,
                buildXpTenths: Int,
                repairXpTenths: Int,
                completionXp: Int,
                points: Int,
            ) {
                row(row) {
                    column(TIER_ID, id)
                    column(TIER_NAME, name)
                    column(TIER_LEVEL, level)
                    columnRSCM(TIER_PLANK, plank)
                    column(TIER_FURNITURE, furniture)
                    column(TIER_BUILD_XP, buildXpTenths)
                    column(TIER_REPAIR_XP, repairXpTenths)
                    column(TIER_COMPLETION_XP, completionXp)
                    column(TIER_POINTS, points)
                }
            }

            tier(
                "dbrow.mahogany_homes_tier_beginner",
                id = 1,
                name = "Beginner",
                level = 1,
                plank = "obj.woodplank",
                furniture = "a Wooden",
                buildXpTenths = 225,
                repairXpTenths = 1275,
                completionXp = 500,
                points = 2,
            )
            tier(
                "dbrow.mahogany_homes_tier_novice",
                id = 2,
                name = "Novice",
                level = 20,
                plank = "obj.plank_oak",
                furniture = "an Oak",
                buildXpTenths = 480,
                repairXpTenths = 1600,
                completionXp = 1250,
                points = 3,
            )
            tier(
                "dbrow.mahogany_homes_tier_adept",
                id = 3,
                name = "Adept",
                level = 50,
                plank = "obj.plank_teak",
                furniture = "a Teak",
                buildXpTenths = 720,
                repairXpTenths = 1900,
                completionXp = 2250,
                points = 4,
            )
            tier(
                "dbrow.mahogany_homes_tier_expert",
                id = 4,
                name = "Expert",
                level = 70,
                plank = "obj.plank_mahogany",
                furniture = "a Mahogany",
                buildXpTenths = 1120,
                repairXpTenths = 2400,
                completionXp = 2750,
                points = 5,
            )
        }

    /** What one supply crate can hold: noted amounts, each with its weight out of 144. */
    fun supplies() =
        dbTable("dbtable.mahogany_homes_supplies", serverOnly = true) {
            column("obj", SUPPLY_OBJ, VarType.OBJ)
            column("rolls", SUPPLY_ROLLS, VarType.INT, VarType.INT)

            fun supply(row: String, obj: String, vararg rolls: Pair<Int, Int>) {
                row(row) {
                    columnRSCM(SUPPLY_OBJ, obj)
                    column(SUPPLY_ROLLS, *rolls.flatMap { listOf(it.first, it.second) }.toTypedArray())
                }
            }

            supply("dbrow.mahogany_homes_supply_cloth", "obj.cloth", 9 to 5, 10 to 1)
            supply("dbrow.mahogany_homes_supply_limestone_brick", "obj.limestonebrick", 9 to 5, 10 to 1)
            supply("dbrow.mahogany_homes_supply_mahogany_plank", "obj.plank_mahogany", 6 to 15, 7 to 3)
            supply("dbrow.mahogany_homes_supply_oak_plank", "obj.plank_oak", 28 to 10, 29 to 15, 30 to 5)
            supply("dbrow.mahogany_homes_supply_soft_clay", "obj.softclay", 45 to 5, 46 to 10, 47 to 10, 48 to 5)
            supply("dbrow.mahogany_homes_supply_steel_bar", "obj.steel_bar", 23 to 5, 24 to 20, 25 to 5)
            supply("dbrow.mahogany_homes_supply_teak_plank", "obj.plank_teak", 15 to 20, 16 to 4)
        }
}
