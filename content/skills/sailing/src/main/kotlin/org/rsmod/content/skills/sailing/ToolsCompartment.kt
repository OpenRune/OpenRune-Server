package org.rsmod.content.skills.sailing

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Player

/**
 * The tools compartment in every cargo hold. The Wiki (Cargo hold): its tools "can be withdrawn
 * from the cargo hold ... as long as the tools are not already kept in the inventory or the bank",
 * so lost ones can always be taken again; nothing is kept per player. The locks follow the world's
 * quest policy; the client's `[proc,sailing_charting_tool_permitted]` reads quest stages only, so on
 * a world that assumes quests complete it hides tools the server allows. Those aren't accepted, as
 * the player couldn't take them back.
 */
public enum class Tool(
    public val slot: Int,
    public val text: String,
    public val give: List<String>,
    public val accept: List<String>,
    private val unlock: List<QuestStage>,
) {
    CaptainsLog(0, "your captain's log", listOf("obj.sailing_log"), listOf("obj.sailing_log_initial", "obj.sailing_log"), emptyList()),
    Spyglass(
        1,
        "a spyglass",
        listOf("obj.sailing_charting_spyglass"),
        listOf("obj.sailing_charting_spyglass"),
        listOf(QuestStage.Pandemonium),
    ),
    CurrentDuck(
        2,
        "your current duck",
        listOf("obj.sailing_charting_current_duck"),
        listOf("obj.sailing_charting_current_duck"),
        listOf(QuestStage.Pandemonium, QuestStage.CurrentAffairs),
    ),
    Crowbar(
        3,
        "a crowbar",
        listOf("obj.sailing_charting_crowbar"),
        listOf("obj.sailing_charting_crowbar"),
        listOf(QuestStage.Pandemonium, QuestStage.PryingTimes),
    ),
    DivingGear(
        4,
        "some diving gear",
        listOf("obj.hundred_pirate_diving_helmet", "obj.hundred_pirate_diving_backpack"),
        listOf("obj.hundred_pirate_diving_helmet", "obj.hundred_pirate_diving_backpack"),
        listOf(QuestStage.Pandemonium, QuestStage.PiratePete),
    );

    public fun isUnlocked(player: Player): Boolean =
        unlock.all { QuestRequirements.hasReached(player, it.quest, it.progress, it.stage) }

    /** Whether the hold takes this tool: only when the player's client then shows it to take back. */
    public fun isDepositable(player: Player): Boolean =
        isUnlocked(player) && unlock.all { player.vars[it.progress] >= it.stage }

    public enum class QuestStage(
        public val quest: String,
        public val progress: String,
        public val stage: Int,
    ) {
        Pandemonium("quest_pandemonium", "varbit.sailing_intro", 50),
        CurrentAffairs("quest_currentaffairs", "varbit.current_affairs", 40),
        PryingTimes("quest_pryingtimes", "varbit.quest_pry", 20),
        PiratePete("subquest_rfd_pirate", "varbit.100_pirate_quest_var", 40),
    }

    public companion object {
        private val byObj: Map<Int, Tool> by lazy {
            entries.flatMap { tool -> tool.accept.map { it.asRSCM(RSCMType.OBJ) to tool } }.toMap()
        }

        public fun at(slot: Int): Tool? = entries.firstOrNull { it.slot == slot }

        public fun of(objId: Int): Tool? = byObj[objId]
    }
}
