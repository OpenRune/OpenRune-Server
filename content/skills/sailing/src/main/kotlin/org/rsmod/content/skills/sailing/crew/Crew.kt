package org.rsmod.content.skills.sailing.crew

import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.table.sailing.SailingCrewRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.sailing.BoatType
import org.rsmod.content.skills.sailing.SailingQuests
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

/**
 * `Common.Crew.js`, which follow the OSRS Wiki's
 * Crew Management page and the skill guide: their Sailing level (boostable) and other
 * requirements, where they wait to be recruited and where they spend their time at the
 * Pandemonium once they have been, and the requirements message the game gives for them.
 */
public data class Crewmate(
    /** Their `unique_id` in cache table 173 (sailing_crew), as the crew slot varbits hold it. */
    val id: Int,
    val key: String,
    val name: String,
    val level: Int,
    val pronoun: String,
    val quests: List<String> = emptyList(),
    /** Diary varbits that must be set. */
    val diaries: List<String> = emptyList(),
    val tempoross: Int = 0,
    /** The NPC they're recruited from and where it stands, if they're spawned for it. */
    val recruitNpc: String?,
    val recruitAt: CoordGrid?,
    /** The NPC at the Pandemonium, where they wait once recruited. */
    val pandemoniumNpc: String,
    val pandemoniumAt: CoordGrid,
    /** What the game lists after "You require the following to recruit this crew member: ". */
    val requirements: String,
) {
    val varbitMet: String?
        get() = if (key == "captain_siad") null else VARBIT_CREW_MET.getValue("$key")

    val varbitUnlocked: String
        get() = VARBIT_CREW_UNLOCKED.getValue("$key")

    val varbitVisibility: String
        get() = if (key == "ghost_jenkins") "varbit.sailing_crew_ghost_jenkins_visibility_control" else VARBIT_CREW_VISIBILITY.getValue("$key")

    /** The NPC that stands on the boat: Command for the captain, nothing for anyone else. */
    val shipNpc: String
        get() = NPC_CREW_SHIP.getValue("$key")

    /** The form that waits on the docks, shown by `sailing_crew_on_dock`. */
    val dockNpc: String
        get() = NPC_CREW_DOCK.getValue("$key")
}

public object Crew {
    /** Crew slots unlock at these (unboosted) Sailing levels, one each. */
    public val SLOT_LEVELS: List<Int> = listOf(40, 55, 70, 85, 95)
    public const val MAX_SLOTS: Int = 5

    /** Crew management needs this Sailing level. */
    public const val MANAGE_LEVEL: Int = 40

    public const val PANDEMONIUM: String = "quest_pandemonium"

    /** Where a crewmate is seen: at their recruit spot, the Pandemonium, aboard, or on the docks. */
    public const val UNRECRUITED: Int = 0
    public const val AT_PANDEMONIUM: Int = 1
    public const val ABOARD: Int = 2
    public const val ON_DOCK: Int = 3

    /** A crew slot's job (client script 9031): idle, the sails, the helm, both, repairs, a hotspot. */
    public const val POSITION_IDLE: Int = 0

    public const val VARBIT_SELECTED_CREW: String = "varbit.sailing_crew_selected_crew_id"
    public const val VARBIT_SELECTED_SLOT: String = "varbit.sailing_crew_selected_slot_id"
    public const val VARBIT_JENKINS_CRANDOR: String = "varbit.sailing_crew_ghost_jenkins_visibility_crandor"
    public const val VARP_TEMPOROSS_KILLS: String = "varp.total_tempoross_kills"

    /** The crewmate waiting on the docks (their id), set on disembarking while ashore. */
    public const val VARBIT_ON_DOCK: String = "varbit.sailing_crew_on_dock"

    private const val VARBIT_WHIRLPOOL_SURPRISE = "varbit.sailing_sidepanel_whirlpool_surprise_active"

    /** The crewmate left waiting with the boat and the port they wait at, as [CrewDeck.dockWaiting] packs them. */
    public const val VARP_DOCK_WAITING: String = "varp.sailing_crew_dock_waiting"

    public fun slotVarbit(slot: Int): String = VARBIT_CREW_SLOT.getValue("${slot + 1}")

    /** The sidepanel's crew list: who is aboard in each slot, and their job. */
    public fun sidepanelVarbit(slot: Int): String = VARBIT_SIDEPANEL_CREW_SLOT.getValue("${slot + 1}")

