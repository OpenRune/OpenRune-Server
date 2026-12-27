package org.rsmod.content.drops

import dtx.core.RollResult
import dtx.core.singleRollable
import dtx.rs.RSPrerollTableBuilder
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.game.entity.Player

private val TATTERED_PAGES =
    listOf("obj.hosdun_moon_page", "obj.hosdun_sun_page", "obj.hosdun_temple_page")

/** One roll for the three pages together: a hit gives the page the player has the fewest of. */
public fun RSPrerollTableBuilder<Player, DropRollItem>.tatteredPageRoll(
    denominator: Int,
    area: String? = null,
) {
    1 outOf denominator rolls
        singleRollable {
            shouldInclude { _, args ->
                val npc = args[KillRollContext.npc]
                val areaChecker = args[KillRollContext.areaChecker]
                area == null ||
                    (npc != null && areaChecker != null && areaChecker.inArea(area, npc.coords))
            }
            selectResult { player, _ -> RollResult.Single(DropRollItem(player.nextTatteredPage(), 1)) }
        }
}

private fun Player.nextTatteredPage(): String = TATTERED_PAGES.minBy(::carriedOrBanked)
