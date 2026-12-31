package org.rsmod.content.drops

import kotlin.math.floor
import org.rsmod.api.droptable.ClueScrollDrops
import org.rsmod.api.droptable.ClueTier
import org.rsmod.game.entity.Player

/** Easy Combat Achievements reward tier unlocked (improves clue drop rate). Stub defaults to true. */
public fun Player.hasUnlockedEasyCombat(): Boolean = true

public fun Player.hasUnlockedMediumCombat(): Boolean = true

public fun Player.hasUnlockedHardCombat(): Boolean = true

public fun Player.hasUnlockedEliteCombat(): Boolean = true

public fun Player.hasUnlockedMasterCombat(): Boolean = true

public fun combatAchievementClueDenominator(baseDenominator: Int): Int =
    floor(baseDenominator - baseDenominator * 0.05).toInt()

public fun Player.clueDropDenominator(baseDenominator: Int, boostPercent: Int = 0): Int {
    var denom = baseDenominator
    if (boostPercent > 0) {
        denom = floor(denom * 100.0 / (100.0 + boostPercent)).toInt().coerceAtLeast(1)
    }
    return denom
}

public fun Player.easyClueDropDenominator(baseDenominator: Int): Int {
    val base =
        if (hasUnlockedEasyCombat()) combatAchievementClueDenominator(baseDenominator) else baseDenominator
    return clueDropDenominator(base)
}

public fun Player.mediumClueDropDenominator(baseDenominator: Int): Int =
    if (hasUnlockedMediumCombat()) combatAchievementClueDenominator(baseDenominator) else baseDenominator

public fun Player.hardClueDropDenominator(baseDenominator: Int): Int =
    if (hasUnlockedHardCombat()) combatAchievementClueDenominator(baseDenominator) else baseDenominator

public fun Player.eliteClueDropDenominator(baseDenominator: Int): Int =
    if (hasUnlockedEliteCombat()) combatAchievementClueDenominator(baseDenominator) else baseDenominator

public fun Player.masterClueDropDenominator(baseDenominator: Int): Int =
    if (hasUnlockedMasterCombat()) combatAchievementClueDenominator(baseDenominator) else baseDenominator

public fun clueTierForObj(obj: String): ClueTier? {
    val normalized = obj.removePrefix("obj.").lowercase()
    return when {
        "beginner" in normalized -> ClueTier.Beginner
        "easy" in normalized -> ClueTier.Easy
        "medium" in normalized -> ClueTier.Medium
        "hard" in normalized -> ClueTier.Hard
        "elite" in normalized -> ClueTier.Elite
        "master" in normalized -> ClueTier.Master
        else -> null
    }
}

/**
 * For `transformObj` on clue scroll drops: what the treasure trails rules hand out for the scroll's
 * tier (a scroll box once X Marks the Spot is done), or null to keep the scroll item.
 */
public fun Player.clueScrollTransformObj(scrollObj: String): String? {
    val tier = clueTierForObj(scrollObj) ?: return null
    return ClueScrollDrops.resolve(this, tier)
}
