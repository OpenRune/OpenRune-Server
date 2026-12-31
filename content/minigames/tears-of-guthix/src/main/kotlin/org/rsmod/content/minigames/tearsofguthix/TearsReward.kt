package org.rsmod.content.minigames.tearsofguthix

import kotlin.math.min
import org.rsmod.api.table.TogRewardRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Player

internal object TearsReward {
    private const val MIN_XP = 10
    private const val MAX_XP = 60.0
    private const val DIARY_BONUS = 1.1

    /** The least trained skill that the player is able to train. */
    fun skill(player: Player): TogRewardRow =
        TogRewardRow.all()
            .filter { player.canTrain(it) }
            .minWith(compareBy({ player.statMap.getXP(it.statGameval) }, { it.priority }))

    fun xp(tears: Int, experience: Int, diaryBonus: Boolean): Double {
        val perTear = min(MAX_XP, MIN_XP + experience / 27 / 10.0)
        return tears * perTear * if (diaryBonus) DIARY_BONUS else 1.0
    }

    private fun Player.canTrain(row: TogRewardRow): Boolean {
        val quest = row.quest
        return when {
            row.statGameval == "stat.construction" -> vars["varbit.poh_house_location"] != 0
            quest.isNotEmpty() -> QuestRequirements.hasCompleted(this, quest)
            else -> true
        }
    }
}
