package org.rsmod.api.stats.plugin.levelup

/**
 * Decides which levels show the level-up pop-up, from the `level-up-popup-interval` server setting.
 *
 * Only the pop-up is throttled; the chat message, fireworks and jingle still play on every level, as
 * does a player's own "Level-up pop-up notifications" setting taking precedence over any interval.
 */
internal object LevelUpPopupRule {
    /**
     * @param interval levels between pop-ups; anything below 2 shows one on every level.
     * @param maxLevel the skill's final level, which always shows a pop-up — it is the milestone
     *   players most expect, and an interval that does not divide it would otherwise skip it.
     */
    fun due(level: Int, maxLevel: Int, interval: Int): Boolean =
        interval <= 1 || level >= maxLevel || level % interval == 0
}
