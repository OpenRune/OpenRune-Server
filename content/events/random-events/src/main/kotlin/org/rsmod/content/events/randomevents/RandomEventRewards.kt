package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType
import dtx.core.ArgMap
import dtx.core.Rollable
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.resolveObj
import org.rsmod.api.droptable.rollCount
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.invtx.invAddOrDrop
import org.rsmod.api.player.output.mes
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.game.entity.Player
import org.rsmod.game.type.cert
import org.rsmod.game.type.uncert
import org.rsmod.map.CoordGrid

@Singleton
class RandomEventRewards
@Inject
constructor(private val objRepo: ObjRepository, private val random: GameRandom) {
    fun table(symbol: String): List<Pair<String, Int>> =
        requireEnum<ItemServerType, Int>(symbol).map { (item, value) -> item.gameval to value }

    /** Rolls [tables] in order until one of them hands something over, and returns what it was. */
    fun roll(
        player: Player,
        vararg tables: Rollable<Player, DropRollItem>,
        announcement: String = "Your reward is",
        dropTile: CoordGrid = player.coords,
    ): List<String> {
        for (table in tables) {
            val given = ArrayList<String>()
            for (drop in table.roll(player, ArgMap()).toDropList()) {
                if (drop.isNothing) continue
                val obj = drop.resolveObj(player) ?: continue
                hand(player, obj, obj, drop.rollCount(random), announcement, dropTile)
                given += obj
            }
            if (given.isNotEmpty()) return given
        }
        return emptyList()
    }

    /** More than one of an item arrives noted: a large loose pile fits no inventory or tile. */
    fun give(
        player: Player,
        obj: String,
        count: Int = 1,
        announcement: String = "Your reward is",
        dropTile: CoordGrid = player.coords,
    ) {
        val reward = if (count > 1) cert(obj).gameval else obj
        hand(player, obj, reward, count, announcement, dropTile)
    }

    private fun hand(
        player: Player,
        obj: String,
        reward: String,
        count: Int,
        announcement: String,
        dropTile: CoordGrid,
    ) {
        val type = uncert(checkNotNull(ServerCacheManager.getItem(obj)) { "Unknown obj: $obj" })
        val kept =
            player.invAddOrDrop(
                objRepo,
                reward,
                count,
                RandomEvents.FULL_INV_DROP_TICKS,
                dropTile,
            )
        val place = if (kept) "" else " - it has been placed <col=ff0000>on the ground</col>"
        player.mes(
            "$announcement: <col=ff0000>$count</col> x <col=ff0000>${type.name}</col>$place.",
        )
        CollectionLog.grant(player, type.id, count)
    }
}
