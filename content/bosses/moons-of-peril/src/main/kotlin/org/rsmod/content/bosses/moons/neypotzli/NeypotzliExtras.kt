package org.rsmod.content.bosses.moons.neypotzli

import org.rsmod.api.player.stat.statRandom
import org.rsmod.api.random.GameRandom
import org.rsmod.game.entity.Player

private const val TOP_LEVEL = 99.0

// UNVERIFIED: one curve fitted to 83 recorded rolls for fish, food, grubs, paste and doses at levels
// 29 to 99. It fits all five, but their own curves could differ a little. Lizards use it too, on three
// recorded rustles, and so does their meat, which was never recorded.
private const val EXTRA_LOW = 16
private const val EXTRA_HIGH = 256

/** The roll for an extra piece of whatever [stat] gathers or makes in Neypotzli. */
internal fun Player.rollsExtra(random: GameRandom, stat: String): Boolean =
    statRandom(random, stat, EXTRA_LOW, EXTRA_HIGH, 0)

/** Neypotzli's experience grows with the level: [atTopLevel] is what level 99 gets. */
internal fun neypotzliXp(level: Int, atTopLevel: Int): Double = level * atTopLevel / TOP_LEVEL
