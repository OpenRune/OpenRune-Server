package org.rsmod.content.skills.construction

import dev.openrune.types.ObjectServerType
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.table.construction.ConstructionPortalDestinationRow
import org.rsmod.game.entity.Player

/** The destination each portal of a house was directed to, keyed like the furniture it sits in. */
internal object PohPortalDestinations {
    val ATTR = AttributeKey<MutableMap<String, Int>>(persistenceKey = "poh_portal_destinations")

    /** Hotspot indices of the three portal frames in a portal chamber. */
    val PORTAL_HOTSPOTS = listOf(3, 4, 5)

    val all: List<ConstructionPortalDestinationRow> =
        ConstructionPortalDestinationRow.all().sortedBy { it.menuOrder }

    private val byRowId = all.associateBy { it.rowId }

    fun get(player: Player, key: String): ConstructionPortalDestinationRow? =
        player.attr[ATTR]?.get(key)?.let(byRowId::get)

    fun set(player: Player, key: String, destination: ConstructionPortalDestinationRow?) {
        val saved = player.attr.getOrPut(ATTR) { mutableMapOf() }
        if (destination == null) saved.remove(key) else saved[key] = destination.rowId
    }

    fun move(player: Player, fromPrefix: String, toPrefix: String) {
        val saved = player.attr[ATTR] ?: return
        for (key in saved.keys.filter { it.startsWith(fromPrefix) }) {
            val destination = saved.remove(key) ?: continue
            saved[toPrefix + key.removePrefix(fromPrefix)] = destination
        }
    }

    fun clear(player: Player, prefix: String) {
        player.attr[ATTR]?.keys?.removeAll { it.startsWith(prefix) }
    }

    /** The portal standing in [frame] once it leads to [destination], or null for other locs. */
    fun portalLoc(
        frame: ObjectServerType,
        destination: ConstructionPortalDestinationRow,
    ): ObjectServerType? =
        when (frame.internalName) {
            "loc.poh_portal_teak_empty" -> destination.teak
            "loc.poh_portal_mag_empty" -> destination.mahogany
            "loc.poh_portal_marble_empty" -> destination.marble
            "loc.poh_portal_league_5_empty" -> destination.league
            else -> null
        }
}
