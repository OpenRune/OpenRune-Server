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

    fun herbiboar() =
        dbTable("dbtable.hunter_herbiboar", serverOnly = true) {
            column("level", 0, VarType.INT)
            column("herb_level", 1, VarType.INT)
            column("inspect_xp_tenths", 2, VarType.INT)
            column("herb_xp_tenths", 3, VarType.INT)
            column("horn_chance", 4, VarType.INT)
            column("horn_charge_catches", 5, VarType.INT)
            column("pet_rate", 6, VarType.INT)
            column("min_legs", 7, VarType.INT)
            column("max_legs", 8, VarType.INT)
            column("loot_source", 9, VarType.INT)
            column("start_locs", 10, VarType.LOC)

            row("dbrow.hunter_herbiboar") {
                column(0, 80)
                column(1, 31)
                column(2, 500)
                column(3, 250)
                column(4, 10)
                column(5, 25)
                column(6, 6500)
                // UNVERIFIED: 3 to 7 sets of tracks (fits the wiki's average of 2.56 fossil rolls).
                column(7, 3)
                column(8, 7)
                // UNVERIFIED: the loot tracker's source (its name in enum 4976).
                column(9, 57)
                columnRSCM(
                    10,
                    "loc.hunting_trail_spawn_fossil1",
                    "loc.hunting_trail_spawn_fossil2",
                    "loc.hunting_trail_spawn_fossil3",
                    "loc.hunting_trail_spawn_fossil4",
                    "loc.hunting_trail_spawn_fossil5",
                )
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
}
