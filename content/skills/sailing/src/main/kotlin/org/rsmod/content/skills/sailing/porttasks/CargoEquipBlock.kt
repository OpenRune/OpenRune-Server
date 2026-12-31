package org.rsmod.content.skills.sailing.porttasks

import dev.openrune.types.ItemServerType
import dev.openrune.util.Wearpos
import org.rsmod.api.player.hook.HeldEquipValidateHook
import org.rsmod.game.entity.Player

/**
 * A crate in the hands takes both of them: nothing can be wielded or held in the off hand until
 */
public class CargoEquipBlock : HeldEquipValidateHook {
    override fun validate(player: Player, type: ItemServerType): String? {
        if (PortTasks.heldCrate(player) == null) {
            return null
        }
        val slots = setOf(type.wearpos1, type.wearpos2, type.wearpos3)
        val hands = Wearpos.RightHand.slot in slots || Wearpos.LeftHand.slot in slots
        return if (hands) HANDS_FULL else null
    }

    private companion object {
        const val HANDS_FULL = "You can't do that while you're holding cargo in your hands."
    }
}
