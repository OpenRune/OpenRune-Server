package org.rsmod.content.events.randomevents

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.InvScope
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.random.GameRandom
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

private const val ROOM_CHOICE_TITLE = "Select an Option"
private const val ROOM_SHUFFLE_RANGE = 1_000_000

/** Choice menu over two to five options, whatever their number. */
suspend fun <T> ProtectedAccess.roomChoose(
    options: List<Pair<String, T>>,
    title: String = ROOM_CHOICE_TITLE,
): T {
    require(options.size in 2..5) { "A choice menu holds two to five options. (size=${options.size})" }
    val o = options
    return when (o.size) {
        2 -> choice2(o[0].first, o[0].second, o[1].first, o[1].second, title)
        3 -> choice3(o[0].first, o[0].second, o[1].first, o[1].second, o[2].first, o[2].second, title)
        4 ->
            choice4(
                o[0].first,
                o[0].second,
                o[1].first,
                o[1].second,
                o[2].first,
                o[2].second,
                o[3].first,
                o[3].second,
                title,
            )
        else ->
            choice5(
                o[0].first,
                o[0].second,
                o[1].first,
                o[1].second,
                o[2].first,
                o[2].second,
                o[3].first,
                o[3].second,
                o[4].first,
                o[4].second,
                title,
            )
    }
}

fun Player.roomCarries(symbol: String): Boolean {
    val id = symbol.asRSCM(RSCMType.OBJ)
    return invMap.values.any { inventory ->
        inventory.type.scope != InvScope.Shared && inventory.any { it != null && it.id == id }
    }
}

fun Player.roomTotalLevel(): Int = ROOM_TOTAL_LEVEL_STATS.sumOf { statBase(it) }

const val ROOM_MAX_TOTAL_LEVEL = 2277

private val ROOM_TOTAL_LEVEL_STATS =
    listOf(
        "stat.attack",
        "stat.defence",
        "stat.strength",
        "stat.hitpoints",
        "stat.ranged",
        "stat.prayer",
        "stat.magic",
        "stat.cooking",
        "stat.woodcutting",
        "stat.fletching",
        "stat.fishing",
        "stat.firemaking",
        "stat.crafting",
        "stat.smithing",
        "stat.mining",
        "stat.herblore",
        "stat.agility",
        "stat.thieving",
        "stat.slayer",
        "stat.farming",
        "stat.runecrafting",
        "stat.hunter",
        "stat.construction",
    )

@Singleton
class RoomSupport
@Inject
constructor(val rooms: EventRooms, val rewards: RandomEventRewards, val random: GameRandom) {
    fun <T> shuffled(list: Collection<T>): List<T> = list.sortedBy { random.of(ROOM_SHUFFLE_RANGE) }

    fun gift(player: Player, dropTile: CoordGrid = player.coords) {
        rewards.roll(player, RandomEventDropTables.GIFTS, dropTile = dropTile)
    }

    /** The keys of a key to group enum, by their group. */
    fun <K : Any> grouped(symbol: String): Map<Int, List<K>> =
        requireEnum<K, Int>(symbol).entries.groupBy({ it.value }, { it.key })

    companion object {
        const val COINS = "obj.coins"
    }
}
