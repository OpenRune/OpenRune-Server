package org.rsmod.content.drops

import org.rsmod.game.entity.Player

public const val X_MARKS_THE_SPOT_QUEST: String = "quest_xmarksthespot"

public enum class ClueScrollTier {
    Beginner,
    Easy,
    Medium,
    Hard,
    Elite,
    Master,
}

public fun Player.hasCompletedXMarksTheSpot(): Boolean = hasCompletedQuest(X_MARKS_THE_SPOT_QUEST)

public fun clueScrollTierForObj(obj: String): ClueScrollTier? {
    val normalized = obj.removePrefix("obj.").lowercase()
    return when {
        "beginner" in normalized -> ClueScrollTier.Beginner
        "easy" in normalized -> ClueScrollTier.Easy
        "medium" in normalized || normalized.startsWith("trail_medium") -> ClueScrollTier.Medium
        "hard" in normalized -> ClueScrollTier.Hard
        "elite" in normalized || normalized.startsWith("trail_elite") -> ClueScrollTier.Elite
        "master" in normalized -> ClueScrollTier.Master
        else -> null
    }
}

public fun clueScrollBoxObj(tier: ClueScrollTier): String = "obj.league_clue_box_${tier.name.lowercase()}"

/**
 * For drop transforms on clue scrolls: the scroll box once X Marks the Spot is complete, otherwise
 * null to keep the scroll itself.
 */
public fun Player.clueScrollTransformObj(scrollObj: String): String? {
    if (!hasCompletedXMarksTheSpot()) {
        return null
    }
    val tier = clueScrollTierForObj(scrollObj) ?: return null
    return clueScrollBoxObj(tier)
}
