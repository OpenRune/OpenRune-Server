package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player

/**
 * One of the two anchors a boat can have built: its raised loc (as built) and lowered loc, and
 * `Anchor.Sailing.js`). The cache has no large drop for the player, so both use the small one.
 */
public data class AnchorKind(
    val raised: String,
    val lowered: String,
    val playerDrop: String,
    val playerPull: String,
    val drop: String,
    val pull: String,
)

/**
 * anchored boat stays held when boarded again, and shows its anchor lowered.
 */
public object BoatAnchor {
    public val KINDS: List<AnchorKind> =
        listOf(
            AnchorKind(
                raised = "loc.sailing_anchor_raised_2x5",
                lowered = "loc.sailing_anchor_lowered_2x5",
                playerDrop = "seq.human_sailing_anchor01_small01_drop01",
                playerPull = "seq.human_sailing_anchor01_small01_pull01",
                drop = "seq.sailing_facilities_anchor01_small01_drop01",
                pull = "seq.sailing_facilities_anchor01_small01_pull01",
            ),
            AnchorKind(
                raised = "loc.sailing_anchor_raised_3x8",
                lowered = "loc.sailing_anchor_lowered_3x8",
                playerDrop = "seq.human_sailing_anchor01_small01_drop01",
                playerPull = "seq.human_sailing_anchor01_large01_pull01",
                drop = "seq.sailing_facilities_anchor01_large01_drop01",
                pull = "seq.sailing_facilities_anchor01_large01_pull01",
            ),
        )

    /** Each boat slot's bit (slot 1 is bit 0): set while that boat is at anchor. */
    public const val VARP: String = "varp.sailing_boat_anchored"

    /** The anchor kind whose raised or lowered loc is [name] (with or without its `loc.`). */
    public fun kindOf(name: String): AnchorKind? {
        val full = if (name.startsWith("loc.")) name else "loc.$name"
        return KINDS.firstOrNull { it.raised == full || it.lowered == full }
    }

    /** Whether [facility] is an anchor. */
    public fun isAnchor(facility: Facility): Boolean = kindOf(locName(facility.loc)) != null

    public fun isDown(player: Player, slot: Int): Boolean = (player.vars[VARP] shr (slot - 1)) and 1 == 1

    public fun setDown(player: Player, slot: Int, down: Boolean) {
        val bit = 1 shl (slot - 1)
        val value = player.vars[VARP]
        VarPlayerIntMapSetter.set(player, VARP, if (down) value or bit else value and bit.inv())
    }

    /** Whether the boat in [slot] has an anchor built. */
    public fun hasAnchor(player: Player, slot: Int, type: BoatType): Boolean =
        BoatFacilities.built(player, slot, type).values.any(::isAnchor)

    /** Whether the boat in [slot] is held at anchor: left anchored, and still with an anchor. */
    public fun holds(player: Player, slot: Int, type: BoatType): Boolean {
        if (!isDown(player, slot)) {
            return false
        }
        if (!hasAnchor(player, slot, type)) {
            setDown(player, slot, false)
            return false
        }
        return true
    }

    private fun locName(id: Int): String = checkNotNull(ServerCacheManager.getObject(id)).internalName
}
