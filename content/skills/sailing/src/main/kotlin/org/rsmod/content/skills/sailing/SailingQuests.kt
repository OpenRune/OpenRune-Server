package org.rsmod.content.skills.sailing

import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Player

/**
 * Sailing's quest locks. They're switched off until the Pandemonium quest work is finished, so
 * every check passes for now: set [ENABLED] to true to turn them on.
 */
public object SailingQuests {
    public const val ENABLED: Boolean = false

    public const val PANDEMONIUM: String = "quest_pandemonium"
    public const val SONG_OF_THE_ELVES: String = "quest_songoftheelves"

    public fun completed(player: Player, quest: String): Boolean =
        !ENABLED || QuestRequirements.hasCompleted(player, quest)
}
