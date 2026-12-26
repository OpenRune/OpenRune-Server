package org.rsmod.content.skills.sailing

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.game.entity.Player

/**
 * The tools compartment in every cargo hold. The Wiki (Cargo hold): its tools "can be withdrawn
 * from the cargo hold ... as long as the tools are not already kept in the inventory or the bank",
 * so lost ones can always be taken again; nothing is kept per player. The client's script 9138
 * shows a tool once its quest progress varbit is reached (the captain's log always), and the slots,
 */
public enum class Tool(
    public val slot: Int,
    public val text: String,
    public val give: List<String>,
    public val accept: List<String>,
    private val unlock: Pair<String, Int>?,
) {
    CaptainsLog(0, "your captain's log", listOf("obj.sailing_log"), listOf("obj.sailing_log_initial", "obj.sailing_log"), null),
    Spyglass(1, "a spyglass", listOf("obj.sailing_charting_spyglass"), listOf("obj.sailing_charting_spyglass"), "varbit.sailing_intro" to 50),
    CurrentDuck(2, "your current duck", listOf("obj.sailing_charting_current_duck"), listOf("obj.sailing_charting_current_duck"), "varbit.current_affairs" to 40),
    Crowbar(3, "a crowbar", listOf("obj.sailing_charting_crowbar"), listOf("obj.sailing_charting_crowbar"), "varbit.quest_pry" to 20),
    DivingGear(
        4,
        "some diving gear",
        listOf("obj.hundred_pirate_diving_helmet", "obj.hundred_pirate_diving_backpack"),
        listOf("obj.hundred_pirate_diving_helmet", "obj.hundred_pirate_diving_backpack"),
        "varbit.100_pirate_quest_var" to 40,
    );

    public fun isUnlocked(player: Player): Boolean = unlock == null || player.vars[unlock.first] >= unlock.second

    public companion object {
        private val byObj: Map<Int, Tool> by lazy {
            entries.flatMap { tool -> tool.accept.map { it.asRSCM(RSCMType.OBJ) to tool } }.toMap()
        }

        public fun at(slot: Int): Tool? = entries.firstOrNull { it.slot == slot }

        public fun of(objId: Int): Tool? = byObj[objId]
    }
}
