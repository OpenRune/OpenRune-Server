package org.rsmod.content.skills.sailing

import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player

/**
 * The boat its owner logged out aboard. In OSRS logging out on a boat keeps it where it was, and
 * angle, level and whether it was moored at its port.
 */
public object BoatAtSea {
    public data class Saved(val slot: Int, val placement: BoatPlacement, val moored: Boolean)

    public fun save(player: Player, boat: Boat) {
        val motion = boat.motion
        val moored = if (boat.dockedAt != null) 1 else 0
        val state =
            boat.slot or
                (motion.angle shl ANGLE_SHIFT) or
                (motion.level shl LEVEL_SHIFT) or
                (moored shl MOORED_SHIFT)
        VarPlayerIntMapSetter.set(player, FINE_X, motion.fineX)
        VarPlayerIntMapSetter.set(player, FINE_Z, motion.fineZ)
        VarPlayerIntMapSetter.set(player, STATE, state)
    }

    /** The boat saved at logout, if any, which is forgotten once read. */
    public fun take(player: Player): Saved? {
        val state = player.vars[STATE]
        val fineX = player.vars[FINE_X]
        val fineZ = player.vars[FINE_Z]
        clear(player)
        val slot = state and SLOT_MASK
        if (slot == 0) {
            return null
        }
        val angle = (state shr ANGLE_SHIFT) and ANGLE_MASK
        val level = (state shr LEVEL_SHIFT) and LEVEL_MASK
        val moored = (state shr MOORED_SHIFT) and 1 == 1
        return Saved(slot, BoatPlacement(fineX, fineZ, level, angle), moored)
    }

    public fun clear(player: Player) {
        for (varp in listOf(FINE_X, FINE_Z, STATE)) {
            if (player.vars[varp] != 0) {
                VarPlayerIntMapSetter.set(player, varp, 0)
            }
        }
    }

    private const val FINE_X = "varp.sailing_boat_at_sea_fine_x"
    private const val FINE_Z = "varp.sailing_boat_at_sea_fine_z"
    private const val STATE = "varp.sailing_boat_at_sea_state"

    private const val SLOT_MASK = 0x7
    private const val ANGLE_SHIFT = 3
    private const val ANGLE_MASK = 0x7FF
    private const val LEVEL_SHIFT = 14
    private const val LEVEL_MASK = 0x3
    private const val MOORED_SHIFT = 16
}
