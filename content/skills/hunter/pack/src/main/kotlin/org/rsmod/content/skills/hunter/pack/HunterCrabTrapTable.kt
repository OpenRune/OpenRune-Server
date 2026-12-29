package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.constants.ConstantProvider
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object HunterCrabTrapTable {
    const val LOCS = 0
    const val CRAB = 1
    const val CATCHES = 2
    const val LEVEL = 3
    const val XP = 4
    const val SAILING_LEVEL = 5
    const val BAIT = 6
    const val DELAY_TICKS = 7
    const val QUEST = 8
    const val QUEST_VAR = 9
    const val LOOT_SOURCE = 10
    const val QUEST_ROW = 11

    // UNVERIFIED: the loot tracker's source (its name in enum 4976)
    private const val CRAB_TRAPPING = 130

    private class Site(
        val row: String,
        val locs: List<Pair<String, Int>>,
        val crab: String,
        val catches: List<Pair<String, Int>>,
        val level: Int,
        val xp: Int,
        val sailing: Int,
        val bait: String,
        val delay: Int,
        val quest: String,
        val questVar: String,
        val questRow: String? = null,
    )

    private val SITES =
        listOf(
            Site(
                row = "dbrow.hunter_crab_trap_pandemonium",
                locs =
                    listOf(
                        "loc.crab_trap_pandemonium_1" to 3,
                        "loc.crab_trap_pandemonium_2" to 3,
                        "loc.crab_trap_pandemonium_3" to 4,
                        "loc.crab_trap_pandemonium_4" to 3,
                        "loc.crab_trap_pandemonium_5" to 4,
                    ),
                crab = "npc.red_crab",
                catches = listOf("obj.red_crab" to 3),
                level = 21,
                xp = 64,
                sailing = 1,
                bait = "obj.brut_fish_cuts",
                delay = 15,
                quest = "quest_pandemonium",
                questVar = "varbit.sailing_intro",
                questRow = "dbrow.quest_pandemonium",
            ),
            Site(
                row = "dbrow.hunter_crab_trap_great_conch_north",
                // UNVERIFIED: the 3 tiles and ticks a crab walks to each trap (guess; no recording has these traps)
                locs =
                    listOf(
                        "loc.crab_trap_great_conch_north_1" to 3,
                        "loc.crab_trap_great_conch_north_2" to 3,
                        "loc.crab_trap_great_conch_north_3" to 3,
                        "loc.crab_trap_great_conch_north_4" to 3,
                        "loc.crab_trap_great_conch_north_5" to 3,
                    ),
                crab = "npc.blue_crab",
                catches = listOf("obj.blue_crab" to 3),
                level = 48,
                xp = 136,
                sailing = 45,
                bait = "obj.brut_fish_cuts",
                delay = 15,
                quest = "quest_troubledtortugans",
                questVar = "varbit.tt",
                questRow = "dbrow.quest_troubledtortugans",
            ),
            Site(
                row = "dbrow.hunter_crab_trap_great_conch_east",
                // UNVERIFIED: the 3 tiles and ticks a crab walks to each trap (guess; no recording has these traps)
                locs =
                    listOf(
                        "loc.crab_trap_great_conch_east_1" to 3,
                        "loc.crab_trap_great_conch_east_2" to 3,
                        "loc.crab_trap_great_conch_east_3" to 3,
                        "loc.crab_trap_great_conch_east_4" to 3,
                        "loc.crab_trap_great_conch_east_5" to 3,
                    ),
                crab = "npc.blue_crab",
                catches = listOf("obj.blue_crab" to 3),
                level = 48,
                xp = 136,
                sailing = 45,
                bait = "obj.brut_fish_cuts",
                delay = 15,
                quest = "quest_troubledtortugans",
                questVar = "varbit.tt",
                questRow = "dbrow.quest_troubledtortugans",
            ),
            Site(
                row = "dbrow.hunter_crab_trap_crown_jewel",
                // UNVERIFIED: the 3 tiles and ticks a crab walks to each trap (guess; no recording has these traps)
                locs =
                    listOf(
                        "loc.crab_trap_crown_jewel_1" to 3,
                        "loc.crab_trap_crown_jewel_2" to 3,
                        "loc.crab_trap_crown_jewel_3" to 3,
                        "loc.crab_trap_crown_jewel_4" to 3,
                        "loc.crab_trap_crown_jewel_5" to 3,
                    ),
                // UNVERIFIED: the crab that comes is of this variety whichever is caught (guess)
                crab = "npc.rainbow_crab_a",
                catches = listOf("obj.rainbow_crab_a" to 3, "obj.rainbow_crab_b" to 4, "obj.rainbow_crab_c" to 5),
                level = 77,
                xp = 216,
                sailing = 64,
                bait = "obj.sailing_fine_fish_offcuts",
                delay = 25,
                quest = "",
                questVar = "",
            ),
        )

    fun crabTraps() =
        dbTable("dbtable.hunter_crab_traps", serverOnly = true) {
            column("locs", LOCS, VarType.LOC, VarType.INT)
            column("crab", CRAB, VarType.NPC)
            column("catches", CATCHES, VarType.OBJ, VarType.INT)
            column("level", LEVEL, VarType.INT)
            column("xp", XP, VarType.INT)
            column("sailing_level", SAILING_LEVEL, VarType.INT)
            column("bait", BAIT, VarType.OBJ)
            column("delay_ticks", DELAY_TICKS, VarType.INT)
            column("quest", QUEST, VarType.STRING)
            column("quest_var", QUEST_VAR, VarType.STRING)
            column("loot_source", LOOT_SOURCE, VarType.INT)
            column("quest_row", QUEST_ROW, VarType.DBROW)

            for (s in SITES) {
                row(s.row) {
                    column(LOCS, s.locs.flatMap { (loc, walk) -> listOf(ConstantProvider.getMapping(loc), walk) })
                    columnRSCM(CRAB, s.crab)
                    column(CATCHES, s.catches.flatMap { (obj, state) -> listOf(ConstantProvider.getMapping(obj), state) })
                    column(LEVEL, s.level)
                    column(XP, s.xp)
                    column(SAILING_LEVEL, s.sailing)
                    columnRSCM(BAIT, s.bait)
                    column(DELAY_TICKS, s.delay)
                    column(QUEST, s.quest)
                    column(QUEST_VAR, s.questVar)
                    column(LOOT_SOURCE, CRAB_TRAPPING)
                    s.questRow?.let { columnRSCM(QUEST_ROW, it) }
                }
            }
        }
}
