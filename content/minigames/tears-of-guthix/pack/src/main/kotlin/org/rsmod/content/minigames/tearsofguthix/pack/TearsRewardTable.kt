package org.rsmod.content.minigames.tearsofguthix.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/**
 * The skills the tears can teach. The one with the least experience is taught, and the lowest
 * priority number wins a tie.
 *
 * UNVERIFIED: only the messages for Farming, Hunter and Sailing were recorded. The other ones, the
 * priorities and the quests come from the wiki.
 */
object TearsRewardTable {
    const val PRIORITY = 0
    const val STAT = 1
    const val MESSAGE = 2
    const val QUEST = 3

    fun rewards() =
        dbTable("dbtable.tog_reward", serverOnly = true) {
            column("priority", PRIORITY, VarType.INT)
            column("stat", STAT, VarType.STAT)
            column("message", MESSAGE, VarType.STRING)
            column("quest", QUEST, VarType.STRING)

            var next = 0
            fun reward(row: String, stat: String, message: String, quest: String? = null) {
                row(row) {
                    column(PRIORITY, next++)
                    columnRSCM(STAT, stat)
                    column(MESSAGE, message)
                    if (quest != null) {
                        column(QUEST, quest)
                    }
                }
            }

            reward("dbrow.tog_reward_attack", "stat.attack", "You feel a brief surge of aggression!")
            reward("dbrow.tog_reward_strength", "stat.strength", "Your muscles bulge!")
            reward("dbrow.tog_reward_ranged", "stat.ranged", "Your aim improves.")
            reward(
                "dbrow.tog_reward_magic", "stat.magic",
                "You feel magical power coursing through your body.",
            )
            reward("dbrow.tog_reward_defence", "stat.defence", "You feel very defensive!")
            reward("dbrow.tog_reward_hitpoints", "stat.hitpoints", "You feel more healthy.")
            reward(
                "dbrow.tog_reward_prayer", "stat.prayer",
                "You suddenly feel very close to the gods.",
            )
            reward("dbrow.tog_reward_agility", "stat.agility", "You feel very nimble.")
            reward(
                "dbrow.tog_reward_herblore", "stat.herblore",
                "You gain a deep understanding of all kinds of strange plants.",
                quest = "quest_druidicritual",
            )
            reward(
                "dbrow.tog_reward_thieving", "stat.thieving",
                "You feel your respect for others' property slipping away.",
            )
            reward(
                "dbrow.tog_reward_crafting", "stat.crafting",
                "Your fingers feel nimble and suited to delicate work.",
            )
            reward(
                "dbrow.tog_reward_runecrafting", "stat.runecrafting",
                "You gain a deep understanding of runes.",
                quest = "quest_runemysteries",
            )
            reward(
                "dbrow.tog_reward_mining", "stat.mining",
                "You gain a deep understanding of the stones of the earth.",
            )
            reward(
                "dbrow.tog_reward_smithing", "stat.smithing",
                "You gain a deep understanding of metal.",
            )
            reward(
                "dbrow.tog_reward_fishing", "stat.fishing",
                "You gain a deep understanding of the creatures of the sea.",
            )
            reward(
                "dbrow.tog_reward_cooking", "stat.cooking",
                "You have a brief urge to cook some food.",
            )
            reward(
                "dbrow.tog_reward_firemaking", "stat.firemaking",
                "You have a brief urge to set light to something!",
            )
            reward(
                "dbrow.tog_reward_woodcutting", "stat.woodcutting",
                "You gain a deep understanding of the trees in the forest.",
            )
            reward(
                "dbrow.tog_reward_fletching", "stat.fletching",
                "You gain a deep understanding of wooden sticks.",
            )
            reward(
                "dbrow.tog_reward_slayer", "stat.slayer",
                "You gain a deep understanding of many strange creatures.",
            )
            reward(
                "dbrow.tog_reward_farming", "stat.farming",
                "You gain a deep understanding of the cycles of nature.",
            )
            reward("dbrow.tog_reward_construction", "stat.construction", "You feel homesick.")
            reward(
                "dbrow.tog_reward_hunter", "stat.hunter",
                "You briefly experience the joy of the hunt.",
            )
            reward(
                "dbrow.tog_reward_sailing", "stat.sailing",
                "You gain a deep understanding of navigating the sea.",
                quest = "quest_pandemonium",
            )
        }
}