    public fun sidepanelPositionVarbit(slot: Int): String = VARBIT_SIDEPANEL_CREW_SLOT_POSITION.getValue("${slot + 1}")

    /**
     * How many crewmates sail on a boat: none on a
     * raft, two on a skiff and five on a sloop (Wiki: the crew in the first slots board).
     */
    public fun capacity(type: BoatType): Int =
        when (type) {
            BoatType.Raft -> 0
            BoatType.Skiff -> 2
            BoatType.Sloop -> 5
        }

    public const val TOO_MANY: String =
        "One or more members of your crew cannot board this boat due to its limited size."

    public fun positionVarbit(slot: Int): String = VARBIT_CREW_SLOT_POSITION.getValue("${slot + 1}")

    public const val NEED_40: String = "You need a Sailing level of 40 to manage a crew."
    public const val REQUIRE: String = "You require the following to recruit this crew member: "

    private fun at(x: Int, z: Int): CoordGrid = CoordGrid(x, z, 0)

    public val ALL: List<Crewmate> =
        listOf(
            Crewmate(
                1, "generic_1", "Jobless Jim", 40, "He",
                recruitNpc = "npc.sailing_crew_generic_1_unrecruited", recruitAt = at(3051, 3256),
                pandemoniumNpc = "npc.sailing_crew_generic_1_recruited", pandemoniumAt = at(3062, 2974),
                requirements = "Level 40 Sailing.",
            ),
            Crewmate(
                2, "generic_2", "Adventurer Ada", 55, "She",
                // Ada waits at the Pandemonium before and after she's recruited.
                recruitNpc = null, recruitAt = null,
                pandemoniumNpc = "npc.sailing_crew_generic_2", pandemoniumAt = at(3047, 2970),
                requirements = "Level 55 Sailing.",
            ),
            Crewmate(
                3, "generic_3", "Jittery Jim", 70, "He",
                recruitNpc = "npc.sailing_crew_generic_3_unrecruited", recruitAt = at(2653, 3165),
                pandemoniumNpc = "npc.sailing_crew_generic_3_recruited", pandemoniumAt = at(3044, 2976),
                requirements = "Level 70 Sailing.",
            ),
            Crewmate(
                4, "generic_4", "Jolly Jim", 85, "He",
                recruitNpc = "npc.sailing_crew_generic_4_unrecruited", recruitAt = at(2796, 3163),
                pandemoniumNpc = "npc.sailing_crew_generic_4_recruited", pandemoniumAt = at(3048, 2974),
                requirements = "Level 85 Sailing.",
            ),
            Crewmate(
                5, "generic_5", "Sailor Jakob", 95, "He",
                recruitNpc = "npc.sailing_crew_generic_5_unrecruited", recruitAt = at(2803, 3412),
                pandemoniumNpc = "npc.sailing_crew_generic_5_recruited", pandemoniumAt = at(3055, 2971),
                requirements = "Level 95 Sailing.",
            ),
            Crewmate(
                6, "werewolf", "Oarswoman Olga", 65, "She",
                quests = listOf("quest_inaidofthemyreque"),
                recruitNpc = "npc.sailing_crew_werewolf_unrecruited", recruitAt = at(3491, 3189),
                pandemoniumNpc = "npc.sailing_crew_werewolf_recruited", pandemoniumAt = at(3043, 2984),
                requirements = "Level 65 Sailing. Gained access to Burgh de Rott.",
            ),
            Crewmate(
                7, "fremennik", "Bosun Zarah", 80, "She",
                quests = listOf("quest_royaltrouble"),
                diaries =
                    listOf(
                        "varbit.fremennik_diary_easy_complete",
                        "varbit.fremennik_diary_medium_complete",
                        "varbit.fremennik_diary_hard_complete",
                    ),
                recruitNpc = "npc.sailing_crew_fremennik_unrecruited", recruitAt = at(2617, 3843),
                pandemoniumNpc = "npc.sailing_crew_fremennik_recruited", pandemoniumAt = at(3065, 2979),
                requirements =
                    "Level 80 Sailing. Completion of Royal Trouble. Completion of the Easy, Medium and Hard " +
                        "Fremennik Achievement Diaries.",
            ),
            Crewmate(
                8, "spirit_angler", "Spotter Virginia", 90, "She",
                tempoross = 100,
                recruitNpc = "npc.sailing_crew_spirit_angler_unrecruited", recruitAt = at(3183, 2848),
                pandemoniumNpc = "npc.sailing_crew_spirit_angler_recruited", pandemoniumAt = at(3040, 2998),
                requirements = "Level 90 Sailing. Have subdued the Tempoross 100 times.",
            ),
            Crewmate(
                9, "captain_siad", "Ex-Captain Siad", 50, "He",
                quests = listOf("quest_touristtrap"),
                // Recruited from Captain Siad at the Desert Mining Camp, spawned by the map.
                recruitNpc = null, recruitAt = null,
                pandemoniumNpc = "npc.sailing_crew_captain_siad_recruited", pandemoniumAt = at(3052, 2979),
                requirements = "Level 50 Sailing. Completion of The Tourist Trap.",
            ),
            Crewmate(
                10, "ghost_jenkins", "Cabin Boy Jenkins", 60, "He",
                quests = listOf("quest_dragonslayer1", "quest_restlessghost"),
                recruitNpc = "npc.sailing_crew_ghost_jenkins_unrecruited", recruitAt = at(2852, 3235),
                pandemoniumNpc = "npc.sailing_crew_ghost_jenkins_recruited", pandemoniumAt = at(3048, 2994),
                requirements = "Level 60 Sailing. Completion of Dragon Slayer I. Completion of The Restless Ghost.",
            ),
        )

