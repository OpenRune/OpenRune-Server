package org.rsmod.game.hero

import kotlin.math.min

/**
 * The slot array is allocated on the first [add] rather than in the constructor: every npc in the
 * world owns a `HeroPoints`, but only the ones something actually fights ever record a contributor.
 */
public class HeroPoints(private val size: Int) {
    private var heroes: Array<Hero?>? = null

    public fun clear() {
        heroes?.fill(null)
    }

    public fun add(uuid: Long, points: Int) {
        require(points > 0) { "`points` must be greater than 0: $points (uuid=$uuid)" }
        if (size == 0) {
            return
        }

        val heroes = heroes ?: arrayOfNulls<Hero>(size).also { this.heroes = it }
        val hero = heroes.firstOrNull { it?.uuid == uuid }
        if (hero != null) {
            val sum = hero.points + points.toLong()
            hero.points = min(Int.MAX_VALUE.toLong(), sum).toInt()
            return
        }

        val emptyIndex = heroes.indexOfFirst { it == null }
        if (emptyIndex != -1) {
            heroes[emptyIndex] = Hero(uuid, points)
        }
    }

    public fun toMutableList(): MutableList<Hero> {
        val heroes = heroes ?: return ArrayList(0)
        // `count` should be slightly faster than dynamically resizing `list`.
        val count = heroes.count { it != null }
        val list = ArrayList<Hero>(count)
        for (hero in heroes) {
            if (hero != null) {
                list += hero
            }
        }
        return list
    }

    public data class Hero(val uuid: Long, var points: Int)
}
