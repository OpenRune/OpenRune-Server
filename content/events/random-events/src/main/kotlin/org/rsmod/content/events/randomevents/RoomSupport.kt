package org.rsmod.content.events.randomevents

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.InvScope
import dev.openrune.types.enums.enum
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.game.entity.Player
import org.rsmod.game.region.Region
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

/** Freeing a region leaves its ground items behind, for the next room that gets the same place. */
internal fun ObjRepository.clearRegion(region: Region) {
    for (zone in region.toZoneList()) {
        findAll(zone).toList().forEach { del(it) }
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

    fun numbered(name: String): List<Pair<Int, String>> =
        enum<Int, String>(name)
            .backing
            .mapNotNull { (key, value) -> value?.let { key to it } }
            .sortedBy { it.first }

    fun gift(player: Player, table: String, dropTile: CoordGrid = player.coords) {
        val item = rewards.pick(table)
        val symbol = rewards.symbol(item)
        val count = if (symbol == COINS) random.of(MIN_COINS, MAX_COINS) else 1
        rewards.give(player, symbol, count, dropTile = dropTile)
    }

    companion object {
        const val COINS = "obj.coins"
        const val MIN_COINS = 20
        const val MAX_COINS = 640
        const val GIFTS = "random_event_room_gifts"
    }
}
