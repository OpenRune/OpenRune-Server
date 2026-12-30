package org.rsmod.content.drops

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.config.refs.BaseParams
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.NpcKillExtraDrops
import org.rsmod.api.random.GameRandom
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

private const val SHARD = "obj.cata_shard"
private val TOTEM_PIECES = listOf("obj.cata_totem1", "obj.cata_totem2", "obj.cata_totem3")
private val AREAS = listOf("area.catacombs_of_kourend", "area.giantsden")

/** Ancient shards and dark totem pieces, which nearly every monster of these two caves can drop. */
@Singleton
public class CatacombsDrops
@Inject
constructor(private val areaChecker: AreaChecker, private val random: GameRandom) : NpcKillExtraDrops {
    override fun drops(player: Player, npc: Npc): List<DropRollItem> {
        val type = npc.visType
        if (type.name == "Ghost" || AREAS.none { areaChecker.inArea(it, npc.coords) }) {
            return emptyList()
        }
        val superior = type.hasParam(BaseParams.slayer_superior_form)
        return buildList {
            if (random.of(shardRate(type.hitpoints)) == 0) {
                add(DropRollItem(SHARD, 1))
            }
            if (superior || random.of(totemRate(type.hitpoints)) == 0) {
                add(DropRollItem(TOTEM_PIECES.minBy(player::carriedOrBanked), 1))
            }
        }
    }

    internal companion object {
        fun shardRate(hitpoints: Int): Int = 2 * (500 - hitpoints.coerceAtMost(400)) / 3

        fun totemRate(hitpoints: Int): Int = (500 - hitpoints).coerceAtLeast(1)
    }
}
