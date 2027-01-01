package org.rsmod.content.drops

import dtx.core.RollResult
import dtx.core.singleRollable
import dtx.rs.RSPrerollTableBuilder
import dtx.rs.brimstoneRarityDenominator
import kotlin.random.Random
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

public fun RSPrerollTableBuilder<Player, DropRollItem>.brimstoneKeyRoll(konarTaskBonus: Boolean = false) {
    100 outOf 100 rolls
        singleRollable {
            shouldInclude { player, otherArgs ->
                val npc = otherArgs[KillRollContext.npc] ?: return@shouldInclude false
                val areaChecker = otherArgs[KillRollContext.areaChecker] ?: return@shouldInclude false
                player.shouldDropBrimstoneKey(npc, areaChecker)
            }
            selectResult { _, otherArgs ->
                val npc = otherArgs[KillRollContext.npc] ?: return@selectResult RollResult.Nothing()
                val denominator =
                    brimstoneKeyOdds(npc, konarTaskBonus)
                        ?: return@selectResult RollResult.Nothing()
                if (Random.nextInt(denominator) != 0) {
                    return@selectResult RollResult.Nothing()
                }
                RollResult.Single(DropRollItem("obj.konar_key", 1))
            }
        }
}

/** One in how many kills drops a key, going by the form that died: some spawn without a level. */
internal fun brimstoneKeyOdds(npc: Npc, konarTaskBonus: Boolean): Int? {
    val level = npc.visType.combatLevel
    return if (level > 0) brimstoneRarityDenominator(level, konarTaskBonus) else null
}
