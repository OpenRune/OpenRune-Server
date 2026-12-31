package org.rsmod.content.skills.hunter

import dtx.rs.RSWeightedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.nothing
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.api.table.hunter.HunterAerialFishRow
import org.rsmod.game.entity.Player

internal object AerialFishingDropTables {
    val goldenTench: RSWeightedTable<Player, DropRollItem> =
        rsPlayerWeightedTable(total = 20_000) {
            name("Aerial fishing golden tench")
            1 weight "obj.golden_tench" count 1
            19_999 weight nothing()
        }

    fun pearl(chance: Int): RSWeightedTable<Player, DropRollItem> =
        rsPlayerWeightedTable(total = chance) {
            name("Aerial fishing Molch pearl")
            1 weight "obj.aerial_fishing_pearl" count 1
            (chance - 1) weight nothing()
        }

    fun fish(
        highestFirst: List<HunterAerialFishRow>,
        skill: Int,
        fishing: Int,
        hunter: Int,
    ): RSWeightedTable<Player, DropRollItem> {
        val total = skill.coerceAtLeast(1)
        return rsPlayerWeightedTable(total = total) {
            name("Aerial fishing")
            var left = total
            for (row in highestFirst) {
                val allowed = fishing >= row.fishingLevel && hunter >= row.hunterLevel
                if (row.roll > 0 && (!allowed || row.roll >= left)) continue
                (left - row.roll) weight row.fish.internalName count 1
                left = row.roll
            }
        }
    }
}
