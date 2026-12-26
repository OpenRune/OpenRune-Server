package org.rsmod.content.skills.sailing.porttasks

import kotlin.random.Random

/**
 * What a finished courier task pays (OSRS Wiki, Courier tasks; Port coin bag; Port reward bag):
 * a bag sized by the task's XP, a coin bag 4 times in 5 and otherwise the destination's reward
 */
public object PortTaskRewards {
    /** The XP from which a task's bag is small, medium, large and huge. */
    private val BAG_XP = intArrayOf(400, 1000, 2500, 6000)

    private const val REWARD_BAG_CHANCE = 0.2

    /** Coins by coin bag size, tiny to huge. */
    public val COINS: List<Pair<Int, Int>> =
        listOf(800 to 1200, 1600 to 2400, 2400 to 3600, 3600 to 5400, 6400 to 9600)

    public fun bagSize(xp: Int): Int = BAG_XP.count { xp >= it }

    public fun bagFor(task: PortTask, random: Random): String {
        val size = bagSize(task.xp)
        // A size and port pair without a Wiki loot table pays a coin bag instead.
        val reward = task.destination?.let { PortTaskData.rewardBags[it.id] }?.getOrNull(size)?.takeIf(::hasLoot)
        return if (reward != null && random.nextDouble() < REWARD_BAG_CHANCE) reward else PortTaskData.coinBags[size]
    }

    public fun hasLoot(bag: String): Boolean {
        for ((port, bags) in PortTaskData.rewardBags) {
            val size = bags.indexOf(bag)
            if (size >= 0) {
                return PortTaskData.rewardTiers.getOrNull(size)?.local?.get(port) != null
            }
        }
        return false
    }

    /** A reward bag's loot: one roll over its size's shared table, the rest its port's own. */
    public fun roll(bag: String, random: Random): Pair<String, Int>? {
        for ((port, bags) in PortTaskData.rewardBags) {
            val size = bags.indexOf(bag)
            if (size < 0) {
                continue
            }
            val tier = PortTaskData.rewardTiers.getOrNull(size) ?: return null
            val local = tier.local[port] ?: return null
            val drop =
                pick(tier.shared, tier.totalWeight, random) ?: pick(local, local.sumOf { it.weight }, random) ?: return null
            return drop.obj to random.nextInt(drop.min, drop.max + 1)
        }
        return null
    }

    private fun pick(drops: List<RewardDrop>, total: Int, random: Random): RewardDrop? {
        if (total <= 0) {
            return null
        }
        var roll = random.nextInt(total)
        for (drop in drops) {
            roll -= drop.weight
            if (roll < 0) {
                return drop
            }
        }
        return null
    }
}
