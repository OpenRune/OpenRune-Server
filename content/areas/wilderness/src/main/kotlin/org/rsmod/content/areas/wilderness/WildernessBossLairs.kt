package org.rsmod.content.areas.wilderness

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.config.SlayerTaskCredit
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

public enum class WildernessLairDiary(public val varbit: String, public val tier: String) {
    Medium("varbit.wilderness_diary_medium_complete", "medium"),
    Hard("varbit.wilderness_diary_hard_complete", "hard"),
}

public fun ProtectedAccess.canEnterWildernessBossLair(
    bossNpc: String,
    bossName: String,
    diary: WildernessLairDiary,
): Boolean {
    if (vars[diary.varbit] == 1 || hasBossSlayerTask(player, bossNpc)) {
        return true
    }
    mes(
        "You need to have completed the ${diary.tier} Wilderness Diary, or be on a $bossName " +
            "boss Slayer task, to enter."
    )
    return false
}

public fun ProtectedAccess.canPeekWildernessBossLair(killsVarp: String, bossName: String): Boolean {
    if (vars[killsVarp] >= PEEK_KILLS) {
        return true
    }
    mes("You need to have killed $bossName at least $PEEK_KILLS times to peek inside.")
    return false
}

public fun Player.startWildernessLairTeleportDelay() {
    if (vars[HARD_DIARY_VARBIT] == 1) {
        return
    }
    VarPlayerIntMapSetter.set(this, TELEPORT_DELAY_VARP, currentMapClock + LAIR_TELEPORT_DELAY)
}

internal fun Player.isWildernessLairTeleportDelayed(): Boolean =
    vars[TELEPORT_DELAY_VARP].let { it != 0 && it > currentMapClock }

private fun hasBossSlayerTask(player: Player, bossNpc: String): Boolean {
    if (player.vars[SLAYER_COUNT_VARP] <= 0) {
        return false
    }
    val type = ServerCacheManager.getNpc(bossNpc) ?: return false
    return SlayerTaskCredit.counts(type, SlayerTaskCredit.taskKey(player))
}

@Singleton
public class EscapeCaveExits @Inject constructor(private val random: GameRandom) {
    private val lastExits = HashMap<String, LastExit>()

    public fun next(lair: String, mapClock: Int): CoordGrid {
        val last = lastExits[lair]
        val index =
            if (last != null && mapClock - last.mapClock < SAME_EXIT_TICKS) {
                last.index
            } else {
                random.of(EXITS.size)
            }
        lastExits[lair] = LastExit(index, mapClock)
        return EXITS[index]
    }

    private data class LastExit(val index: Int, val mapClock: Int)

    private companion object {
        private const val SAME_EXIT_TICKS = 17

        private val EXITS =
            listOf(
                CoordGrid(3360, 10295, 0),
                CoordGrid(3341, 10255, 0),
                CoordGrid(3376, 10255, 0),
            )
    }
}

private const val PEEK_KILLS = 20
private const val LAIR_TELEPORT_DELAY = 3
private const val SLAYER_COUNT_VARP = "varp.slayer_count"
private const val HARD_DIARY_VARBIT = "varbit.wilderness_diary_hard_complete"
private const val TELEPORT_DELAY_VARP = "varp.wilderness_lair_teleport_delay"
