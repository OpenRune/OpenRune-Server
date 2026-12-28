package org.rsmod.content.skills.sailing.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.DBTableBuilder
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/** What the cache's `sailing_crew` rows leave out: who can be recruited, what they ask for, their NPCs and varbits. */
object CrewRecruitTable {
    const val CREW = 0
    const val KEY = 1
    const val NAME = 2
    const val PRONOUN = 3
    const val LEVEL = 4
    const val QUESTS = 5
    const val DIARIES = 6
    const val TEMPOROSS = 7
    const val REQUIREMENTS = 8
    const val RECRUIT_NPC = 9
    const val PANDEMONIUM_NPC = 10
    const val WORLD_NPC = 11
    const val DOCK_NPC = 12
    const val MET = 13
    const val UNLOCKED = 14
    const val VISIBILITY = 15

    private const val FIRST_ROW = 57390

    fun recruits(): DBTable =
        dbTable("dbtable.sailing_crew_recruit", serverOnly = true) {
            column("crew", CREW, VarType.DBROW)
            column("key", KEY, VarType.STRING)
            column("name", NAME, VarType.STRING)
            column("pronoun", PRONOUN, VarType.STRING)
            column("level", LEVEL, VarType.INT)
            column("quests", QUESTS, VarType.STRING)
            column("diaries", DIARIES, VarType.STRING)
            column("tempoross", TEMPOROSS, VarType.INT)
            column("requirements", REQUIREMENTS, VarType.STRING)
            column("recruit_npc", RECRUIT_NPC, VarType.NPC)
            column("pandemonium_npc", PANDEMONIUM_NPC, VarType.NPC)
            column("world_npc", WORLD_NPC, VarType.NPC)
            column("dock_npc", DOCK_NPC, VarType.NPC)
            column("met", MET, VarType.STRING)
            column("unlocked", UNLOCKED, VarType.STRING)
            column("visibility", VISIBILITY, VarType.STRING)

            with(CrewRecruitRows(this, FIRST_ROW)) {
                crewmate(
                    "dbrow.sailing_crew_generic_1",
                    key = "generic_1",
                    name = "Jobless Jim",
                    pronoun = "He",
                    level = 40,
                    requirements = "Level 40 Sailing.",
                    recruitNpc = "npc.sailing_crew_generic_1_unrecruited",
                    pandemoniumNpc = "npc.sailing_crew_generic_1_recruited",
                    worldNpc = "npc.sailing_crew_generic_1_world",
                    dockNpc = "npc.sailing_crew_generic_1_dock",
                    met = "varbit.sailing_crew_generic_1_met",
                    unlocked = "varbit.sailing_crew_generic_1_unlocked",
                    visibility = "varbit.sailing_crew_generic_1_visibility",
                )
                crewmate(
                    "dbrow.sailing_crew_generic_2",
                    key = "generic_2",
                    name = "Adventurer Ada",
                    pronoun = "She",
                    level = 55,
                    requirements = "Level 55 Sailing.",
                    pandemoniumNpc = "npc.sailing_crew_generic_2",
                    worldNpc = "npc.sailing_crew_generic_2_world",
                    dockNpc = "npc.sailing_crew_generic_2_dock",
                    met = "varbit.sailing_crew_generic_2_met",
                    unlocked = "varbit.sailing_crew_generic_2_unlocked",
                    visibility = "varbit.sailing_crew_generic_2_visibility",
                )
                crewmate(
                    "dbrow.sailing_crew_generic_3",
                    key = "generic_3",
                    name = "Jittery Jim",
                    pronoun = "He",
                    level = 70,
                    requirements = "Level 70 Sailing.",
                    recruitNpc = "npc.sailing_crew_generic_3_unrecruited",
                    pandemoniumNpc = "npc.sailing_crew_generic_3_recruited",
                    worldNpc = "npc.sailing_crew_generic_3_world",
                    dockNpc = "npc.sailing_crew_generic_3_dock",
                    met = "varbit.sailing_crew_generic_3_met",
                    unlocked = "varbit.sailing_crew_generic_3_unlocked",
                    visibility = "varbit.sailing_crew_generic_3_visibility",
                )
                crewmate(
                    "dbrow.sailing_crew_generic_4",
                    key = "generic_4",
                    name = "Jolly Jim",
                    pronoun = "He",
                    level = 85,
                    requirements = "Level 85 Sailing.",
                    recruitNpc = "npc.sailing_crew_generic_4_unrecruited",
                    pandemoniumNpc = "npc.sailing_crew_generic_4_recruited",
                    worldNpc = "npc.sailing_crew_generic_4_world",
                    dockNpc = "npc.sailing_crew_generic_4_dock",
                    met = "varbit.sailing_crew_generic_4_met",
                    unlocked = "varbit.sailing_crew_generic_4_unlocked",
                    visibility = "varbit.sailing_crew_generic_4_visibility",
                )
                crewmate(
                    "dbrow.sailing_crew_generic_5",
                    key = "generic_5",
                    name = "Sailor Jakob",
                    pronoun = "He",
                    level = 95,
                    requirements = "Level 95 Sailing.",
                    recruitNpc = "npc.sailing_crew_generic_5_unrecruited",
                    pandemoniumNpc = "npc.sailing_crew_generic_5_recruited",
                    worldNpc = "npc.sailing_crew_generic_5_world",
                    dockNpc = "npc.sailing_crew_generic_5_dock",
                    met = "varbit.sailing_crew_generic_5_met",
                    unlocked = "varbit.sailing_crew_generic_5_unlocked",
                    visibility = "varbit.sailing_crew_generic_5_visibility",
                )
                crewmate(
                    "dbrow.sailing_crew_werewolf",
                    key = "werewolf",
                    name = "Oarswoman Olga",
                    pronoun = "She",
                    level = 65,
                    quests = listOf("quest_inaidofthemyreque"),
                    requirements = "Level 65 Sailing. Gained access to Burgh de Rott.",
                    recruitNpc = "npc.sailing_crew_werewolf_unrecruited",
                    pandemoniumNpc = "npc.sailing_crew_werewolf_recruited",
                    worldNpc = "npc.sailing_crew_werewolf_world",
                    dockNpc = "npc.sailing_crew_werewolf_dock",
                    met = "varbit.sailing_crew_werewolf_met",
                    unlocked = "varbit.sailing_crew_werewolf_unlocked",
                    visibility = "varbit.sailing_crew_werewolf_visibility",
                )
                crewmate(
                    "dbrow.sailing_crew_fremennik",
                    key = "fremennik",
                    name = "Bosun Zarah",
                    pronoun = "She",
                    level = 80,
                    quests = listOf("quest_royaltrouble"),
                    diaries = listOf(
                        "varbit.fremennik_diary_easy_complete",
                        "varbit.fremennik_diary_medium_complete",
                        "varbit.fremennik_diary_hard_complete",
                    ),
                    requirements =
                        "Level 80 Sailing. Completion of Royal Trouble. Completion of the " +
                            "Easy, Medium and Hard Fremennik Achievement Diaries.",
                    recruitNpc = "npc.sailing_crew_fremennik_unrecruited",
                    pandemoniumNpc = "npc.sailing_crew_fremennik_recruited",
                    worldNpc = "npc.sailing_crew_fremennik_world",
                    dockNpc = "npc.sailing_crew_fremennik_dock",
                    met = "varbit.sailing_crew_fremennik_met",
                    unlocked = "varbit.sailing_crew_fremennik_unlocked",
                    visibility = "varbit.sailing_crew_fremennik_visibility",
                )
                crewmate(
                    "dbrow.sailing_crew_spirit_angler",
                    key = "spirit_angler",
                    name = "Spotter Virginia",
                    pronoun = "She",
                    level = 90,
                    tempoross = 100,
                    requirements = "Level 90 Sailing. Have subdued the Tempoross 100 times.",
                    recruitNpc = "npc.sailing_crew_spirit_angler_unrecruited",
                    pandemoniumNpc = "npc.sailing_crew_spirit_angler_recruited",
                    worldNpc = "npc.sailing_crew_spirit_angler_world",
                    dockNpc = "npc.sailing_crew_spirit_angler_dock",
                    met = "varbit.sailing_crew_spirit_angler_met",
                    unlocked = "varbit.sailing_crew_spirit_angler_unlocked",
                    visibility = "varbit.sailing_crew_spirit_angler_visibility",
                )
                crewmate(
                    "dbrow.sailing_crew_captain_siad",
                    key = "captain_siad",
                    name = "Ex-Captain Siad",
                    pronoun = "He",
                    level = 50,
                    quests = listOf("quest_touristtrap"),
                    requirements = "Level 50 Sailing. Completion of The Tourist Trap.",
                    pandemoniumNpc = "npc.sailing_crew_captain_siad_recruited",
                    worldNpc = "npc.sailing_crew_captain_siad_world",
                    dockNpc = "npc.sailing_crew_captain_siad_dock",
                    unlocked = "varbit.sailing_crew_captain_siad_unlocked",
                    visibility = "varbit.sailing_crew_captain_siad_visibility",
                )
                crewmate(
                    "dbrow.sailing_crew_ghost_jenkins",
                    key = "ghost_jenkins",
                    name = "Cabin Boy Jenkins",
                    pronoun = "He",
                    level = 60,
                    quests = listOf("quest_dragonslayer1", "quest_restlessghost"),
                    requirements = "Level 60 Sailing. Completion of Dragon Slayer I. Completion of The Restless Ghost.",
                    recruitNpc = "npc.sailing_crew_ghost_jenkins_unrecruited",
                    pandemoniumNpc = "npc.sailing_crew_ghost_jenkins_recruited",
                    worldNpc = "npc.sailing_crew_ghost_jenkins_world",
                    dockNpc = "npc.sailing_crew_ghost_jenkins_dock",
                    met = "varbit.sailing_crew_ghost_jenkins_met",
                    unlocked = "varbit.sailing_crew_ghost_jenkins_unlocked",
                    visibility = "varbit.sailing_crew_ghost_jenkins_visibility_control",
                )
            }
        }
}

