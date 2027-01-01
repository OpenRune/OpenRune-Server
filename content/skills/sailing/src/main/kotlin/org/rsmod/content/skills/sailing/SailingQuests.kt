package org.rsmod.content.skills.sailing

import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Player

/** Sailing's quest locks, following the world's quest requirement mode. */
public object SailingQuests {
    public const val PANDEMONIUM: String = "quest_pandemonium"
    public const val SONG_OF_THE_ELVES: String = "quest_songoftheelves"

    public fun completed(player: Player, quest: String): Boolean =
        QuestRequirements.hasCompleted(player, quest)
}
