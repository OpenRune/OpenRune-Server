package dev.openrune.tables.skills

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import dev.openrune.tables.production.productionTable

object Firemaking {

    const val COL_FORESTER_INITIAL_TICKS = 7
    const val COL_FORESTER_LOG_TICKS = 8
    const val COL_FORESTER_ANIMATION = 9

    /**
     * Experience is in tenths.
     *
     * UNVERIFIED: the campfire ticks of jatoba, camphor, ironwood and rosewood logs. They follow the
     * line through the measured logs: `102 + 46 * (level - 1) / 98`, rounded, and 99 less per tend.
     */
    fun logs() = productionTable(
        "dbtable.firemaking_logs",
        serverOnly = true,
        defaultCategory = "Burn",
        requireOutput = false,
        extraColumns = {
            column("forester_initial_ticks", COL_FORESTER_INITIAL_TICKS, VarType.INT)
            column("forester_log_ticks", COL_FORESTER_LOG_TICKS, VarType.INT)
            column("forester_animation", COL_FORESTER_ANIMATION, VarType.SEQ)
        },
    ) {
        row("dbrow.firemaking_normal_logs") {
            production {
                input("obj.logs")
                statReq("stat.firemaking", 1)
                xp(400)
            }
            column(COL_FORESTER_INITIAL_TICKS, 102)
            column(COL_FORESTER_LOG_TICKS, 3)
            columnRSCM(COL_FORESTER_ANIMATION, "seq.forestry_campfire_burning_logs")
        }
        row("dbrow.firemaking_achey_tree_logs") {
            production {
                input("obj.achey_tree_logs")
                statReq("stat.firemaking", 1)
                xp(400)
            }
            column(COL_FORESTER_INITIAL_TICKS, 102)
            column(COL_FORESTER_LOG_TICKS, 3)
            columnRSCM(COL_FORESTER_ANIMATION, "seq.forestry_campfire_burning_achey_tree_logs")
        }
        row("dbrow.firemaking_oak_logs") {
            production {
                input("obj.oak_logs")
                statReq("stat.firemaking", 15)
                xp(600)
            }
            column(COL_FORESTER_INITIAL_TICKS, 109)
            column(COL_FORESTER_LOG_TICKS, 10)
            columnRSCM(COL_FORESTER_ANIMATION, "seq.forestry_campfire_burning_oak_logs")
        }
        row("dbrow.firemaking_willow_logs") {
            production {
                input("obj.willow_logs")
                statReq("stat.firemaking", 30)
                xp(900)
            }
            column(COL_FORESTER_INITIAL_TICKS, 116)
            column(COL_FORESTER_LOG_TICKS, 17)
            columnRSCM(COL_FORESTER_ANIMATION, "seq.forestry_campfire_burning_willow_logs")
        }
        row("dbrow.firemaking_teak_logs") {
            production {
                input("obj.teak_logs")
                statReq("stat.firemaking", 35)
                xp(1050)
            }
            column(COL_FORESTER_INITIAL_TICKS, 118)
            column(COL_FORESTER_LOG_TICKS, 19)
            columnRSCM(COL_FORESTER_ANIMATION, "seq.forestry_campfire_burning_teak_logs")
        }
        row("dbrow.firemaking_jatoba_logs") {
            production {
                input("obj.jatoba_logs")
                statReq("stat.firemaking", 40)
                xp(1200)
            }
            column(COL_FORESTER_INITIAL_TICKS, 120)
            column(COL_FORESTER_LOG_TICKS, 21)
            columnRSCM(COL_FORESTER_ANIMATION, "seq.forestry_campfire_burning_jatoba_logs")
        }
        row("dbrow.firemaking_arctic_pine_logs") {
            production {
                input("obj.arctic_pine_log")
                statReq("stat.firemaking", 42)
                xp(1250)
            }
            column(COL_FORESTER_INITIAL_TICKS, 121)
            column(COL_FORESTER_LOG_TICKS, 22)
            columnRSCM(COL_FORESTER_ANIMATION, "seq.forestry_campfire_burning_arctic_pine_log")
        }
        row("dbrow.firemaking_maple_logs") {
            production {
                input("obj.maple_logs")
                statReq("stat.firemaking", 45)
                xp(1350)
            }
            column(COL_FORESTER_INITIAL_TICKS, 123)
            column(COL_FORESTER_LOG_TICKS, 24)
            columnRSCM(COL_FORESTER_ANIMATION, "seq.forestry_campfire_burning_maple_logs")
        }
        row("dbrow.firemaking_mahogany_logs") {
            production {
                input("obj.mahogany_logs")
                statReq("stat.firemaking", 50)
                xp(1575)
            }
            column(COL_FORESTER_INITIAL_TICKS, 125)
            column(COL_FORESTER_LOG_TICKS, 26)
            columnRSCM(COL_FORESTER_ANIMATION, "seq.forestry_campfire_burning_mahogany_logs")
        }
        row("dbrow.firemaking_yew_logs") {
            production {
                input("obj.yew_logs")
                statReq("stat.firemaking", 60)
                xp(2025)
            }
            column(COL_FORESTER_INITIAL_TICKS, 130)
            column(COL_FORESTER_LOG_TICKS, 31)
            columnRSCM(COL_FORESTER_ANIMATION, "seq.forestry_campfire_burning_yew_logs")
        }
        row("dbrow.firemaking_blisterwood_logs") {
            production {
                input("obj.blisterwood_logs")
                statReq("stat.firemaking", 62)
                xp(960)
            }
            column(COL_FORESTER_INITIAL_TICKS, 131)
            column(COL_FORESTER_LOG_TICKS, 32)
            columnRSCM(COL_FORESTER_ANIMATION, "seq.forestry_campfire_burning_blisterwood_logs")
        }
        row("dbrow.firemaking_camphor_logs") {
            production {
                input("obj.camphor_logs")
                statReq("stat.firemaking", 66)
                xp(1800)
            }
            column(COL_FORESTER_INITIAL_TICKS, 133)
            column(COL_FORESTER_LOG_TICKS, 34)
            columnRSCM(COL_FORESTER_ANIMATION, "seq.forestry_campfire_burning_camphor_logs")
        }
        row("dbrow.firemaking_magic_logs") {
            production {
                input("obj.magic_logs")
                statReq("stat.firemaking", 75)
                xp(3038)
            }
            column(COL_FORESTER_INITIAL_TICKS, 137)
            column(COL_FORESTER_LOG_TICKS, 38)
            columnRSCM(COL_FORESTER_ANIMATION, "seq.forestry_campfire_burning_magic_logs")
        }
        row("dbrow.firemaking_ironwood_logs") {
            production {
                input("obj.ironwood_logs")
                statReq("stat.firemaking", 80)
                xp(2205)
            }
            column(COL_FORESTER_INITIAL_TICKS, 139)
            column(COL_FORESTER_LOG_TICKS, 40)
            columnRSCM(COL_FORESTER_ANIMATION, "seq.forestry_campfire_burning_ironwood_logs")
        }
        row("dbrow.firemaking_redwood_logs") {
            production {
                input("obj.redwood_logs")
                statReq("stat.firemaking", 90)
                xp(3500)
            }
            column(COL_FORESTER_INITIAL_TICKS, 144)
            column(COL_FORESTER_LOG_TICKS, 45)
            columnRSCM(COL_FORESTER_ANIMATION, "seq.forestry_campfire_burning_redwood_logs")
        }
        row("dbrow.firemaking_rosewood_logs") {
            production {
                input("obj.rosewood_logs")
                statReq("stat.firemaking", 92)
                xp(2680)
            }
            column(COL_FORESTER_INITIAL_TICKS, 145)
            column(COL_FORESTER_LOG_TICKS, 46)
            columnRSCM(COL_FORESTER_ANIMATION, "seq.forestry_campfire_burning_rosewood_logs")
        }
        row("dbrow.firemaking_blue_logs") {
            production {
                input("obj.blue_logs")
                statReq("stat.firemaking", 1)
                xp(500)
            }
            column(COL_FORESTER_INITIAL_TICKS, 102)
            column(COL_FORESTER_LOG_TICKS, 3)
        }
        row("dbrow.firemaking_green_logs") {
            production {
                input("obj.green_logs")
                statReq("stat.firemaking", 1)
                xp(500)
            }
            column(COL_FORESTER_INITIAL_TICKS, 102)
            column(COL_FORESTER_LOG_TICKS, 3)
        }
        row("dbrow.firemaking_purple_logs") {
            production {
                input("obj.trail_logs_purple")
                statReq("stat.firemaking", 1)
                xp(500)
            }
            column(COL_FORESTER_INITIAL_TICKS, 102)
            column(COL_FORESTER_LOG_TICKS, 3)
        }
        row("dbrow.firemaking_red_logs") {
            production {
                input("obj.red_logs")
                statReq("stat.firemaking", 1)
                xp(500)
            }
            column(COL_FORESTER_INITIAL_TICKS, 102)
            column(COL_FORESTER_LOG_TICKS, 3)
        }
        row("dbrow.firemaking_white_logs") {
            production {
                input("obj.trail_logs_white")
                statReq("stat.firemaking", 1)
                xp(500)
            }
            column(COL_FORESTER_INITIAL_TICKS, 102)
            column(COL_FORESTER_LOG_TICKS, 3)
        }
    }

