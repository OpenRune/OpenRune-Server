package org.rsmod.content.raids.toa.raid.loot

import org.rsmod.api.random.GameRandom

internal class LootItem(val obj: String, val count: Int)

internal class UniqueRoll<K>(val winner: K, val obj: String?) {
    val consolation: Boolean
        get() = obj == null
}

internal class ToaLootRoll<K>(
    val unique: UniqueRoll<K>?,
    val commons: Map<K, List<LootItem>>,
    val dung: Set<K>,
)

internal class ToaLootRoller<K>(
    private val random: GameRandom,
    private val pickCommon: (K) -> CommonDrop,
    private val pickUnique: (K, Int) -> String,
    private val rateBoost: (K) -> Double = { 1.0 },
) {
    fun rollRaid(
        points: Map<K, Int>,
        raidLevel: Int,
        departedUniquePoints: Double = 0.0,
        forceUnique: Boolean = false,
        inLevel: (String) -> Boolean,
    ): ToaLootRoll<K> {
        val weights = LinkedHashMap<K, Double>()
        val dung = HashSet<K>()
        for ((player, playerPoints) in points) {
            if (playerPoints < ToaLootMath.DUNG_BELOW_POINTS) {
                dung += player
            } else {
                val weight = playerPoints * rateBoost(player)
                if (weight > 0.0) weights[player] = weight
            }
        }
        val unique = rollUnique(weights, raidLevel, departedUniquePoints, forceUnique, inLevel)
        val commons = HashMap<K, List<LootItem>>()
        for ((player, playerPoints) in points) {
            if (player in dung || (unique?.consolation == false && unique.winner == player)) continue
            commons[player] = rollCommons(player, playerPoints, raidLevel)
        }
        return ToaLootRoll(unique, commons, dung)
    }

    private fun rollUnique(
        weights: Map<K, Double>,
        raidLevel: Int,
        departedUniquePoints: Double,
        forceUnique: Boolean,
        inLevel: (String) -> Boolean,
    ): UniqueRoll<K>? {
        if (weights.isEmpty()) return null
        val currentPoints = weights.values.sum()
        val chance = ToaLootMath.uniqueChance(currentPoints + departedUniquePoints, raidLevel)
        if (!forceUnique && random.randomDouble() >= chance) return null

        val ticket = if (weights.size == 1) 0.0 else random.randomDouble() * currentPoints
        var cumulative = 0.0
        val winner = weights.entries.first { (_, weight) ->
            cumulative += weight
            ticket < cumulative
        }.key
        val obj = pickUnique(winner, raidLevel)
        if (inLevel(obj) || random.of(ToaLootMath.OUT_OF_LEVEL_ODDS) == 0) {
            return UniqueRoll(winner, obj)
        }
        return UniqueRoll(winner, null)
    }

    fun rollCommons(player: K, points: Int, raidLevel: Int): List<LootItem> =
        List(ToaLootMath.COMMON_ROLLS) {
            val drop = pickCommon(player)
            LootItem(drop.obj, ToaLootMath.commonQuantity(points, drop.pointsPerUnit, raidLevel))
        }

    fun rollThread(player: K, killCount: Int, obtained: Boolean): Boolean =
        passes(player, ToaLootMath.threadChance(killCount, obtained))

    fun rollJewel(
        player: K,
        killCount: Int,
        jewels: List<String>,
        owned: Set<String>,
        allObtained: Boolean,
    ): String? {
        if (!passes(player, ToaLootMath.jewelChance(killCount, allObtained))) return null
        val missing = if (allObtained) jewels else jewels.filter { it !in owned }
        return random.pick(missing.ifEmpty { jewels })
    }

    fun rollPet(player: K, points: Int, raidLevel: Int): Boolean =
        passes(player, ToaLootMath.petChance(points, raidLevel))

    fun rollEliteClue(player: K, points: Int, combatAchievementBonus: Boolean): Boolean =
        passes(player, ToaLootMath.eliteClueChance(points, combatAchievementBonus))

    private fun passes(player: K, chance: Double): Boolean =
        random.randomDouble() < chance * rateBoost(player)
}
