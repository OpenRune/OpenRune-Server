package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.constants.ConstantProvider
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object HunterActivityTables {
    fun trackingRules() =
        dbTable("dbtable.hunter_tracking_rules", serverOnly = true) {
            column("fail_levels", 0, VarType.INT)
            column("pursuit_charges", 1, VarType.INT)

            row("dbrow.hunter_tracking_rules") {
                column(0, 2)
                column(1, 10)
            }
        }

    fun falconryFees() =
        dbTable("dbtable.hunter_falconry_fees", serverOnly = true) {
            column("fee", 0, VarType.INT)
            column("investment", 1, VarType.INT)

            row("dbrow.hunter_falconry_fees") {
                column(0, 500)
                column(1, 500_000)
            }
        }

    fun falconryRules() =
        dbTable("dbtable.hunter_falconry_rules", serverOnly = true) {
            column("leave_prey_ticks", 0, VarType.INT)
            column("kebbit_respawn_ticks", 1, VarType.INT)
            column("falcon_ticks", 2, VarType.INT)
            column("perch_range", 3, VarType.INT)
            column("perch_ticks", 4, VarType.INT)
            column("perch_spotanims", 5, VarType.INT, VarType.STRING, VarType.STRING)

            row("dbrow.hunter_falconry_rules") {
                column(0, 101)
                column(1, 7)
                column(2, 110)
                // UNVERIFIED: perches at most 4 tiles away (guess; none farther is recorded)
                column(3, 4)
                column(4, 17)
                column(
                    5,
                    listOf(
                        1,
                        "spotanim.falcon_hit_post1",
                        "spotanim.falcon_launch_anim1",
                        3,
                        "spotanim.falcon_hit_post3",
                        "spotanim.falcon_launch_anim3",
                    ),
                )
            }
        }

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

    fun netTrap() =
        dbTable("dbtable.hunter_net_trap", serverOnly = true) {
            column("level", 0, VarType.INT)

            row("dbrow.hunter_net_trap") { column(0, 29) }
        }

    fun deadfallRules() =
        dbTable("dbtable.hunter_deadfall_rules", serverOnly = true) {
            column("limit", 0, VarType.INT)
            column("log_keep_rate", 1, VarType.INT)
            column("refused_logs", 2, VarType.OBJ)

            row("dbrow.hunter_deadfall_rules") {
                column(0, 2)
                column(1, 4)
                columnRSCM(2, "obj.redwood_logs", "obj.arctic_pine_log")
            }
        }

    fun pitfallRules() =
        dbTable("dbtable.hunter_pitfall_rules", serverOnly = true) {
            column("spear_bonus", 0, VarType.INT)
            column("fur_low", 1, VarType.INT)
            column("fur_high", 2, VarType.INT)
            column("spiked_collapse_ticks", 3, VarType.INT)
            column("full_collapse_ticks", 4, VarType.INT)
            column("pit_locs", 5, VarType.LOC)
            column("gear", 6, VarType.OBJ, VarType.OBJ, VarType.OBJ, VarType.INT, VarType.INT)

            row("dbrow.hunter_pitfall_rules") {
                // UNVERIFIED: 13 of 256 for the 5% of the spear (rounded)
                column(0, 13)
                // UNVERIFIED: a perfect fur by the Hunter level, from 96 to 320 of 256 (guess)
                column(1, 96)
                column(2, 320)
                // UNVERIFIED: 300 ticks for a spiked pit and 142 for a full one (Leagues captures only)
                column(3, 300)
                column(4, 142)
                column(5, PIT_LOCS.map { ConstantProvider.getMapping(it) })
                column(6, PIT_GEAR.flatMap { (pieces, set, each) -> pieces.map { ConstantProvider.getMapping(it) } + set + each })
            }
        }

    private val PIT_GEAR =
        listOf(
            Triple(listOf("obj.hunting_hat_jaguar", "obj.hunting_torso_jaguar", "obj.hunting_trousers_jaguar"), 20, 0),
            Triple(listOf("obj.hunting_hat_leopard", "obj.hunting_torso_leopard", "obj.hunting_trousers_leopard"), 40, 0),
            Triple(listOf("obj.hunting_hat_tiger", "obj.hunting_torso_tiger", "obj.hunting_trousers_tiger"), 60, 20),
        )

    private val PIT_LOCS =
        listOf(
            "loc.hunting_pitfall_1",
            "loc.hunting_pitfall_2",
            "loc.hunting_pitfall_3",
            "loc.hunting_pitfall_4",
            "loc.hunting_pitfall_5",
            "loc.hunting_pitfall_6",
            "loc.hunting_pitfall_7",
            "loc.hunting_pitfall_8",
            "loc.hunting_pitfall_9",
            "loc.hunting_pitfall_10",
            "loc.hunting_pitfall_11",
            "loc.hunting_pitfall_12",
            "loc.hunting_pitfall_13",
            "loc.hunting_pitfall_14",
            "loc.hunting_pitfall_15",
            "loc.hunting_pitfall_16",
            "loc.hunting_pitfall_17",
            "loc.hunting_pitfall_18",
            "loc.hunting_pitfall_19",
            "loc.hunting_pitfall_20",
            "loc.hunting_pitfall_21",
            "loc.hunting_pitfall_22",
            "loc.hunting_pitfall_23",
            "loc.hunting_pitfall_24",
            "loc.hunting_pitfall_25",
        )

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