    const val COL_LOG_ITEM = 0
    const val COL_FIRELIGHTER = 1
    const val COL_FIRE_OBJECT = 2
    const val COL_CAMPFIRE_OBJECT = 3
    const val COL_INDEX = 4

    fun firelighters() = dbTable("dbtable.firemaking_colored_logs", serverOnly = true) {

        column("log_item", COL_LOG_ITEM, VarType.OBJ)
        column("firelighter", COL_FIRELIGHTER, VarType.OBJ)
        column("fire_object", COL_FIRE_OBJECT, VarType.LOC)
        column("campfire_object", COL_CAMPFIRE_OBJECT, VarType.LOC)
        column("index", COL_INDEX, VarType.INT)

        row("dbrow.firemaking_colored_logs_blue") {
            columnRSCM(COL_LOG_ITEM, "obj.blue_logs")
            columnRSCM(COL_FIRELIGHTER, "obj.gnomish_firelighter_blue")
            columnRSCM(COL_FIRE_OBJECT, "loc.blue_fire")
            columnRSCM(COL_CAMPFIRE_OBJECT, "loc.forestry_fire_blue")
            column(COL_INDEX, 0)
        }

        row("dbrow.firemaking_colored_logs_green") {
            columnRSCM(COL_LOG_ITEM, "obj.green_logs")
            columnRSCM(COL_FIRELIGHTER, "obj.gnomish_firelighter_green")
            columnRSCM(COL_FIRE_OBJECT, "loc.green_fire")
            columnRSCM(COL_CAMPFIRE_OBJECT, "loc.forestry_fire_green")
            column(COL_INDEX, 1)
        }

        row("dbrow.firemaking_colored_logs_purple") {
            columnRSCM(COL_LOG_ITEM, "obj.trail_logs_purple")
            columnRSCM(COL_FIRELIGHTER, "obj.trail_gnomish_firelighter_purple")
            columnRSCM(COL_FIRE_OBJECT, "loc.trail_purple_fire")
            columnRSCM(COL_CAMPFIRE_OBJECT, "loc.forestry_fire_purple")
            column(COL_INDEX, 2)
        }

        row("dbrow.firemaking_colored_logs_red") {
            columnRSCM(COL_LOG_ITEM, "obj.red_logs")
            columnRSCM(COL_FIRELIGHTER, "obj.gnomish_firelighter_red")
            columnRSCM(COL_FIRE_OBJECT, "loc.red_fire")
            columnRSCM(COL_CAMPFIRE_OBJECT, "loc.forestry_fire_red")
            column(COL_INDEX, 3)
        }

        row("dbrow.firemaking_colored_logs_white") {
            columnRSCM(COL_LOG_ITEM, "obj.trail_logs_white")
            columnRSCM(COL_FIRELIGHTER, "obj.trail_gnomish_firelighter_white")
            columnRSCM(COL_FIRE_OBJECT, "loc.trail_white_fire")
            columnRSCM(COL_CAMPFIRE_OBJECT, "loc.forestry_fire_white")
            column(COL_INDEX, 4)
        }
    }

