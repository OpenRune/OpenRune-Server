package org.rsmod.content.skills.sailing.trawling

import jakarta.inject.Singleton
import org.rsmod.content.skills.sailing.Boat
import org.rsmod.content.skills.sailing.BoatDeck
import org.rsmod.content.skills.sailing.BoatFacilities
import org.rsmod.content.skills.sailing.DeckTile
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.game.entity.Player
import org.rsmod.game.worldentity.DeckLoc

/** One trawling net on a boat's deck: its loc, kind, hotspot and how deep it hangs (0: raised). */
public class TrawlingNet(
    public val loc: DeckLoc,
    public val name: String,
    public val tier: NetTier,
    public val size: NetSize,
    public val hotspot: Int,
) {
    public val tile: DeckTile = DeckTile(loc.x, loc.z)
    public var depth: Int = 0
    public val lowered: Boolean
        get() = depth > 0
}

/** A boat's nets and the fish they hold between them (up to [Trawling.NET_CAPACITY]). */
public class BoatNets(public val boat: Boat, public val nets: List<TrawlingNet>) {
    public val catch: LinkedHashMap<String, Int> = LinkedHashMap()

    public val total: Int
        get() = catch.values.sum()

    public val room: Int
        get() = (Trawling.NET_CAPACITY - total).coerceAtLeast(0)

    public fun at(tile: DeckTile): TrawlingNet? = nets.firstOrNull { it.tile == tile }

    public fun atHotspot(hotspot: Int): TrawlingNet? = nets.firstOrNull { it.hotspot == hotspot }

    /** Puts up to [count] of [obj] in the nets; returns how many fit. */
    public fun add(obj: String, count: Int): Int {
        val added = minOf(count, room)
        if (added > 0) {
            catch[obj] = (catch[obj] ?: 0) + added
        }
        return added
    }

    public fun take(obj: String, count: Int) {
        val left = (catch[obj] ?: 0) - count
        if (left > 0) catch[obj] = left else catch.remove(obj)
    }
}

/**
 * The trawling nets of the boats at sea: each net's depth, the fish they've caught and the
 * sidepanel's net rows (two at most, by hotspot: each row's depth graphic and its hotspot).
 */
@Singleton
public class TrawlingNets {
    private val boats = HashMap<Boat, BoatNets>()

    /** The nets on [boat]'s deck, found the first time they're asked for. */
    public fun of(boat: Boat): BoatNets? {
        boats[boat]?.let { return it }
        val nets =
            boat.entity.deckLocs.mapNotNull { loc ->
                val name = BoatDeck.nameOf(loc)
                val (tier, size) = NetTier.of(name) ?: return@mapNotNull null
                val hotspot = BoatFacilities.hotspotAt(boat.type, DeckTile(loc.x, loc.z))?.id ?: return@mapNotNull null
                TrawlingNet(loc, name, tier, size, hotspot)
            }
        if (nets.isEmpty()) {
            return null
        }
        return BoatNets(boat, nets.sortedBy { it.hotspot }).also { boats[boat] = it }
    }

    /** The boat is gone: its nets with it. Returns what they held. */
    public fun remove(boat: Boat): BoatNets? = boats.remove(boat)

    /** Every boat with nets, for the catch rolls. */
    public val all: Collection<BoatNets>
        get() = boats.values

    /** Moves [net] to [depth], playing its animation; false if it's already there. */
    public fun setDepth(nets: BoatNets, net: TrawlingNet, depth: Int, player: Player?): Boolean {
        if (net.depth == depth) {
            return false
        }
        val from = net.depth
        net.depth = depth
        BoatDeck.animate(nets.boat, net.size.locMove(from, depth)) { it == net.loc }
        updatePanel(nets, nets.boat.owner)
        if (player != null && player !== nets.boat.owner) {
            updatePanel(nets, player)
        }
        return true
    }

    /** The sidepanel's net rows for [player]. */
    public fun updatePanel(nets: BoatNets, player: Player) {
        for (i in 0 until PANEL_NETS) {
            val net = nets.nets.getOrNull(i)
            player.setVarbit(depthVarbit(i), net?.depth ?: 0)
            player.setVarbit(hotspotVarbit(i), net?.hotspot ?: 0)
        }
    }

    /** Clears the sidepanel's net rows. */
    public fun clearPanel(player: Player) {
        for (i in 0 until PANEL_NETS) {
            player.setVarbit(depthVarbit(i), 0)
            player.setVarbit(hotspotVarbit(i), 0)
        }
    }

    /** Tests only. */
    public fun clear() {
        boats.clear()
    }

    public companion object {
        public const val PANEL_NETS: Int = 2

        /** The sidepanel's facility rows: four buttons a row, the first hotspot's in the fourth row. */
        public const val ROW_BUTTONS: Int = 4
        public const val ROW_HOTSPOT0: Int = 3

        private val DEPTH_VARBITS: List<String> =
            listOf(
                "varbit.sailing_sidepanel_boat_trawling_net_0_depth",
                "varbit.sailing_sidepanel_boat_trawling_net_1_depth",
            )

        private val HOTSPOT_VARBITS: List<String> =
            listOf(
                "varbit.sailing_sidepanel_boat_trawling_net_0_hotspot_id",
                "varbit.sailing_sidepanel_boat_trawling_net_1_hotspot_id",
            )

        public fun depthVarbit(index: Int): String = DEPTH_VARBITS[index]

        public fun hotspotVarbit(index: Int): String = HOTSPOT_VARBITS[index]

        /** The hotspot and button a sidepanel click lands on, or null above the facility rows. */
        public fun rowButton(comsub: Int): Pair<Int, Int>? {
            val row = comsub / ROW_BUTTONS - ROW_HOTSPOT0
            return if (row < 0) null else row to comsub % ROW_BUTTONS
        }
    }
}
