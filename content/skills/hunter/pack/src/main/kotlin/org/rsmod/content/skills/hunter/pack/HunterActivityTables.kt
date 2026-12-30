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

    fun monkeyTrap() =
        dbTable("dbtable.hunter_monkey_trap", serverOnly = true) {
            column("level", 0, VarType.INT)
            column("xp_tenths", 1, VarType.INT)
            column("low", 2, VarType.INT)
            column("high", 3, VarType.INT)
            column("regrow_ticks", 4, VarType.INT)
            column("shed_tails", 5, VarType.NPC)

            row("dbrow.hunter_monkey_trap") {
                column(0, 60)
                column(1, 10000)
                column(2, -79)
                column(3, 227)
                // UNVERIFIED: how long each stage of the tail takes to grow (guess)
                column(4, 50)
                columnRSCM(
                    5,
                    "npc.hunting_monkey_sans_tail_1",
                    "npc.hunting_monkey_sans_tail_2",
                    "npc.hunting_monkey_sans_tail_3",
                )
            }
        }

    fun stymphike() =
        dbTable("dbtable.hunter_stymphike", serverOnly = true) {
            column("level", 0, VarType.INT)
            column("peek_xp_tenths", 1, VarType.INT)
            column("kill_xp_tenths", 2, VarType.INT)
            column("alerted_xp_tenths", 3, VarType.INT)
            column("pile_take", 4, VarType.INT)
            column("bait_extra_rate", 5, VarType.INT)
            column("spawn_ticks", 6, VarType.INT)
            column("peek_ticks", 7, VarType.INT)
            column("bird_ticks", 8, VarType.INT)
            column("alerted_damage", 9, VarType.INT)
            column("trees", 10, VarType.LOC)

            row("dbrow.hunter_stymphike") {
                column(0, 82)
                column(1, 1250)
                column(2, 13500)
                column(3, 8910)
                column(4, 10)
                // UNVERIFIED: one, two and three letvek are as likely (guess; the wiki gives no odds)
                column(5, 3)
                column(6, 65)
                // UNVERIFIED: the ticks between two peeks (three fit in the wiki's 65)
                column(7, 20)
                // UNVERIFIED: how long the bird stays (guess)
                column(8, 100)
                column(9, 6)
                columnRSCM(
                    10,
                    "loc.hunting_stymphike_tree_0",
                    "loc.hunting_stymphike_tree_1",
                    "loc.hunting_stymphike_tree_2",
                    "loc.hunting_stymphike_tree_3",
                    "loc.hunting_stymphike_tree_4",
                )
            }
        }

    fun crabTrapBuild() =
        dbTable("dbtable.hunter_crab_trap_build", serverOnly = true) {
            column("level", 0, VarType.INT)
            column("xp_tenths", 1, VarType.INT)
            column("hammers", 2, VarType.OBJ)
            column("saws", 3, VarType.OBJ)
            column("nails_needed", 4, VarType.INT)

            row("dbrow.hunter_crab_trap_build") {
                column(0, 10)
                column(1, 300)
                columnRSCM(2, "obj.hammer", "obj.imcando_hammer", "obj.imcando_hammer_offhand")
                columnRSCM(
                    3,
                    "obj.poh_saw",
                    "obj.eyeglo_crystal_saw",
                    "obj.wearable_saw",
                    "obj.wearable_saw_offhand",
                )
                column(4, 2)
            }
        }

    fun goatPit() =
        dbTable("dbtable.hunter_goat_pit", serverOnly = true) {
            column("level", 0, VarType.INT)
            column("pet_rate", 1, VarType.INT)
            column("prod_xp_tenths", 2, VarType.INT)
            column("lure_xp_tenths", 3, VarType.INT)
            column("push_tiles", 4, VarType.INT)
            column("goat_respawn_ticks", 5, VarType.INT)
            column("loot_source", 6, VarType.INT)

            row("dbrow.hunter_goat_pit") {
                column(0, 60)
                column(1, 40000)
                column(2, 200)
                column(3, 100)
                // UNVERIFIED: how far a prod drives a goat (recorded on a sheep of Sheep Herder)
                column(4, 4)
                // UNVERIFIED: how soon a goat returns (guess)
                column(5, 10)
                // UNVERIFIED: the loot tracker's source (its name in enum 4976)
                column(6, 137)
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
