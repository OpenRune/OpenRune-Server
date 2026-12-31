package org.rsmod.content.skills.sailing.porttasks

import kotlin.random.Random

/**
 * What a finished courier task pays (OSRS Wiki, Courier tasks; Port coin bag; Port reward bag):
 * a bag sized by the task's XP, a coin bag 4 times in 5 and otherwise the destination's reward
 * bag, whose loot is in the drop tables.
 */
public object PortTaskRewards {
    /** The XP from which a task's bag is small, medium, large and huge. */
    private val BAG_XP = intArrayOf(400, 1000, 2500, 6000)

    private const val REWARD_BAG_CHANCE = 0.2

    /** Coins by coin bag size, tiny to huge. */
    public val COINS: List<Pair<Int, Int>> =
        listOf(800 to 1200, 1600 to 2400, 2400 to 3600, 3600 to 5400, 6400 to 9600)

    public fun bagSize(xp: Int): Int = BAG_XP.count { xp >= it }

    /** A finished [task]'s bag; a size and port pair that [hasLoot] knows no loot for pays a coin bag instead. */
    public fun bagFor(task: PortTask, random: Random, hasLoot: (String) -> Boolean): String {
        val size = bagSize(task.xp)
        val reward = task.destination?.let { PortTaskData.rewardBags[it.id] }?.getOrNull(size)?.takeIf(hasLoot)
        return if (reward != null && random.nextDouble() < REWARD_BAG_CHANCE) reward else PortTaskData.coinBags[size]
    }
}