    public fun byId(id: Int): Crewmate? = ALL.firstOrNull { it.id == id }

    public fun byKey(key: String): Crewmate = ALL.first { it.key == key }

    public fun pandemoniumDone(player: Player): Boolean = SailingQuests.completed(player, PANDEMONIUM)

    public fun canManage(player: Player): Boolean = player.stat(SAILING) >= MANAGE_LEVEL

    /** Every requirement a crewmate asks for; their Sailing level may be boosted (Wiki). */
    public fun meetsRequirements(player: Player, crew: Crewmate): Boolean {
        if (player.stat(SAILING) < crew.level) {
            return false
        }
        if (crew.quests.any { !QuestRequirements.hasCompleted(player, it) }) {
            return false
        }
        if (crew.diaries.any { player.vars[it] == 0 }) {
            return false
        }
        return crew.tempoross == 0 || player.vars[VARP_TEMPOROSS_KILLS] >= crew.tempoross
    }

    /** Hearing ghosts: a ghostspeak amulet, or Morytania legs 2 or better (Wiki, Cabin Boy Jenkins). */
    public fun hearsGhosts(player: Player): Boolean =
        GHOSTSPEAK.any { it in player.worn }

    private val GHOSTSPEAK =
        listOf(
            "obj.amulet_of_ghostspeak",
            "obj.amulet_of_ghostspeak_enchanted",
            "obj.morytania_legs_medium",
            "obj.morytania_legs_hard",
            "obj.morytania_legs_elite",
        )

    public fun isRecruited(player: Player, crew: Crewmate): Boolean = player.vars[crew.varbitUnlocked] == 1

    public fun hasMet(player: Player, crew: Crewmate): Boolean = crew.varbitMet?.let { player.vars[it] == 1 } ?: false

    public fun setMet(player: Player, crew: Crewmate) {
        val varbit = crew.varbitMet ?: return
        if (player.vars[varbit] == 0) {
            player.setVarbit(varbit, 1)
        }
    }

    /** Crew slots unlocked by the player's unboosted Sailing level. */
    public fun slotLimit(player: Player): Int = SLOT_LEVELS.count { player.statBase(SAILING) >= it }

    public fun slot(player: Player, slot: Int): Int = player.vars[slotVarbit(slot)]

    public fun slotOf(player: Player, crew: Crewmate): Int = (0 until MAX_SLOTS).firstOrNull { slot(player, it) == crew.id } ?: -1

    public fun freeSlot(player: Player): Int = (0 until slotLimit(player)).firstOrNull { slot(player, it) == 0 } ?: -1

    /** The crewmates in the player's crew, by slot. */
    public fun members(player: Player): List<Crewmate> = (0 until MAX_SLOTS).mapNotNull { byId(slot(player, it)) }

    /**
     * Recruits [crew]: they're unlocked, met, and take the first free crew slot if there is one.
     * Returns the slot they took, or -1 when they've gone to wait at the Pandemonium.
     */
    public fun recruit(player: Player, crew: Crewmate): Int {
        setMet(player, crew)
        player.setVarbit(crew.varbitUnlocked, 1)
        val slot = if (slotOf(player, crew) >= 0) -1 else freeSlot(player)
        if (slot >= 0) {
            setSlot(player, slot, crew.id)
        }
        return slot
    }

