package org.rsmod.content.skills.hunter

import dtx.rs.RSWeightedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

internal object PitfallDropTables {
    fun fur(perfect: String, tatty: String, perfectOf256: Int): RSWeightedTable<Player, DropRollItem> {
        val weight = perfectOf256.coerceIn(0, FUR_ROLL)
        return rsPlayerWeightedTable(total = FUR_ROLL) {
            name("Pitfall trap: fur")
            if (weight > 0) weight weight perfect count 1
            if (weight < FUR_ROLL) (FUR_ROLL - weight) weight tatty count 1
        }
    }

    fun extra(obj: String, count: IntRange): RSWeightedTable<Player, DropRollItem> =
        rsPlayerWeightedTable(total = 1) {
            name("Pitfall trap: extra")
            // UNVERIFIED: each count is as likely (guess)
            1 weight obj count count
        }

    private const val FUR_ROLL = 256
}
