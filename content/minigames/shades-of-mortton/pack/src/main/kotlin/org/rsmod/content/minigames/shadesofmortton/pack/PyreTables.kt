package org.rsmod.content.minigames.shadesofmortton.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/** Xp is in tenths. Only loar remains burnt on ordinary logs were recorded, the rest is the wiki's. */
object PyreTables {
    private const val LOGS = 0
    private const val PYRE_LOGS = 1
    private const val OIL_DOSES = 2
    private const val LEVEL = 3
    private const val FIREMAKING_XP = 4
    private const val PRAYER_XP = 5
    private const val LAID_PYRE = 6
    private const val LADEN_PYRE = 7

    private const val REMAINS = 0
    private const val TIER = 1
    private const val MIN_COINS = 2
    private const val MAX_COINS = 3
    private const val KEYS = 4
    private const val KEYS_WEIGHT = 5
    private const val OTHER_KEYS = 6
    private const val OTHER_KEYS_WEIGHT = 7

    /** The prayer xp column has one value for every kind of remains the logs can burn. */
    fun pyres() =
        dbTable("dbtable.shade_pyre", serverOnly = true) {
            column("logs", LOGS, VarType.OBJ)
            column("pyre_logs", PYRE_LOGS, VarType.OBJ)
            column("oil_doses", OIL_DOSES, VarType.INT)
            column("level", LEVEL, VarType.INT)
            column("firemaking_xp", FIREMAKING_XP, VarType.INT)
            column("prayer_xp", PRAYER_XP, VarType.INT)
            column("laid_pyre", LAID_PYRE, VarType.LOC)
            column("laden_pyre", LADEN_PYRE, VarType.LOC)

            row("dbrow.shade_pyre_logs") {
                columnRSCM(LOGS, "obj.logs")
                columnRSCM(PYRE_LOGS, "obj.logs_pyre")
                column(OIL_DOSES, 2)
                column(LEVEL, 5)
                column(FIREMAKING_XP, 500)
                column(PRAYER_XP, listOf(250, 375))
                columnRSCM(LAID_PYRE, "loc.temple_pyre_logs")
                columnRSCM(LADEN_PYRE, "loc.temple_pyre_bones_logs")
            }

            row("dbrow.shade_pyre_oak") {
                columnRSCM(LOGS, "obj.oak_logs")
                columnRSCM(PYRE_LOGS, "obj.oak_logs_pyre")
                column(OIL_DOSES, 2)
                column(LEVEL, 20)
                column(FIREMAKING_XP, 700)
                column(PRAYER_XP, listOf(330, 455))
                columnRSCM(LAID_PYRE, "loc.temple_pyre_oak")
                columnRSCM(LADEN_PYRE, "loc.temple_pyre_bones_oak")
            }

            row("dbrow.shade_pyre_willow") {
                columnRSCM(LOGS, "obj.willow_logs")
                columnRSCM(PYRE_LOGS, "obj.willow_logs_pyre")
                column(OIL_DOSES, 3)
                column(LEVEL, 35)
                column(FIREMAKING_XP, 1000)
                column(PRAYER_XP, listOf(335, 460, 610))
                columnRSCM(LAID_PYRE, "loc.temple_pyre_willow")
                columnRSCM(LADEN_PYRE, "loc.temple_pyre_bones_willow")
            }

            row("dbrow.shade_pyre_teak") {
                columnRSCM(LOGS, "obj.teak_logs")
                columnRSCM(PYRE_LOGS, "obj.teak_logs_pyre")
                column(OIL_DOSES, 3)
                column(LEVEL, 40)
                column(FIREMAKING_XP, 1200)
                column(PRAYER_XP, listOf(337, 462, 612))
                columnRSCM(LAID_PYRE, "loc.temple_pyre_teak")
                columnRSCM(LADEN_PYRE, "loc.temple_pyre_bones_teak")
            }

            row("dbrow.shade_pyre_arctic_pine") {
                columnRSCM(LOGS, "obj.arctic_pine_log")
                columnRSCM(PYRE_LOGS, "obj.arctic_pine_logs_pyre")
                column(OIL_DOSES, 2)
                column(LEVEL, 47)
                column(FIREMAKING_XP, 1585)
                column(PRAYER_XP, listOf(339, 464, 614))
                columnRSCM(LAID_PYRE, "loc.temple_pyre_arctic_pine")
                columnRSCM(LADEN_PYRE, "loc.temple_pyre_bones_arctic_pine")
            }

            row("dbrow.shade_pyre_maple") {
                columnRSCM(LOGS, "obj.maple_logs")
                columnRSCM(PYRE_LOGS, "obj.maple_logs_pyre")
                column(OIL_DOSES, 3)
                column(LEVEL, 50)
                column(FIREMAKING_XP, 1750)
                column(PRAYER_XP, listOf(340, 465, 615))
                columnRSCM(LAID_PYRE, "loc.temple_pyre_maple")
                columnRSCM(LADEN_PYRE, "loc.temple_pyre_bones_maple")
            }

            row("dbrow.shade_pyre_mahogany") {
                columnRSCM(LOGS, "obj.mahogany_logs")
                columnRSCM(PYRE_LOGS, "obj.mahogany_logs_pyre")
                column(OIL_DOSES, 3)
                column(LEVEL, 55)
                column(FIREMAKING_XP, 2100)
                column(PRAYER_XP, listOf(343, 468, 618))
                columnRSCM(LAID_PYRE, "loc.temple_pyre_mahogany")
                columnRSCM(LADEN_PYRE, "loc.temple_pyre_bones_mahogany")
            }

            row("dbrow.shade_pyre_yew") {
                columnRSCM(LOGS, "obj.yew_logs")
                columnRSCM(PYRE_LOGS, "obj.yew_logs_pyre")
                column(OIL_DOSES, 4)
                column(LEVEL, 65)
                column(FIREMAKING_XP, 2550)
                column(PRAYER_XP, listOf(345, 470, 620, 795))
                columnRSCM(LAID_PYRE, "loc.temple_pyre_yew")
                columnRSCM(LADEN_PYRE, "loc.temple_pyre_bones_yew")
            }

            row("dbrow.shade_pyre_camphor") {
                columnRSCM(LOGS, "obj.camphor_logs")
                columnRSCM(PYRE_LOGS, "obj.camphor_logs_pyre")
                column(OIL_DOSES, 4)
                column(LEVEL, 71)
                column(FIREMAKING_XP, 3200)
                column(PRAYER_XP, listOf(345, 475, 620, 795))
                columnRSCM(LAID_PYRE, "loc.temple_pyre_camphor")
                columnRSCM(LADEN_PYRE, "loc.temple_pyre_bones_camphor")
            }

            row("dbrow.shade_pyre_magic") {
                columnRSCM(LOGS, "obj.magic_logs")
                columnRSCM(PYRE_LOGS, "obj.magic_logs_pyre")
                column(OIL_DOSES, 4)
                column(LEVEL, 80)
                column(FIREMAKING_XP, 4045)
                column(PRAYER_XP, listOf(350, 475, 625, 800, 1000))
                columnRSCM(LAID_PYRE, "loc.temple_pyre_magic")
                columnRSCM(LADEN_PYRE, "loc.temple_pyre_bones_magic")
            }

            row("dbrow.shade_pyre_ironwood") {
                columnRSCM(LOGS, "obj.ironwood_logs")
                columnRSCM(PYRE_LOGS, "obj.ironwood_logs_pyre")
                column(OIL_DOSES, 4)
                column(LEVEL, 85)
                column(FIREMAKING_XP, 4350)
                column(PRAYER_XP, listOf(355, 475, 625, 805, 1000))
                columnRSCM(LAID_PYRE, "loc.temple_pyre_ironwood")
                columnRSCM(LADEN_PYRE, "loc.temple_pyre_bones_ironwood")
            }

            row("dbrow.shade_pyre_redwood") {
                columnRSCM(LOGS, "obj.redwood_logs")
                columnRSCM(PYRE_LOGS, "obj.redwood_logs_pyre")
                column(OIL_DOSES, 4)
                column(LEVEL, 95)
                column(FIREMAKING_XP, 5000)
                column(PRAYER_XP, listOf(355, 480, 630, 805, 1005, 1205))
                columnRSCM(LAID_PYRE, "loc.temple_pyre_redwood")
                columnRSCM(LADEN_PYRE, "loc.temple_pyre_bones_redwood")
            }

            row("dbrow.shade_pyre_rosewood") {
                columnRSCM(LOGS, "obj.rosewood_logs")
                columnRSCM(PYRE_LOGS, "obj.rosewood_logs_pyre")
                column(OIL_DOSES, 4)
                column(LEVEL, 97)
                column(FIREMAKING_XP, 5900)
                column(PRAYER_XP, listOf(356, 480, 630, 806, 1005, 1205))
                columnRSCM(LAID_PYRE, "loc.temple_pyre_rosewood")
                columnRSCM(LADEN_PYRE, "loc.temple_pyre_bones_rosewood")
            }
        }

