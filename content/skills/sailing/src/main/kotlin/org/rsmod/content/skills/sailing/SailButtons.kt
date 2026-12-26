package org.rsmod.content.skills.sailing

/**
 * BSD-2-Clause). Slot 0 raises full sail from rest and otherwise stops; slot 1 reverses from rest
 * and lowers a step; slot 2 sets half sail from rest and raises a step.
 */
public object SailButtons {
    public fun next(slot: Int, mode: BoatMoveMode): BoatMoveMode? =
        when (slot) {
            0 -> if (mode == BoatMoveMode.Stopped) BoatMoveMode.Full else BoatMoveMode.Stopped
            1 ->
                when (mode) {
                    BoatMoveMode.Stopped -> BoatMoveMode.Reverse
                    BoatMoveMode.Full -> BoatMoveMode.Half
                    BoatMoveMode.Half -> BoatMoveMode.Stopped
                    BoatMoveMode.Reverse -> null
                }
            2 ->
                when (mode) {
                    BoatMoveMode.Stopped -> BoatMoveMode.Half
                    BoatMoveMode.Half -> BoatMoveMode.Full
                    BoatMoveMode.Reverse -> BoatMoveMode.Stopped
                    BoatMoveMode.Full -> null
                }
            else -> null
        }

    public fun sound(from: BoatMoveMode, to: BoatMoveMode): String? =
        when (from to to) {
            BoatMoveMode.Stopped to BoatMoveMode.Half -> "synth.sailing_sail_down_to_half_01"
            BoatMoveMode.Stopped to BoatMoveMode.Full -> "synth.sailing_sail_down_to_full_02"
            BoatMoveMode.Half to BoatMoveMode.Full -> "synth.sailing_sail_half_to_full_01"
            BoatMoveMode.Full to BoatMoveMode.Half -> "synth.sailing_sail_full_to_half_01"
            BoatMoveMode.Half to BoatMoveMode.Stopped -> "synth.sailing_sail_half_to_down_01"
            BoatMoveMode.Full to BoatMoveMode.Stopped -> "synth.sailing_sail_full_to_down_01"
            else -> null
        }
}
