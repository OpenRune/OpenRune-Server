package org.rsmod.content.drops

import dtx.core.RollResult
import dtx.core.singleRollable
import dtx.rs.RSPrerollTableBuilder
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.game.entity.Player

private val TATTERED_PAGES =
    listOf("obj.hosdun_moon_page", "obj.hosdun_sun_page", "obj.hosdun_temple_page")

private val BRIMSTONE_RING_PARTS = listOf("obj.hydra_eye", "obj.hydra_fang", "obj.hydra_heart")

public fun RSPrerollTableBuilder<Player, DropRollItem>.tatteredPageRoll(
    denominator: Int,
    area: String? = null,
) {
    1 outOf denominator rolls fewestOwned(TATTERED_PAGES, area)
}

public fun RSPrerollTableBuilder<Player, DropRollItem>.brimstoneRingPartRoll(
    numerator: Int,
    denominator: Int,
) {
    numerator outOf denominator rolls fewestOwned(BRIMSTONE_RING_PARTS)
}

/** Gives the piece the player owns the fewest of; the first one listed wins a tie. */
private fun fewestOwned(pieces: List<String>, area: String? = null) =
    singleRollable<Player, DropRollItem> {
        shouldInclude { _, args ->
            val npc = args[KillRollContext.npc]
            val areaChecker = args[KillRollContext.areaChecker]
            area == null ||
                (npc != null && areaChecker != null && areaChecker.inArea(area, npc.coords))
        }
        selectResult { player, _ ->
            RollResult.Single(DropRollItem(pieces.minBy(player::carriedOrBanked), 1))
        }
    }
