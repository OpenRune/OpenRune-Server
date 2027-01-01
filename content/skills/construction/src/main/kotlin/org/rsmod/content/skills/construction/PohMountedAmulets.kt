package org.rsmod.content.skills.construction

import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.TeleportJewelleryDestinationsRow
import org.rsmod.game.entity.Player

internal class AmuletSpot(val loc: String, destination: String) {
    val destination: TeleportJewelleryDestinationsRow =
        TeleportJewelleryDestinationsRow.getRow(destination)
}

/** The teleport amulets on the walls of a portal nexus, one loc per left-click destination. */
internal enum class PohMountedAmulet(
    val plainLoc: String,
    val leftClick: String,
    val returnedObj: String,
    val spots: List<AmuletSpot>,
) {
    XericsTalisman(
        plainLoc = "loc.poh_amulet_xeric",
        leftClick = "varbit.poh_nexus_xeric",
        returnedObj = "obj.xeric_talisman_empty",
        spots =
            listOf(
                AmuletSpot(
                    "loc.poh_amulet_xeric_lookout",
                    "dbrow.teleport_jewellery_xeric_lookout",
                ),
                AmuletSpot("loc.poh_amulet_xeric_glade", "dbrow.teleport_jewellery_xeric_glade"),
                AmuletSpot(
                    "loc.poh_amulet_xeric_inferno",
                    "dbrow.teleport_jewellery_xeric_inferno",
                ),
                AmuletSpot("loc.poh_amulet_xeric_heart", "dbrow.teleport_jewellery_xeric_heart"),
                AmuletSpot("loc.poh_amulet_xeric_honour", "dbrow.teleport_jewellery_xeric_honour"),
            ),
    ),
    DigsitePendant(
        plainLoc = "loc.poh_amulet_digsite",
        leftClick = "varbit.poh_nexus_digsite",
        returnedObj = "obj.necklace_of_digsite_1",
        spots =
            listOf(
                AmuletSpot(
                    "loc.poh_amulet_dig_digsite",
                    "dbrow.teleport_jewellery_digsite_digsite",
                ),
                AmuletSpot(
                    "loc.poh_amulet_dig_fossil",
                    "dbrow.teleport_jewellery_digsite_fossil_island",
                ),
                AmuletSpot(
                    "loc.poh_amulet_dig_lithkren",
                    "dbrow.teleport_jewellery_digsite_lithkren_dungeon",
                ),
            ),
    );

    val locs: List<String>
        get() = spots.map(AmuletSpot::loc) + plainLoc

    fun shownLoc(player: Player): String =
        spots.getOrNull(player.vars[leftClick] - 1)?.loc ?: plainLoc

    fun setLeftClick(player: Player, spot: AmuletSpot) {
        VarPlayerIntMapSetter.set(player, leftClick, spots.indexOf(spot) + 1)
    }
}
