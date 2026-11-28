package org.rsmod.content.minigames.tempoross

import java.util.Locale
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.intVarp
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants
import org.rsmod.game.entity.Player

var Player.temporossBestPoints: Int by intVarp(TemporossConstants.VARP_BEST_POINTS)
var Player.temporossBestTicks: Int by intVarp(TemporossConstants.VARP_BEST_TICKS)
var Player.temporossRewardSearches: Int by intVarp(TemporossConstants.VARP_REWARD_SEARCHES)

object TemporossOutfitUnlocks {
    fun has(player: Player, part: String): Boolean {
        val unlock = TemporossConstants.OUTFIT_PARTS.firstOrNull { it.part == part } ?: return false
        return player.vars[unlock.unlock] != 0
    }

    fun unlock(player: Player, part: String) {
        val unlock = TemporossConstants.OUTFIT_PARTS.firstOrNull { it.part == part } ?: return
        VarPlayerIntMapSetter.set(player, unlock.unlock, 1)
    }
}

object TemporossStats {
    fun time(ticks: Int): String {
        if (ticks <= 0) return "-"
        val centiseconds = ticks * 60
        val minutes = centiseconds / 6_000
        val seconds = (centiseconds % 6_000) / 100
        val hundredths = centiseconds % 100
        return if (hundredths == 0) {
            "%d:%02d".format(minutes, seconds)
        } else {
            "%d:%02d.%02d".format(minutes, seconds, hundredths)
        }
    }

    fun points(points: Int): String = String.format(Locale.ROOT, "%,d", points)

    fun timeSuffix(current: Int, previous: Int): String =
        when {
            previous <= 0 || current < previous -> " (new personal best)."
            else -> ". Personal best: ${time(previous)}."
        }

    fun pointsSuffix(current: Int, previous: Int): String =
        when {
            current > previous -> " (new personal best)."
            previous > 0 -> ". Personal best: ${points(previous)}."
            else -> "."
        }
}
