package org.rsmod.content.minigames.tearsofguthix

import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.max
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.table.QuestRow
import org.rsmod.api.table.TogRewardRow
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Player

/** When a player may enter the cave again, and for how long. */
internal object TearsVisits {
    private const val DAYS_BETWEEN = 7
    private const val XP_BETWEEN = 100_000
    private const val BILLION = 1_000_000_000L

    private val Player.questPoints by intVarp("varp.qp")
    private var Player.questPointsDue by intVarBit("varbit.tog_qp_before_return")
    private var Player.xpDueBillions by intVarBit("varbit.tog_xp_billions")
    private var Player.xpDueRest by intVarp("varp.tog_xp_before_return")
    private var Player.lastVisitDay by intVarBit("varbit.tog_last_visit_day")

    private var allQuestPoints: Int = 0

    fun load() {
        allQuestPoints =
            QuestRow.all().filter { it.releaseType == null }.sumOf { it.questpointsOverride }
    }

    /**
     * A tick for each quest point. Nobody earns points on a server that counts every quest as
     * completed, so there everyone gets the time of all quests.
     */
    fun ticksInCave(player: Player): Int {
        val assumed =
            QuestRequirements.activePolicy().mode == QuestRequirementMode.AssumeCompleted
        return if (assumed) max(player.questPoints, allQuestPoints) else player.questPoints
    }

    fun record(player: Player, day: Int = today()) {
        val due = totalXp(player) + XP_BETWEEN
        player.questPointsDue = player.questPoints + 1
        player.xpDueBillions = (due / BILLION).toInt()
        player.xpDueRest = (due % BILLION).toInt()
        player.lastVisitDay = day
    }

    fun mayEnter(player: Player): Boolean = daysLeft(player) == 0 && hasNewStories(player)

    fun daysLeft(player: Player, day: Int = today()): Int =
        if (player.lastVisitDay == 0) {
            0
        } else {
            (player.lastVisitDay + DAYS_BETWEEN - day).coerceIn(0, DAYS_BETWEEN)
        }

    fun hasNewStories(player: Player): Boolean =
        player.lastVisitDay == 0 ||
            player.questPoints >= player.questPointsDue ||
            totalXp(player) >= xpDue(player)

    fun xpDue(player: Player): Long = player.xpDueBillions * BILLION + player.xpDueRest

    private fun totalXp(player: Player): Long =
        TogRewardRow.all().sumOf { player.statMap.getXP(it.statGameval).toLong() }

    private fun today(): Int = LocalDate.now(ZoneOffset.UTC).toEpochDay().toInt()
}