    /** Key weights are out of 1000, coins make up the rest. */
    fun remains() =
        dbTable("dbtable.shade_remains", serverOnly = true) {
            column("remains", REMAINS, VarType.OBJ)
            column("tier", TIER, VarType.INT)
            column("min_coins", MIN_COINS, VarType.INT)
            column("max_coins", MAX_COINS, VarType.INT)
            column("keys", KEYS, VarType.OBJ)
            column("keys_weight", KEYS_WEIGHT, VarType.INT)
            column("other_keys", OTHER_KEYS, VarType.OBJ)
            column("other_keys_weight", OTHER_KEYS_WEIGHT, VarType.INT)

            row("dbrow.shade_remains_loar") {
                columnRSCM(REMAINS, "obj.shade_bones1")
                column(TIER, 0)
                column(MIN_COINS, 200)
                column(MAX_COINS, 300)
                columnRSCM(
                    KEYS,
                    "obj.shadekey_bronze_bloodred",
                    "obj.shadekey_bronze_brown",
                    "obj.shadekey_bronze_crimson",
                )
                column(KEYS_WEIGHT, 790)
            }

            row("dbrow.shade_remains_phrin") {
                columnRSCM(REMAINS, "obj.shade_bones2")
                column(TIER, 1)
                column(MIN_COINS, 400)
                column(MAX_COINS, 500)
                columnRSCM(
                    KEYS,
                    "obj.shadekey_steel_bloodred",
                    "obj.shadekey_steel_brown",
                    "obj.shadekey_steel_crimson",
                )
                column(KEYS_WEIGHT, 665)
                columnRSCM(
                    OTHER_KEYS,
                    "obj.shadekey_bronze_black",
                    "obj.shadekey_bronze_purple",
                )
                column(OTHER_KEYS_WEIGHT, 125)
            }

            row("dbrow.shade_remains_riyl") {
                columnRSCM(REMAINS, "obj.shade_bones3")
                column(TIER, 2)
                column(MIN_COINS, 600)
                column(MAX_COINS, 700)
                columnRSCM(
                    KEYS,
                    "obj.shadekey_black_bloodred",
                    "obj.shadekey_black_brown",
                    "obj.shadekey_black_crimson",
                )
                column(KEYS_WEIGHT, 665)
                columnRSCM(
                    OTHER_KEYS,
                    "obj.shadekey_steel_black",
                    "obj.shadekey_steel_purple",
                )
                column(OTHER_KEYS_WEIGHT, 125)
            }

            row("dbrow.shade_remains_asyn") {
                columnRSCM(REMAINS, "obj.shade_bones4")
                column(TIER, 3)
                column(MIN_COINS, 800)
                column(MAX_COINS, 900)
                columnRSCM(
                    KEYS,
                    "obj.shadekey_silver_bloodred",
                    "obj.shadekey_silver_brown",
                )
                column(KEYS_WEIGHT, 508)
                columnRSCM(
                    OTHER_KEYS,
                    "obj.shadekey_black_crimson",
                    "obj.shadekey_black_black",
                    "obj.shadekey_black_purple",
                )
                column(OTHER_KEYS_WEIGHT, 282)
            }

            row("dbrow.shade_remains_fiyr") {
                columnRSCM(REMAINS, "obj.shade_bones5")
                column(TIER, 4)
                column(MIN_COINS, 2000)
                column(MAX_COINS, 4000)
                columnRSCM(
                    KEYS,
                    "obj.shadekey_silver_brown",
                    "obj.shadekey_silver_crimson",
                    "obj.shadekey_silver_black",
                    "obj.shadekey_silver_purple",
                )
                column(KEYS_WEIGHT, 634)
                columnRSCM(OTHER_KEYS, "obj.shadekey_gold_bloodred")
                column(OTHER_KEYS_WEIGHT, 156)
            }

            row("dbrow.shade_remains_urium") {
                columnRSCM(REMAINS, "obj.shade_bones6")
                column(TIER, 5)
                column(MIN_COINS, 2000)
                column(MAX_COINS, 7000)
                columnRSCM(
                    KEYS,
                    "obj.shadekey_gold_bloodred",
                    "obj.shadekey_gold_brown",
                    "obj.shadekey_gold_crimson",
                    "obj.shadekey_gold_black",
                    "obj.shadekey_gold_purple",
                )
                column(KEYS_WEIGHT, 790)
            }
        }
}
