package org.rsmod.content.quest.manager

import org.rsmod.game.entity.Player

public object QuestRequirements {
    @Volatile
    private var policy: QuestRequirementPolicy = QuestRequirementPolicy()

    public fun install(policy: QuestRequirementPolicy) {
        this.policy = policy
    }

    public fun activePolicy(): QuestRequirementPolicy = policy

    public fun hasCompleted(player: Player, quest: String): Boolean =
        satisfies(player, quest, QuestRequirement.Completed)

    public fun isOnQuest(player: Player, quest: String): Boolean =
        satisfies(player, quest, QuestRequirement.InProgress)

    public fun hasNotCompleted(player: Player, quest: String): Boolean =
        satisfies(player, quest, QuestRequirement.NotCompleted)

    /**
     * Whether [player] has reached [stage] of [progressVar], a varp or varbit that [quest] moves
     * through. This reads saved progress for quests the server has no script for, and the active
     * policy still decides: assumed or virtual completions count as reached.
     */
    public fun hasReached(player: Player, quest: String, progressVar: String, stage: Int): Boolean {
        val active = policy
        return when (active.mode) {
            QuestRequirementMode.AssumeCompleted -> true
            QuestRequirementMode.VirtualCompletions ->
                active.isVirtuallyCompleted(quest) ||
                    realProgressReaches(player, quest, progressVar, stage)
            QuestRequirementMode.RespectProgress ->
                realProgressReaches(player, quest, progressVar, stage)
        }
    }

    private fun realProgressReaches(
        player: Player,
        quest: String,
        progressVar: String,
        stage: Int,
    ): Boolean =
        Quest.get(quest)?.isQuestCompleted(player) == true || player.vars[progressVar] >= stage

    public fun satisfies(player: Player, quest: String, requirement: QuestRequirement): Boolean {
        val active = policy
        return when (active.mode) {
            QuestRequirementMode.RespectProgress -> realProgressSatisfies(player, quest, requirement)
            QuestRequirementMode.AssumeCompleted -> requirement == QuestRequirement.Completed
            QuestRequirementMode.VirtualCompletions ->
                if (active.isVirtuallyCompleted(quest)) {
                    requirement == QuestRequirement.Completed
                } else {
                    realProgressSatisfies(player, quest, requirement)
                }
        }
    }

    private fun realProgressSatisfies(
        player: Player,
        quest: String,
        requirement: QuestRequirement,
    ): Boolean {
        val state = Quest.get(quest)?.questState(player) ?: QuestProgressState.NOT_STARTED
        return when (requirement) {
            QuestRequirement.Completed -> state.isCompleted
            QuestRequirement.InProgress -> state.isInProgress
            QuestRequirement.NotCompleted -> !state.isCompleted
        }
    }
}