    /** Puts a crewmate (0 for none) in a slot, idle; a crewmate in another slot moves out of it. */
    public fun setSlot(player: Player, slot: Int, id: Int) {
        if (id != 0) {
            for (other in 0 until MAX_SLOTS) {
                if (other != slot && slot(player, other) == id) {
                    player.setVarbit(slotVarbit(other), 0)
                    player.setVarbit(positionVarbit(other), POSITION_IDLE)
                }
            }
        }
        player.setVarbit(slotVarbit(slot), id)
        player.setVarbit(positionVarbit(slot), POSITION_IDLE)
    }

    /**
     * The crewmate's Deckhandiness, from 1 to 5, as the client works it out: their cache stat, at
     * least 2 while a whirlpool surprise is active.
     */
    public fun deckhandiness(player: Player, crew: Crewmate): Int {
        val stat = SailingCrewRow.all().firstOrNull { it.uniqueId == crew.id }?.statDeckhandiness ?: 1
        val boosted = if (player.vars[VARBIT_WHIRLPOOL_SURPRISE] == 1) maxOf(stat, 2) else stat
        return boosted.coerceIn(1, 5)
    }

    /** The crewmates in the slots that sail on a boat holding [capacity], first slots first. */
    public fun sailing(player: Player, capacity: Int): List<Pair<Int, Crewmate>> =
        (0 until MAX_SLOTS).mapNotNull { slot -> byId(slot(player, slot))?.let { slot to it } }.take(capacity)

    /**
     * Sends where each crewmate is seen: at their recruit spot until recruited, then at the
     * Pandemonium, aboard the player's boat ([aboard], by id) or waiting on the docks while the
     * player is ashore. Jenkins haunts Crandor until recruited.
     */
    public fun refreshVisibility(player: Player, aboard: Collection<Int> = emptyList()) {
        val onDock = if (player.worldEntity == null) CrewDeck.waitingCrew(player) else 0
        for (crew in ALL) {
            val visibility =
                when {
                    !isRecruited(player, crew) -> UNRECRUITED
                    crew.id in aboard -> ABOARD
                    crew.id == onDock -> ON_DOCK
                    else -> AT_PANDEMONIUM
                }
            if (player.vars[crew.varbitVisibility] != visibility) {
                player.setVarbit(crew.varbitVisibility, visibility)
            }
        }
        val crandor = if (isRecruited(player, byKey("ghost_jenkins"))) 0 else 1
        if (player.vars[VARBIT_JENKINS_CRANDOR] != crandor) {
            player.setVarbit(VARBIT_JENKINS_CRANDOR, crandor)
        }
    }

    private const val SAILING = "stat.sailing"
}

private val VARBIT_CREW_MET: Map<String, String> =
    mapOf(
        "werewolf" to "varbit.sailing_crew_werewolf_met",
        "fremennik" to "varbit.sailing_crew_fremennik_met",
        "generic_1" to "varbit.sailing_crew_generic_1_met",
        "generic_2" to "varbit.sailing_crew_generic_2_met",
        "generic_3" to "varbit.sailing_crew_generic_3_met",
        "generic_4" to "varbit.sailing_crew_generic_4_met",
        "generic_5" to "varbit.sailing_crew_generic_5_met",
        "ghost_jenkins" to "varbit.sailing_crew_ghost_jenkins_met",
        "spirit_angler" to "varbit.sailing_crew_spirit_angler_met",
    )

private val VARBIT_CREW_UNLOCKED: Map<String, String> =
    mapOf(
        "werewolf" to "varbit.sailing_crew_werewolf_unlocked",
        "fremennik" to "varbit.sailing_crew_fremennik_unlocked",
        "generic_1" to "varbit.sailing_crew_generic_1_unlocked",
        "generic_2" to "varbit.sailing_crew_generic_2_unlocked",
        "generic_3" to "varbit.sailing_crew_generic_3_unlocked",
        "generic_4" to "varbit.sailing_crew_generic_4_unlocked",
        "generic_5" to "varbit.sailing_crew_generic_5_unlocked",
        "captain_siad" to "varbit.sailing_crew_captain_siad_unlocked",
        "ghost_jenkins" to "varbit.sailing_crew_ghost_jenkins_unlocked",
        "spirit_angler" to "varbit.sailing_crew_spirit_angler_unlocked",
    )

