package org.rsmod.content.raids.cox.raid

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** The party figures the raid's monsters scale by, fixed when the leader begins the raid. */
data class CoxScalingInputs(
    val size: Int,
    val maxCombat: Int,
    val maxHitpoints: Int,
    val averageMining: Int,
    val challenge: Boolean,
)

/** A monster's levels as the cache gives them, before the raid scales them. */
data class CoxBaseLevels(
    val hitpoints: Int,
    val attack: Int,
    val strength: Int,
    val defence: Int,
    val ranged: Int,
    val magic: Int,
)

enum class CoxMonsterKind {
    Standard,

    /** Scavenger beasts and vespine soldiers: scaled as a solo raid's, whatever the party. */
    Single,
    Tekton,
    Guardian,
    GlowingCrystal,
    OlmHead,
    OlmClaw,
    OlmMageClaw,
}

/**
 * The Wiki's Chambers of Xeric scaling (and the Wiki DPS calculator's
 * `src/lib/scaling/ChambersOfXeric.ts`):
 * - levels scale with the party's highest Hitpoints level (55 + 44 x hp/99), hitpoints with its
 *   highest combat level (60 to 126);
 * - party size n: offence x (100 + 7 x isqrt(n-1) + (n-1))%, defence x (100 + isqrt(n-1) +
 *   (n-1) x 7/10)%, hitpoints x (1 + n/2);
 * - Challenge Mode: +50% offence, hitpoints and defence (Tekton's defence +20% under four raiders,
 *   else +35%; the glowing crystal's hitpoints and defence are not raised);
 * - scavenger beasts and vespine soldiers scale as a solo raid's, +50% in Challenge Mode;
 * - Guardians' base hitpoints are 151 + the party's average Mining level;
 * - the Great Olm: head 800 + 400k, claws 600 + 300k, k = min(n-1, 50) - 3 x (min(n, 50) / 8);
 *   the mage claw's Magic is halved.
 */
object CoxScaling {
    private const val CHALLENGE_PERCENT = 50

    fun scale(
        base: CoxBaseLevels,
        kind: CoxMonsterKind,
        magicDefensive: Boolean,
        inputs: CoxScalingInputs,
    ): CoxBaseLevels {
        val size = inputs.size.coerceIn(1, 100)
        val offensives = buildList {
            if (base.attack != 1) add(Stat.Attack)
            if (base.strength != 1) add(Stat.Strength)
            if (base.ranged != 1) add(Stat.Ranged)
            if (!magicDefensive && base.magic != 1) add(Stat.Magic)
        }
        val defensives = buildList {
            if (base.defence != 1) add(Stat.Defence)
            if (magicDefensive && base.magic != 1) add(Stat.Magic)
        }
        val baseOffensive = max(1, offensives.maxOfOrNull { base[it] } ?: 1)
        val baseDefensive = max(1, defensives.maxOfOrNull { base[it] } ?: 1)
        val baseHp =
            if (kind == CoxMonsterKind.Guardian) 151 + inputs.averageMining else base.hitpoints
        var offensive: Int
        var defensive: Int
        var hp: Int
        if (kind == CoxMonsterKind.Single) {
            var hpScaler = inputs.maxCombat.coerceIn(60, 126)
            var statScaler = inputs.maxHitpoints.coerceIn(55, 99)
            if (inputs.challenge) {
                statScaler = addPercent(statScaler, CHALLENGE_PERCENT)
                hpScaler = addPercent(hpScaler, CHALLENGE_PERCENT)
            }
            hp = max(baseHp * hpScaler / 126, 5)
            offensive = max(baseOffensive * statScaler / 99, 1)
            defensive = max(baseDefensive * statScaler / 99, 1)
        } else {
            val others = size - 1
            val highestCombat = inputs.maxCombat.coerceIn(60, 126)
            val highestHp = (55 + 44 * inputs.maxHitpoints / 99).coerceIn(55, 99)
            offensive = baseOffensive * highestHp / 99
            defensive = baseDefensive * highestHp / 99
            hp = baseHp * highestCombat / 126
            val root = sqrt(others.toDouble()).toInt()
            offensive = offensive * (100 + root * 7 + others) / 100
            defensive = defensive * (100 + root + others * 7 / 10) / 100
            hp += hp * (size * 50 / 100)
            if (inputs.challenge) {
                offensive = addPercent(offensive, CHALLENGE_PERCENT)
                if (kind != CoxMonsterKind.GlowingCrystal) hp = addPercent(hp, CHALLENGE_PERCENT)
                defensive =
                    when (kind) {
                        CoxMonsterKind.Tekton -> addPercent(defensive, if (size < 4) 20 else 35)
                        CoxMonsterKind.GlowingCrystal -> defensive
                        else -> addPercent(defensive, CHALLENGE_PERCENT)
                    }
            }
            hp = hp.coerceIn(50, 30000)
            offensive = offensive.coerceIn(50, 5000)
            defensive = defensive.coerceIn(50, 20000)
        }
        val levels = HashMap<Stat, Int>()
        for (stat in Stat.entries) levels[stat] = base[stat]
        for (stat in offensives) levels[stat] = offensive
        for (stat in defensives) levels[stat] = defensive
        if (kind == CoxMonsterKind.OlmHead || kind.isClaw) {
            val k = min(size - 1, 50) - 3 * (min(size, 50) / 8)
            hp = if (kind == CoxMonsterKind.OlmHead) 800 + 400 * k else 600 + 300 * k
            if (kind == CoxMonsterKind.OlmMageClaw) levels[Stat.Magic] = levels.getValue(Stat.Magic) / 2
        }
        return CoxBaseLevels(
            hitpoints = hp,
            attack = levels.getValue(Stat.Attack),
            strength = levels.getValue(Stat.Strength),
            defence = levels.getValue(Stat.Defence),
            ranged = levels.getValue(Stat.Ranged),
            magic = levels.getValue(Stat.Magic),
        )
    }

    /**
     * A max hit given at the base scale, grown with the scaled offence as a max hit follows the
     * effective level (not from a source: the Wiki gives max hits at the base scale only).
     */
    fun maxHit(baseMaxHit: Int, baseLevel: Int, scaledLevel: Int): Int {
        if (baseMaxHit <= 0) return 0
        return max(1, baseMaxHit * (scaledLevel + 9) / (baseLevel + 9))
    }

    private val CoxMonsterKind.isClaw: Boolean
        get() = this == CoxMonsterKind.OlmClaw || this == CoxMonsterKind.OlmMageClaw

    private fun addPercent(value: Int, percent: Int): Int = value + value * percent / 100

    private enum class Stat {
        Attack,
        Strength,
        Defence,
        Ranged,
        Magic,
    }

    private operator fun CoxBaseLevels.get(stat: Stat): Int =
        when (stat) {
            Stat.Attack -> attack
            Stat.Strength -> strength
            Stat.Defence -> defence
            Stat.Ranged -> ranged
            Stat.Magic -> magic
        }
}
