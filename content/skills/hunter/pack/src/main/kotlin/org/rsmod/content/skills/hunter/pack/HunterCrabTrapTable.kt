package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.constants.ConstantProvider
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object HunterCrabTrapTable {
    const val LOCS = 0
    const val VARBITS = 1
    const val CRAB = 2
    const val CATCHES = 3
    const val LEVEL = 4
    const val XP = 5
    const val SAILING_LEVEL = 6
    const val BAIT = 7
    const val DELAY_TICKS = 8
    const val QUEST = 9
    const val QUEST_VAR = 10
    const val QUEST_NAME = 11

    private class Site(
        val row: String,
        val locs: List<String>,
        val varbits: List<String>,
        val crab: String,
        val catches: List<String>,
        val level: Int,
        val xp: Int,
        val sailing: Int,
        val bait: String,
        val delay: Int,
        val quest: String,
        val questVar: String,
        val questName: String,
    )

    private val SITES =
        listOf(
            Site(
                row = "dbrow.hunter_crab_trap_pandemonium",
                locs =
                    listOf(
                        "loc.crab_trap_pandemonium_1",
                        "loc.crab_trap_pandemonium_2",
                        "loc.crab_trap_pandemonium_3",
                        "loc.crab_trap_pandemonium_4",
                        "loc.crab_trap_pandemonium_5",
                    ),
                varbits =
                    listOf(
                        "varbit.crab_trap_pandemonium_1",
                        "varbit.crab_trap_pandemonium_2",
                        "varbit.crab_trap_pandemonium_3",
                        "varbit.crab_trap_pandemonium_4",
                        "varbit.crab_trap_pandemonium_5",
                    ),
                crab = "npc.red_crab",
                catches = listOf("obj.red_crab"),
                level = 21,
                xp = 64,
                sailing = 1,
                bait = "obj.brut_fish_cuts",
                delay = 15,
                quest = "quest_pandemonium",
                questVar = "varbit.sailing_intro",
                questName = "Pandemonium",
            ),
            Site(
                row = "dbrow.hunter_crab_trap_great_conch_north",
                locs =
                    listOf(
                        "loc.crab_trap_great_conch_north_1",
                        "loc.crab_trap_great_conch_north_2",
                        "loc.crab_trap_great_conch_north_3",
                        "loc.crab_trap_great_conch_north_4",
                        "loc.crab_trap_great_conch_north_5",
                    ),
                varbits =
                    listOf(
                        "varbit.crab_trap_great_conch_north_1",
                        "varbit.crab_trap_great_conch_north_2",
                        "varbit.crab_trap_great_conch_north_3",
                        "varbit.crab_trap_great_conch_north_4",
                        "varbit.crab_trap_great_conch_north_5",
                    ),
                crab = "npc.blue_crab",
                catches = listOf("obj.blue_crab"),
                level = 48,
                xp = 136,
                sailing = 45,
                bait = "obj.brut_fish_cuts",
                delay = 15,
                quest = "quest_troubledtortugans",
                questVar = "varbit.tt",
                questName = "Troubled Tortugans",
            ),
            Site(
                row = "dbrow.hunter_crab_trap_great_conch_east",
                locs =
                    listOf(
                        "loc.crab_trap_great_conch_east_1",
                        "loc.crab_trap_great_conch_east_2",
                        "loc.crab_trap_great_conch_east_3",
                        "loc.crab_trap_great_conch_east_4",
                        "loc.crab_trap_great_conch_east_5",
                    ),
                varbits =
                    listOf(
                        "varbit.crab_trap_great_conch_east_1",
                        "varbit.crab_trap_great_conch_east_2",
                        "varbit.crab_trap_great_conch_east_3",
                        "varbit.crab_trap_great_conch_east_4",
                        "varbit.crab_trap_great_conch_east_5",
                    ),
                crab = "npc.blue_crab",
                catches = listOf("obj.blue_crab"),
                level = 48,
                xp = 136,
                sailing = 45,
                bait = "obj.brut_fish_cuts",
                delay = 15,
                quest = "quest_troubledtortugans",
                questVar = "varbit.tt",
                questName = "Troubled Tortugans",
            ),
            Site(
                row = "dbrow.hunter_crab_trap_crown_jewel",
                locs =
                    listOf(
                        "loc.crab_trap_crown_jewel_1",
                        "loc.crab_trap_crown_jewel_2",
                        "loc.crab_trap_crown_jewel_3",
                        "loc.crab_trap_crown_jewel_4",
                        "loc.crab_trap_crown_jewel_5",
                    ),
                varbits =
                    listOf(
                        "varbit.crab_trap_crown_jewel_1",
                        "varbit.crab_trap_crown_jewel_2",
                        "varbit.crab_trap_crown_jewel_3",
                        "varbit.crab_trap_crown_jewel_4",
                        "varbit.crab_trap_crown_jewel_5",
                    ),
                crab = "npc.rainbow_crab_a",
                catches = listOf("obj.rainbow_crab_a", "obj.rainbow_crab_b", "obj.rainbow_crab_c"),
                level = 77,
                xp = 216,
                sailing = 64,
                bait = "obj.sailing_fine_fish_offcuts",
                delay = 25,
                quest = "",
                questVar = "",
                questName = "",
            ),
        )

    fun crabTraps() =
        dbTable("dbtable.hunter_crab_traps", serverOnly = true) {
            column("locs", LOCS, VarType.LOC)
            column("varbits", VARBITS, VarType.STRING)
            column("crab", CRAB, VarType.NPC)
            column("catches", CATCHES, VarType.OBJ)
            column("level", LEVEL, VarType.INT)
            column("xp", XP, VarType.INT)
            column("sailing_level", SAILING_LEVEL, VarType.INT)
            column("bait", BAIT, VarType.OBJ)
            column("delay_ticks", DELAY_TICKS, VarType.INT)
            column("quest", QUEST, VarType.STRING)
            column("quest_var", QUEST_VAR, VarType.STRING)
            column("quest_name", QUEST_NAME, VarType.STRING)

            for (s in SITES) {
                row(s.row) {
                    column(LOCS, s.locs.map { ConstantProvider.getMapping(it) })
                    column(VARBITS, s.varbits)
                    columnRSCM(CRAB, s.crab)
                    column(CATCHES, s.catches.map { ConstantProvider.getMapping(it) })
                    column(LEVEL, s.level)
                    column(XP, s.xp)
                    column(SAILING_LEVEL, s.sailing)
                    columnRSCM(BAIT, s.bait)
                    column(DELAY_TICKS, s.delay)
                    column(QUEST, s.quest)
                    column(QUEST_VAR, s.questVar)
                    column(QUEST_NAME, s.questName)
                }
            }
        }
}
