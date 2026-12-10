package org.rsmod.api.combat.manager.bolts

public object BoltMath {
    public const val RUBY_PERCENT: Int = 20
    public const val RUBY_CAP: Int = 100
    public const val RUBY_PERCENT_ZARYTE: Int = 22
    public const val RUBY_CAP_ZARYTE: Int = 110
    public const val RUBY_SELF_PERCENT: Int = 10

    public fun opalBonus(rangedLevel: Int, zaryte: Boolean): Int =
        rangedLevel / if (zaryte) 9 else 10

    public fun pearlBonus(rangedLevel: Int, zaryte: Boolean, fiery: Boolean): Int =
        when {
            fiery -> rangedLevel / if (zaryte) 13 else 15
            else -> rangedLevel / if (zaryte) 18 else 20
        }

    public fun dragonstoneBonus(rangedLevel: Int, zaryte: Boolean): Int =
        rangedLevel * (if (zaryte) 22 else 20) / 100

    public fun rubyDamage(targetHitpoints: Int, zaryte: Boolean): Int {
        val percent = if (zaryte) RUBY_PERCENT_ZARYTE else RUBY_PERCENT
        val cap = if (zaryte) RUBY_CAP_ZARYTE else RUBY_CAP
        return minOf(targetHitpoints * percent / 100, cap)
    }

    /** The hitpoints a ruby proc costs the attacker; `0` when they cannot spare any. */
    public fun rubySelfCost(attackerHitpoints: Int): Int =
        attackerHitpoints * RUBY_SELF_PERCENT / 100

    public fun diamondMaxHitMultiplier(zaryte: Boolean): Double = if (zaryte) 1.26 else 1.15

    public fun onyxMaxHitMultiplier(zaryte: Boolean): Double = if (zaryte) 1.32 else 1.2

    public fun onyxHeal(damage: Int): Int = damage / 4

    public fun emeraldPoison(zaryte: Boolean): Int = if (zaryte) 6 else 5

    /** Prayer points drained from a player by Clear Mind, never more than they have left. */
    public fun sapphireDrain(rangedLevel: Int, zaryte: Boolean, targetPrayer: Int): Int =
        minOf(rangedLevel / if (zaryte) 18 else 20, targetPrayer)

    public fun sapphireRestore(drained: Int): Int = drained / 2

    public fun sapphireNpcRestore(npcRangedLevel: Int): Int = npcRangedLevel / 10 / 8

    public const val JADE_STUN_TICKS: Int = 8

    /** Earth's Fury dodge chance: -16% at Agility 1 rising to 110% at 99. */
    public fun jadeDodgePerMille(agilityLevel: Int): Int = -160 + (agilityLevel - 1) * 1260 / 98
}