private class CrewRecruitRows(private val table: DBTableBuilder, private var nextRow: Int) {
    fun crewmate(
        crew: String,
        key: String,
        name: String,
        pronoun: String,
        level: Int,
        requirements: String,
        pandemoniumNpc: String,
        worldNpc: String,
        dockNpc: String,
        unlocked: String,
        visibility: String,
        met: String? = null,
        recruitNpc: String? = null,
        quests: List<String> = emptyList(),
        diaries: List<String> = emptyList(),
        tempoross: Int? = null,
    ) {
        table.row(nextRow++) {
            columnRSCM(CrewRecruitTable.CREW, crew)
            column(CrewRecruitTable.KEY, key)
            column(CrewRecruitTable.NAME, name)
            column(CrewRecruitTable.PRONOUN, pronoun)
            column(CrewRecruitTable.LEVEL, level)
            if (quests.isNotEmpty()) column(CrewRecruitTable.QUESTS, *quests.toTypedArray())
            if (diaries.isNotEmpty()) column(CrewRecruitTable.DIARIES, *diaries.toTypedArray())
            if (tempoross != null) column(CrewRecruitTable.TEMPOROSS, tempoross)
            column(CrewRecruitTable.REQUIREMENTS, requirements)
            if (recruitNpc != null) columnRSCM(CrewRecruitTable.RECRUIT_NPC, recruitNpc)
            columnRSCM(CrewRecruitTable.PANDEMONIUM_NPC, pandemoniumNpc)
            columnRSCM(CrewRecruitTable.WORLD_NPC, worldNpc)
            columnRSCM(CrewRecruitTable.DOCK_NPC, dockNpc)
            if (met != null) column(CrewRecruitTable.MET, met)
            column(CrewRecruitTable.UNLOCKED, unlocked)
            column(CrewRecruitTable.VISIBILITY, visibility)
        }
    }
}
