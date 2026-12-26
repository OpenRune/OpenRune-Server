package org.rsmod.content.raids.cox.reward

import org.rsmod.api.random.GameRandom

data class CoxLootItem(val obj: String, val count: Int)

/** One unique of the ancient chest, with its weight in Normal and in Challenge Mode. */
class CoxUnique(val obj: String, val name: String, val normal: Int, val challenge: Int)

/** One line of the common table: what the line gives at most, at 131,071 points. */
class CoxCommon(val obj: String, val max: Int)

class CoxLootRoll<K>(val loot: Map<K, List<CoxLootItem>>, val uniques: List<Pair<K, String>>)

/**
 * The ancient chest's rolls (tsps `Rewards.ChambersOfXeric`), checked against the Wiki (Ancient
 * chest): every 8,676 team points is 1% of a unique, at most 65.7% (570,000 points) a roll, with the
 * rest rolling again. The receiver is drawn by personal points; one who left keeps the chance but
 * the item is lost. Everyone without a unique gets two different common lines, each its maximum x
 * personal points / 131,071 (at least 1), an ancient tablet (1 in 10, if not owned) taking one, and
 * an elite clue 1 in 12. The olmlet is 1 in 53 with a unique; in Challenge Mode within the target
 * time, the twisted ancestral colour kit 1 in 75 and metamorphic dust 1 in 400.
 */
class CoxLootRoller<K>(private val random: GameRandom) {
    fun uniqueRolls(totalPoints: Int): Int {
        var left = totalPoints
        var won = 0
        while (left > 0) {
            val points = minOf(UNIQUE_CAP, left)
            left -= points
            if (random.randomDouble() * 100 < points.toDouble() / POINTS_PER_PERCENT) won++
        }
        return won
    }

    fun roll(
        entrants: List<K>,
        present: Set<K>,
        pointsOf: (K) -> Int,
        totalPoints: Int,
        challenge: Boolean,
        inTime: Boolean,
        ownsTablet: (K) -> Boolean,
    ): CoxLootRoll<K> {
        val loot = LinkedHashMap<K, MutableList<CoxLootItem>>()
        for (key in present) loot[key] = mutableListOf()
        val uniques = mutableListOf<Pair<K, String>>()
        repeat(uniqueRolls(totalPoints)) {
            val receiver = pickWeighted(entrants) { maxOf(0, pointsOf(it)) } ?: return@repeat
            val unique = pickWeighted(UNIQUES) { if (challenge) it.challenge else it.normal }!!
            val items = loot[receiver] ?: return@repeat
            items += CoxLootItem(unique.obj, 1)
            uniques += receiver to unique.obj
            if (random.of(1, OLMLET_ROLL) == 1) {
                items += CoxLootItem(OLMLET, 1)
                uniques += receiver to OLMLET
            }
        }
        val winners = uniques.map { it.first }.toSet()
        for ((key, items) in loot) {
            if (key !in winners) {
                val commons = commons(pointsOf(key))
                if (random.of(1, TABLET_ROLL) == 1 && !ownsTablet(key)) {
                    commons[1] = CoxLootItem(TABLET, 1)
                }
                items += commons
                if (random.of(1, CLUE_ROLL) == 1) items += CoxLootItem(ELITE_CLUE, 1)
            }
            if (challenge && inTime) {
                if (random.of(1, KIT_ROLL) == 1) {
                    items += CoxLootItem(KIT, 1)
                    uniques += key to KIT
                }
                if (random.of(1, DUST_ROLL) == 1) {
                    items += CoxLootItem(DUST, 1)
                    uniques += key to DUST
                }
            }
        }
        return CoxLootRoll(loot, uniques)
    }

    /** Two different lines of the common table. */
    fun commons(points: Int): MutableList<CoxLootItem> {
        val first = random.of(0, COMMONS.size - 1)
        var second = random.of(0, COMMONS.size - 2)
        if (second >= first) second++
        return mutableListOf(common(COMMONS[first], points), common(COMMONS[second], points))
    }

    private fun <T> pickWeighted(entries: List<T>, weight: (T) -> Int): T? {
        val total = entries.sumOf(weight)
        if (total <= 0) return null
        var roll = random.of(0, total - 1)
        for (entry in entries) {
            roll -= weight(entry)
            if (roll < 0) return entry
        }
        return entries.last()
    }