    const val COL_UNLIT = 0
    const val COL_LIT = 1
    const val COL_LEVEL_LIGHT = 2
    const val COL_EMPTY = 3
    const val COL_NOUN = 4

    /**
     * `empty` is the form a still can fill with lamp oil. `noun` is how the messages call it; a
     * source without one is lit and put out in silence.
     *
     * UNVERIFIED: every noun but `lantern`, which the bullseye and sapphire lanterns use, and `lamp`.
     */
    fun sources() =
        dbTable("dbtable.light_sources", serverOnly = true) {
            column("unlit", COL_UNLIT, VarType.OBJ)
            column("lit", COL_LIT, VarType.OBJ)
            column("level", COL_LEVEL_LIGHT, VarType.INT)
            column("empty", COL_EMPTY, VarType.OBJ)
            column("noun", COL_NOUN, VarType.STRING)

            row("dbrow.light_source_candle") {
                columnRSCM(COL_UNLIT, "obj.unlit_candle")
                columnRSCM(COL_LIT, "obj.lit_candle")
                column(COL_LEVEL_LIGHT, 1)
                column(COL_NOUN, "candle")
            }

            row("dbrow.light_source_black_candle") {
                columnRSCM(COL_UNLIT, "obj.unlit_black_candle")
                columnRSCM(COL_LIT, "obj.lit_black_candle")
                column(COL_LEVEL_LIGHT, 1)
                column(COL_NOUN, "candle")
            }

            row("dbrow.light_source_torch") {
                columnRSCM(COL_UNLIT, "obj.torch_unlit")
                columnRSCM(COL_LIT, "obj.torch_lit")
                column(COL_LEVEL_LIGHT, 1)
                column(COL_NOUN, "torch")
            }

            row("dbrow.light_source_candle_lantern") {
                columnRSCM(COL_UNLIT, "obj.candle_lantern_unlit")
                columnRSCM(COL_LIT, "obj.candle_lantern_lit")
                column(COL_LEVEL_LIGHT, 4)
                column(COL_NOUN, "lantern")
            }

            row("dbrow.light_source_candle_lantern_black") {
                columnRSCM(COL_UNLIT, "obj.candle_lantern_black_unlit")
                columnRSCM(COL_LIT, "obj.candle_lantern_black_lit")
                column(COL_LEVEL_LIGHT, 4)
                column(COL_NOUN, "lantern")
            }

            row("dbrow.light_source_oil_lamp") {
                columnRSCM(COL_UNLIT, "obj.oil_lamp_unlit")
                columnRSCM(COL_LIT, "obj.oil_lamp_lit")
                column(COL_LEVEL_LIGHT, 12)
                columnRSCM(COL_EMPTY, "obj.oil_lamp_empty")
                column(COL_NOUN, "lamp")
            }

            row("dbrow.light_source_oil_lantern") {
                columnRSCM(COL_UNLIT, "obj.oil_lantern_unlit")
                columnRSCM(COL_LIT, "obj.oil_lantern_lit")
                column(COL_LEVEL_LIGHT, 26)
                columnRSCM(COL_EMPTY, "obj.oil_lantern_empty")
                column(COL_NOUN, "lantern")
            }

            row("dbrow.light_source_bullseye_lantern") {
                columnRSCM(COL_UNLIT, "obj.bullseye_lantern_unlit")
                columnRSCM(COL_LIT, "obj.bullseye_lantern_lit")
                column(COL_LEVEL_LIGHT, 49)
                columnRSCM(COL_EMPTY, "obj.bullseye_lantern_empty")
                column(COL_NOUN, "lantern")
            }

            row("dbrow.light_source_mining_helmet") {
                columnRSCM(COL_UNLIT, "obj.cave_goblin_mining_helmet_unlit")
                columnRSCM(COL_LIT, "obj.cave_goblin_mining_helmet_lit")
                column(COL_LEVEL_LIGHT, 65)
                column(COL_NOUN, "helmet")
            }

            row("dbrow.light_source_sapphire_lantern") {
                columnRSCM(COL_UNLIT, "obj.tog_sapphire_lantern_unlit")
                columnRSCM(COL_LIT, "obj.tog_sapphire_lantern_lit")
                column(COL_LEVEL_LIGHT, 49)
                columnRSCM(COL_EMPTY, "obj.tog_sapphire_lantern_empty")
                column(COL_NOUN, "lantern")
            }

            row("dbrow.light_source_bug_lantern") {
                columnRSCM(COL_UNLIT, "obj.slayer_buglan_off")
                columnRSCM(COL_LIT, "obj.slayer_buglan_on")
                column(COL_LEVEL_LIGHT, 33)
            }
        }
}
