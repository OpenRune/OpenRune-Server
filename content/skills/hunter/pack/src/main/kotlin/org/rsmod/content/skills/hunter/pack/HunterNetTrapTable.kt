package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.constants.ConstantProvider
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object HunterNetTrapTable {
    const val NAME = 0
    const val NPC = 1
    const val LEVEL = 2
    const val XP_TENTHS = 3
    const val LOCS = 4
    const val LOOT = 5
    const val LOW = 6
    const val HIGH = 7
    const val BAIT = 8
    const val SMOKABLE = 9
    const val YOUNG_TEXT = 10
    const val RELEASE_TEXT = 11

    private class Tree(
        val row: String,
        val name: String,
        val npc: String,
        val level: Int,
        val xpTenths: Int,
        val locs: List<String>,
        val loot: List<Pair<String, Int>>,
        val low: Int,
        val high: Int,
        val bait: String? = null,
        val smokable: Boolean = true,
        val youngText: String? = null,
        // UNVERIFIED: the line (Leagues captures only; a guess for the red and black salamanders)
        val releaseText: String = "You release the salamander and it darts away.",
    )

    private val TREES =
        listOf(
            Tree(
                // UNVERIFIED: its sounds and its ticks (Leagues captures only; normal worlds have the same for three others)
                "dbrow.hunter_net_trap_swamp",
                "swamp lizard",
                "npc.salamander_green",
                29,
                1520,
                listOf(
                    "loc.hunting_sapling_up_swamp",
                    "loc.hunting_sapling_setting_swamp",
                    "loc.hunting_sapling_set_swamp",
                    "loc.hunting_sapling_net_set_swamp",
                    "loc.hunting_sapling_catching_green",
                    "loc.hunting_sapling_full_green",
                    "loc.hunting_sapling_failing_swamp",
                    "loc.hunting_sapling_up_reset_swamp",
                    "loc.hunting_sapling_net_reset_swamp",
                ),
                listOf("obj.green_salamander" to 1),
                52,
                360,
                "obj.salamander_tar_green",
                // UNVERIFIED: the line (Leagues captures only)
                releaseText = "You release the lizard and it darts away.",
            ),
            Tree(
                "dbrow.hunter_net_trap_orange",
                "orange salamander",
                "npc.salamander_orange",
                47,
                2240,
                listOf(
                    "loc.hunting_sapling_up_orange",
                    "loc.hunting_sapling_setting_orange",
                    "loc.hunting_sapling_set_orange",
                    "loc.hunting_sapling_net_set_orange",
                    "loc.hunting_sapling_catching_orange",
                    "loc.hunting_sapling_full_orange",
                    "loc.hunting_sapling_failing_orange",
                    "loc.hunting_sapling_up_reset_orange",
                    "loc.hunting_sapling_net_reset_orange",
                ),
                listOf("obj.orange_salamander" to 1),
                16,
                288,
                "obj.salamander_tar_orange",
            ),
            Tree(
                "dbrow.hunter_net_trap_red",
                "red salamander",
                "npc.salamander_red",
                59,
                2720,
                listOf(
                    "loc.hunting_sapling_up_red",
                    "loc.hunting_sapling_setting_red",
                    "loc.hunting_sapling_set_red",
                    "loc.hunting_sapling_net_set_red",
                    "loc.hunting_sapling_catching_red",
                    "loc.hunting_sapling_full_red",
                    "loc.hunting_sapling_failing_red",
                    "loc.hunting_sapling_up_reset_red",
                    "loc.hunting_sapling_net_reset_red",
                ),
                listOf("obj.red_salamander" to 1),
                0,
                240,
                "obj.salamander_tar_red",
            ),
            Tree(
                // UNVERIFIED: its sounds and its ticks are those of the other salamanders (no capture has one caught)
                "dbrow.hunter_net_trap_black",
                "black salamander",
                "npc.salamander_black",
                67,
                3192,
                listOf(
                    "loc.hunting_sapling_up_black",
                    "loc.hunting_sapling_setting_black",
                    "loc.hunting_sapling_set_black",
                    "loc.hunting_sapling_net_set_black",
                    "loc.hunting_sapling_catching_black",
                    "loc.hunting_sapling_full_black",
                    "loc.hunting_sapling_failing_black",
                    "loc.hunting_sapling_up_reset_black",
                    "loc.hunting_sapling_net_reset_black",
                ),
                listOf("obj.black_salamander" to 1),
                0,
                212,
                "obj.salamander_tar_black",
            ),
            Tree(
                "dbrow.hunter_net_trap_mountain",
                "tecu salamander",
                "npc.salamander_mountain",
                79,
                3440,
                listOf(
                    "loc.hunting_sapling_up_mountain",
                    "loc.hunting_sapling_setting_mountain",
                    "loc.hunting_sapling_set_mountain",
                    "loc.hunting_sapling_net_set_mountain",
                    "loc.hunting_sapling_catching_mountain",
                    "loc.hunting_sapling_full_mountain",
                    "loc.hunting_sapling_failing_mountain",
                    "loc.hunting_sapling_up_reset_mountain",
                    "loc.hunting_sapling_net_reset_mountain",
                ),
                listOf("obj.immature_mountain_salamander" to 999, "obj.mountain_salamander" to 1),
                1,
                212,
                smokable = false,
                // UNVERIFIED: the line, also for a mature one (Leagues captures only)
                youngText = "The salamander that pops out of the net doesn't look to be fully grown.",
            ),
        )

    fun netTraps() =
        dbTable("dbtable.hunter_net_traps", serverOnly = true) {
            column("name", NAME, VarType.STRING)
            column("npc", NPC, VarType.NPC)
            column("level", LEVEL, VarType.INT)
            column("xp_tenths", XP_TENTHS, VarType.INT)
            column("locs", LOCS, VarType.LOC)
            column("loot", LOOT, VarType.OBJ, VarType.INT)
            column("low", LOW, VarType.INT)
            column("high", HIGH, VarType.INT)
            column("bait", BAIT, VarType.OBJ)
            column("smokable", SMOKABLE, VarType.BOOLEAN)
            column("young_text", YOUNG_TEXT, VarType.STRING)
            column("release_text", RELEASE_TEXT, VarType.STRING)

            for (tree in TREES) {
                row(tree.row) {
                    column(NAME, tree.name)
                    columnRSCM(NPC, tree.npc)
                    column(LEVEL, tree.level)
                    column(XP_TENTHS, tree.xpTenths)
                    column(LOCS, tree.locs.map { ConstantProvider.getMapping(it) })
                    column(LOOT, tree.loot.flatMap { (obj, weight) -> listOf(ConstantProvider.getMapping(obj), weight) })
                    column(LOW, tree.low)
                    column(HIGH, tree.high)
                    tree.bait?.let { columnRSCM(BAIT, it) }
                    column(SMOKABLE, tree.smokable)
                    tree.youngText?.let { column(YOUNG_TEXT, it) }
                    column(RELEASE_TEXT, tree.releaseText)
                }
            }
        }
}