    companion object {
        const val POINTS_PER_PERCENT = 8676
        const val UNIQUE_CAP = 570_000
        const val COMMON_CAP = 131_071
        const val OLMLET_ROLL = 53
        const val TABLET_ROLL = 10
        const val CLUE_ROLL = 12
        const val KIT_ROLL = 75
        const val DUST_ROLL = 400

        const val OLMLET = "obj.olmpet"
        const val TABLET = "obj.raids_spellunlock_tablet"
        const val ELITE_CLUE = "obj.trail_elite_emote_exp1"
        const val KIT = "obj.ancestral_robes_twisted_kit"
        const val DUST = "obj.raids_challenge_morph"

        fun common(line: CoxCommon, points: Int): CoxLootItem {
            val share = points.coerceIn(0, COMMON_CAP).toLong()
            return CoxLootItem(line.obj, maxOf(1, (line.max * share / COMMON_CAP).toInt()))
        }

        val UNIQUES =
            listOf(
                CoxUnique("obj.raids_prayerscroll", "Dexterous prayer scroll", 14, 12),
                CoxUnique("obj.raids_prayerscroll_augury", "Arcane prayer scroll", 14, 12),
                CoxUnique("obj.twisted_buckler", "Twisted buckler", 4, 4),
                CoxUnique("obj.dragonhunter_xbow", "Dragon hunter crossbow", 4, 4),
                CoxUnique("obj.dinhs_bulwark", "Dinh's bulwark", 3, 3),
                CoxUnique("obj.ancestral_hat", "Ancestral hat", 4, 4),
                CoxUnique("obj.ancestral_robe_top", "Ancestral robe top", 4, 4),
                CoxUnique("obj.ancestral_robe_bottom", "Ancestral robe bottom", 4, 4),
                CoxUnique("obj.dragon_claws", "Dragon claws", 3, 3),
                CoxUnique("obj.elder_maul", "Elder maul", 2, 2),
                CoxUnique("obj.kodai_insignia", "Kodai insignia", 2, 2),
                CoxUnique("obj.twisted_bow", "Twisted bow", 2, 2),
            )

        val COMMONS =
            listOf(
                CoxCommon("obj.deathrune", 3640),
                CoxCommon("obj.bloodrune", 4095),
                CoxCommon("obj.soulrune", 6553),
                CoxCommon("obj.rune_arrow", 9362),
                CoxCommon("obj.dragon_arrow", 648),
                CoxCommon("obj.cert_unidentified_ranarr", 138),
                CoxCommon("obj.cert_unidentified_toadflax", 210),
                CoxCommon("obj.cert_unidentified_irit", 675),
                CoxCommon("obj.cert_unidentified_avantoe", 337),
                CoxCommon("obj.cert_unidentified_kwuarm", 289),
                CoxCommon("obj.cert_unidentified_snapdragon", 84),
                CoxCommon("obj.cert_unidentified_cadantine", 330),
                CoxCommon("obj.cert_unidentified_lantadyme", 442),
                CoxCommon("obj.cert_unidentified_dwarf_weed", 546),
                CoxCommon("obj.cert_unidentified_torstol", 134),
                CoxCommon("obj.cert_silver_ore", 6553),
                CoxCommon("obj.cert_coal", 6553),
                CoxCommon("obj.cert_gold_ore", 2978),
                CoxCommon("obj.cert_mithril_ore", 4095),
                CoxCommon("obj.cert_adamantite_ore", 789),
                CoxCommon("obj.cert_runite_ore", 65),
                CoxCommon("obj.cert_uncut_sapphire", 697),
                CoxCommon("obj.cert_uncut_emerald", 923),
                CoxCommon("obj.cert_uncut_ruby", 541),
                CoxCommon("obj.cert_uncut_diamond", 258),
                CoxCommon("obj.lizardman_fang", 4681),
                CoxCommon("obj.cert_blankrune_high", 65535),
                CoxCommon("obj.cert_hosidius_saltpetre", 4681),
                CoxCommon("obj.cert_plank_teak", 1365),
                CoxCommon("obj.cert_plank_mahogany", 550),
                CoxCommon("obj.cert_lovakengj_dynamite_fused", 2427),
                CoxCommon("obj.raids_prayerscroll_preserve", 1),
                CoxCommon("obj.raids_ancient_relic", 1),
            )
    }
}
