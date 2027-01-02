package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.enums.enum
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.invtx.invAddOrDrop
import org.rsmod.api.player.output.mes
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.game.entity.Player
import org.rsmod.game.type.cert
import org.rsmod.map.CoordGrid

@Singleton
class RandomEventRewards @Inject constructor(
    private val objRepo: ObjRepository,
    private val random: GameRandom,
) {
    fun table(name: String): List<Pair<ItemServerType, Int>> =
        enum<ItemServerType, Int>(name).backing.mapNotNull { (item, weight) ->
            weight?.let { item to it }
        }

    fun pick(name: String): ItemServerType = pick(table(name))

    fun pick(entries: List<Pair<ItemServerType, Int>>): ItemServerType {
        var roll = random.of(entries.sumOf { it.second })
        for ((item, weight) in entries) {
            roll -= weight
            if (roll < 0) return item
        }
        return entries.last().first
    }

    fun give(
        player: Player,
        item: ItemServerType,
        count: Int = 1,
        announcement: String = "Your reward is",
    ) {
        give(player, symbol(item), count, announcement)
    }

    /** More than one of an item arrives noted: a large loose pile fits no inventory or tile. */
    fun give(
        player: Player,
        obj: String,
        count: Int = 1,
        announcement: String = "Your reward is",
        dropTile: CoordGrid = player.coords,
    ) {
        val reward = if (count > 1) symbol(cert(obj)) else obj
        player.invAddOrDrop(objRepo, reward, count, FULL_INV_DROP_TICKS, dropTile)
        val name = ServerCacheManager.getItem(obj.asRSCM(RSCMType.OBJ))?.name ?: obj
        player.mes("$announcement: <col=ff0000>$count</col> x <col=ff0000>$name</col>.")
    }

    fun symbol(item: ItemServerType): String = RSCM.getReverseMapping(RSCMType.OBJ, item.id)

    private companion object {
        const val FULL_INV_DROP_TICKS = 18_000
    }
}
