package org.rsmod.content.raids.tob.reward

import org.rsmod.api.random.GameRandom
import org.rsmod.content.raids.tob.party.TobMode

data class TobLootItem(val obj: String, val count: Int)

/** What one raider brought to the vault: deaths across the raid and damage dealt to the bosses. */
class TobRaider<K>(val key: K, val deaths: Int, val damage: Int)

class TobLootRoll<K>(val loot: Map<K, List<TobLootItem>>, val winner: K?, val unique: String?)

/** Wiki (Monumental chest): the rates for each mode. Hard Mode isn't run here, so it pays as Normal. */
class TobLootRates(val unique: Double, val common: Double, val clue: Double, val pet: Double) {
    companion object {
        val NORMAL = TobLootRates(unique = 1 / 9.1, common = 1.0, clue = 3 / 25.0, pet = 1 / 650.0)
        val ENTRY = TobLootRates(unique = 0.0, common = 0.2, clue = 1 / 25.0, pet = 0.0)

        fun of(mode: TobMode): TobLootRates = if (mode == TobMode.Entry) ENTRY else NORMAL
    }
}

object TobLootMath {
    const val COMMON_ROLLS = 3
    private const val DEATH_PENALTY = 0.2

    /** The Wiki gives no formula for deaths; each one costs a fifth of a raider's share. */
    fun standing(deaths: Int): Double = maxOf(0.0, 1 - DEATH_PENALTY * deaths)

    fun teamStanding(raiders: List<TobRaider<*>>): Double =
        if (raiders.isEmpty()) 0.0 else raiders.sumOf { standing(it.deaths) } / raiders.size

    fun share(raider: TobRaider<*>): Double = standing(raider.deaths) * raider.damage

    fun commonCount(base: Int, scale: Double): Int = maxOf(1, (base * scale).toInt())
}

/**
 * Rolls the whole party's chests at once (tsps `rollRaid`). One unique for the team at most, drawn
 * by standing and damage; everyone else gets three common rolls, scaled for mode and deaths.
 */
class TobLootRoller<K>(
    private val random: GameRandom,
    private val pickCommon: (K) -> TobLootItem,
    private val pickUnique: (K) -> String,
) {
    fun roll(raiders: List<TobRaider<K>>, rates: TobLootRates): TobLootRoll<K> {
        val team = TobLootMath.teamStanding(raiders)
        val eligible = raiders.filter { TobLootMath.share(it) > 0 }
        val winner =
            if (eligible.isNotEmpty() && random.randomDouble() < rates.unique * team) {
                pickWinner(eligible)
            } else {
                null
            }
        val unique = winner?.let { pickUnique(it.key) }
        val loot = LinkedHashMap<K, List<TobLootItem>>()
        for (raider in raiders) {
            val items = ArrayList<TobLootItem>()
            when {
                raider === winner && unique != null -> items += TobLootItem(unique, 1)
                raider.damage <= 0 -> {
                    items += TobLootItem(CABBAGE, 1)
                    items += TobLootItem(MESSAGE, 1)
                }
                else ->
                    repeat(TobLootMath.COMMON_ROLLS) {
                        val drop = pickCommon(raider.key)
                        items.merge(drop.obj, TobLootMath.commonCount(drop.count, rates.common * team))
                    }
            }
            val own = TobLootMath.standing(raider.deaths)
            if (random.randomDouble() < rates.clue * own) items.merge(ELITE_CLUE, 1)
            if (random.randomDouble() < rates.pet * own) items.merge(PET, 1)
            loot[raider.key] = items
        }
        return TobLootRoll(loot, winner?.key.takeIf { unique != null }, unique)
    }

    private fun pickWinner(raiders: List<TobRaider<K>>): TobRaider<K> {
        val total = raiders.sumOf(TobLootMath::share)
        var roll = random.randomDouble() * total
        for (raider in raiders) {
            roll -= TobLootMath.share(raider)
            if (roll < 0) return raider
        }
        return raiders.last()
    }

    private fun MutableList<TobLootItem>.merge(obj: String, count: Int) {
        val index = indexOfFirst { it.obj == obj }
        if (index == -1) add(TobLootItem(obj, count))
        else this[index] = TobLootItem(obj, this[index].count + count)
    }

    companion object {
        const val CABBAGE = "obj.cabbage"
        const val MESSAGE = "obj.tob_vampyre_message"
        const val ELITE_CLUE = "obj.trail_elite_emote_exp1"
        const val PET = "obj.verzikpet"
    }
}