private val VARBIT_CREW_VISIBILITY: Map<String, String> =
    mapOf(
        "werewolf" to "varbit.sailing_crew_werewolf_visibility",
        "fremennik" to "varbit.sailing_crew_fremennik_visibility",
        "generic_1" to "varbit.sailing_crew_generic_1_visibility",
        "generic_2" to "varbit.sailing_crew_generic_2_visibility",
        "generic_3" to "varbit.sailing_crew_generic_3_visibility",
        "generic_4" to "varbit.sailing_crew_generic_4_visibility",
        "generic_5" to "varbit.sailing_crew_generic_5_visibility",
        "captain_siad" to "varbit.sailing_crew_captain_siad_visibility",
        "spirit_angler" to "varbit.sailing_crew_spirit_angler_visibility",
    )

private val NPC_CREW_SHIP: Map<String, String> =
    mapOf(
        "werewolf" to "npc.sailing_crew_werewolf_ship",
        "fremennik" to "npc.sailing_crew_fremennik_ship",
        "generic_1" to "npc.sailing_crew_generic_1_ship",
        "generic_2" to "npc.sailing_crew_generic_2_ship",
        "generic_3" to "npc.sailing_crew_generic_3_ship",
        "generic_4" to "npc.sailing_crew_generic_4_ship",
        "generic_5" to "npc.sailing_crew_generic_5_ship",
        "captain_siad" to "npc.sailing_crew_captain_siad_ship",
        "ghost_jenkins" to "npc.sailing_crew_ghost_jenkins_ship",
        "spirit_angler" to "npc.sailing_crew_spirit_angler_ship",
    )

private val NPC_CREW_DOCK: Map<String, String> =
    mapOf(
        "werewolf" to "npc.sailing_crew_werewolf_dock",
        "fremennik" to "npc.sailing_crew_fremennik_dock",
        "generic_1" to "npc.sailing_crew_generic_1_dock",
        "generic_2" to "npc.sailing_crew_generic_2_dock",
        "generic_3" to "npc.sailing_crew_generic_3_dock",
        "generic_4" to "npc.sailing_crew_generic_4_dock",
        "generic_5" to "npc.sailing_crew_generic_5_dock",
        "captain_siad" to "npc.sailing_crew_captain_siad_dock",
        "ghost_jenkins" to "npc.sailing_crew_ghost_jenkins_dock",
        "spirit_angler" to "npc.sailing_crew_spirit_angler_dock",
    )

private val VARBIT_CREW_SLOT: Map<String, String> =
    mapOf(
        "1" to "varbit.sailing_crew_slot_1",
        "2" to "varbit.sailing_crew_slot_2",
        "3" to "varbit.sailing_crew_slot_3",
        "4" to "varbit.sailing_crew_slot_4",
        "5" to "varbit.sailing_crew_slot_5",
    )

private val VARBIT_SIDEPANEL_CREW_SLOT: Map<String, String> =
    mapOf(
        "1" to "varbit.sailing_sidepanel_crew_slot_1",
        "2" to "varbit.sailing_sidepanel_crew_slot_2",
        "3" to "varbit.sailing_sidepanel_crew_slot_3",
        "4" to "varbit.sailing_sidepanel_crew_slot_4",
        "5" to "varbit.sailing_sidepanel_crew_slot_5",
    )

private val VARBIT_SIDEPANEL_CREW_SLOT_POSITION: Map<String, String> =
    mapOf(
        "1" to "varbit.sailing_sidepanel_crew_slot_1_position",
        "2" to "varbit.sailing_sidepanel_crew_slot_2_position",
        "3" to "varbit.sailing_sidepanel_crew_slot_3_position",
        "4" to "varbit.sailing_sidepanel_crew_slot_4_position",
        "5" to "varbit.sailing_sidepanel_crew_slot_5_position",
    )

private val VARBIT_CREW_SLOT_POSITION: Map<String, String> =
    mapOf(
        "1" to "varbit.sailing_crew_slot_1_position",
        "2" to "varbit.sailing_crew_slot_2_position",
        "3" to "varbit.sailing_crew_slot_3_position",
        "4" to "varbit.sailing_crew_slot_4_position",
        "5" to "varbit.sailing_crew_slot_5_position",
    )
