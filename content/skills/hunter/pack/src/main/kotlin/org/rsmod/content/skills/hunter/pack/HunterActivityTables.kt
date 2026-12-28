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
                column(1, 8)
                column(2, 5)
                column(3, 100)
                column(4, 100)
                column(5, 300)
                column(6, 100)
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
            column("visible_after_minutes", 6, VarType.INT)

            row("dbrow.hunter_crystal_impling") {
                column(0, 80)
                column(1, 280)
                column(2, 8)
                column(3, 141)
                column(4, 28)
                column(5, 161)
                column(6, 3)
            }
        }

    fun butterflyRules() =
        dbTable("dbtable.hunter_butterfly_rules", serverOnly = true) {
            column("barehanded_extra_levels", 0, VarType.INT)
            column("respawn_ticks", 1, VarType.INT)
            column("sunlight_run_percent", 2, VarType.INT)
            column("max_shared", 3, VarType.INT)

            row("dbrow.hunter_butterfly_rules") {
                column(0, 10)
                column(1, 7)
                column(2, 5)
                column(3, 3)
            }
        }

    fun implingRules() =
        dbTable("dbtable.hunter_impling_rules", serverOnly = true) {
            column("barehanded_extra_levels", 0, VarType.INT)
            column("max_attempts", 1, VarType.INT)
            column("cycle_ticks", 2, VarType.INT)
            column("invisible_ticks", 3, VarType.INT)
            column("high_rolls", 4, VarType.INT)
            column("min_rolls", 5, VarType.INT)
            column("max_rolls", 6, VarType.INT)
            column("jar_break_num", 7, VarType.INT)
            column("jar_break_den", 8, VarType.INT)

            row("dbrow.hunter_impling_rules") {
                column(0, 10)
                column(1, 20)
                column(2, 3000)
                column(3, 200)
                column(4, 4)
                column(5, 5)
                column(6, 10)
                column(7, 1)
                column(8, 10)
            }
        }
}
