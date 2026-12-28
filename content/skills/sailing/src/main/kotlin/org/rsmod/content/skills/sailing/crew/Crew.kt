package org.rsmod.content.skills.sailing.crew

import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.table.sailing.SailingCrewRecruitRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.sailing.BoatType
import org.rsmod.content.skills.sailing.SailingQuests
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.game.entity.Player

/**
 * A crewmate from the cache's `sailing_crew` row and the sailing pack's `sailing_crew_recruit` row
 * for it. What they ask for, and where they wait before and after they're recruited, follow the
 * OSRS Wiki's Crew Management page and the skill guide.
 */
public data class Crewmate(
    /** Their `unique_id`, as the crew slot varbits hold it. */
    val id: Int,
    val key: String,
    val name: String,
    /** The Sailing level they ask for; a boost counts. */
    val level: Int,
    val pronoun: String,
    val quests: List<String>,
    /** Diary varbits that must be set. */
    val diaries: List<String>,
    val tempoross: Int,
    /** What the game lists after "You require the following to recruit this crew member: ". */
    val requirements: String,
    /** The NPC they're recruited from, if it's their own. */
    val recruitNpc: String?,
    /** The NPC at the Pandemonium, where they wait once recruited. */
    val pandemoniumNpc: String,
    /** The form those two show, by their visibility varbit. */
    val worldNpc: String,
    /** The NPC that stands on the boat: Command for the captain, nothing for anyone else. */
    val shipNpc: String,
    /** The form that waits on the docks, shown by `sailing_crew_on_dock`. */
    val dockNpc: String,
    val varbitMet: String?,
    val varbitUnlocked: String,
    val varbitVisibility: String,
    val deckhandiness: Int,
)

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

    /** Everyone who can be recruited, in the order crew management lists them. */
    public val ALL: List<Crewmate> by lazy { SailingCrewRecruitRow.all().map { it.toCrewmate() }.sortedBy(Crewmate::id) }

    private fun SailingCrewRecruitRow.toCrewmate(): Crewmate =
        Crewmate(
            id = crew.uniqueId,
            key = key,
            name = name,
            level = level,
            pronoun = pronoun,
            quests = quests,
            diaries = diaries,
            tempoross = tempoross ?: 0,
            requirements = requirements,
            recruitNpc = recruitNpc?.internalName,
            pandemoniumNpc = pandemoniumNpc.internalName,
            worldNpc = worldNpc.internalName,
            shipNpc = crew.boatNpc.internalName,
            dockNpc = dockNpc.internalName,
            varbitMet = met,
            varbitUnlocked = unlocked,
            varbitVisibility = visibility,
            deckhandiness = crew.statDeckhandiness,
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
        val boosted = if (player.vars[VARBIT_WHIRLPOOL_SURPRISE] == 1) maxOf(crew.deckhandiness, 2) else crew.deckhandiness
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
        val onDock = if (player.worldEntity == null) player.vars[VARBIT_ON_DOCK] else 0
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
