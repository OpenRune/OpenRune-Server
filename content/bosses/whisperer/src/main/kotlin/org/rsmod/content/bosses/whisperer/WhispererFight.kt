package org.rsmod.content.bosses.whisperer

import org.rsmod.game.entity.Npc

internal object WhispererVarns {
    const val AWAKENED = "varn.awakened_state"
    const val SKIP_KILLCOUNT = "varn.skip_killcount"
    const val IMPERFECT_KILL = "varn.dt2_imperfect_kill"
}

/** In the order she repeats them. A fight starts with the seeds or the screech, not the siphon. */
internal enum class Special(val ability: String) {
    Seeds("corrupted_seeds"),
    Screech("screech"),
    Siphon("soul_siphon");

    val next: Special
        get() = entries[(ordinal + 1) % entries.size]

    companion object {
        val FIRST = listOf(Seeds, Screech)
    }
}

/** [sameStyle] tells for each shot whether it keeps the volley's first style or swaps it. */
internal class VolleyStage(val fromSpecials: Int, val sameStyle: List<Boolean>, val rate: Int)

internal enum class Difficulty(
    val specialHitpoints: List<Int>,
    val volleys: List<VolleyStage>,
    val rangedMaxHit: Int,
    val magicMaxHit: Int,
    val meleeHit: IntRange,
    val meleePenetration: Int,
    val tentacleDamage: Int,
    val seedTicks: Int,
    val seedDangerDamage: IntRange,
    val seedHatchDamage: Int,
    val screeches: Int,
    val screechDamage: Int,
    val screechEnergyTicks: Int,
    val bigPillars: List<Int>,
    val siphonTicks: Int,
    val bindEndCycle: Int,
    val chaseDelay: Int,
    val enrageHitpoints: Int,
    val sanityRestore: Int,
    val shadowDrain: Int,
) {
    Normal(
        specialHitpoints = listOf(720, 495, 270),
        volleys =
            listOf(
                VolleyStage(0, listOf(true, true, true), rate = 10),
                VolleyStage(1, listOf(true, true, false), rate = 10),
                VolleyStage(3, listOf(true, false, true), rate = 8),
            ),
        rangedMaxHit = 40,
        magicMaxHit = 36,
        meleeHit = 15..42,
        meleePenetration = 50,
        tentacleDamage = 20,
        seedTicks = 40,
        seedDangerDamage = 15..25,
        seedHatchDamage = 15,
        screeches = 3,
        screechDamage = 45,
        screechEnergyTicks = 13,
        bigPillars = listOf(60),
        siphonTicks = 20,
        bindEndCycle = 170,
        chaseDelay = 5,
        enrageHitpoints = 140,
        sanityRestore = 1,
        shadowDrain = 3,
    ),
    Awakened(
        specialHitpoints = listOf(2400, 2120, 1820, 1600, 1310, 1050, 800, 500),
        volleys =
            listOf(
                VolleyStage(0, listOf(true, true, false, false, false), rate = 10),
                VolleyStage(2, listOf(true, false, false, true, true), rate = 10),
                VolleyStage(7, listOf(true, false, true, false, true), rate = 8),
            ),
        rangedMaxHit = 53,
        magicMaxHit = 45,
        meleeHit = 50..72,
        meleePenetration = 73,
        tentacleDamage = 30,
        seedTicks = 26,
        seedDangerDamage = 60..75,
        seedHatchDamage = 20,
        screeches = 5,
        screechDamage = 70,
        screechEnergyTicks = 14,
        bigPillars = listOf(100, 80, 60),
        siphonTicks = 36,
        bindEndCycle = 140,
        chaseDelay = 3,
        enrageHitpoints = 250,
        sanityRestore = 0,
        shadowDrain = 4,
    );

    val maxPillarHitpoints: Int
        get() = bigPillars.first()
}

internal class WhispererFight(val boss: Npc, val difficulty: Difficulty, firstSpecial: Special) {
    var nextSpecial: Special = firstSpecial
    var specialsUsed: Int = 0

    var running: Special? = null
    var cancelSpecial: (() -> Unit)? = null

    var chaseStart: Int? = null
    var meleeReadyAt: Int = 0

    var enragedShots: Int = 0

    /** Bumped by every new action, so whatever an older one still had scheduled is dropped. */
    var action: Int = 0

    val awakened: Boolean
        get() = difficulty == Difficulty.Awakened

    val specialsDone: Boolean
        get() = specialsUsed >= difficulty.specialHitpoints.size

    val volleyStage: VolleyStage
        get() = difficulty.volleys.last { specialsUsed >= it.fromSpecials }

    val dueSpecial: Special?
        get() {
            if (running != null || specialsDone) return null
            val threshold = difficulty.specialHitpoints[specialsUsed]
            return nextSpecial.takeIf { boss.hitpoints <= threshold }
        }
}
