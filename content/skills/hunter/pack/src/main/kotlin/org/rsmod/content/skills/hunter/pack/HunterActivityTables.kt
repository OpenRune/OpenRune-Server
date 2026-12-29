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

    fun netTrap() =
        dbTable("dbtable.hunter_net_trap", serverOnly = true) {
            column("level", 0, VarType.INT)
            column("full_ticks", 1, VarType.INT)
            column("obj_duration", 2, VarType.INT)

            row("dbrow.hunter_net_trap") {
                column(0, 29)
                // UNVERIFIED: the timer of a full net (Leagues captures only)
                column(1, 100)
                // UNVERIFIED: 100 ticks on the ground (Leagues captures only; the wiki has about a minute)
                column(2, 100)
            }
        }

    fun deadfallRules() =
        dbTable("dbtable.hunter_deadfall_rules", serverOnly = true) {
            column("limit", 0, VarType.INT)
            column("log_keep_rate", 1, VarType.INT)
            column("collapse_ticks", 2, VarType.INT)

            row("dbrow.hunter_deadfall_rules") {
                column(0, 2)
                column(1, 4)
                // UNVERIFIED: 100 ticks until it collapses (Leagues captures only)
                column(2, 100)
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
            column("pit_varbits", 6, VarType.STRING)
            column("gear", 7, VarType.OBJ, VarType.OBJ, VarType.OBJ, VarType.INT, VarType.INT)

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
                column(6, PIT_VARBITS)
                column(7, PIT_GEAR.flatMap { (pieces, set, each) -> pieces.map { ConstantProvider.getMapping(it) } + set + each })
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

    private val PIT_VARBITS =
        listOf(
            "varbit.hunt_pitfall_state1",
            "varbit.hunt_pitfall_state2",
            "varbit.hunt_pitfall_state3",
            "varbit.hunt_pitfall_state4",
            "varbit.hunt_pitfall_state5",
            "varbit.hunt_pitfall_state6",
            "varbit.hunt_pitfall_state7",
            "varbit.hunt_pitfall_state8",
            "varbit.hunt_pitfall_state9",
            "varbit.hunt_pitfall_state10",
            "varbit.hunt_pitfall_state11",
            "varbit.hunt_pitfall_state12",
            "varbit.hunt_pitfall_state13",
            "varbit.hunt_pitfall_state14",
            "varbit.hunt_pitfall_state15",
            "varbit.hunt_pitfall_state16",
            "varbit.hunt_pitfall_state17",
            "varbit.hunt_pitfall_state18",
            "varbit.hunt_pitfall_state19",
            "varbit.hunt_pitfall_state20",
            "varbit.hunt_pitfall_state21",
            "varbit.hunt_pitfall_state22",
            "varbit.hunt_pitfall_state23",
            "varbit.hunt_pitfall_state24",
            "varbit.hunt_pitfall_state25",
        )
}
