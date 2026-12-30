package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.constants.ConstantProvider
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object HunterActivityTables {
    fun outfit() =
        dbTable("dbtable.hunter_outfit", serverOnly = true) {
            column("pieces", 0, VarType.OBJ)
            column("bonus_tenths", 1, VarType.INT)
            column("set_bonus_tenths", 2, VarType.INT)

            row("dbrow.hunter_outfit") {
                column(
                    0,
                    listOf("obj.hg_hunter_hood", "obj.hg_hunter_top", "obj.hg_hunter_legs", "obj.hg_hunter_boots")
                        .map { ConstantProvider.getMapping(it) },
                )
                column(1, listOf(2, 8, 6, 4))
                column(2, 5)
            }
        }

    fun rabbitSnare() =
        dbTable("dbtable.hunter_rabbit_snare", serverOnly = true) {
            column("level", 0, VarType.INT)
            column("empty_ticks", 1, VarType.INT)
            column("ferret_low", 2, VarType.INT)
            column("ferret_high", 3, VarType.INT)

            row("dbrow.hunter_rabbit_snare") {
                column(0, 27)
                // UNVERIFIED: how long the hole a rabbit leaves stays empty (guess)
                column(1, 50)
                column(2, 192)
                column(3, 256)
            }
        }

    fun trapRules() =
        dbTable("dbtable.hunter_trap_rules", serverOnly = true) {
            column("smoke_level", 0, VarType.INT)
            column("bait_bonus", 1, VarType.INT)
            column("smoke_bonus", 2, VarType.INT)
            column("collapse_ticks", 3, VarType.INT)
            column("obj_duration", 4, VarType.INT)
            column("laid_obj_duration", 5, VarType.INT)
            column("laid_obj_reveal", 6, VarType.INT)

            row("dbrow.hunter_trap_rules") {
                column(0, 39)
                // UNVERIFIED: 8 and 5 of 256 for the 3% and 2% of bait and smoke (rounded)
                column(1, 8)
                column(2, 5)
                column(3, 100)
                column(4, 100)
                column(5, 300)
                column(6, 100)
            }
        }

    fun birdHouse() =
        dbTable("dbtable.hunter_bird_house", serverOnly = true) {
            column("seeds_needed", 0, VarType.INT)
            column("full_minutes", 1, VarType.INT)
            column("birds", 2, VarType.INT)
            column("nest_rolls", 3, VarType.INT)
            column("seed_nest_low", 4, VarType.INT)
            column("seed_nest_high", 5, VarType.INT)
            column("loot_source", 6, VarType.INT)

            row("dbrow.hunter_bird_house") {
                column(0, 10)
                // UNVERIFIED: a house is full after exactly 50 minutes (the wiki says about 50)
                column(1, 50)
                column(2, 10)
                column(3, 5)
                column(4, 0)
                column(5, 200)
                column(6, 45)
            }
        }

    fun crystalImpling() =
        dbTable("dbtable.hunter_crystal_impling", serverOnly = true) {
            column("level", 0, VarType.INT)
            column("xp", 1, VarType.INT)
            column("net_low", 2, VarType.INT)
            column("net_high", 3, VarType.INT)
            column("bonus_low", 4, VarType.INT)
            column("bonus_high", 5, VarType.INT)
            column("jar", 6, VarType.OBJ)
            column("npc", 7, VarType.NPC)

            row("dbrow.hunter_crystal_impling") {
                column(0, 80)
                column(1, 280)
                column(2, 8)
                column(3, 141)
                column(4, 28)
                column(5, 161)
                columnRSCM(6, "obj.ii_captured_impling_12")
                columnRSCM(7, "npc.ii_impling_type_12_johnny")
            }
        }

    fun butterflyRules() =
        dbTable("dbtable.hunter_butterfly_rules", serverOnly = true) {
            column("barehanded_extra_levels", 0, VarType.INT)
            column("max_shared", 1, VarType.INT)

            row("dbrow.hunter_butterfly_rules") {
                column(0, 10)
                column(1, 3)
            }
        }

    fun implingRules() =
        dbTable("dbtable.hunter_impling_rules", serverOnly = true) {
            column("barehanded_extra_levels", 0, VarType.INT)
            column("cycle_ticks", 1, VarType.INT)
            column("high_rolls", 2, VarType.INT)
            column("min_rolls", 3, VarType.INT)
            column("max_rolls", 4, VarType.INT)
            column("jar_break_num", 5, VarType.INT)
            column("jar_break_den", 6, VarType.INT)
            column("defender_evade_low", 7, VarType.INT)
            column("defender_evade_high", 8, VarType.INT)
            column("repellent_evade", 9, VarType.INT)
            column("repellent_bonus", 10, VarType.INT)

            row("dbrow.hunter_impling_rules") {
                column(0, 10)
                column(1, 3000)
                column(2, 4)
                column(3, 5)
                column(4, 10)
                column(5, 1)
                column(6, 10)
                // UNVERIFIED: the odds against an imp defender in 256ths, and the repellent's (RuneScape's wiki)
                column(7, 80)
                column(8, 230)
                column(9, 128)
                column(10, 20)
            }
        }
}
