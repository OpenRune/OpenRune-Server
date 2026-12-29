package org.rsmod.content.skills.hunter

import dtx.core.Single
import dtx.impl.chain.ChainEnd
import dtx.impl.chain.ChainRollable
import dtx.impl.chain.ChainRollableHooksBuilder
import dtx.impl.chain.ChainRollableImpl
import dtx.rs.RSChainedTable
import dtx.rs.RSWeightedTable
import dtx.rs.rsChainedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.nothing
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.api.player.stat.stat
import org.rsmod.api.table.HerbiboarHerbsRow
import org.rsmod.game.entity.Player

object HerbiboarDropTables {
    private const val HERB_ROLL = 256

    val fossils: RSWeightedTable<Player, DropRollItem> =
        rsPlayerWeightedTable(total = 3500) {
            name("Herbiboar trail inspection")
            1260 weight "obj.fossil_numulite" count 5..24
            70 weight "obj.fossil_small_unid" count 1
            35 weight "obj.fossil_medium_unid" count 1
            28 weight "obj.fossil_large_unid" count 1
            7 weight "obj.fossil_rare_unid" count 1
            2100 weight nothing()
        }

    val herbs: RSChainedTable<Player, DropRollItem> = rsChainedTable {
        name("Herbiboar harvest")
        for (row in HerbiboarHerbsRow.all().sortedBy { it.order }) addEntry(herb(row))
    }

    private fun herb(row: HerbiboarHerbsRow): ChainRollable<Player, DropRollItem> =
        ChainRollableImpl(
            base = 0,
            rollChance = HERB_ROLL,
            next = ChainEnd(),
            rollable = Single(DropRollItem(row.cleaning.inputGameval, 1)),
            hooks =
                ChainRollableHooksBuilder<Player, DropRollItem>()
                    // UNVERIFIED: the boosted level (the wiki on skilling, not on the herbiboar)
                    .adjustChance { player, _, roll ->
                        herbChance(row, player.stat("stat.herblore")) to roll
                    }
                    .build(),
        )

    internal fun herbChance(row: HerbiboarHerbsRow, level: Int): Int =
        HunterTrapScript.catchChance256(row.low, row.high, level).coerceIn(0, HERB_ROLL)
}
